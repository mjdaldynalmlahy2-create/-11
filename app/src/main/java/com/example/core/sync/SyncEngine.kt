package com.example.core.sync

import androidx.room.withTransaction
import com.example.core.common.AppPreferences
import com.example.core.common.ArabicTextUtils
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.core.common.SyncMode
import com.example.core.common.SyncWatermarks
import com.example.core.database.ActivityLogEntity
import com.example.core.database.AppDatabase
import com.example.core.database.AuditAction
import com.example.core.database.AuditLogEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.FeedbackEntity
import com.example.core.database.ItemBudgetEntity
import com.example.core.database.NoteEntity
import com.example.core.database.NoteStatus
import com.example.core.database.NoteType
import com.example.core.database.PaymentEntity
import com.example.core.database.ReceivableEntity
import com.example.core.database.ReceivableType
import com.example.core.database.SyncOpEntity
import com.example.core.database.SyncOpType
import com.example.core.database.SyncState
import com.example.core.network.ActivityDoc
import com.example.core.network.AuditDoc
import com.example.core.network.ExpenseDoc
import com.example.core.network.FeedbackDoc
import com.example.core.network.FirestoreErrorHandler
import com.example.core.network.FirestoreRemoteDataSource
import com.example.core.network.ItemBudgetDoc
import com.example.core.network.NoteDoc
import com.example.core.network.OperationType
import com.example.core.network.PaymentDoc
import com.example.core.network.ReceivableDoc
import com.example.domain.ConsumptionTracker
import com.google.firebase.Timestamp
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Date

data class SyncProgressState(
    val syncing: Boolean = false,
    val currentStep: Int = 0,
    val totalSteps: Int = 0,
    val statusText: String = "",
    val summaryBanner: String? = null,
    val conflictAlertCount: Int = 0,
    val lastSyncedAt: Long = 0L
)

private object ProcessSyncExecutionLock {
    // A process-wide mutex coordinates repository-driven sync and WorkManager
    // workers, which construct separate SyncEngine instances.
    val mutex = Mutex()
}

private data class CollectionPullResult<T>(
    val docs: List<T>,
    val maxWatermarkMillis: Long
)

