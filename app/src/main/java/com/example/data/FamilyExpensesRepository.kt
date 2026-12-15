package com.example.data

import android.content.Context
import android.net.Uri
import android.os.Build
import com.example.BuildConfig
import com.example.core.audio.SoundEvent
import com.example.core.audio.SoundManager
import com.example.core.common.AppPreferences
import com.example.core.common.ArabicTextUtils
import com.example.core.common.AttachmentManager
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.core.common.SyncMode
import com.example.core.common.UuidGenerator
import com.example.core.sync.ExpenseBaseSnapshot
import com.example.core.database.ActivityLogEntity
import com.example.core.database.AppDatabase
import com.example.core.database.AttachmentEntity
import com.example.core.database.AttachmentUploadState
import com.example.core.database.AuditAction
import com.example.core.database.AuditLogEntity
import com.example.core.database.BudgetChangeSource
import com.example.core.database.BudgetHistoryEntity
import com.example.core.database.CurrencyRateEntity
import com.example.core.database.ExpenseEntity
import com.example.core.database.ErrorLevel
import com.example.core.database.ErrorLogEntity
import com.example.core.database.FeedbackEntity
import com.example.core.database.IgnoreCorrectionEntity
import com.example.core.database.ItemBudgetEntity
import com.example.core.database.NoteEntity
import com.example.core.database.NoteStatus
import com.example.core.database.NoteType
import com.example.core.database.PaymentEntity
import com.example.core.database.ReceivableEntity
import com.example.core.database.ReceivableType
import com.example.core.database.RecurrenceFreq
import com.example.core.database.RecurringTemplateEntity
import com.example.core.database.SyncOpEntity
import com.example.core.database.SyncOpType
import com.example.core.database.SyncState
import com.example.core.network.FamilyDoc
import com.example.core.network.FirestoreRemoteDataSource
import com.example.core.network.MemberDoc
import com.example.core.security.SecurityManager
import com.example.core.sync.NotificationChannels
import com.example.core.sync.SyncEngine
import com.example.core.widget.ExpenseSummaryWidgetProvider
import com.example.domain.BudgetCalculator
import com.example.domain.ConsumptionTracker
import com.example.domain.DemoDataGenerator
import com.example.domain.DuplicateDetector
import com.example.domain.ImportExportManager
import com.example.domain.ImportPreviewResult
import com.example.domain.MigrationReconciliationReport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

