package com.example.core.database

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

enum class SyncState { SYNCED, PENDING, CONFLICT }
enum class FamilyRole { OWNER, EDITOR, VIEWER }
enum class ReceivableType { RECEIVABLE, DEBT }
enum class NoteType { GENERAL, FIELD, EXPENSE }
enum class NoteStatus { PENDING, REPLIED }
enum class BudgetChangeSource { MANUAL_EDIT, PLAN, IMPORT }
enum class AuditAction { CREATE, UPDATE, DELETE, RESTORE, PURGE, IMPORT, MERGE }
enum class SyncOpType { UPSERT, DELETE, RESTORE, PURGE }
enum class ErrorLevel { ERROR, WARN, INFO }
enum class AttachmentUploadState { PENDING, UPLOADED, FAILED }
enum class RecurrenceFreq { DAILY, WEEKLY, MONTHLY, YEARLY }

@Entity(
    tableName = "expenses",
    indices = [
        Index(value = ["spentAt"]),
        Index(value = ["itemKey"]),
        Index(value = ["deletedAt"]),
        Index(value = ["syncState"]),
        Index(value = ["hidden"]),
        Index(value = ["contentSig"])
    ]
)
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val itemName: String,
    val itemKey: String,
    val beneficiary: String,
    val amountMinor: Long,
    val currency: String = "YER",
    val fxRate: Double? = null,
    val categoryGroup: String = "",
    val notes: String = "",
    val dateText: String = "",
    val amountText: String = "",
    val spentAt: Long,
    val createdAt: Long,
    val createdBy: String,
    val createdByName: String,
    val updatedAt: Long,
    val updatedBy: String,
    val version: Long = 1L,
    val baseVersion: Long = 1L,
    val deletedAt: Long? = null,
    val deleteBatchId: String? = null,
    val hidden: Boolean = false,
    val editedManually: Boolean = false,
    val contentSig: String,
    val daysSinceLast: Int? = null,
    val lastPurchaseAt: Long? = null,
    val tracked: Boolean = false,
    val syncState: SyncState = SyncState.PENDING,
    val conflictPayloadJson: String? = null,
    /**
     * The last known server state at the moment this row was edited locally.
     * [com.example.core.sync.SyncEngine.mergeExpense] uses it as the common
     * ancestor of a three-way merge, so a field only conflicts when both the
     * local edit and the remote change touched it.
     */
    val baseSnapshotJson: String? = null,
    val legacyId: String? = null,
    val legacyUuid: String? = null
)

@Fts4(contentEntity = ExpenseEntity::class)
@Entity(tableName = "expenses_fts")
data class ExpenseFtsEntity(
    @ColumnInfo(name = "itemName") val itemName: String,
    @ColumnInfo(name = "beneficiary") val beneficiary: String,
    @ColumnInfo(name = "notes") val notes: String,
    @ColumnInfo(name = "dateText") val dateText: String,
    @ColumnInfo(name = "amountText") val amountText: String
)

@Entity(
    tableName = "attachments",
    indices = [Index(value = ["expenseId"]), Index(value = ["ownerType", "ownerId"])]
)
data class AttachmentEntity(
    @PrimaryKey val id: String,
    val expenseId: String,
    val ownerType: String = "EXPENSE", // EXPENSE or PAYMENT
    val ownerId: String = "",
    val localPath: String,
    val thumbPath: String = "",
    val remotePath: String? = null,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val uploadState: AttachmentUploadState = AttachmentUploadState.PENDING,
    val createdAt: Long
)

@Entity(tableName = "item_budgets")
data class ItemBudgetEntity(
    @PrimaryKey val itemKey: String,
    val displayName: String,
    val monthlyBudgetMinor: Long,
    val updatedAt: Long,
    val updatedBy: String
)

@Entity(
    tableName = "budget_history",
    indices = [Index(value = ["at"])]
)
data class BudgetHistoryEntity(
    @PrimaryKey val id: String,
    val itemKey: String,
    val displayName: String,
    val oldValueMinor: Long,
    val newValueMinor: Long,
    val source: BudgetChangeSource,
    val note: String,
    val at: Long,
    val actorName: String
)

