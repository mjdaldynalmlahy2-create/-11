package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ExpenseDao {
    @Query("SELECT * FROM expenses WHERE deletedAt IS NULL ORDER BY spentAt DESC, createdAt DESC")
    fun observeActiveExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun observeDeletedExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE syncState = 'CONFLICT' AND deletedAt IS NULL ORDER BY updatedAt DESC")
    fun observeConflictExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses WHERE deletedAt IS NULL")
    suspend fun getAllActiveSync(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses")
    suspend fun getAllIncludingDeletedSync(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ExpenseEntity?

    @Query("SELECT * FROM expenses WHERE legacyId = :legacyId OR legacyUuid = :legacyUuid LIMIT 1")
    suspend fun findByLegacy(legacyId: String?, legacyUuid: String?): ExpenseEntity?

    @Query(
        """
        SELECT expenses.* FROM expenses
        JOIN expenses_fts ON expenses.rowid = expenses_fts.rowid
        WHERE expenses.deletedAt IS NULL AND expenses_fts MATCH :ftsQuery
        ORDER BY expenses.spentAt DESC
        """
    )
    suspend fun searchFts(ftsQuery: String): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(expense: ExpenseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(expenses: List<ExpenseEntity>)

    @Query("UPDATE expenses SET currency = 'YER', fxRate = NULL WHERE currency != 'YER' OR fxRate IS NOT NULL")
    suspend fun normalizeCurrencyToYER(): Int

    @Update
    suspend fun updateAll(expenses: List<ExpenseEntity>)

    @Query("UPDATE expenses SET deletedAt = :deletedAt, deleteBatchId = :batchId, updatedAt = :now, updatedBy = :actor, version = version + 1, syncState = :syncState WHERE id = :id")
    suspend fun softDelete(id: String, deletedAt: Long, batchId: String?, now: Long, actor: String, syncState: SyncState)

    /** Records the last synced state before a local edit, keeping an earlier snapshot if one exists. */
    @Query("UPDATE expenses SET baseSnapshotJson = :snapshot WHERE id = :id AND baseSnapshotJson IS NULL")
    suspend fun setBaseSnapshotIfAbsent(id: String, snapshot: String)

    @Query("UPDATE expenses SET deletedAt = NULL, deleteBatchId = NULL, updatedAt = :now, updatedBy = :actor, version = version + 1, syncState = :syncState WHERE id = :id")
    suspend fun restore(id: String, now: Long, actor: String, syncState: SyncState)

    @Query("UPDATE expenses SET deletedAt = NULL, deleteBatchId = NULL, updatedAt = :now, updatedBy = :actor, version = version + 1, syncState = :syncState WHERE deleteBatchId = :batchId")
    suspend fun restoreBatch(batchId: String, now: Long, actor: String, syncState: SyncState): Int

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun purgeById(id: String)

    @Query("DELETE FROM expenses WHERE deletedAt IS NOT NULL AND deletedAt < :cutoffMillis")
    suspend fun purgeOlderThan(cutoffMillis: Long): Int

    @Query("DELETE FROM expenses WHERE deletedAt IS NOT NULL")
    suspend fun purgeAllTrash()

    @Query("DELETE FROM expenses")
    suspend fun deleteAllHard()

    @Query("DELETE FROM expenses WHERE id LIKE 'DEMO_%'")
    suspend fun deleteDemoExpenses(): Int

    @Query("SELECT DISTINCT itemName FROM expenses WHERE deletedAt IS NULL ORDER BY itemName ASC")
    fun observeDistinctItemNames(): Flow<List<String>>

    @Query("SELECT DISTINCT beneficiary FROM expenses WHERE deletedAt IS NULL ORDER BY beneficiary ASC")
    fun observeDistinctBeneficiaries(): Flow<List<String>>
}

@Dao
interface AttachmentDao {
    @Query("SELECT * FROM attachments ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE expenseId = :expenseId ORDER BY createdAt ASC")
    fun observeForExpense(expenseId: String): Flow<List<AttachmentEntity>>

    @Query("SELECT * FROM attachments WHERE expenseId = :expenseId")
    suspend fun getForExpense(expenseId: String): List<AttachmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(attachment: AttachmentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(list: List<AttachmentEntity>)

    @Query("DELETE FROM attachments WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM attachments WHERE expenseId = :expenseId")
    suspend fun deleteForExpense(expenseId: String)
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM item_budgets ORDER BY displayName ASC")
    fun observeBudgets(): Flow<List<ItemBudgetEntity>>

    @Query("SELECT * FROM item_budgets")
    suspend fun getAllSync(): List<ItemBudgetEntity>

    @Query("SELECT * FROM item_budgets WHERE itemKey = :itemKey LIMIT 1")
    suspend fun getByKey(itemKey: String): ItemBudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(budget: ItemBudgetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(list: List<ItemBudgetEntity>)

    @Query("DELETE FROM item_budgets WHERE itemKey = :itemKey")
    suspend fun deleteByKey(itemKey: String)

    @Query("SELECT * FROM budget_history ORDER BY at DESC LIMIT 50")
    fun observeHistory(): Flow<List<BudgetHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: BudgetHistoryEntity)

    @Query("DELETE FROM budget_history WHERE id NOT IN (SELECT id FROM budget_history ORDER BY at DESC LIMIT 50)")
    suspend fun trimHistory()
}

@Dao
interface ReceivableDao {
    @Query("SELECT * FROM receivables WHERE deletedAt IS NULL ORDER BY dateMillis DESC")
    fun observeActive(): Flow<List<ReceivableEntity>>

    @Query("SELECT * FROM receivables WHERE deletedAt IS NULL")
    suspend fun getAllActiveSync(): List<ReceivableEntity>

    @Query("SELECT * FROM receivables WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): ReceivableEntity?

    @Query("SELECT * FROM payments ORDER BY paidAtMillis DESC")
    fun observeAllPayments(): Flow<List<PaymentEntity>>

    @Query("SELECT * FROM payments WHERE receivableId = :recId ORDER BY paidAtMillis DESC")
    suspend fun getPaymentsForReceivable(recId: String): List<PaymentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReceivable(item: ReceivableEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReceivables(items: List<ReceivableEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: PaymentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayments(payments: List<PaymentEntity>)

    @Query("UPDATE receivables SET deletedAt = :deletedAt, updatedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, deletedAt: Long, now: Long)

    @Query("DELETE FROM receivables WHERE id LIKE 'DEMO_%'")
    suspend fun deleteDemoReceivables(): Int

    @Query("DELETE FROM payments WHERE id LIKE 'DEMO_%'")
    suspend fun deleteDemoPayments(): Int
}

@Dao
interface NoteDao {
    @Query("SELECT * FROM notes WHERE deletedAt IS NULL ORDER BY createdAt DESC")
    fun observeActiveNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE deletedAt IS NULL")
    suspend fun getAllActiveSync(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(notes: List<NoteEntity>)

    @Query("UPDATE notes SET deletedAt = :now WHERE id = :id")
    suspend fun softDelete(id: String, now: Long)

    @Query("UPDATE notes SET deletedAt = :now WHERE deletedAt IS NULL")
    suspend fun softDeleteAll(now: Long)

    @Query("DELETE FROM notes WHERE id LIKE 'DEMO_%'")
    suspend fun deleteDemoNotes(): Int
}

@Dao
interface AuditAndActivityDao {
    @Query("SELECT * FROM audit_logs ORDER BY at DESC LIMIT 300")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs WHERE entityId = :entityId ORDER BY at DESC")
    fun observeForEntity(entityId: String): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs WHERE id = :id LIMIT 1")
    suspend fun getAuditById(id: String): AuditLogEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAudit(entry: AuditLogEntity)

    @Query("SELECT * FROM activity_logs ORDER BY at DESC LIMIT 100")
    fun observeActivityLogs(): Flow<List<ActivityLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertActivity(entry: ActivityLogEntity)

    @Query("DELETE FROM activity_logs WHERE id NOT IN (SELECT id FROM activity_logs ORDER BY at DESC LIMIT 100)")
    suspend fun trimActivityLogs()

    @Query("DELETE FROM activity_logs")
    suspend fun clearActivityLogs()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFeedback(entry: FeedbackEntity)

    @Query("SELECT * FROM feedback ORDER BY at DESC")
    fun observeFeedback(): Flow<List<FeedbackEntity>>
}

@Dao
interface SyncAndDiagnosticsDao {
    @Query("SELECT * FROM sync_ops ORDER BY createdAt ASC")
    fun observePendingOps(): Flow<List<SyncOpEntity>>

    @Query("SELECT COUNT(*) FROM sync_ops")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT * FROM sync_ops ORDER BY createdAt ASC")
    suspend fun getAllPendingOpsSync(): List<SyncOpEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueOp(op: SyncOpEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueueOps(ops: List<SyncOpEntity>)

    @Query("DELETE FROM sync_ops WHERE entityId LIKE 'DEMO_%'")
    suspend fun deleteDemoSyncOps(): Int

    @Query("DELETE FROM sync_ops WHERE id = :id")
    suspend fun deleteOp(id: String)

    @Query("UPDATE sync_ops SET attempts = :attempts, nextRetryAt = :nextRetryAt, lastError = :lastError WHERE id = :id")
    suspend fun markOpFailed(id: String, attempts: Int, nextRetryAt: Long, lastError: String?)

    @Query("SELECT * FROM error_logs ORDER BY at DESC LIMIT 200")
    fun observeErrorLogs(): Flow<List<ErrorLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertErrorLog(entry: ErrorLogEntity)

    @Query("DELETE FROM error_logs WHERE id NOT IN (SELECT id FROM error_logs ORDER BY at DESC LIMIT 200)")
    suspend fun trimErrorLogs()

    @Query("DELETE FROM error_logs")
    suspend fun clearErrorLogs()

    @Query("SELECT * FROM recurring_templates ORDER BY nextDueMillis ASC")
    fun observeRecurring(): Flow<List<RecurringTemplateEntity>>

    @Query("SELECT * FROM recurring_templates WHERE enabled = 1")
    suspend fun getEnabledRecurringSync(): List<RecurringTemplateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecurring(template: RecurringTemplateEntity)

    @Query("DELETE FROM recurring_templates WHERE id = :id")
    suspend fun deleteRecurring(id: String)

    @Query("DELETE FROM recurring_templates WHERE id LIKE 'DEMO_%'")
    suspend fun deleteDemoRecurring(): Int

    @Query("SELECT * FROM currency_rates ORDER BY code ASC")
    fun observeCurrencyRates(): Flow<List<CurrencyRateEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCurrencyRate(rate: CurrencyRateEntity)

    @Query("DELETE FROM currency_rates WHERE code = :code")
    suspend fun deleteCurrencyRate(code: String)

    @Query("DELETE FROM currency_rates WHERE code != 'YER'")
    suspend fun deleteNonYemeniCurrencyRates(): Int

    @Query("SELECT * FROM ignore_corrections")
    fun observeIgnoredCorrections(): Flow<List<IgnoreCorrectionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertIgnoredCorrection(item: IgnoreCorrectionEntity)
}
