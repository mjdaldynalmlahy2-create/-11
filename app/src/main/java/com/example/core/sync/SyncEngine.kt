package com.example.core.sync

import com.example.core.common.AppPreferences
import com.example.core.common.ArabicTextUtils
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.core.common.SyncMode
import com.example.core.database.ActivityLogEntity
import com.example.core.database.AppDatabase
import com.example.core.database.AuditAction
import com.example.core.database.AuditLogEntity
import com.example.core.database.BudgetChangeSource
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
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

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

class SyncEngine(
    private val db: AppDatabase,
    private val remote: FirestoreRemoteDataSource,
    private val prefs: AppPreferences
) {
    private val syncMutex = ProcessSyncExecutionLock.mutex
    private val _progress = MutableStateFlow(SyncProgressState())
    val progress: StateFlow<SyncProgressState> = _progress.asStateFlow()

    private val backoffScheduleMs = listOf(30_000L, 60_000L, 120_000L, 300_000L, 900_000L)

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
            val eligibleOps = if (isManual) pendingOps else pendingOps.filter { it.nextRetryAt <= now }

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

            // 1. PUSH in batches of max 400
            val famRef = remote.db.collection("families").document(fid)
            val existingExpenseIds = fetchAllDocuments(
                famRef.collection("expenses").whereArrayContains("readableByUids", uid)
            ).map { it.id }.toSet()
            val existingBudgetIds = fetchAllDocuments(
                famRef.collection("budgets").whereArrayContains("readableByUids", uid)
            ).map { it.id }.toSet()
            val existingRecIds = fetchAllDocuments(
                famRef.collection("receivables").whereArrayContains("readableByUids", uid)
            ).map { it.id }.toSet()
            val existingNoteIds = fetchAllDocuments(
                famRef.collection("notes").whereArrayContains("readableByUids", uid)
            ).map { it.id }.toSet()
            val existingPaymentIds = fetchAllDocuments(
                famRef.collection("payments").whereArrayContains("readableByUids", uid)
            ).map { it.id }.toSet()
            val existingAuditIds = if (eligibleOps.any { it.entityType == "AUDIT" }) {
                runCatching {
                    fetchAllDocuments(
                        famRef.collection("audit").whereArrayContains("readableByUids", uid)
                    ).map { it.id }.toSet()
                }.getOrDefault(emptySet())
            } else emptySet()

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
                                val payload = buildExpenseMap(fid, ownerUid, readable, exp, includeCreatedAt = op.entityId !in existingExpenseIds)
                                if (op.entityId in existingExpenseIds) {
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
                                // Only delete a remote payment document that is actually visible to this owner.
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
                                // A local-only demo note may never have been uploaded.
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
                    for (op in chunk) {
                        db.syncAndDiagnosticsDao().deleteOp(op.id)
                        if (op.entityType == "EXPENSE") {
                            db.expenseDao().getById(op.entityId)?.let { exp ->
                                db.expenseDao().upsert(
                                    exp.copy(
                                        syncState = SyncState.SYNCED,
                                        baseVersion = exp.version,
                                        // Local and remote now agree, so there is no
                                        // outstanding ancestor to merge against.
                                        baseSnapshotJson = null
                                    )
                                )
                            }
                        }
                    }
                    _progress.value = _progress.value.copy(currentStep = _progress.value.currentStep + chunk.size)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Counters represent committed writes only; failed batches must not look successful.
                    uploadedCount = uploadedBeforeChunk
                    deletedCount = deletedBeforeChunk
                    FirestoreErrorHandler.handleFirestoreError(e, OperationType.WRITE, "families/$fid/batch")
                    for (op in chunk) {
                        val nextAttempt = op.attempts + 1
                        val delayMs = backoffScheduleMs[(nextAttempt - 1).coerceIn(0, backoffScheduleMs.lastIndex)]
                        db.syncAndDiagnosticsDao().markOpFailed(op.id, nextAttempt, System.currentTimeMillis() + delayMs, e.message)
                    }
                }
            }

            // Keep locally queued changes authoritative if a write was deferred or failed.
            // Otherwise an older cloud snapshot could overwrite the user's unsynced edit
            // (or resurrect a locally deleted budget/note) before its retry succeeds.
            val unresolvedOps = db.syncAndDiagnosticsDao().getAllPendingOpsSync()
            val pendingBudgetKeys = unresolvedOps
                .filter { it.entityType == "BUDGET" }
                .map { it.entityId }
                .toSet()
            val pendingReceivableIds = unresolvedOps
                .filter { it.entityType == "RECEIVABLE" }
                .map { it.entityId }
                .toSet()
            val pendingPaymentIds = unresolvedOps
                .filter { it.entityType == "PAYMENT" }
                .map { it.entityId }
                .toSet()
            val pendingNoteIds = unresolvedOps
                .filter { it.entityType == "NOTE" }
                .map { it.entityId }
                .toSet()

            // 2. PULL (15s timeout per page, up to 300 docs per page)
            _progress.value = _progress.value.copy(
                currentStep = eligibleOps.size + 1,
                statusText = "⚡ جاري جلب البيانات من السحابة..."
            )
            val remoteExpenses = fetchAllDocuments(
                famRef.collection("expenses").whereArrayContains("readableByUids", uid)
            ).mapNotNull {
                it.toObject(ExpenseDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            for (rDoc in remoteExpenses) {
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

            // Pull budgets
            val remoteBudgets = fetchAllDocuments(
                famRef.collection("budgets").whereArrayContains("readableByUids", uid)
            ).mapNotNull {
                it.toObject(ItemBudgetDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            remoteBudgets.forEach { b ->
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

            // Pull receivables & payments & notes
            fetchAllDocuments(
                famRef.collection("receivables").whereArrayContains("readableByUids", uid)
            ).mapNotNull {
                it.toObject(ReceivableDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.forEach { r ->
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

            fetchAllDocuments(
                famRef.collection("payments").whereArrayContains("readableByUids", uid)
            ).mapNotNull {
                it.toObject(PaymentDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.forEach { p ->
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

            fetchAllDocuments(
                famRef.collection("notes").whereArrayContains("readableByUids", uid)
            ).mapNotNull {
                it.toObject(NoteDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }.forEach { n ->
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

            // Pull family visitor/activity logs
            runCatching {
                val actSnap = withTimeout(10_000L) {
                    famRef.collection("activity").whereArrayContains("readableByUids", uid).limit(100).get().await()
                }
                actSnap.toObjects(ActivityDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).forEach { act ->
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

            // Pull family audit trail logs
            runCatching {
                val auditSnap = withTimeout(10_000L) {
                    famRef.collection("audit")
                        .whereArrayContains("readableByUids", uid)
                        .limit(200)
                        .get()
                        .await()
                }
                auditSnap.toObjects(AuditDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).forEach { doc ->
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

            // Pull viewer feedback entries
            runCatching {
                val fbSnap = withTimeout(10_000L) {
                    famRef.collection("feedback")
                        .whereArrayContains("readableByUids", uid)
                        .limit(100)
                        .get()
                        .await()
                }
                fbSnap.toObjects(FeedbackDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE).forEach { doc ->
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

            // 3. Recalculate consumption 100ms after sync per Spec 5.4 & 8.4
            delay(100L)
            val active = db.expenseDao().getAllActiveSync()
            val updatedConsumption = ConsumptionTracker.calculateAllItemsConsumption(active)
            if (updatedConsumption.isNotEmpty()) {
                db.expenseDao().updateAll(updatedConsumption)
            }

            val finishedAt = System.currentTimeMillis()
            // Re-read the live queue after pull as well, so edits created during
            // either push or pull prevent a false "fully synced" status.
            val totalDeferredOpsCount = db.syncAndDiagnosticsDao().getAllPendingOpsSync().size
            // Pull may have completed even when one or more upload batches were deferred.
            // Do not advance the "fully synced" marker until every queued write succeeds.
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

    /**
     * Reads every matching document in bounded pages.
     * The previous one-page limit silently left older expenses and finance records unsynced.
     */
    private suspend fun fetchAllDocuments(
        baseQuery: Query,
        pageSize: Int = 300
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

        // Rows written before the snapshot column existed (or created by an import)
        // have no common ancestor, so a field-level merge is not decidable. Fall
        // back to whole-record comparison for those rows only.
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

        // Three-way merge: a field only conflicts when the local edit and the
        // remote change both moved it away from the common ancestor, and to
        // different values. Otherwise the changed side wins for that field.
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

        // When the merge reproduces the remote document the local edit is fully
        // absorbed; otherwise the merged record stays PENDING so it is pushed and
        // the other device converges on the combined result.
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
            // The remote state is the new common ancestor for the next round.
            baseSnapshotJson = if (matchesRemote) null else ExpenseBaseSnapshot.of(remoteEntity).toJson()
        ) to false
    }

    /** Serializes the remote side of a conflict so the resolve screen can show it. */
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
}