@Entity(
    tableName = "receivables",
    indices = [Index(value = ["deletedAt"]), Index(value = ["person"])]
)
data class ReceivableEntity(
    @PrimaryKey val id: String,
    val person: String,
    val totalMinor: Long,
    val type: ReceivableType,
    val dateMillis: Long,
    val dueDateMillis: Long? = null,
    val note: String = "",
    val paid: Boolean = false,
    val createdBy: String,
    val createdByName: String,
    val createdAt: Long,
    val updatedAt: Long,
    val version: Long = 1L,
    val deletedAt: Long? = null,
    val syncState: SyncState = SyncState.PENDING
)

@Entity(
    tableName = "payments",
    indices = [Index(value = ["receivableId"])]
)
data class PaymentEntity(
    @PrimaryKey val id: String,
    val receivableId: String,
    val amountMinor: Long,
    val paidAtMillis: Long,
    val note: String = "",
    val createdBy: String,
    val createdByName: String = "",
    val attachmentPath: String? = null,
    val syncState: SyncState = SyncState.PENDING
)

@Entity(
    tableName = "notes",
    indices = [Index(value = ["createdAt"]), Index(value = ["deletedAt"])]
)
data class NoteEntity(
    @PrimaryKey val id: String,
    val text: String,
    val authorUid: String,
    val authorName: String,
    val authorRole: String,
    val type: NoteType = NoteType.GENERAL,
    val relatedExpenseId: String? = null,
    val relatedItemKey: String? = null,
    val status: NoteStatus = NoteStatus.PENDING,
    val adminReply: String? = null,
    val repliedByName: String? = null,
    val repliedAtMillis: Long? = null,
    val createdAt: Long,
    val deletedAt: Long? = null,
    val syncState: SyncState = SyncState.PENDING
)

@Entity(
    tableName = "audit_logs",
    indices = [Index(value = ["entityId"]), Index(value = ["at"])]
)
data class AuditLogEntity(
    @PrimaryKey val id: String,
    val entityType: String,
    val entityId: String,
    val action: AuditAction,
    val actorUid: String,
    val actorName: String,
    val at: Long,
    val diffJson: String
)

@Entity(
    tableName = "activity_logs",
    indices = [Index(value = ["at"])]
)
data class ActivityLogEntity(
    @PrimaryKey val id: String,
    val uid: String,
    val displayName: String,
    val role: String,
    val at: Long,
    val deviceLabel: String
)

@Entity(tableName = "feedback")
data class FeedbackEntity(
    @PrimaryKey val id: String,
    val uid: String,
    val rating: Int,
    val comment: String,
    val at: Long,
    val appVersion: String,
    val androidVersion: String,
    val locale: String
)

@Entity(
    tableName = "sync_ops",
    indices = [Index(value = ["createdAt"])]
)
data class SyncOpEntity(
    @PrimaryKey val id: String,
    val entityType: String,
    val entityId: String,
    val op: SyncOpType,
    val payloadJson: String,
    val createdAt: Long,
    val attempts: Int = 0,
    val nextRetryAt: Long = 0L,
    val lastError: String? = null
)

@Entity(
    tableName = "error_logs",
    indices = [Index(value = ["at"])]
)
data class ErrorLogEntity(
    @PrimaryKey val id: String,
    val level: ErrorLevel,
    val message: String,
    val stack: String = "",
    val at: Long
)

@Entity(tableName = "recurring_templates")
data class RecurringTemplateEntity(
    @PrimaryKey val id: String,
    val itemName: String,
    val beneficiary: String,
    val amountMinor: Long,
    val frequency: RecurrenceFreq,
    val nextDueMillis: Long,
    val enabled: Boolean = true,
    val createdAt: Long
)

@Entity(tableName = "currency_rates")
data class CurrencyRateEntity(
    @PrimaryKey val code: String,
    val symbol: String,
    val rateToBase: Double,
    val updatedAt: Long
)

@Entity(tableName = "ignore_corrections")
data class IgnoreCorrectionEntity(
    @PrimaryKey val pairKey: String,
    val nameA: String,
    val nameB: String,
    val createdAt: Long
)