class SyncEngine(
    private val db: AppDatabase,
    private val remote: FirestoreRemoteDataSource,
    private val prefs: AppPreferences
) {
    private val syncMutex = ProcessSyncExecutionLock.mutex
    private val _progress = MutableStateFlow(SyncProgressState())
    val progress: StateFlow<SyncProgressState> = _progress.asStateFlow()

    private val backoffScheduleMs = listOf(30_000L, 60_000L, 120_000L, 300_000L, 900_000L)

    companion object {
        internal const val TARGETED_EXISTENCE_THRESHOLD = 50
        internal const val DELTA_OVERLAP_MS = 5_000L
        internal const val FULL_RECONCILE_INTERVAL_MS = 24L * 3600_000L
        internal const val DEFAULT_PULL_PAGE_SIZE = 200

        internal fun entityDependencyPriority(entityType: String): Int = when (entityType) {
            "BUDGET" -> 0
            "RECEIVABLE" -> 1
            "EXPENSE" -> 2
            "PAYMENT" -> 3
            "NOTE" -> 4
            "AUDIT" -> 5
            else -> 6
        }

        internal fun sortOpsForBatch(ops: List<SyncOpEntity>): List<SyncOpEntity> =
            ops.sortedWith(compareBy<SyncOpEntity>({ entityDependencyPriority(it.entityType) }, { it.createdAt }))

        internal fun computeNextWatermark(current: Long, observedTimestamps: Iterable<Long>): Long {
            val maxObserved = observedTimestamps.maxOrNull() ?: 0L
            return maxOf(current, maxObserved)
        }
    }

    suspend fun runSyncNow(isManual: Boolean = false): Result<String> {
        val settings = prefs.settingsFlow.first()
        if (settings.syncMode == SyncMode.OFFLINE_FROZEN) {
            return Result.failure(IllegalStateException("🔌 وضع القطع مفعل - المزامنة معطلة"))
        }
        val uid = remote.currentUserId()
        val fid = settings.activeFamilyId
        if (uid.isNullOrBlank() || fid.isBlank()) {
            return Result.failure(IllegalStateException("⚠️ لا يوجد حساب عائلة متصل للمزامنة"))
        }
        if (!syncMutex.tryLock()) {
            return Result.failure(IllegalStateException("المزامنة جارية بالفعل..."))
        }

        return try {
            val familyRes = remote.getFamily(fid)
            val family = familyRes.getOrElse { throw it }
                ?: throw IllegalStateException("العائلة غير موجودة أو لم تعد متاحة لهذا الحساب")
            val memberUids = family.memberUids.distinct()
            if (uid !in memberUids) {
                throw IllegalStateException("الحساب الحالي ليس عضواً في هذه العائلة")
            }
            val ownerUid = family.ownerUid.ifBlank {
                throw IllegalStateException("بيانات مالك العائلة غير مكتملة")
            }

            val pendingOps = db.syncAndDiagnosticsDao().getAllPendingOpsSync()
            val now = System.currentTimeMillis()
            val eligibleOpsRaw = if (isManual) pendingOps else pendingOps.filter { it.nextRetryAt <= now }
            val eligibleOps = sortOpsForBatch(eligibleOpsRaw)

            _progress.value = SyncProgressState(
                syncing = true,
                currentStep = 0,
                totalSteps = eligibleOps.size + 2,
                statusText = "⚡⚡⚡ جاري رفع البيانات بسرعة البرق..."
            )

            var uploadedCount = 0
            var deletedCount = 0
            var downloadedCount = 0
            var conflictCount = 0

            val famRef = remote.db.collection("families").document(fid)

            // 1. PUSH in dependency-sorted batches of max 400.
            // Skip all existence scans when there are no pending ops to push.
            if (eligibleOps.isNotEmpty()) {
                val opsByType = eligibleOps.groupBy { it.entityType }
                val (existingExpenseIds, existingBudgetIds, existingRecIds, existingNoteIds, existingPaymentIds, existingAuditIds) = coroutineScope {
                    val expTask = async {
                        val ids = opsByType["EXPENSE"].orEmpty().map { it.entityId }.distinct()
                        resolveExistingIds(famRef.collection("expenses"), uid, ids)
                    }
                    val bgtTask = async {
                        val ids = opsByType["BUDGET"].orEmpty().map { sanitizeFirestoreDocId(it.entityId) }.distinct()
                        resolveExistingIds(famRef.collection("budgets"), uid, ids)
                    }
                    val recTask = async {
                        val ids = opsByType["RECEIVABLE"].orEmpty().map { it.entityId }.distinct()
                        resolveExistingIds(famRef.collection("receivables"), uid, ids)
                    }
                    val noteTask = async {
                        val ids = opsByType["NOTE"].orEmpty().map { it.entityId }.distinct()
                        resolveExistingIds(famRef.collection("notes"), uid, ids)
                    }
                    val payTask = async {
                        val ids = opsByType["PAYMENT"].orEmpty().map { it.entityId }.distinct()
                        resolveExistingIds(famRef.collection("payments"), uid, ids)
                    }
                    val audTask = async {
                        val ids = opsByType["AUDIT"].orEmpty().map { it.entityId }.distinct()
                        runCatching { resolveExistingIds(famRef.collection("audit"), uid, ids) }.getOrDefault(emptySet())
                    }
                    ExistingIdBundle(
                        expTask.await(),
                        bgtTask.await(),
                        recTask.await(),
                        noteTask.await(),
                        payTask.await(),
                        audTask.await()
                    )
                }

                val chunks = eligibleOps.chunked(400)
                for (chunk in chunks) {
                    val uploadedBeforeChunk = uploadedCount
                    val deletedBeforeChunk = deletedCount
                    val batch = remote.db.batch()

                    for (op in chunk) {
                        when (op.entityType) {
                            "EXPENSE" -> {
                                val exp = db.expenseDao().getById(op.entityId)
                                val docRef = famRef.collection("expenses").document(op.entityId)
                                if (op.op == SyncOpType.PURGE) {
                                    batch.delete(docRef)
                                    deletedCount++
                                } else if (exp != null) {
                                    val readable = if (exp.hidden) listOf(ownerUid) else memberUids
                                    val existsRemotely = op.entityId in existingExpenseIds
                                    val payload = buildExpenseMap(fid, ownerUid, readable, exp, includeCreatedAt = !existsRemotely)
                                    if (existsRemotely) {
                                        batch.update(docRef, payload)
                                    } else {
                                        batch.set(docRef, payload)
                                    }
                                    if (exp.deletedAt != null) deletedCount++ else uploadedCount++
                                }
                            }
                            "BUDGET" -> {
                                val b = db.budgetDao().getByKey(op.entityId)
                                val docId = sanitizeFirestoreDocId(op.entityId)
                                val docRef = famRef.collection("budgets").document(docId)
                                if (op.op == SyncOpType.DELETE || b == null) {
                                    batch.delete(docRef)
                                } else {
                                    val fields = mutableMapOf<String, Any>(
                                        "familyId" to fid,
                                        "ownerUid" to ownerUid,
                                        "readableByUids" to memberUids,
                                        "itemKey" to b.itemKey,
                                        "displayName" to b.displayName.take(120),
                                        "monthlyBudgetMinor" to b.monthlyBudgetMinor,
                                        "updatedBy" to uid,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                    if (docId in existingBudgetIds) {
                                        batch.update(docRef, fields)
                                    } else {
                                        fields["createdAt"] = FieldValue.serverTimestamp()
                                        batch.set(docRef, fields)
                                    }
                                }
                                uploadedCount++
                            }
                            "RECEIVABLE" -> {
                                val r = db.receivableDao().getById(op.entityId)
                                val docRef = famRef.collection("receivables").document(op.entityId)
                                if (op.op == SyncOpType.PURGE) {
                                    batch.delete(docRef)
                                } else if (r != null) {
                                    val map = mutableMapOf<String, Any>(
                                        "familyId" to fid,
                                        "ownerUid" to ownerUid,
                                        "readableByUids" to memberUids,
                                        "person" to r.person.take(120),
                                        "totalMinor" to r.totalMinor,
                                        "type" to r.type.name,
                                        "dateMillis" to r.dateMillis,
                                        "note" to r.note.take(500),
                                        "paid" to r.paid,
                                        "createdBy" to r.createdBy,
                                        "createdByName" to r.createdByName.take(80),
                                        "version" to r.version,
                                        "updatedAt" to FieldValue.serverTimestamp()
                                    )
                                    r.dueDateMillis?.let { map["dueDateMillis"] = it }
                                    r.deletedAt?.let { map["deletedAtMillis"] = it }
                                    if (op.entityId in existingRecIds) {
                                        batch.update(docRef, map)
                                    } else {
                                        map["createdAt"] = FieldValue.serverTimestamp()
                                        batch.set(docRef, map)
                                    }
                                    uploadedCount++
                                }
                            }
                            "PAYMENT" -> {
                                val docRef = famRef.collection("payments").document(op.entityId)
                                if (op.op == SyncOpType.PURGE) {
                                    if (op.entityId in existingPaymentIds) {
                                        batch.delete(docRef)
                                        deletedCount++
                                    }
                                } else {
                                    val p = db.receivableDao().observeAllPayments().first().firstOrNull { it.id == op.entityId }
                                    if (p != null && p.id !in existingPaymentIds) {
                                        batch.set(
                                            docRef,
                                            mapOf(
                                                "familyId" to fid,
                                                "ownerUid" to ownerUid,
                                                "readableByUids" to memberUids,
                                                "receivableId" to p.receivableId,
                                                "amountMinor" to p.amountMinor,
                                                "paidAtMillis" to p.paidAtMillis,
                                                "note" to p.note.take(500),
                                                "createdBy" to uid,
                                                "createdAt" to FieldValue.serverTimestamp(),
                                                "updatedAt" to FieldValue.serverTimestamp()
                                            )
                                        )
                                        uploadedCount++
                                    }
                                }
                            }
                            "NOTE" -> {
                                val docRef = famRef.collection("notes").document(op.entityId)
                                if (op.op == SyncOpType.PURGE) {
                                    if (op.entityId in existingNoteIds) {
                                        batch.delete(docRef)
                                        deletedCount++
                                    }
                                } else {
                                    val n = db.noteDao().getById(op.entityId)
                                    if (n != null) {
                                        val readable = listOf(ownerUid, n.authorUid).distinct()
                                        val map = mutableMapOf<String, Any>(
                                            "familyId" to fid,
                                            "ownerUid" to ownerUid,
                                            "readableByUids" to readable,
                                            "text" to n.text.take(1000),
                                            "authorUid" to n.authorUid,
                                            "authorName" to n.authorName.take(80),
                                            "authorRole" to n.authorRole,
                                            "type" to n.type.name,
                                            "status" to n.status.name,
                                            "createdAtMillis" to n.createdAt,
                                            "updatedAt" to FieldValue.serverTimestamp()
                                        )
                                        n.relatedExpenseId?.let { map["relatedExpenseId"] = it }
                                        n.relatedItemKey?.let { map["relatedItemKey"] = it }
                                        n.adminReply?.let { map["adminReply"] = it.take(1000) }
                                        n.repliedByName?.let { map["repliedByName"] = it.take(80) }
                                        n.repliedAtMillis?.let { map["repliedAtMillis"] = it }
                                        n.deletedAt?.let { map["deletedAtMillis"] = it }
                                        if (n.id in existingNoteIds) {
                                            batch.update(docRef, map)
                                        } else {
                                            map["createdAt"] = FieldValue.serverTimestamp()
                                            batch.set(docRef, map)
                                        }
                                        uploadedCount++
                                    }
                                }
                            }
                            "AUDIT" -> {
                                val aud = db.auditAndActivityDao().getAuditById(op.entityId)
                                if (aud != null && aud.id !in existingAuditIds &&
                                    (aud.actorUid == uid || aud.actorUid == "local_owner")
                                ) {
                                    val docRef = famRef.collection("audit").document(aud.id)
                                    batch.set(
                                        docRef,
                                        mapOf(
                                            "familyId" to fid,
                                            "ownerUid" to ownerUid,
                                            "readableByUids" to memberUids,
                                            "entityType" to aud.entityType.take(40),
                                            "entityId" to aud.entityId.take(128),
                                            "action" to aud.action.name,
                                            "actorUid" to uid,
                                            "actorName" to aud.actorName.ifBlank { "عضو" }.take(80),
                                            "atMillis" to aud.at.coerceAtLeast(1L),
                                            "diffJson" to aud.diffJson.take(2000),
                                            "createdAt" to FieldValue.serverTimestamp()
                                        )
                                    )
                                    uploadedCount++
                                }
                            }
                        }
                    }

                    try {
                        withTimeout(15_000L) { batch.commit().await() }
                        db.withTransaction {
                            for (op in chunk) {
                                db.syncAndDiagnosticsDao().deleteOp(op.id)
                                if (op.entityType == "EXPENSE") {
                                    db.expenseDao().getById(op.entityId)?.let { exp ->
                                        db.expenseDao().upsert(
                                            exp.copy(
                                                syncState = SyncState.SYNCED,
                                                baseVersion = exp.version,
                                                baseSnapshotJson = null
                                            )
                                        )
                                    }
                                }
                            }
                        }
                        _progress.value = _progress.value.copy(currentStep = _progress.value.currentStep + chunk.size)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        uploadedCount = uploadedBeforeChunk
                        deletedCount = deletedBeforeChunk
                        FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "families/$fid/batch")
                        val retryAt = System.currentTimeMillis()
                        db.withTransaction {
                            for (op in chunk) {
                                val nextAttempt = op.attempts + 1
                                val delayMs = backoffScheduleMs[(nextAttempt - 1).coerceIn(0, backoffScheduleMs.lastIndex)]
                                db.syncAndDiagnosticsDao().markOpFailed(op.id, nextAttempt, retryAt + delayMs, e.message)
                            }
                        }
                    }
                }
            }

            // Keep locally queued changes authoritative if a write was deferred or failed.
            val unresolvedOps = db.syncAndDiagnosticsDao().getAllPendingOpsSync()
            val pendingBudgetKeys = unresolvedOps.filter { it.entityType == "BUDGET" }.map { it.entityId }.toSet()
            val pendingReceivableIds = unresolvedOps.filter { it.entityType == "RECEIVABLE" }.map { it.entityId }.toSet()
            val pendingPaymentIds = unresolvedOps.filter { it.entityType == "PAYMENT" }.map { it.entityId }.toSet()
            val pendingNoteIds = unresolvedOps.filter { it.entityType == "NOTE" }.map { it.entityId }.toSet()

            // 2. PULL concurrently using incremental updatedAt watermarks (falling back to initial/periodic full pull).
            _progress.value = _progress.value.copy(
                currentStep = eligibleOps.size + 1,
                statusText = "⚡ جاري جلب التحديثات من السحابة..."
            )

            val prevWatermarks = if (settings.lastPulledAtMillis == 0L) {
                SyncWatermarks()
            } else {
                prefs.getSyncWatermarks(fid, uid)
            }
            val needFullReconcile = prevWatermarks.fullReconcileAt == 0L ||
                prevWatermarks.expensesAt == 0L ||
                (now - prevWatermarks.fullReconcileAt >= FULL_RECONCILE_INTERVAL_MS)

            val (expensePull, budgetPull, recPull, payPull, notePull, actPull, auditPull, feedbackPull) = coroutineScope {
                val expTask = async {
                    pullUpdatedCollection(
                        col = famRef.collection("expenses"),
                        uid = uid,
                        watermarkMillis = prevWatermarks.expensesAt,
                        fullScan = needFullReconcile
                    ) { snap -> snap.toObject(ExpenseDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                }
                val bgtTask = async {
                    pullUpdatedCollection(
                        col = famRef.collection("budgets"),
                        uid = uid,
                        watermarkMillis = prevWatermarks.budgetsAt,
                        fullScan = needFullReconcile
                    ) { snap -> snap.toObject(ItemBudgetDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                }
                val recTask = async {
                    pullUpdatedCollection(
                        col = famRef.collection("receivables"),
                        uid = uid,
                        watermarkMillis = prevWatermarks.receivablesAt,
                        fullScan = needFullReconcile
                    ) { snap -> snap.toObject(ReceivableDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                }
                val payTask = async {
                    pullUpdatedCollection(
                        col = famRef.collection("payments"),
                        uid = uid,
                        watermarkMillis = prevWatermarks.paymentsAt,
                        fullScan = needFullReconcile
                    ) { snap -> snap.toObject(PaymentDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                }
                val noteTask = async {
                    pullUpdatedCollection(
                        col = famRef.collection("notes"),
                        uid = uid,
                        watermarkMillis = prevWatermarks.notesAt,
                        fullScan = needFullReconcile
                    ) { snap -> snap.toObject(NoteDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                }
                val actTask = async {
                    runCatching {
                        pullLogCollection(
                            col = famRef.collection("activity"),
                            uid = uid,
                            lastAtMillis = prevWatermarks.activityAt,
                            limitCount = 100L
                        ) { snap ->
                            snap.toObject(ActivityDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }.let { docs ->
                            val maxAt = computeNextWatermark(
                                prevWatermarks.activityAt,
                                docs.map { if (it.atMillis > 0L) it.atMillis else (it.createdAt?.toDate()?.time ?: 0L) }
                            )
                            CollectionPullResult(docs, maxAt)
                        }
                    }.getOrNull()
                }
                val auditTask = async {
                    runCatching {
                        pullLogCollection(
                            col = famRef.collection("audit"),
                            uid = uid,
                            lastAtMillis = prevWatermarks.auditAt,
                            limitCount = 200L
                        ) { snap ->
                            snap.toObject(AuditDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }.let { docs ->
                            val maxAt = computeNextWatermark(
                                prevWatermarks.auditAt,
                                docs.map { if (it.atMillis > 0L) it.atMillis else (it.createdAt?.toDate()?.time ?: 0L) }
                            )
                            CollectionPullResult(docs, maxAt)
                        }
                    }.getOrNull()
                }
                val fbTask = async {
                    runCatching {
                        pullLogCollection(
                            col = famRef.collection("feedback"),
                            uid = uid,
                            lastAtMillis = prevWatermarks.feedbackAt,
                            limitCount = 100L
                        ) { snap ->
                            snap.toObject(FeedbackDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        }.let { docs ->
                            val maxAt = computeNextWatermark(
                                prevWatermarks.feedbackAt,
                                docs.map { if (it.atMillis > 0L) it.atMillis else (it.createdAt?.toDate()?.time ?: 0L) }
                            )
                            CollectionPullResult(docs, maxAt)
                        }
                    }.getOrNull()
                }
                PullBundle(
                    expTask.await(),
                    bgtTask.await(),
                    recTask.await(),
                    payTask.await(),
                    noteTask.await(),
                    actTask.await(),
                    auditTask.await(),
                    fbTask.await()
                )
            }

            // Apply all pulled records atomically inside a single Room transaction.
            db.withTransaction {
                for (rDoc in expensePull.docs) {
                    val local = db.expenseDao().getById(rDoc.id)
                    if (local == null) {
                        db.expenseDao().upsert(rDoc.toLocalEntity())
                        downloadedCount++
                    } else {
                        val resolution = mergeExpense(local, rDoc)
                        if (resolution.first != local) {
                            db.expenseDao().upsert(resolution.first)
                            if (resolution.second) conflictCount++ else downloadedCount++
                        }
                    }
                }

                budgetPull.docs.forEach { b ->
                    if (b.itemKey !in pendingBudgetKeys) {
                        db.budgetDao().upsert(
                            ItemBudgetEntity(
                                itemKey = b.itemKey,
                                displayName = b.displayName,
                                monthlyBudgetMinor = b.monthlyBudgetMinor,
                                updatedAt = b.updatedAt?.toDate()?.time ?: System.currentTimeMillis(),
                                updatedBy = b.updatedBy
                            )
                        )
                    }
                }

                recPull.docs.forEach { r ->
                    if (r.id !in pendingReceivableIds) {
                        db.receivableDao().upsertReceivable(
                            ReceivableEntity(
                                id = r.id,
                                person = r.person,
                                totalMinor = r.totalMinor,
                                type = enumValues<ReceivableType>().firstOrNull { it.name == r.type } ?: ReceivableType.RECEIVABLE,
                                dateMillis = r.dateMillis,
                                dueDateMillis = r.dueDateMillis,
                                note = r.note,
                                paid = r.paid,
                                createdBy = r.createdBy,
                                createdByName = r.createdByName,
                                createdAt = r.createdAt?.toDate()?.time ?: r.dateMillis,
                                updatedAt = r.updatedAt?.toDate()?.time ?: r.dateMillis,
                                version = r.version,
                                deletedAt = r.deletedAtMillis,
                                syncState = SyncState.SYNCED
                            )
                        )
                    }
                }

                payPull.docs.forEach { p ->
                    if (p.id !in pendingPaymentIds) {
                        db.receivableDao().insertPayment(
                            PaymentEntity(
                                id = p.id,
                                receivableId = p.receivableId,
                                amountMinor = p.amountMinor,
                                paidAtMillis = p.paidAtMillis,
                                note = p.note,
                                createdBy = p.createdBy,
                                syncState = SyncState.SYNCED
                            )
                        )
                    }
                }

                notePull.docs.forEach { n ->
                    if (n.id !in pendingNoteIds) {
                        db.noteDao().upsert(
                            NoteEntity(
                                id = n.id,
                                text = n.text,
                                authorUid = n.authorUid,
                                authorName = n.authorName,
                                authorRole = n.authorRole,
                                type = enumValues<NoteType>().firstOrNull { it.name == n.type } ?: NoteType.GENERAL,
                                relatedExpenseId = n.relatedExpenseId,
                                relatedItemKey = n.relatedItemKey,
                                status = enumValues<NoteStatus>().firstOrNull { it.name == n.status } ?: NoteStatus.PENDING,
                                adminReply = n.adminReply,
                                repliedByName = n.repliedByName,
                                repliedAtMillis = n.repliedAtMillis,
                                createdAt = n.createdAtMillis,
                                deletedAt = n.deletedAtMillis,
                                syncState = SyncState.SYNCED
                            )
                        )
                    }
                }

                if (actPull != null && actPull.docs.isNotEmpty()) {
                    actPull.docs.forEach { act ->
                        db.auditAndActivityDao().insertActivity(
                            ActivityLogEntity(
                                id = act.id,
                                uid = act.uid,
                                displayName = act.displayName.ifBlank { "عضو" },
                                role = act.role,
                                at = if (act.atMillis > 0L) act.atMillis else (act.createdAt?.toDate()?.time ?: System.currentTimeMillis()),
                                deviceLabel = act.deviceLabel
                            )
                        )
                    }
                    db.auditAndActivityDao().trimActivityLogs()
                }

                if (auditPull != null && auditPull.docs.isNotEmpty()) {
                    auditPull.docs.forEach { doc ->
                        val action = enumValues<AuditAction>().firstOrNull { it.name == doc.action } ?: AuditAction.UPDATE
                        db.auditAndActivityDao().insertAudit(
                            AuditLogEntity(
                                id = doc.id,
                                entityType = doc.entityType,
                                entityId = doc.entityId,
                                action = action,
                                actorUid = doc.actorUid,
                                actorName = doc.actorName.ifBlank { "عضو" },
                                at = if (doc.atMillis > 0L) doc.atMillis else (doc.createdAt?.toDate()?.time ?: System.currentTimeMillis()),
                                diffJson = doc.diffJson
                            )
                        )
                    }
                }

                if (feedbackPull != null && feedbackPull.docs.isNotEmpty()) {
                    feedbackPull.docs.forEach { doc ->
                        db.auditAndActivityDao().insertFeedback(
                            FeedbackEntity(
                                id = doc.id,
                                uid = doc.uid,
                                rating = doc.rating.coerceIn(1, 5),
                                comment = doc.comment,
                                at = if (doc.atMillis > 0L) doc.atMillis else (doc.createdAt?.toDate()?.time ?: System.currentTimeMillis()),
                                appVersion = doc.appVersion,
                                androidVersion = doc.androidVersion,
                                locale = doc.locale
                            )
                        )
                    }
                }
            }

            // 3. Recalculate consumption 100ms after sync per Spec 5.4 & 8.4
            delay(100L)
            val active = db.expenseDao().getAllActiveSync()
            val updatedConsumption = ConsumptionTracker.calculateAllItemsConsumption(active)
            if (updatedConsumption.isNotEmpty()) {
                db.expenseDao().updateAll(updatedConsumption)
            }

            val finishedAt = System.currentTimeMillis()
            val nextWatermarks = SyncWatermarks(
                expensesAt = expensePull.maxWatermarkMillis.takeIf { it > 0L } ?: now,
                budgetsAt = budgetPull.maxWatermarkMillis.takeIf { it > 0L } ?: now,
                receivablesAt = recPull.maxWatermarkMillis.takeIf { it > 0L } ?: now,
                paymentsAt = payPull.maxWatermarkMillis.takeIf { it > 0L } ?: now,
                notesAt = notePull.maxWatermarkMillis.takeIf { it > 0L } ?: now,
                activityAt = actPull?.maxWatermarkMillis ?: prevWatermarks.activityAt,
                auditAt = auditPull?.maxWatermarkMillis ?: prevWatermarks.auditAt,
                feedbackAt = feedbackPull?.maxWatermarkMillis ?: prevWatermarks.feedbackAt,
                fullReconcileAt = if (needFullReconcile) finishedAt else prevWatermarks.fullReconcileAt
            )
            prefs.saveSyncWatermarks(fid, uid, nextWatermarks)

            val totalDeferredOpsCount = db.syncAndDiagnosticsDao().getAllPendingOpsSync().size
            val lastSuccessfulSync = if (totalDeferredOpsCount == 0) finishedAt else settings.lastSyncedAtMillis
            prefs.setSyncTimestamps(finishedAt, lastSuccessfulSync)
            val summary = when {
                totalDeferredOpsCount > 0 ->
                    "⚠️ مزامنة جزئية - تحميل $downloadedCount - رفع $uploadedCount - حذف $deletedCount - عمليات مؤجلة $totalDeferredOpsCount"
                downloadedCount == 0 && uploadedCount == 0 && deletedCount == 0 ->
                    "⚡⚡ لا توجد بيانات جديدة - كل شي مزامن!"
                else ->
                    "⚡ مزامنة البيانات - تحميل $downloadedCount - رفع $uploadedCount - حذف $deletedCount"
            }

            _progress.value = SyncProgressState(
                syncing = false,
                currentStep = _progress.value.totalSteps,
                totalSteps = _progress.value.totalSteps,
                statusText = if (totalDeferredOpsCount > 0) "اكتملت المزامنة مع عمليات مؤجلة" else "اكتملت المزامنة بنجاح",
                summaryBanner = summary,
                conflictAlertCount = conflictCount,
                lastSyncedAt = lastSuccessfulSync
            )
            Result.success(summary)
        } catch (e: CancellationException) {
            _progress.value = _progress.value.copy(syncing = false)
            throw e
        } catch (e: Exception) {
            FirestoreErrorHandler.handleFirestoreError(e, OperationType.LIST, "families/$fid")
            _progress.value = _progress.value.copy(syncing = false, summaryBanner = "⚠️ تعذر الاتصال - سيتم حفظ البيانات محلياً")
            Result.failure(e)
        } finally {
            syncMutex.unlock()
        }
    }

    fun isSyncRunning(): Boolean = syncMutex.isLocked

    fun clearBanners() {
        _progress.value = _progress.value.copy(summaryBanner = null, conflictAlertCount = 0)
    }

    private suspend fun resolveExistingIds(
        collection: CollectionReference,
        uid: String,
        targetDocIds: List<String>
    ): Set<String> {
        if (targetDocIds.isEmpty()) return emptySet()
        if (targetDocIds.size > TARGETED_EXISTENCE_THRESHOLD) {
            return fetchAllDocuments(
                collection.whereArrayContains("readableByUids", uid)
            ).map { it.id }.toSet()
        }
        val existing = HashSet<String>(targetDocIds.size)
        for (group in targetDocIds.chunked(16)) {
            val hits = coroutineScope {
                group.map { id ->
                    async {
                        val ref: DocumentReference = collection.document(id)
                        val exists = try {
                            withTimeout(10_000L) { ref.get().await().exists() }
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (_: Exception) {
                            false
                        }
                        if (exists) id else null
                    }
                }.awaitAll()
            }
            hits.forEach { if (it != null) existing.add(it) }
        }
        return existing
    }

    private suspend fun <T> pullUpdatedCollection(
        col: CollectionReference,
        uid: String,
        watermarkMillis: Long,
        fullScan: Boolean,
        mapper: (DocumentSnapshot) -> T?
    ): CollectionPullResult<T> {
        val base = col.whereArrayContains("readableByUids", uid)
        val query = if (!fullScan && watermarkMillis > 0L) {
            val overlapMillis = (watermarkMillis - DELTA_OVERLAP_MS).coerceAtLeast(1L)
            base.whereGreaterThanOrEqualTo("updatedAt", Timestamp(Date(overlapMillis)))
                .orderBy("updatedAt", Query.Direction.ASCENDING)
        } else {
            base.orderBy("updatedAt", Query.Direction.ASCENDING)
        }
        val snapshots = fetchAllDocuments(query, pageSize = DEFAULT_PULL_PAGE_SIZE)
        val timestamps = snapshots.mapNotNull { snap ->
            snap.getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)?.toDate()?.time
        }
        val nextWatermark = computeNextWatermark(watermarkMillis, timestamps)
        return CollectionPullResult(
            docs = snapshots.mapNotNull(mapper),
            maxWatermarkMillis = nextWatermark
        )
    }

    private suspend fun <T> pullLogCollection(
        col: CollectionReference,
        uid: String,
        lastAtMillis: Long,
        limitCount: Long,
        mapper: (DocumentSnapshot) -> T?
    ): List<T> {
        val base = col.whereArrayContains("readableByUids", uid)
        val query = if (lastAtMillis > 0L) {
            base.whereGreaterThan("atMillis", lastAtMillis)
                .orderBy("atMillis", Query.Direction.DESCENDING)
                .limit(limitCount)
        } else {
            base.orderBy("atMillis", Query.Direction.DESCENDING)
                .limit(limitCount)
        }
        val snap = withTimeout(10_000L) { query.get().await() }
        return snap.documents.mapNotNull(mapper)
    }

    /**
     * Reads every matching document in bounded pages.
     */
    private suspend fun fetchAllDocuments(
        baseQuery: Query,
        pageSize: Int = DEFAULT_PULL_PAGE_SIZE
    ): List<DocumentSnapshot> {
        require(pageSize in 1..500) { "Firestore page size must be between 1 and 500" }
        val documents = ArrayList<DocumentSnapshot>()
        var cursor: DocumentSnapshot? = null

        while (true) {
            val pageQuery = (if (cursor == null) baseQuery else baseQuery.startAfter(cursor))
                .limit(pageSize.toLong())
            val page = withTimeout(15_000L) { pageQuery.get().await() }
            documents.addAll(page.documents)

            if (page.size() < pageSize) break
            cursor = page.documents.lastOrNull() ?: break
        }

        return documents
    }

    private fun buildExpenseMap(
        fid: String,
        ownerUid: String,
        readableByUids: List<String>,
        exp: ExpenseEntity,
        includeCreatedAt: Boolean
    ): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "familyId" to fid,
            "ownerUid" to ownerUid,
            "readableByUids" to readableByUids.ifEmpty { listOf(ownerUid) },
            "itemName" to exp.itemName.take(120),
            "itemKey" to exp.itemKey.take(120),
            "beneficiary" to exp.beneficiary.take(120),
            "amountMinor" to exp.amountMinor,
            "currency" to "YER",
            "categoryGroup" to exp.categoryGroup.take(80),
            "notes" to exp.notes.take(2000),
            "spentAtMillis" to exp.spentAt,
            "createdAtMillis" to exp.createdAt,
            "createdBy" to exp.createdBy,
            "createdByName" to exp.createdByName.take(80),
            "updatedBy" to exp.updatedBy,
            "version" to exp.version,
            "hidden" to exp.hidden,
            "editedManually" to exp.editedManually,
            "contentSig" to exp.contentSig.take(64),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (includeCreatedAt) {
            map["createdAt"] = FieldValue.serverTimestamp()
        }
        exp.deletedAt?.takeIf { it > 0L }?.let { map["deletedAtMillis"] = it }
        return map
    }

    /**
     * Implements Spec 5.2 conflict detection & field-level merge.
     * Returns Pair(mergedEntity, isConflict).
     */
    fun mergeExpense(local: ExpenseEntity, remote: ExpenseDoc): Pair<ExpenseEntity, Boolean> {
        if (local.syncState != SyncState.PENDING) {
            return remote.toLocalEntity().copy(
                daysSinceLast = local.daysSinceLast,
                lastPurchaseAt = local.lastPurchaseAt,
                tracked = local.tracked
            ) to false
        }

        if (remote.version <= local.baseVersion) {
            return local to false
        }

        val remoteEntity = remote.toLocalEntity()
        val base = ExpenseBaseSnapshot.fromJson(local.baseSnapshotJson)

        if (base == null) {
            val coreIdentical = local.itemName == remote.itemName &&
                local.categoryGroup == remote.categoryGroup &&
                local.beneficiary == remote.beneficiary &&
                local.amountMinor == remote.amountMinor &&
                local.spentAt == remote.spentAtMillis &&
                local.notes == remote.notes &&
                local.deletedAt == remote.deletedAtMillis

            if (coreIdentical) {
                return local.copy(
                    version = maxOf(local.version, remote.version),
                    baseVersion = remote.version,
                    syncState = SyncState.SYNCED,
                    conflictPayloadJson = null
                ) to false
            }
            return local.copy(
                syncState = SyncState.CONFLICT,
                conflictPayloadJson = conflictPayload(remote, listOf("wholeRecord"))
            ) to true
        }

        val conflictingFields = ArrayList<String>()

        fun <T> pick(field: String, localValue: T, remoteValue: T, baseValue: T): T = when {
            localValue == remoteValue -> localValue
            localValue == baseValue -> remoteValue
            remoteValue == baseValue -> localValue
            else -> {
                conflictingFields += field
                localValue
            }
        }

        val mergedItemName = pick("itemName", local.itemName, remoteEntity.itemName, base.itemName)
        val mergedBeneficiary = pick("beneficiary", local.beneficiary, remoteEntity.beneficiary, base.beneficiary)
        val mergedAmount = pick("amountMinor", local.amountMinor, remoteEntity.amountMinor, base.amountMinor)
        val mergedCategory = pick("categoryGroup", local.categoryGroup, remoteEntity.categoryGroup, base.categoryGroup)
        val mergedNotes = pick("notes", local.notes, remoteEntity.notes, base.notes)
        val mergedSpentAt = pick("spentAt", local.spentAt, remoteEntity.spentAt, base.spentAt)
        val mergedDeletedAt = pick("deletedAt", local.deletedAt, remoteEntity.deletedAt, base.deletedAt)

        if (conflictingFields.isNotEmpty()) {
            return local.copy(
                syncState = SyncState.CONFLICT,
                conflictPayloadJson = conflictPayload(remote, conflictingFields)
            ) to true
        }

        val mergedItemKey = ArabicTextUtils.normalizeArabic(mergedItemName)
        val matchesRemote = mergedItemName == remoteEntity.itemName &&
            mergedBeneficiary == remoteEntity.beneficiary &&
            mergedAmount == remoteEntity.amountMinor &&
            mergedCategory == remoteEntity.categoryGroup &&
            mergedNotes == remoteEntity.notes &&
            mergedSpentAt == remoteEntity.spentAt &&
            mergedDeletedAt == remoteEntity.deletedAt

        return local.copy(
            itemName = mergedItemName,
            itemKey = mergedItemKey,
            beneficiary = mergedBeneficiary,
            amountMinor = mergedAmount,
            amountText = MoneyUtils.formatNumber(mergedAmount),
            categoryGroup = mergedCategory,
            notes = mergedNotes,
            spentAt = mergedSpentAt,
            dateText = DateTimeUtils.formatOfficialArabicDate(mergedSpentAt),
            contentSig = ArabicTextUtils.computeContentSig(
                mergedItemKey, mergedBeneficiary, mergedAmount, mergedSpentAt
            ),
            deletedAt = mergedDeletedAt,
            version = maxOf(local.version, remote.version),
            baseVersion = remote.version,
            syncState = if (matchesRemote) SyncState.SYNCED else SyncState.PENDING,
            conflictPayloadJson = null,
            baseSnapshotJson = if (matchesRemote) null else ExpenseBaseSnapshot.of(remoteEntity).toJson()
        ) to false
    }

    private fun conflictPayload(remote: ExpenseDoc, fields: List<String>): String =
        JSONObject().apply {
            put("itemName", remote.itemName)
            put("beneficiary", remote.beneficiary)
            put("amountMinor", remote.amountMinor)
            put("spentAtMillis", remote.spentAtMillis)
            put("notes", remote.notes)
            put("categoryGroup", remote.categoryGroup)
            put("version", remote.version)
            put("deletedAtMillis", remote.deletedAtMillis ?: JSONObject.NULL)
            put("updatedBy", remote.updatedBy)
            put("fields", org.json.JSONArray(fields))
        }.toString()

    private fun ExpenseDoc.toLocalEntity(): ExpenseEntity {
        return ExpenseEntity(
            id = id,
            itemName = itemName,
            itemKey = itemKey.ifBlank { ArabicTextUtils.normalizeArabic(itemName) },
            beneficiary = beneficiary.ifBlank { "غير محدد" },
            amountMinor = amountMinor,
            currency = "YER",
            fxRate = null,
            categoryGroup = categoryGroup,
            notes = notes,
            dateText = DateTimeUtils.formatOfficialArabicDate(spentAtMillis),
            amountText = MoneyUtils.formatNumber(amountMinor),
            spentAt = spentAtMillis,
            createdAt = createdAtMillis,
            createdBy = createdBy,
            createdByName = createdByName,
            updatedAt = updatedAt?.toDate()?.time ?: createdAtMillis,
            updatedBy = updatedBy,
            version = version,
            baseVersion = version,
            deletedAt = deletedAtMillis,
            hidden = hidden,
            editedManually = editedManually,
            contentSig = contentSig.ifBlank { ArabicTextUtils.computeContentSig(itemKey, beneficiary, amountMinor, spentAtMillis) },
            syncState = SyncState.SYNCED
        )
    }

    private fun sanitizeFirestoreDocId(key: String): String {
        val hex = key.toByteArray(Charsets.UTF_8).joinToString("") { "%02x".format(it) }
        return "BGT_${hex.take(100)}"
    }

    private data class ExistingIdBundle(
        val expenseIds: Set<String>,
        val budgetIds: Set<String>,
        val receivableIds: Set<String>,
        val noteIds: Set<String>,
        val paymentIds: Set<String>,
        val auditIds: Set<String>
    )

    private data class PullBundle(
        val expenses: CollectionPullResult<ExpenseDoc>,
        val budgets: CollectionPullResult<ItemBudgetDoc>,
        val receivables: CollectionPullResult<ReceivableDoc>,
        val payments: CollectionPullResult<PaymentDoc>,
        val notes: CollectionPullResult<NoteDoc>,
        val activity: CollectionPullResult<ActivityDoc>?,
        val audit: CollectionPullResult<AuditDoc>?,
        val feedback: CollectionPullResult<FeedbackDoc>?
    )
}
