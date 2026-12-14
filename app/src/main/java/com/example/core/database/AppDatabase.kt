package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class RoomTypeConverters {
    @TypeConverter fun fromSyncState(v: SyncState): String = v.name
    @TypeConverter fun toSyncState(v: String): SyncState = enumValues<SyncState>().firstOrNull { it.name == v } ?: SyncState.PENDING

    @TypeConverter fun fromReceivableType(v: ReceivableType): String = v.name
    @TypeConverter fun toReceivableType(v: String): ReceivableType = enumValues<ReceivableType>().firstOrNull { it.name == v } ?: ReceivableType.RECEIVABLE

    @TypeConverter fun fromNoteType(v: NoteType): String = v.name
    @TypeConverter fun toNoteType(v: String): NoteType = enumValues<NoteType>().firstOrNull { it.name == v } ?: NoteType.GENERAL

    @TypeConverter fun fromNoteStatus(v: NoteStatus): String = v.name
    @TypeConverter fun toNoteStatus(v: String): NoteStatus = enumValues<NoteStatus>().firstOrNull { it.name == v } ?: NoteStatus.PENDING

    @TypeConverter fun fromBudgetSource(v: BudgetChangeSource): String = v.name
    @TypeConverter fun toBudgetSource(v: String): BudgetChangeSource = enumValues<BudgetChangeSource>().firstOrNull { it.name == v } ?: BudgetChangeSource.MANUAL_EDIT

    @TypeConverter fun fromAuditAction(v: AuditAction): String = v.name
    @TypeConverter fun toAuditAction(v: String): AuditAction = enumValues<AuditAction>().firstOrNull { it.name == v } ?: AuditAction.UPDATE

    @TypeConverter fun fromSyncOpType(v: SyncOpType): String = v.name
    @TypeConverter fun toSyncOpType(v: String): SyncOpType = enumValues<SyncOpType>().firstOrNull { it.name == v } ?: SyncOpType.UPSERT

    @TypeConverter fun fromErrorLevel(v: ErrorLevel): String = v.name
    @TypeConverter fun toErrorLevel(v: String): ErrorLevel = enumValues<ErrorLevel>().firstOrNull { it.name == v } ?: ErrorLevel.ERROR

    @TypeConverter fun fromAttachmentState(v: AttachmentUploadState): String = v.name
    @TypeConverter fun toAttachmentState(v: String): AttachmentUploadState = enumValues<AttachmentUploadState>().firstOrNull { it.name == v } ?: AttachmentUploadState.PENDING

    @TypeConverter fun fromRecurrenceFreq(v: RecurrenceFreq): String = v.name
    @TypeConverter fun toRecurrenceFreq(v: String): RecurrenceFreq = enumValues<RecurrenceFreq>().firstOrNull { it.name == v } ?: RecurrenceFreq.MONTHLY
}

@Database(
    entities = [
        ExpenseEntity::class,
        ExpenseFtsEntity::class,
        AttachmentEntity::class,
        ItemBudgetEntity::class,
        BudgetHistoryEntity::class,
        ReceivableEntity::class,
        PaymentEntity::class,
        NoteEntity::class,
        AuditLogEntity::class,
        ActivityLogEntity::class,
        FeedbackEntity::class,
        SyncOpEntity::class,
        ErrorLogEntity::class,
        RecurringTemplateEntity::class,
        CurrencyRateEntity::class,
        IgnoreCorrectionEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(RoomTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun budgetDao(): BudgetDao
    abstract fun receivableDao(): ReceivableDao
    abstract fun noteDao(): NoteDao
    abstract fun auditAndActivityDao(): AuditAndActivityDao
    abstract fun syncAndDiagnosticsDao(): SyncAndDiagnosticsDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "family_expenses_v2.db"
                )
                    // Never destroy user data on a schema change: every version bump
                    // must add its migration to AppMigrations.ALL.
                    .addMigrations(*AppMigrations.ALL)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