class FamilyExpensesRepository(
    private val context: Context,
    val db: AppDatabase,
    val prefs: AppPreferences,
    val remote: FirestoreRemoteDataSource,
    val syncEngine: SyncEngine,
    val securityManager: SecurityManager,
    private val soundManager: SoundManager? = null
) {
    private val expenseDao = db.expenseDao()
    private val attachmentDao = db.attachmentDao()
    private val budgetDao = db.budgetDao()
    private val receivableDao = db.receivableDao()
    private val noteDao = db.noteDao()
    private val auditDao = db.auditAndActivityDao()
    private val syncDao = db.syncAndDiagnosticsDao()

    val activeExpenses: Flow<List<ExpenseEntity>> = expenseDao.observeActiveExpenses()
    val deletedExpenses: Flow<List<ExpenseEntity>> = expenseDao.observeDeletedExpenses()
    val conflictExpenses: Flow<List<ExpenseEntity>> = expenseDao.observeConflictExpenses()
    val attachments: Flow<List<AttachmentEntity>> = attachmentDao.observeAll()
    val budgets: Flow<List<ItemBudgetEntity>> = budgetDao.observeBudgets()
    val budgetHistory: Flow<List<BudgetHistoryEntity>> = budgetDao.observeHistory()
    val receivables: Flow<List<ReceivableEntity>> = receivableDao.observeActive()
    val payments: Flow<List<PaymentEntity>> = receivableDao.observeAllPayments()
    val notes: Flow<List<NoteEntity>> = noteDao.observeActiveNotes()
    val auditLogs: Flow<List<AuditLogEntity>> = auditDao.observeAuditLogs()
    val activityLogs: Flow<List<ActivityLogEntity>> = auditDao.observeActivityLogs()
    val feedbackList = auditDao.observeFeedback()
    val errorLogs = syncDao.observeErrorLogs()
    val pendingSyncCount = syncDao.observePendingCount()
    val recurringTemplates = syncDao.observeRecurring()
    val ignoredCorrections = syncDao.observeIgnoredCorrections()

    suspend fun seedDefaultCurrenciesIfEmpty() = withContext(Dispatchers.IO) {
        val previousRates = syncDao.observeCurrencyRates().first()
        val rateByCode = previousRates.associate { it.code.uppercase() to it.rateToBase }
        val fallbackRates = mapOf("SAR" to 140.0, "USD" to 530.0, "AED" to 144.0)
        val currentSettings = prefs.settingsFlow.first()

        // Convert saved quick-button amounts once, using the rate already stored on this device.
        val normalizedButtons = currentSettings.customQuickButtons.map { button ->
            val code = button.currency.uppercase()
            val rate = if (code == "YER") 1.0 else {
                rateByCode[code] ?: fallbackRates[code] ?: 1.0
            }
            val amountYER = if (code == "YER") button.amountMajor else {
                MoneyUtils.toMajorDouble(MoneyUtils.toMinorUnits(button.amountMajor * rate))
            }
            button.copy(amountMajor = amountYER, currency = "YER")
        }
        if (normalizedButtons != currentSettings.customQuickButtons) {
            prefs.setCustomQuickButtons(normalizedButtons)
        }

        prefs.setDefaultCurrency("YER")
        expenseDao.normalizeCurrencyToYER()
        syncDao.deleteNonYemeniCurrencyRates()
        syncDao.upsertCurrencyRate(
            CurrencyRateEntity("YER", "ر.ي", 1.0, System.currentTimeMillis())
        )
    }

    suspend fun addExpense(
        itemName: String,
        beneficiary: String,
        amountMinor: Long,
        currency: String,
        fxRate: Double?,
        notes: String,
        spentAtMillis: Long,
        attachmentUris: List<Uri>,
        hidden: Boolean = false,
        categoryGroup: String = ""
    ): Result<ExpenseEntity> = withContext(Dispatchers.IO) {
        val cleanItem = ArabicTextUtils.sanitizeText(itemName, 120)
        if (cleanItem.isBlank()) return@withContext Result.failure(IllegalArgumentException("يرجى إدخال اسم البند"))
        if (amountMinor <= 0L) return@withContext Result.failure(IllegalArgumentException("المبلغ غير صالح!"))

        val settings = prefs.settingsFlow.first()
        val cleanBen = ArabicTextUtils.sanitizeText(beneficiary.ifBlank { "غير محدد" }, 120)
        val cleanCat = ArabicTextUtils.sanitizeText(categoryGroup, 80)
        val cleanNotes = ArabicTextUtils.stripInjectedRepeatText(ArabicTextUtils.sanitizeText(notes, 2000))
        val itemKey = ArabicTextUtils.normalizeArabic(cleanItem)
        val uid = remote.currentUserId() ?: "local_owner"
        val actorName = settings.visitorName.ifBlank { "مدير النظام" }
        val now = System.currentTimeMillis()
        val id = UuidGenerator.nextId("EXP")

        val baseMinor = amountMinor

        val entity = ExpenseEntity(
            id = id,
            itemName = cleanItem,
            itemKey = itemKey,
            beneficiary = cleanBen,
            amountMinor = baseMinor,
            currency = "YER",
            fxRate = null,
            categoryGroup = cleanCat,
            notes = cleanNotes,
            dateText = DateTimeUtils.formatOfficialArabicDate(spentAtMillis),
            amountText = MoneyUtils.formatNumber(baseMinor),
            spentAt = spentAtMillis,
            createdAt = now,
            createdBy = uid,
            createdByName = actorName,
            updatedAt = now,
            updatedBy = uid,
            version = 1L,
            baseVersion = 1L,
            hidden = hidden || itemKey in settings.hiddenItemsSet,
            editedManually = false,
            contentSig = ArabicTextUtils.computeContentSig(itemKey, cleanBen, baseMinor, spentAtMillis),
            syncState = SyncState.PENDING
        )

        expenseDao.upsert(entity)
        attachmentUris.take(5).forEach { uri ->
            AttachmentManager.saveCompressedImageFromUri(context, uri, id)?.let { att ->
                attachmentDao.upsert(att)
            }
        }
        recalculateAllConsumption()
        enqueueSyncOp("EXPENSE", id, SyncOpType.UPSERT, "{}")
        insertAudit("EXPENSE", id, AuditAction.CREATE, uid, actorName, """{"item":"$cleanItem","amountMinor":$baseMinor}""")
        checkAndAlertBudgetThreshold(itemKey, cleanItem)
        ExpenseSummaryWidgetProvider.requestRefresh(context)
        maybeTriggerAutoSync()
        Result.success(entity)
    }

    suspend fun updateExpense(
        expenseId: String,
        itemName: String,
        beneficiary: String,
        amountMinor: Long,
        currency: String = "YER",
        fxRate: Double? = null,
        notes: String,
        spentAtMillis: Long,
        newAttachmentUris: List<Uri> = emptyList(),
        categoryGroup: String = ""
    ): Result<ExpenseEntity> = withContext(Dispatchers.IO) {
        val existing = expenseDao.getById(expenseId)
            ?: return@withContext Result.failure(IllegalArgumentException("المصروف غير موجود"))
        val cleanItem = ArabicTextUtils.sanitizeText(itemName, 120)
        if (cleanItem.isBlank()) return@withContext Result.failure(IllegalArgumentException("يرجى إدخال اسم البند"))
        if (amountMinor <= 0L) return@withContext Result.failure(IllegalArgumentException("المبلغ غير صالح!"))

        val settings = prefs.settingsFlow.first()
        val cleanBen = ArabicTextUtils.sanitizeText(beneficiary.ifBlank { "غير محدد" }, 120)
        val cleanCat = ArabicTextUtils.sanitizeText(categoryGroup, 80)
        val cleanNotes = ArabicTextUtils.stripInjectedRepeatText(ArabicTextUtils.sanitizeText(notes, 2000))
        val itemKey = ArabicTextUtils.normalizeArabic(cleanItem)
        val uid = remote.currentUserId() ?: existing.createdBy
        val actorName = settings.visitorName.ifBlank { "مدير النظام" }
        val now = System.currentTimeMillis()

        val baseMinor = amountMinor

        // Capture the last synced state before the local edit overwrites it, so a
        // later pull can merge field by field instead of flagging the whole record.
        val baseSnapshotJson = existing.baseSnapshotJson
            ?: if (existing.syncState == SyncState.SYNCED) ExpenseBaseSnapshot.of(existing).toJson() else null

        val updated = existing.copy(
            itemName = cleanItem,
            itemKey = itemKey,
            beneficiary = cleanBen,
            amountMinor = baseMinor,
            currency = "YER",
            fxRate = null,
            categoryGroup = cleanCat,
            notes = cleanNotes,
            dateText = DateTimeUtils.formatOfficialArabicDate(spentAtMillis),
            amountText = MoneyUtils.formatNumber(baseMinor),
            spentAt = spentAtMillis,
            updatedAt = now,
            updatedBy = uid,
            version = existing.version + 1L,
            editedManually = true,
            contentSig = ArabicTextUtils.computeContentSig(itemKey, cleanBen, baseMinor, spentAtMillis),
            syncState = SyncState.PENDING,
            baseSnapshotJson = baseSnapshotJson
        )
        expenseDao.upsert(updated)
        val existingAttCount = attachmentDao.getForExpense(expenseId).size
        val remainingSlots = (5 - existingAttCount).coerceAtLeast(0)
        newAttachmentUris.take(remainingSlots).forEach { uri ->
            AttachmentManager.saveCompressedImageFromUri(context, uri, expenseId)?.let { att ->
                attachmentDao.upsert(att)
            }
        }
        recalculateAllConsumption()
        enqueueSyncOp("EXPENSE", expenseId, SyncOpType.UPSERT, "{}")
        insertAudit("EXPENSE", expenseId, AuditAction.UPDATE, uid, actorName, """{"old":${existing.amountMinor},"new":$baseMinor}""")
        checkAndAlertBudgetThreshold(itemKey, cleanItem)
        ExpenseSummaryWidgetProvider.requestRefresh(context)
        maybeTriggerAutoSync()
        Result.success(updated)
    }

    suspend fun softDeleteExpenses(ids: List<String>): String = withContext(Dispatchers.IO) {
        val batchId = UuidGenerator.nextId("DEL")
        val now = System.currentTimeMillis()
        val uid = remote.currentUserId() ?: "local_owner"
        val settings = prefs.settingsFlow.first()
        val actorName = settings.visitorName.ifBlank { "مدير النظام" }
        ids.forEach { id ->
            expenseDao.getById(id)?.takeIf { it.syncState == SyncState.SYNCED }?.let {
                expenseDao.setBaseSnapshotIfAbsent(id, ExpenseBaseSnapshot.of(it).toJson())
            }
            expenseDao.softDelete(id, now, batchId, now, uid, SyncState.PENDING)
            enqueueSyncOp("EXPENSE", id, SyncOpType.DELETE, "{}")
            insertAudit("EXPENSE", id, AuditAction.DELETE, uid, actorName, """{"batchId":"$batchId"}""")
        }
        prefs.setLastDeleteBatchId(batchId)
        recalculateAllConsumption()
        ExpenseSummaryWidgetProvider.requestRefresh(context)
        maybeTriggerAutoSync()
        batchId
    }

    suspend fun restoreDeleteBatch(batchId: String): Int = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val uid = remote.currentUserId() ?: "local_owner"
        val settings = prefs.settingsFlow.first()
        val actorName = settings.visitorName.ifBlank { "مدير النظام" }
        val toRestore = expenseDao.getAllIncludingDeletedSync().filter { it.deleteBatchId == batchId }
        toRestore.filter { it.syncState == SyncState.SYNCED }.forEach {
            expenseDao.setBaseSnapshotIfAbsent(it.id, ExpenseBaseSnapshot.of(it).toJson())
        }
        val restored = expenseDao.restoreBatch(batchId, now, uid, SyncState.PENDING)
        val all = expenseDao.getAllActiveSync().filter { it.updatedAt == now }
        all.forEach {
            enqueueSyncOp("EXPENSE", it.id, SyncOpType.RESTORE, "{}")
            insertAudit("EXPENSE", it.id, AuditAction.RESTORE, uid, actorName, """{"batchId":"$batchId"}""")
        }
        recalculateAllConsumption()
        ExpenseSummaryWidgetProvider.requestRefresh(context)
        maybeTriggerAutoSync()
        restored
    }

    suspend fun restoreExpense(id: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val uid = remote.currentUserId() ?: "local_owner"
        val settings = prefs.settingsFlow.first()
        val actorName = settings.visitorName.ifBlank { "مدير النظام" }
        expenseDao.getById(id)?.takeIf { it.syncState == SyncState.SYNCED }?.let {
            expenseDao.setBaseSnapshotIfAbsent(id, ExpenseBaseSnapshot.of(it).toJson())
        }
        expenseDao.restore(id, now, uid, SyncState.PENDING)
        enqueueSyncOp("EXPENSE", id, SyncOpType.RESTORE, "{}")
        insertAudit("EXPENSE", id, AuditAction.RESTORE, uid, actorName, "{}")
        recalculateAllConsumption()
        ExpenseSummaryWidgetProvider.requestRefresh(context)
        maybeTriggerAutoSync()
    }

    suspend fun purgeExpenseForever(id: String) = withContext(Dispatchers.IO) {
        val uid = remote.currentUserId() ?: "local_owner"
        val settings = prefs.settingsFlow.first()
        val actorName = settings.visitorName.ifBlank { "مدير النظام" }
        attachmentDao.getForExpense(id).forEach { att ->
            File(att.localPath).delete()
            File(att.thumbPath).delete()
        }
        attachmentDao.deleteForExpense(id)
        expenseDao.purgeById(id)
        enqueueSyncOp("EXPENSE", id, SyncOpType.PURGE, "{}")
        insertAudit("EXPENSE", id, AuditAction.PURGE, uid, actorName, "{}")
        ExpenseSummaryWidgetProvider.requestRefresh(context)
        maybeTriggerAutoSync()
    }

    suspend fun emptyTrashForever() = withContext(Dispatchers.IO) {
        val deleted = expenseDao.getAllIncludingDeletedSync().filter { it.deletedAt != null }
        deleted.forEach { purgeExpenseForever(it.id) }
        expenseDao.purgeAllTrash()
        ExpenseSummaryWidgetProvider.requestRefresh(context)
    }

    /**
     * Binds the single local Room database to one account/workspace at a time.
     * On a later identity change, archive the previous data and attachments
     * inside app-private storage before clearing the live database. This is a
     * compatibility guard until all Room entities and DAO queries are natively
     * workspace-scoped.
     *
     * A blank stored scope is treated as a legacy installation: preserve its
     * current data and bind it to the first verified account to avoid silently
     * destroying an existing user's records during upgrade.
     */
    suspend fun ensureLocalWorkspaceScope(scopeId: String): Boolean = withContext(Dispatchers.IO) {
        require(scopeId.isNotBlank() && scopeId.length <= 384) { "معرّف مساحة العمل غير صالح" }
        val previousScope = prefs.localDataScopeFlow.first()
        if (previousScope == scopeId) return@withContext false

        val previousSettings = prefs.settingsFlow.first()
        val targetUid = scopeId.takeIf { it.startsWith("firebase:") }
            ?.removePrefix("firebase:")
            ?.substringBefore(":")
        val targetFamilyId = scopeId.substringAfter(":family:", "").takeIf { it.isNotBlank() }
        val legacyIdentityMismatch = previousScope.isBlank() && (
            (previousSettings.activeFamilyId.isNotBlank() &&
                previousSettings.activeFamilyId != targetFamilyId) ||
            (previousSettings.activeFamilyId.isBlank() &&
                previousSettings.activeOwnerUid.isNotBlank() &&
                targetUid != null &&
                previousSettings.activeOwnerUid != targetUid)
        )
        val mustArchiveAndClear = previousScope.isNotBlank() || legacyIdentityMismatch
        val previousScopeUid = previousScope.takeIf { it.startsWith("firebase:") }
            ?.removePrefix("firebase:")
            ?.substringBefore(":")
        val previousScopeFamilyId = previousScope.takeIf { it.contains(":family:") }
            ?.substringAfter(":family:")
        val canSyncPreviousWorkspace =
            previousScopeUid != null &&
                previousScopeUid == remote.currentUserId() &&
                previousScopeFamilyId != null &&
                previousScopeFamilyId == previousSettings.activeFamilyId

        if (mustArchiveAndClear) {
            if (previousSettings.activeFamilyId.isNotBlank() && canSyncPreviousWorkspace) {
                check(!syncEngine.isSyncRunning()) {
                    "هناك مزامنة جارية. انتظر اكتمالها ثم بدّل مساحة العمل."
                }
                // Only sync when both the authenticated UID and family ID match
                // the saved scope. A newly signed-in account must never upload
                // the previous account's pending queue.
                syncEngine.runSyncNow(isManual = true)
                check(!syncEngine.isSyncRunning()) {
                    "لم تنتهِ المزامنة؛ لم يتم تبديل مساحة العمل."
                }
            }

            val archiveRoot = File(context.filesDir, "workspace_archives")
            check(archiveRoot.exists() || archiveRoot.mkdirs()) {
                "تعذر إنشاء مجلد أرشيف مساحة العمل"
            }
            val scopeDigest = MessageDigest.getInstance("SHA-256")
                .digest(previousScope.toByteArray(Charsets.UTF_8))
                .take(10)
                .joinToString("") { "%02x".format(it) }
            val archiveDir = File(archiveRoot, "${scopeDigest}_${System.currentTimeMillis()}")
            check(archiveDir.mkdirs()) { "تعذر إنشاء أرشيف مساحة العمل السابقة" }

            // Export the financial records and preserve attachment bytes before
            // any destructive database operation. If archiving fails, abort.
            File(archiveDir, "backup.json").writeText(exportFullJsonBackup(password = null))
            val pendingOperations = JSONArray().apply {
                syncDao.getAllPendingOpsSync().forEach { op ->
                    put(
                        JSONObject().apply {
                            put("id", op.id)
                            put("entityType", op.entityType)
                            put("entityId", op.entityId)
                            put("operation", op.op.name)
                            put("payloadJson", op.payloadJson)
                            put("createdAt", op.createdAt)
                            put("attempts", op.attempts)
                            put("nextRetryAt", op.nextRetryAt)
                            put("lastError", op.lastError)
                        }
                    )
                }
            }
            File(archiveDir, "pending_sync_operations.json").writeText(pendingOperations.toString(2))
            val attachmentMetadata = JSONArray().apply {
                attachmentDao.observeAll().first().forEach { attachment ->
                    put(
                        JSONObject().apply {
                            put("id", attachment.id)
                            put("expenseId", attachment.expenseId)
                            put("ownerType", attachment.ownerType)
                            put("ownerId", attachment.ownerId)
                            put("localPath", attachment.localPath)
                            put("thumbPath", attachment.thumbPath)
                            put("remotePath", attachment.remotePath)
                            put("sizeBytes", attachment.sizeBytes)
                            put("width", attachment.width)
                            put("height", attachment.height)
                            put("uploadState", attachment.uploadState.name)
                            put("createdAt", attachment.createdAt)
                        }
                    )
                }
            }
            File(archiveDir, "attachments.json").writeText(attachmentMetadata.toString(2))
            File(archiveDir, "auxiliary.json").writeText(exportWorkspaceAuxiliaryJson().toString(2))
            val attachmentsDir = File(context.filesDir, "attachments")
            if (attachmentsDir.exists()) {
                attachmentsDir.copyRecursively(
                    target = File(archiveDir, "attachments"),
                    overwrite = true,
                    onError = { _, exception -> throw exception }
                )
            }

            db.clearAllTables()
            if (attachmentsDir.exists()) {
                check(attachmentsDir.deleteRecursively()) {
                    "تعذر تنظيف مرفقات مساحة العمل السابقة"
                }
            }
            prefs.resetWorkspacePreferences()
            prefs.clearFamilySession()
        }

        restoreArchivedWorkspace(scopeId)
        prefs.setLocalDataScope(scopeId)
        ExpenseSummaryWidgetProvider.requestRefresh(context)
        true
    }

    /**
     * Restore only an archive whose digest matches the exact account/workspace
     * being activated. Financial rows are restored only when the old workspace
     * still had queued operations; otherwise Firebase remains the source of
     * truth and will download the current cloud state. Attachment files are
     * restored in either case because this build stores them locally.
     */
    private suspend fun restoreArchivedWorkspace(scopeId: String) {
        val archiveRoot = File(context.filesDir, "workspace_archives")
        if (!archiveRoot.isDirectory) return
        val scopeDigest = MessageDigest.getInstance("SHA-256")
            .digest(scopeId.toByteArray(Charsets.UTF_8))
            .take(10)
            .joinToString("") { "%02x".format(it) }
        val archiveDir = archiveRoot.listFiles()
            ?.filter { it.isDirectory && it.name.startsWith("${scopeDigest}_") }
            ?.maxByOrNull { it.name.substringAfterLast("_").toLongOrNull() ?: 0L }
            ?: return

        val pendingFile = File(archiveDir, "pending_sync_operations.json")
        val pendingArray = if (pendingFile.isFile) {
            runCatching { JSONArray(pendingFile.readText()) }.getOrNull()
        } else null
        if (pendingArray != null && pendingArray.length() > 0) {
            val backupFile = File(archiveDir, "backup.json")
            if (backupFile.isFile) {
                restoreFromJsonOrLegacy(backupFile.readText(), password = null)
            }
            for (index in 0 until pendingArray.length()) {
                val item = pendingArray.optJSONObject(index) ?: continue
                val operation = runCatching {
                    SyncOpType.valueOf(item.optString("operation"))
                }.getOrNull() ?: continue
                syncDao.enqueueOp(
                    SyncOpEntity(
                        id = item.optString("id"),
                        entityType = item.optString("entityType"),
                        entityId = item.optString("entityId"),
                        op = operation,
                        payloadJson = item.optString("payloadJson", "{}"),
                        createdAt = item.optLong("createdAt", System.currentTimeMillis()),
                        attempts = item.optInt("attempts", 0),
                        nextRetryAt = item.optLong("nextRetryAt", 0L),
                        lastError = item.optString("lastError").takeIf { it.isNotBlank() }
                    )
                )
            }
        }

        val archivedAttachments = File(archiveDir, "attachments")
        val liveAttachments = File(context.filesDir, "attachments")
        if (archivedAttachments.isDirectory) {
            check(liveAttachments.exists() || liveAttachments.mkdirs()) {
                "تعذر تجهيز مجلد المرفقات لمساحة العمل"
            }
            archivedAttachments.copyRecursively(
                target = liveAttachments,
                overwrite = true,
                onError = { _, exception -> throw exception }
            )
        }

        restoreWorkspaceAuxiliaryJson(File(archiveDir, "auxiliary.json"))

        val metadataFile = File(archiveDir, "attachments.json")
        if (metadataFile.isFile) {
            val array = runCatching { JSONArray(metadataFile.readText()) }.getOrNull()
            if (array != null) {
                val attachments = buildList {
                    for (index in 0 until array.length()) {
                        val item = array.optJSONObject(index) ?: continue
                        val id = item.optString("id").takeIf { it.isNotBlank() } ?: continue
                        val expenseId = item.optString("expenseId").takeIf { it.isNotBlank() } ?: continue
                        val localPath = item.optString("localPath").takeIf { it.isNotBlank() } ?: continue
                        val uploadState = runCatching {
                            AttachmentUploadState.valueOf(item.optString("uploadState"))
                        }.getOrDefault(AttachmentUploadState.PENDING)
                        add(
                            AttachmentEntity(
                                id = id,
                                expenseId = expenseId,
                                ownerType = item.optString("ownerType", "EXPENSE"),
                                ownerId = item.optString("ownerId", expenseId),
                                localPath = localPath,
                                thumbPath = item.optString("thumbPath"),
                                remotePath = item.optString("remotePath").takeIf { it.isNotBlank() },
                                sizeBytes = item.optLong("sizeBytes"),
                                width = item.optInt("width"),
                                height = item.optInt("height"),
                                uploadState = uploadState,
                                createdAt = item.optLong("createdAt")
                            )
                        )
                    }
                }
                if (attachments.isNotEmpty()) attachmentDao.upsertAll(attachments)
            }
        }
    }

    private suspend fun exportWorkspaceAuxiliaryJson(): JSONObject {
        val root = JSONObject()
        root.put("auditLogs", JSONArray().apply {
            auditDao.observeAuditLogs().first().forEach { row ->
                put(JSONObject().apply {
                    put("id", row.id)
                    put("entityType", row.entityType)
                    put("entityId", row.entityId)
                    put("action", row.action.name)
                    put("actorUid", row.actorUid)
                    put("actorName", row.actorName)
                    put("at", row.at)
                    put("diffJson", row.diffJson)
                })
            }
        })
        root.put("activityLogs", JSONArray().apply {
            auditDao.observeActivityLogs().first().forEach { row ->
                put(JSONObject().apply {
                    put("id", row.id)
                    put("uid", row.uid)
                    put("displayName", row.displayName)
                    put("role", row.role)
                    put("at", row.at)
                    put("deviceLabel", row.deviceLabel)
                })
            }
        })
        root.put("feedback", JSONArray().apply {
            feedbackList.first().forEach { row ->
                put(JSONObject().apply {
                    put("id", row.id)
                    put("uid", row.uid)
                    put("rating", row.rating)
                    put("comment", row.comment)
                    put("at", row.at)
                    put("appVersion", row.appVersion)
                    put("androidVersion", row.androidVersion)
                    put("locale", row.locale)
                })
            }
        })
        root.put("errorLogs", JSONArray().apply {
            errorLogs.first().forEach { row ->
                put(JSONObject().apply {
                    put("id", row.id)
                    put("level", row.level.name)
                    put("message", row.message)
                    put("stack", row.stack)
                    put("at", row.at)
                })
            }
        })
        root.put("recurringTemplates", JSONArray().apply {
            recurringTemplates.first().forEach { row ->
                put(JSONObject().apply {
                    put("id", row.id)
                    put("itemName", row.itemName)
                    put("beneficiary", row.beneficiary)
                    put("amountMinor", row.amountMinor)
                    put("frequency", row.frequency.name)
                    put("nextDueMillis", row.nextDueMillis)
                    put("enabled", row.enabled)
                    put("createdAt", row.createdAt)
                })
            }
        })
        root.put("currencyRates", JSONArray().apply {
            syncDao.observeCurrencyRates().first().forEach { row ->
                put(JSONObject().apply {
                    put("code", row.code)
                    put("symbol", row.symbol)
                    put("rateToBase", row.rateToBase)
                    put("updatedAt", row.updatedAt)
                })
            }
        })
        root.put("ignoredCorrections", JSONArray().apply {
            ignoredCorrections.first().forEach { row ->
                put(JSONObject().apply {
                    put("pairKey", row.pairKey)
                    put("nameA", row.nameA)
                    put("nameB", row.nameB)
                    put("createdAt", row.createdAt)
                })
            }
        })
        root.put("budgetHistory", JSONArray().apply {
            budgetHistory.first().forEach { row ->
                put(JSONObject().apply {
                    put("id", row.id)
                    put("itemKey", row.itemKey)
                    put("displayName", row.displayName)
                    put("oldValueMinor", row.oldValueMinor)
                    put("newValueMinor", row.newValueMinor)
                    put("source", row.source.name)
                    put("note", row.note)
                    put("at", row.at)
                    put("actorName", row.actorName)
                })
            }
        })
        return root
    }

    private suspend fun restoreWorkspaceAuxiliaryJson(file: File) {
        if (!file.isFile) return
        val root = runCatching { JSONObject(file.readText()) }.getOrNull() ?: return

        root.optJSONArray("auditLogs")?.let { rows ->
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val id = row.optString("id").takeIf { it.isNotBlank() } ?: continue
                val action = runCatching { AuditAction.valueOf(row.optString("action")) }.getOrNull() ?: continue
                auditDao.insertAudit(
                    AuditLogEntity(
                        id = id,
                        entityType = row.optString("entityType"),
                        entityId = row.optString("entityId"),
                        action = action,
                        actorUid = row.optString("actorUid"),
                        actorName = row.optString("actorName"),
                        at = row.optLong("at"),
                        diffJson = row.optString("diffJson")
                    )
                )
            }
        }
        root.optJSONArray("activityLogs")?.let { rows ->
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val id = row.optString("id").takeIf { it.isNotBlank() } ?: continue
                auditDao.insertActivity(
                    ActivityLogEntity(
                        id = id,
                        uid = row.optString("uid"),
                        displayName = row.optString("displayName"),
                        role = row.optString("role"),
                        at = row.optLong("at"),
                        deviceLabel = row.optString("deviceLabel")
                    )
                )
            }
            auditDao.trimActivityLogs()
        }
        root.optJSONArray("feedback")?.let { rows ->
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val id = row.optString("id").takeIf { it.isNotBlank() } ?: continue
                auditDao.insertFeedback(
                    FeedbackEntity(
                        id = id,
                        uid = row.optString("uid"),
                        rating = row.optInt("rating"),
                        comment = row.optString("comment"),
                        at = row.optLong("at"),
                        appVersion = row.optString("appVersion"),
                        androidVersion = row.optString("androidVersion"),
                        locale = row.optString("locale")
                    )
                )
            }
        }
        root.optJSONArray("errorLogs")?.let { rows ->
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val id = row.optString("id").takeIf { it.isNotBlank() } ?: continue
                val level = runCatching { ErrorLevel.valueOf(row.optString("level")) }.getOrDefault(ErrorLevel.ERROR)
                syncDao.insertErrorLog(
                    ErrorLogEntity(
                        id = id,
                        level = level,
                        message = row.optString("message"),
                        stack = row.optString("stack"),
                        at = row.optLong("at")
                    )
                )
            }
            syncDao.trimErrorLogs()
        }
        root.optJSONArray("recurringTemplates")?.let { rows ->
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val id = row.optString("id").takeIf { it.isNotBlank() } ?: continue
                val frequency = runCatching { RecurrenceFreq.valueOf(row.optString("frequency")) }
                    .getOrDefault(RecurrenceFreq.MONTHLY)
                syncDao.upsertRecurring(
                    RecurringTemplateEntity(
                        id = id,
                        itemName = row.optString("itemName"),
                        beneficiary = row.optString("beneficiary"),
                        amountMinor = row.optLong("amountMinor"),
                        frequency = frequency,
                        nextDueMillis = row.optLong("nextDueMillis"),
                        enabled = row.optBoolean("enabled", true),
                        createdAt = row.optLong("createdAt")
                    )
                )
            }
        }
        root.optJSONArray("currencyRates")?.let { rows ->
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val code = row.optString("code").takeIf { it.isNotBlank() } ?: continue
                syncDao.upsertCurrencyRate(
                    CurrencyRateEntity(
                        code = code,
                        symbol = row.optString("symbol"),
                        rateToBase = row.optDouble("rateToBase", 1.0),
                        updatedAt = row.optLong("updatedAt")
                    )
                )
            }
        }
        root.optJSONArray("ignoredCorrections")?.let { rows ->
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val pairKey = row.optString("pairKey").takeIf { it.isNotBlank() } ?: continue
                syncDao.insertIgnoredCorrection(
                    IgnoreCorrectionEntity(
                        pairKey = pairKey,
                        nameA = row.optString("nameA"),
                        nameB = row.optString("nameB"),
                        createdAt = row.optLong("createdAt")
                    )
                )
            }
        }
        root.optJSONArray("budgetHistory")?.let { rows ->
            for (i in 0 until rows.length()) {
                val row = rows.optJSONObject(i) ?: continue
                val id = row.optString("id").takeIf { it.isNotBlank() } ?: continue
                val source = runCatching { BudgetChangeSource.valueOf(row.optString("source")) }
                    .getOrDefault(BudgetChangeSource.MANUAL_EDIT)
                budgetDao.insertHistory(
                    BudgetHistoryEntity(
                        id = id,
                        itemKey = row.optString("itemKey"),
                        displayName = row.optString("displayName"),
                        oldValueMinor = row.optLong("oldValueMinor"),
                        newValueMinor = row.optLong("newValueMinor"),
                        source = source,
                        note = row.optString("note"),
                        at = row.optLong("at"),
                        actorName = row.optString("actorName")
                    )
                )
            }
            budgetDao.trimHistory()
        }
    }

    suspend fun deleteAllDataSafely() = withContext(Dispatchers.IO) {
        // Auto-backup before hard wipe (Spec 9.1 S25)
        val json = exportFullJsonBackup(password = null)
        val dir = File(context.filesDir, "backups").apply { mkdirs() }
        File(dir, "pre_wipe_backup_${System.currentTimeMillis()}.json").writeText(json)

        val active = expenseDao.getAllIncludingDeletedSync()
        active.forEach { enqueueSyncOp("EXPENSE", it.id, SyncOpType.PURGE, "{}") }
        expenseDao.deleteAllHard()
        val activeNotes = noteDao.getAllActiveSync()
        val now = System.currentTimeMillis()
        noteDao.softDeleteAll(now)
        activeNotes.forEach { enqueueSyncOp("NOTE", it.id, SyncOpType.UPSERT, "{}") }
        ExpenseSummaryWidgetProvider.requestRefresh(context)
        maybeTriggerAutoSync()
    }

    suspend fun resolveConflict(expenseId: String, keepLocal: Boolean) = withContext(Dispatchers.IO) {
        val exp = expenseDao.getById(expenseId) ?: return@withContext
        val payloadStr = exp.conflictPayloadJson ?: return@withContext
        val uid = remote.currentUserId() ?: exp.updatedBy
        val now = System.currentTimeMillis()
        val obj = JSONObject(payloadStr)
        val remoteVer = obj.optLong("version", exp.version)

        val resolved = if (keepLocal) {
            exp.copy(
                version = maxOf(exp.version, remoteVer) + 1L,
                baseVersion = remoteVer,
                updatedAt = now,
                updatedBy = uid,
                syncState = SyncState.PENDING,
                conflictPayloadJson = null,
                // The remote document is now the common ancestor, so the next pull
                // merges against it instead of re-reporting this record.
                baseSnapshotJson = ExpenseBaseSnapshot.fromConflictPayload(obj).toJson()
            )
        } else {
            val itemName = obj.optString("itemName", exp.itemName)
            val itemKey = ArabicTextUtils.normalizeArabic(itemName)
            val ben = obj.optString("beneficiary", exp.beneficiary)
            val amt = obj.optLong("amountMinor", exp.amountMinor)
            val spentAt = obj.optLong("spentAtMillis", exp.spentAt)
            val notes = obj.optString("notes", exp.notes)
            exp.copy(
                itemName = itemName,
                itemKey = itemKey,
                beneficiary = ben,
                amountMinor = amt,
                notes = notes,
                dateText = DateTimeUtils.formatOfficialArabicDate(spentAt),
                amountText = MoneyUtils.formatNumber(amt),
                spentAt = spentAt,
                version = remoteVer,
                baseVersion = remoteVer,
                updatedAt = now,
                syncState = SyncState.SYNCED,
                conflictPayloadJson = null,
                baseSnapshotJson = null,
                contentSig = ArabicTextUtils.computeContentSig(itemKey, ben, amt, spentAt)
            )
        }
        expenseDao.upsert(resolved)
        if (keepLocal) {
            enqueueSyncOp("EXPENSE", expenseId, SyncOpType.UPSERT, "{}")
            maybeTriggerAutoSync()
        }
        recalculateAllConsumption()
    }

    suspend fun setItemBudget(
        itemKeyRaw: String,
        displayName: String,
        newBudgetMinor: Long,
        source: BudgetChangeSource = BudgetChangeSource.MANUAL_EDIT,
        note: String = ""
    ) = withContext(Dispatchers.IO) {
        val key = ArabicTextUtils.normalizeArabic(itemKeyRaw)
        val old = budgetDao.getByKey(key)?.monthlyBudgetMinor ?: 0L
        val uid = remote.currentUserId() ?: "local_owner"
        val settings = prefs.settingsFlow.first()
        val actorName = settings.visitorName.ifBlank { "مدير النظام" }
        val now = System.currentTimeMillis()

        if (newBudgetMinor <= 0L) {
            budgetDao.deleteByKey(key)
            enqueueSyncOp("BUDGET", key, SyncOpType.DELETE, "{}")
        } else {
            budgetDao.upsert(ItemBudgetEntity(key, displayName.ifBlank { key }, newBudgetMinor, now, uid))
            enqueueSyncOp("BUDGET", key, SyncOpType.UPSERT, "{}")
        }
        budgetDao.insertHistory(
            BudgetHistoryEntity(
                id = UuidGenerator.nextId("BH"),
                itemKey = key,
                displayName = displayName.ifBlank { key },
                oldValueMinor = old,
                newValueMinor = newBudgetMinor,
                source = source,
                note = note,
                at = now,
                actorName = actorName
            )
        )
        budgetDao.trimHistory()
        maybeTriggerAutoSync()
    }

    suspend fun mergeCategoryNames(oldNames: List<String>, targetCanonicalName: String): Int = withContext(Dispatchers.IO) {
        val canonical = ArabicTextUtils.sanitizeText(targetCanonicalName, 120)
        if (canonical.isBlank()) return@withContext 0
        val newKey = ArabicTextUtils.normalizeArabic(canonical)
        val normalizedTargets = oldNames.map { it.trim() }.toSet()
        val uid = remote.currentUserId() ?: "local_owner"
        val now = System.currentTimeMillis()

        val active = expenseDao.getAllActiveSync()
        val matching = active.filter { it.itemName.trim() in normalizedTargets || it.itemKey == newKey }
        val updated = matching.map { e ->
            e.copy(
                itemName = canonical,
                itemKey = newKey,
                updatedAt = now,
                updatedBy = uid,
                version = e.version + 1L,
                contentSig = ArabicTextUtils.computeContentSig(newKey, e.beneficiary, e.amountMinor, e.spentAt),
                syncState = SyncState.PENDING
            )
        }
        if (updated.isNotEmpty()) {
            expenseDao.updateAll(updated)
            updated.forEach { enqueueSyncOp("EXPENSE", it.id, SyncOpType.UPSERT, "{}") }
            val settings = prefs.settingsFlow.first()
            val actorName = settings.visitorName.ifBlank { "مدير النظام" }
            insertAudit("CATEGORY", newKey, AuditAction.MERGE, uid, actorName, """{"merged":${updated.size},"target":"$canonical"}""")
            recalculateAllConsumption()
            ExpenseSummaryWidgetProvider.requestRefresh(context)
            maybeTriggerAutoSync()
        }
        updated.size
    }

    suspend fun ignoreCorrectionPair(pairKey: String, nameA: String, nameB: String) = withContext(Dispatchers.IO) {
        syncDao.insertIgnoredCorrection(IgnoreCorrectionEntity(pairKey, nameA, nameB, System.currentTimeMillis()))
    }

    suspend fun deleteDuplicateCopies(keepId: String, deleteIds: List<String>): Int = withContext(Dispatchers.IO) {
        val toDelete = deleteIds.filter { it != keepId }
        if (toDelete.isEmpty()) return@withContext 0
        softDeleteExpenses(toDelete)
        toDelete.size
    }

    suspend fun addReceivable(
        person: String,
        totalMinor: Long,
        type: ReceivableType,
        dateMillis: Long,
        dueDateMillis: Long?,
        note: String
    ) = withContext(Dispatchers.IO) {
        val uid = remote.currentUserId() ?: "local_owner"
        val settings = prefs.settingsFlow.first()
        val actorName = settings.visitorName.ifBlank { "مدير النظام" }
        val now = System.currentTimeMillis()
        val id = UuidGenerator.nextId("REC")
        val rec = ReceivableEntity(
            id = id,
            person = ArabicTextUtils.sanitizeText(person, 120),
            totalMinor = totalMinor,
            type = type,
            dateMillis = dateMillis,
            dueDateMillis = dueDateMillis,
            note = ArabicTextUtils.sanitizeText(note, 500),
            paid = false,
            createdBy = uid,
            createdByName = actorName,
            createdAt = now,
            updatedAt = now,
            syncState = SyncState.PENDING
        )
        receivableDao.upsertReceivable(rec)
        enqueueSyncOp("RECEIVABLE", id, SyncOpType.UPSERT, "{}")
        maybeTriggerAutoSync()
    }

    suspend fun recordReceivablePayment(
        receivable: ReceivableEntity,
        amountMinor: Long,
        note: String,
        attachmentUri: Uri?,
        addAsExpense: Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        val uid = remote.currentUserId() ?: "local_owner"
        val settings = prefs.settingsFlow.first()
        val actorName = settings.visitorName.ifBlank { "مدير النظام" }
        val now = System.currentTimeMillis()
        val payId = UuidGenerator.nextId("PAY")

        val attPath = attachmentUri?.let {
            AttachmentManager.saveCompressedImageFromUri(context, it, receivable.id, "PAYMENT", payId)?.localPath
        }
        val payment = PaymentEntity(
            id = payId,
            receivableId = receivable.id,
            amountMinor = amountMinor,
            paidAtMillis = now,
            note = ArabicTextUtils.sanitizeText(note, 500),
            createdBy = uid,
            createdByName = actorName,
            attachmentPath = attPath,
            syncState = SyncState.PENDING
        )
        receivableDao.insertPayment(payment)
        enqueueSyncOp("PAYMENT", payId, SyncOpType.UPSERT, "{}")

        val allPayments = receivableDao.getPaymentsForReceivable(receivable.id)
        val paidSum = allPayments.sumOf { it.amountMinor }
        val isNowPaid = paidSum >= receivable.totalMinor
        val newlySettled = !receivable.paid && isNowPaid
        receivableDao.upsertReceivable(
            receivable.copy(
                paid = isNowPaid,
                updatedAt = now,
                version = receivable.version + 1L,
                syncState = SyncState.PENDING
            )
        )
        enqueueSyncOp("RECEIVABLE", receivable.id, SyncOpType.UPSERT, "{}")

        if (addAsExpense) {
            addExpense(
                itemName = if (receivable.type == ReceivableType.DEBT) "سداد دين: ${receivable.person}" else "دفعة: ${receivable.person}",
                beneficiary = receivable.person,
                amountMinor = amountMinor,
                currency = settings.defaultCurrency,
                fxRate = null,
                notes = note,
                spentAtMillis = now,
                attachmentUris = emptyList()
            )
        } else {
            maybeTriggerAutoSync()
        }
        newlySettled
    }

    suspend fun deleteReceivable(id: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        receivableDao.softDelete(id, now, now)
        enqueueSyncOp("RECEIVABLE", id, SyncOpType.UPSERT, "{}")
        maybeTriggerAutoSync()
    }

    suspend fun addNote(
        text: String,
        type: NoteType = NoteType.GENERAL,
        relatedExpenseId: String? = null,
        relatedItemKey: String? = null
    ) = withContext(Dispatchers.IO) {
        val clean = ArabicTextUtils.sanitizeText(text, 1000)
        if (clean.isBlank()) return@withContext
        val settings = prefs.settingsFlow.first()
        val uid = remote.currentUserId() ?: "local_owner"
        val authorName = settings.visitorName.ifBlank { "مستخدم" }
        val id = UuidGenerator.nextId("NOT")
        val note = NoteEntity(
            id = id,
            text = clean,
            authorUid = uid,
            authorName = authorName,
            authorRole = settings.activeRole,
            type = type,
            relatedExpenseId = relatedExpenseId,
            relatedItemKey = relatedItemKey,
            status = NoteStatus.PENDING,
            createdAt = System.currentTimeMillis(),
            syncState = SyncState.PENDING
        )
        noteDao.upsert(note)
        enqueueSyncOp("NOTE", id, SyncOpType.UPSERT, "{}")
        maybeTriggerAutoSync()
    }

    suspend fun replyToNote(note: NoteEntity, replyText: String) = withContext(Dispatchers.IO) {
        val clean = ArabicTextUtils.sanitizeText(replyText, 1000)
        if (clean.isBlank()) return@withContext
        val settings = prefs.settingsFlow.first()
        val now = System.currentTimeMillis()
        val updated = note.copy(
            status = NoteStatus.REPLIED,
            adminReply = clean,
            repliedByName = settings.visitorName.ifBlank { "المدير" },
            repliedAtMillis = now,
            syncState = SyncState.PENDING
        )
        noteDao.upsert(updated)
        enqueueSyncOp("NOTE", note.id, SyncOpType.UPSERT, "{}")
        maybeTriggerAutoSync()
    }

    suspend fun deleteNote(id: String) = withContext(Dispatchers.IO) {
        noteDao.softDelete(id, System.currentTimeMillis())
        enqueueSyncOp("NOTE", id, SyncOpType.UPSERT, "{}")
        maybeTriggerAutoSync()
    }

    suspend fun deleteAllNotes() = withContext(Dispatchers.IO) {
        val activeNotes = noteDao.getAllActiveSync()
        if (activeNotes.isEmpty()) return@withContext
        noteDao.softDeleteAll(System.currentTimeMillis())
        activeNotes.forEach { enqueueSyncOp("NOTE", it.id, SyncOpType.UPSERT, "{}") }
        maybeTriggerAutoSync()
    }

    suspend fun addRecurringTemplate(itemName: String, beneficiary: String, amountMinor: Long, freq: RecurrenceFreq) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = now
            when (freq) {
                RecurrenceFreq.DAILY -> add(java.util.Calendar.DAY_OF_MONTH, 1)
                RecurrenceFreq.WEEKLY -> add(java.util.Calendar.WEEK_OF_YEAR, 1)
                RecurrenceFreq.MONTHLY -> add(java.util.Calendar.MONTH, 1)
                RecurrenceFreq.YEARLY -> add(java.util.Calendar.YEAR, 1)
            }
        }
        syncDao.upsertRecurring(
            RecurringTemplateEntity(
                id = UuidGenerator.nextId("REC_TPL"),
                itemName = ArabicTextUtils.sanitizeText(itemName, 120),
                beneficiary = ArabicTextUtils.sanitizeText(beneficiary.ifBlank { "غير محدد" }, 120),
                amountMinor = amountMinor,
                frequency = freq,
                nextDueMillis = cal.timeInMillis,
                enabled = true,
                createdAt = now
            )
        )
    }

    suspend fun recordAndAdvanceRecurringTemplate(template: RecurringTemplateEntity): Result<ExpenseEntity> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cal = java.util.Calendar.getInstance().apply {
            timeInMillis = maxOf(template.nextDueMillis, now)
            when (template.frequency) {
                RecurrenceFreq.DAILY -> add(java.util.Calendar.DAY_OF_MONTH, 1)
                RecurrenceFreq.WEEKLY -> add(java.util.Calendar.WEEK_OF_YEAR, 1)
                RecurrenceFreq.MONTHLY -> add(java.util.Calendar.MONTH, 1)
                RecurrenceFreq.YEARLY -> add(java.util.Calendar.YEAR, 1)
            }
        }
        val res = addExpense(
            itemName = template.itemName,
            beneficiary = template.beneficiary,
            amountMinor = template.amountMinor,
            currency = "YER",
            fxRate = null,
            notes = "مصروف متكرر (${template.frequency.name})",
            spentAtMillis = now,
            attachmentUris = emptyList()
        )
        if (res.isSuccess) {
            syncDao.upsertRecurring(template.copy(nextDueMillis = cal.timeInMillis))
        }
        res
    }

    suspend fun toggleRecurring(template: RecurringTemplateEntity) = withContext(Dispatchers.IO) {
        syncDao.upsertRecurring(template.copy(enabled = !template.enabled))
    }

    suspend fun deleteRecurring(id: String) = withContext(Dispatchers.IO) {
        syncDao.deleteRecurring(id)
    }

    suspend fun syncOwnerFamilySettingsToCloud(): Result<Unit> = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        if (settings.activeFamilyId.isBlank() || settings.activeRole != "OWNER" || remote.currentUserId() == null) {
            return@withContext Result.success(Unit)
        }
        val fam = remote.getFamily(settings.activeFamilyId).getOrNull()
        remote.updateFamilySettings(
            familyId = settings.activeFamilyId,
            ownerUid = settings.activeOwnerUid.ifBlank { remote.currentUserId() ?: "" },
            readableByUids = fam?.memberUids ?: listOfNotNull(remote.currentUserId()),
            blockViewers = settings.blockViewers,
            hiddenItems = settings.hiddenItemsSet.toList(),
            monthlyBudgetMinor = settings.monthlyBudgetMinor,
            tickerText = settings.customTickerText,
            reminderTime = settings.reminderTime,
            securityStatementEnabled = !settings.securityPopupDisabled,
            defaultCurrency = settings.defaultCurrency
        )
    }

    suspend fun toggleHiddenItem(itemKeyRaw: String) = withContext(Dispatchers.IO) {
        val key = ArabicTextUtils.normalizeArabic(itemKeyRaw)
        val settings = prefs.settingsFlow.first()
        val current = settings.hiddenItemsSet.toMutableSet()
        val nowHidden = if (key in current) {
            current.remove(key)
            false
        } else {
            current.add(key)
            true
        }
        prefs.setHiddenItems(current)

        val matching = expenseDao.getAllActiveSync().filter { it.itemKey == key }
        if (matching.isNotEmpty()) {
            expenseDao.updateAll(matching.map { it.copy(hidden = nowHidden, syncState = SyncState.PENDING) })
            matching.forEach { enqueueSyncOp("EXPENSE", it.id, SyncOpType.UPSERT, "{}") }
        }
        syncOwnerFamilySettingsToCloud()
    }

    suspend fun recordVisitorActivityLocal(uid: String, displayName: String, role: String) = withContext(Dispatchers.IO) {
        auditDao.insertActivity(
            ActivityLogEntity(
                id = UuidGenerator.nextId("ACT"),
                uid = uid,
                displayName = displayName,
                role = role,
                at = System.currentTimeMillis(),
                deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}"
            )
        )
        auditDao.trimActivityLogs()
    }

    suspend fun previewSpreadsheetImport(input: InputStream, fileName: String): ImportPreviewResult = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        val existing = expenseDao.getAllIncludingDeletedSync()
        ImportExportManager.parseSpreadsheetOrCsv(
            input = input,
            fileName = fileName,
            existingExpenses = existing,
            actorUid = remote.currentUserId() ?: "local_owner",
            actorName = settings.visitorName.ifBlank { "مستورد" },
            hiddenItems = settings.hiddenItemsSet
        )
    }

    suspend fun commitImportRows(rows: List<ExpenseEntity>): Int = withContext(Dispatchers.IO) {
        if (rows.isEmpty()) return@withContext 0
        expenseDao.upsertAll(rows)
        rows.forEach { enqueueSyncOp("EXPENSE", it.id, SyncOpType.UPSERT, "{}") }
        val uid = remote.currentUserId() ?: "local_owner"
        val settings = prefs.settingsFlow.first()
        val actorName = settings.visitorName.ifBlank { "مستورد" }
        insertAudit("IMPORT", rows.first().id, AuditAction.IMPORT, uid, actorName, """{"count":${rows.size}}""")
        recalculateAllConsumption()
        ExpenseSummaryWidgetProvider.requestRefresh(context)
        maybeTriggerAutoSync()
        rows.size
    }

    suspend fun exportFullJsonBackup(password: String?): String = withContext(Dispatchers.IO) {
        ImportExportManager.exportJsonBackup(
            expenses = expenseDao.getAllIncludingDeletedSync(),
            receivables = receivableDao.getAllActiveSync(),
            payments = receivableDao.observeAllPayments().first(),
            notes = noteDao.observeActiveNotes().first(),
            budgets = budgetDao.getAllSync(),
            budgetHistory = budgetDao.observeHistory().first(),
            password = password
        )
    }

    suspend fun restoreFromJsonOrLegacy(rawJson: String, password: String?): MigrationReconciliationReport = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        val plain = ImportExportManager.decryptJsonBackupIfNeeded(rawJson, password)
        val existing = expenseDao.getAllIncludingDeletedSync()
        val report = ImportExportManager.parseBackupOrLegacyJson(
            rawJson = plain,
            existingExpenses = existing,
            actorUid = remote.currentUserId() ?: "local_owner",
            actorName = settings.visitorName.ifBlank { "مهاجر" }
        )
        if (report.parsedExpenses.isNotEmpty()) {
            expenseDao.upsertAll(report.parsedExpenses)
            report.parsedExpenses.forEach { enqueueSyncOp("EXPENSE", it.id, SyncOpType.UPSERT, "{}") }
        }
        if (report.parsedReceivables.isNotEmpty()) {
            receivableDao.upsertReceivables(report.parsedReceivables)
            report.parsedReceivables.forEach { enqueueSyncOp("RECEIVABLE", it.id, SyncOpType.UPSERT, "{}") }
        }
        if (report.parsedPayments.isNotEmpty()) {
            receivableDao.insertPayments(report.parsedPayments)
            report.parsedPayments.forEach { enqueueSyncOp("PAYMENT", it.id, SyncOpType.UPSERT, "{}") }
        }
        if (report.parsedNotes.isNotEmpty()) {
            noteDao.upsertAll(report.parsedNotes)
            report.parsedNotes.forEach { enqueueSyncOp("NOTE", it.id, SyncOpType.UPSERT, "{}") }
        }
        if (report.parsedBudgets.isNotEmpty()) {
            budgetDao.upsertAll(report.parsedBudgets)
            report.parsedBudgets.forEach { enqueueSyncOp("BUDGET", it.itemKey, SyncOpType.UPSERT, "{}") }
        }
        if (report.parsedHiddenItems.isNotEmpty()) {
            prefs.setHiddenItems(settings.hiddenItemsSet + report.parsedHiddenItems)
        }
        recalculateAllConsumption()
        ExpenseSummaryWidgetProvider.requestRefresh(context)
        maybeTriggerAutoSync()
        report
    }

    suspend fun migrateFromLegacyRtdbUrl(rtdbBaseUrl: String): Result<MigrationReconciliationReport> = withContext(Dispatchers.IO) {
        var conn: HttpsURLConnection? = null
        try {
            val validatedJsonUrl = validateLegacyRtdbJsonUrl(rtdbBaseUrl)
            conn = (URL(validatedJsonUrl).openConnection() as? HttpsURLConnection
                ?: error("اتصال HTTPS مطلوب")).apply {
                instanceFollowRedirects = false
                connectTimeout = 15_000
                readTimeout = 20_000
                requestMethod = "GET"
            }
            val code = conn.responseCode
            if (code in 300..399) {
                return@withContext Result.failure(SecurityException("لا يُسمح بإعادة التوجيه عند الترحيل من رابط قاعدة البيانات"))
            }
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("فشل السحب من الرابط (HTTP $code)"))
            }
            val text = readUtf8Bounded(conn.inputStream, MAX_RTDB_MIGRATION_BYTES)
            val report = restoreFromJsonOrLegacy(text, null)
            Result.success(report)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    private fun readUtf8Bounded(stream: InputStream, maxBytes: Int): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        stream.use { input ->
            while (true) {
                val n = input.read(buf)
                if (n <= 0) break
                total += n
                if (total > maxBytes) {
                    throw IllegalStateException("حجم بيانات الترحيل يتجاوز الحد الأقصى المسموح")
                }
                out.write(buf, 0, n)
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    companion object {
        private const val MAX_RTDB_MIGRATION_BYTES = 16 * 1024 * 1024

        internal fun validateLegacyRtdbJsonUrl(rtdbBaseUrl: String): String {
            val cleanBase = rtdbBaseUrl.trim().trimEnd('/')
            require(cleanBase.isNotEmpty()) { "يرجى إدخال رابط قاعدة البيانات" }
            val uri = runCatching { URI(cleanBase) }.getOrNull()
                ?: throw IllegalArgumentException("صيغة الرابط غير صالحة")
            require(uri.scheme.equals("https", ignoreCase = true)) { "يجب أن يبدأ الرابط بـ https://" }
            require(uri.userInfo.isNullOrBlank()) { "الرابط غير موثوق" }
            val host = uri.host?.lowercase()?.trimEnd('.')
                ?: throw IllegalArgumentException("اسم النطاق غير صالح")
            val trustedRtdbHost = (host.endsWith(".firebaseio.com") && host.length > ".firebaseio.com".length) ||
                (host.endsWith(".firebasedatabase.app") && host.length > ".firebasedatabase.app".length)
            require(trustedRtdbHost) {
                "يُسمح فقط بروابط Firebase Realtime Database (.firebaseio.com أو .firebasedatabase.app)"
            }
            return if (cleanBase.endsWith(".json")) cleanBase else "$cleanBase/.json"
        }
    }

    suspend fun exportXlsxToStream(out: OutputStream, expenses: List<ExpenseEntity>) = withContext(Dispatchers.IO) {
        val recs = receivableDao.getAllActiveSync()
        val pays = receivableDao.observeAllPayments().first().groupBy { it.receivableId }
        ImportExportManager.exportToXlsx(out, expenses, recs, pays)
    }

    suspend fun exportPdfToStream(out: OutputStream, periodLabel: String, expenses: List<ExpenseEntity>, useArabicDigits: Boolean) = withContext(Dispatchers.IO) {
        ImportExportManager.exportArabicMonthlyPdf(context, out, "تقرير مصاريف العائلة", periodLabel, expenses, useArabicDigits)
    }

    suspend fun recalculateAllConsumption() = withContext(Dispatchers.IO) {
        val active = expenseDao.getAllActiveSync()
        val updated = ConsumptionTracker.calculateAllItemsConsumption(active)
        if (updated.isNotEmpty()) {
            expenseDao.updateAll(updated)
        }
    }

    suspend fun seedFullYearDemoDataIfEligible(): Int = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        if (settings.demoYearSeeded || settings.activeRole == "VIEWER") {
            return@withContext 0
        }
        val existing = expenseDao.getAllIncludingDeletedSync()
        if (existing.isNotEmpty()) {
            prefs.setDemoYearSeeded(true)
            return@withContext 0
        }
        loadFullYearDemoData()
    }

    suspend fun loadFullYearDemoData(): Int = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        val uid = remote.currentUserId() ?: "local_owner"
        val actorName = settings.visitorName.ifBlank { "مدير النظام" }
        val now = System.currentTimeMillis()
        val bundle = DemoDataGenerator.generateFullYear(
            nowMillis = now,
            actorUid = uid,
            actorName = actorName,
            hiddenItems = settings.hiddenItemsSet
        )

        expenseDao.upsertAll(bundle.expenses)

        val existingBudgets = budgetDao.getAllSync().associateBy { it.itemKey }
        val newBudgets = bundle.budgets.filter { it.itemKey !in existingBudgets }
        if (newBudgets.isNotEmpty()) {
            budgetDao.upsertAll(newBudgets)
        }

        if (settings.monthlyBudgetMinor <= 0L) {
            prefs.setMonthlyBudgetMinor(bundle.suggestedMonthlyBudgetMinor)
        }

        receivableDao.upsertReceivables(bundle.receivables)
        receivableDao.insertPayments(bundle.payments)
        noteDao.upsertAll(bundle.notes)
        bundle.recurringTemplates.forEach { syncDao.upsertRecurring(it) }

        recalculateAllConsumption()
        prefs.setDemoYearSeeded(true)

        if (settings.activeFamilyId.isNotBlank() && remote.currentUserId() != null) {
            val ops = buildList {
                bundle.expenses.forEachIndexed { idx, exp ->
                    add(
                        SyncOpEntity(
                            id = "EXPENSE:${exp.id}",
                            entityType = "EXPENSE",
                            entityId = exp.id,
                            op = SyncOpType.UPSERT,
                            payloadJson = "{}",
                            createdAt = now + idx
                        )
                    )
                }
                newBudgets.forEachIndexed { idx, b ->
                    add(
                        SyncOpEntity(
                            id = "BUDGET:${b.itemKey}",
                            entityType = "BUDGET",
                            entityId = b.itemKey,
                            op = SyncOpType.UPSERT,
                            payloadJson = "{}",
                            createdAt = now + 2000L + idx
                        )
                    )
                }
                bundle.receivables.forEachIndexed { idx, rec ->
                    add(
                        SyncOpEntity(
                            id = "RECEIVABLE:${rec.id}",
                            entityType = "RECEIVABLE",
                            entityId = rec.id,
                            op = SyncOpType.UPSERT,
                            payloadJson = "{}",
                            createdAt = now + 3000L + idx
                        )
                    )
                }
                bundle.payments.forEachIndexed { idx, pay ->
                    add(
                        SyncOpEntity(
                            id = "PAYMENT:${pay.id}",
                            entityType = "PAYMENT",
                            entityId = pay.id,
                            op = SyncOpType.UPSERT,
                            payloadJson = "{}",
                            createdAt = now + 4000L + idx
                        )
                    )
                }
                bundle.notes.forEachIndexed { idx, n ->
                    add(
                        SyncOpEntity(
                            id = "NOTE:${n.id}",
                            entityType = "NOTE",
                            entityId = n.id,
                            op = SyncOpType.UPSERT,
                            payloadJson = "{}",
                            createdAt = now + 5000L + idx
                        )
                    )
                }
            }
            if (ops.isNotEmpty()) {
                syncDao.enqueueOps(ops)
            }
            maybeTriggerAutoSync()
        }

        ExpenseSummaryWidgetProvider.requestRefresh(context)
        bundle.expenses.size
    }

    suspend fun clearDemoDataOnly(): Int = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        val now = System.currentTimeMillis()
        val syncedDemoExpenseIds = expenseDao.getAllIncludingDeletedSync()
            .filter { it.id.startsWith(DemoDataGenerator.DEMO_ID_PREFIX) && it.syncState == SyncState.SYNCED }
            .map { it.id }
        val syncedDemoRecIds = receivableDao.getAllActiveSync()
            .filter { it.id.startsWith(DemoDataGenerator.DEMO_ID_PREFIX) && it.syncState == SyncState.SYNCED }
            .map { it.id }
        val demoPaymentIds = receivableDao.observeAllPayments().first()
            .filter { it.id.startsWith(DemoDataGenerator.DEMO_ID_PREFIX) }
            .map { it.id }
        val demoNoteIds = noteDao.getAllActiveSync()
            .filter { it.id.startsWith(DemoDataGenerator.DEMO_ID_PREFIX) }
            .map { it.id }

        syncDao.deleteDemoSyncOps()
        val deletedExpenses = expenseDao.deleteDemoExpenses()
        val deletedPayments = receivableDao.deleteDemoPayments()
        val deletedReceivables = receivableDao.deleteDemoReceivables()
        val deletedNotes = noteDao.deleteDemoNotes()
        val deletedRecurring = syncDao.deleteDemoRecurring()

        if (settings.activeFamilyId.isNotBlank() &&
            remote.currentUserId() != null &&
            settings.activeRole == "OWNER"
        ) {
            val purgeOps = buildList {
                syncedDemoExpenseIds.forEachIndexed { idx, id ->
                    add(
                        SyncOpEntity(
                            id = "EXPENSE:$id",
                            entityType = "EXPENSE",
                            entityId = id,
                            op = SyncOpType.PURGE,
                            payloadJson = "{}",
                            createdAt = now + idx
                        )
                    )
                }
                syncedDemoRecIds.forEachIndexed { idx, id ->
                    add(
                        SyncOpEntity(
                            id = "RECEIVABLE:$id",
                            entityType = "RECEIVABLE",
                            entityId = id,
                            op = SyncOpType.PURGE,
                            payloadJson = "{}",
                            createdAt = now + 1000L + idx
                        )
                    )
                }
                demoPaymentIds.forEachIndexed { idx, id ->
                    add(
                        SyncOpEntity(
                            id = "PAYMENT:$id",
                            entityType = "PAYMENT",
                            entityId = id,
                            op = SyncOpType.PURGE,
                            payloadJson = "{}",
                            createdAt = now + 2000L + idx
                        )
                    )
                }
                demoNoteIds.forEachIndexed { idx, id ->
                    add(
                        SyncOpEntity(
                            id = "NOTE:$id",
                            entityType = "NOTE",
                            entityId = id,
                            op = SyncOpType.PURGE,
                            payloadJson = "{}",
                            createdAt = now + 3000L + idx
                        )
                    )
                }
            }
            if (purgeOps.isNotEmpty()) {
                syncDao.enqueueOps(purgeOps)
                maybeTriggerAutoSync()
            }
        }

        recalculateAllConsumption()
        prefs.setDemoYearSeeded(true)
        ExpenseSummaryWidgetProvider.requestRefresh(context)
        deletedExpenses + deletedReceivables + deletedPayments + deletedNotes + deletedRecurring
    }

    suspend fun joinFamilyByInviteCode(
        codeRaw: String,
        visitorName: String
    ): Result<Pair<MemberDoc, FamilyDoc?>> = withContext(Dispatchers.IO) {
        val joinRes = remote.joinByInviteCode(codeRaw, visitorName)
        val member = joinRes.getOrElse { return@withContext Result.failure(it) }
        val family = remote.getFamily(member.familyId, forceServer = true).getOrNull()
        Result.success(member to family)
    }

    suspend fun submitFeedback(rating: Int, comment: String) = withContext(Dispatchers.IO) {
        val settings = prefs.settingsFlow.first()
        val uid = remote.currentUserId() ?: "local_viewer"
        val fbId = UuidGenerator.nextId("FB")
        val cleanComment = ArabicTextUtils.sanitizeText(comment, 1000)
        val safeRating = rating.coerceIn(1, 5)
        auditDao.insertFeedback(
            FeedbackEntity(
                id = fbId,
                uid = uid,
                rating = safeRating,
                comment = cleanComment,
                at = System.currentTimeMillis(),
                appVersion = BuildConfig.VERSION_NAME,
                androidVersion = Build.VERSION.RELEASE.orEmpty().take(30),
                locale = "ar"
            )
        )
        if (settings.activeFamilyId.isNotBlank() && remote.currentUserId() != null) {
            val ownerUid = settings.activeOwnerUid.ifBlank { uid }
            remote.submitFeedback(
                familyId = settings.activeFamilyId,
                ownerUid = ownerUid,
                rating = safeRating,
                comment = cleanComment,
                feedbackId = fbId
            )
        }
    }

    private suspend fun checkAndAlertBudgetThreshold(itemKey: String, displayName: String) {
        val settings = prefs.settingsFlow.first()
        val budget = budgetDao.getByKey(itemKey) ?: return
        val nowYm = DateTimeUtils.yearMonthKey(System.currentTimeMillis())
        val monthSpent = expenseDao.getAllActiveSync()
            .filter { it.itemKey == itemKey && DateTimeUtils.yearMonthKey(it.spentAt) == nowYm }
            .sumOf { it.amountMinor }
        val eval = BudgetCalculator.evaluate(itemKey, displayName, monthSpent, budget.monthlyBudgetMinor, 1) ?: return
        if (eval.percent >= 80) {
            val alertedTokens = settings.alertedBudgetStatesCsv.split("|").filter { it.isNotBlank() }.toSet()
            val level = if (eval.percent > 100) "EXCEED" else "WARN"
            val token = "$nowYm:$itemKey=$level"
            val exceedToken = "$nowYm:$itemKey=EXCEED"
            val shouldTriggerSound = token !in alertedTokens && (level == "EXCEED" || exceedToken !in alertedTokens)
            if (shouldTriggerSound) {
                prefs.markBudgetStateAlerted(nowYm, itemKey, level)
                soundManager?.play(if (level == "EXCEED") SoundEvent.BUDGET_EXCEEDED else SoundEvent.BUDGET_WARNING)
            }
            if (settings.notificationsEnabled) {
                val title = if (eval.percent > 100) "🚨 تجاوز ميزانية $displayName" else "⚠️ اقتراب من حد ميزانية $displayName"
                val body = "وصل الصرف إلى ${eval.percent}% (${eval.statusText(settings.useArabicDigits)})"
                NotificationChannels.postNotification(context, NotificationChannels.BUDGET, itemKey.hashCode(), title, body)
            }
        }
    }

    private suspend fun enqueueSyncOp(entityType: String, entityId: String, op: SyncOpType, payload: String) {
        syncDao.enqueueOp(
            SyncOpEntity(
                id = "$entityType:$entityId",
                entityType = entityType,
                entityId = entityId,
                op = op,
                payloadJson = payload,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    private suspend fun insertAudit(entityType: String, entityId: String, action: AuditAction, uid: String, name: String, diffJson: String) {
        val id = UuidGenerator.nextId("AUD")
        auditDao.insertAudit(
            AuditLogEntity(
                id = id,
                entityType = entityType,
                entityId = entityId,
                action = action,
                actorUid = uid,
                actorName = name,
                at = System.currentTimeMillis(),
                diffJson = diffJson
            )
        )
        val settings = prefs.settingsFlow.first()
        if (settings.activeFamilyId.isNotBlank() && settings.activeRole != "VIEWER") {
            enqueueSyncOp("AUDIT", id, SyncOpType.UPSERT, "{}")
        }
    }

    private suspend fun maybeTriggerAutoSync() {
        val settings = prefs.settingsFlow.first()
        if (settings.syncMode == SyncMode.AUTO && settings.activeFamilyId.isNotBlank() && remote.currentUserId() != null) {
            syncEngine.runSyncNow(isManual = false)
        }
    }
}
