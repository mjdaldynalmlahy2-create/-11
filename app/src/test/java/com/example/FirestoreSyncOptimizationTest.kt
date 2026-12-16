package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.core.common.ArabicTextUtils
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.core.common.SyncMode
import com.example.core.common.SyncWatermarks
import com.example.core.common.UuidGenerator
import com.example.core.database.ExpenseEntity
import com.example.core.database.SyncOpEntity
import com.example.core.database.SyncOpType
import com.example.core.database.SyncState
import com.example.core.network.ExpenseDoc
import com.example.core.sync.ExpenseBaseSnapshot
import com.example.core.sync.SyncEngine
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirestoreSyncOptimizationTest {

    @After
    fun tearDown() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        runBlocking(Dispatchers.IO) {
            app.repository.db.clearAllTables()
            app.repository.prefs.setSyncMode(SyncMode.AUTO)
            app.repository.prefs.clearFamilySession()
            app.repository.prefs.resetWorkspacePreferences()
        }
    }

    @Test
    fun `version bumped to 2_0_7 and versionCode 20007`() {
        assertEquals("2.0.7", BuildConfig.VERSION_NAME)
        assertEquals(20007, BuildConfig.VERSION_CODE)
    }

    @Test
    fun `sync watermarks persist per family and uid and clear cleanly on reset or session clear`() = runBlocking(Dispatchers.IO) {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val prefs = app.repository.prefs

        assertEquals(SyncWatermarks(), prefs.getSyncWatermarks("FAM_A", "UID_1"))

        val famAWatermarks = SyncWatermarks(
            expensesAt = 1_700_000_100_000L,
            budgetsAt = 1_700_000_200_000L,
            receivablesAt = 1_700_000_300_000L,
            paymentsAt = 1_700_000_400_000L,
            notesAt = 1_700_000_500_000L,
            activityAt = 1_700_000_600_000L,
            auditAt = 1_700_000_700_000L,
            feedbackAt = 1_700_000_800_000L,
            fullReconcileAt = 1_700_000_900_000L
        )
        val famBWatermarks = SyncWatermarks(expensesAt = 1_800_000_000_000L, fullReconcileAt = 1_800_000_000_000L)

        prefs.saveSyncWatermarks("FAM_A", "UID_1", famAWatermarks)
        prefs.saveSyncWatermarks("FAM_B", "UID_1", famBWatermarks)

        assertEquals(famAWatermarks, prefs.getSyncWatermarks("FAM_A", "UID_1"))
        assertEquals(famBWatermarks, prefs.getSyncWatermarks("FAM_B", "UID_1"))
        assertEquals(SyncWatermarks(), prefs.getSyncWatermarks("FAM_A", "UID_OTHER"))

        prefs.clearFamilySession()
        assertEquals(SyncWatermarks(), prefs.getSyncWatermarks("FAM_A", "UID_1"))
        assertEquals(SyncWatermarks(), prefs.getSyncWatermarks("FAM_B", "UID_1"))

        prefs.saveSyncWatermarks("FAM_A", "UID_1", famAWatermarks)
        prefs.resetWorkspacePreferences()
        assertEquals(SyncWatermarks(), prefs.getSyncWatermarks("FAM_A", "UID_1"))
    }

    @Test
    fun `sortOpsForBatch orders parent entities before dependent children across chunk boundaries`() {
        val baseTime = 1_700_000_000_000L
        val ops = listOf(
            SyncOpEntity("AUDIT:a1", "AUDIT", "a1", SyncOpType.UPSERT, "{}", baseTime + 1),
            SyncOpEntity("NOTE:n1", "NOTE", "n1", SyncOpType.UPSERT, "{}", baseTime + 2),
            SyncOpEntity("PAYMENT:p1", "PAYMENT", "p1", SyncOpType.UPSERT, "{}", baseTime + 3),
            SyncOpEntity("EXPENSE:e2", "EXPENSE", "e2", SyncOpType.UPSERT, "{}", baseTime + 10),
            SyncOpEntity("RECEIVABLE:r1", "RECEIVABLE", "r1", SyncOpType.UPSERT, "{}", baseTime + 20),
            SyncOpEntity("EXPENSE:e1", "EXPENSE", "e1", SyncOpType.UPSERT, "{}", baseTime + 5),
            SyncOpEntity("BUDGET:b1", "BUDGET", "b1", SyncOpType.UPSERT, "{}", baseTime + 30)
        )

        val sorted = SyncEngine.sortOpsForBatch(ops)
        assertEquals(
            listOf("BUDGET:b1", "RECEIVABLE:r1", "EXPENSE:e1", "EXPENSE:e2", "PAYMENT:p1", "NOTE:n1", "AUDIT:a1"),
            sorted.map { it.id }
        )

        assertEquals(
            5_000L,
            SyncEngine.computeNextWatermark(2_000L, listOf(1_500L, 5_000L, 3_000L))
        )
        assertEquals(
            2_000L,
            SyncEngine.computeNextWatermark(2_000L, emptyList())
        )
    }

    @Test
    fun `mergeExpense resolves non-overlapping edits cleanly and flags true field conflicts`() {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val engine = app.repository.syncEngine
        val now = 1_750_000_000_000L

        val baseEntity = ExpenseEntity(
            id = "EXP-MERGE-1",
            itemName = "كهرباء",
            itemKey = ArabicTextUtils.normalizeArabic("كهرباء"),
            beneficiary = "البيت",
            amountMinor = 500_000L,
            currency = "YER",
            categoryGroup = "فواتير",
            notes = "ملاحظة قديمة",
            dateText = DateTimeUtils.formatOfficialArabicDate(now),
            amountText = MoneyUtils.formatNumber(500_000L),
            spentAt = now,
            createdAt = now,
            createdBy = "owner",
            createdByName = "المدير",
            updatedAt = now,
            updatedBy = "owner",
            version = 1L,
            baseVersion = 1L,
            contentSig = ArabicTextUtils.computeContentSig("كهرباء", "البيت", 500_000L, now),
            syncState = SyncState.SYNCED
        )
        val ancestorJson = ExpenseBaseSnapshot.of(baseEntity).toJson()

        // Local edits notes; remote edits amountMinor -> zero conflict, both changes preserved.
        val localEditedNotes = baseEntity.copy(
            notes = "تم السداد نقداً",
            version = 2L,
            baseVersion = 1L,
            baseSnapshotJson = ancestorJson,
            syncState = SyncState.PENDING
        )
        val remoteEditedAmount = ExpenseDoc(
            id = "EXP-MERGE-1",
            familyId = "FAM-1",
            ownerUid = "owner",
            readableByUids = listOf("owner"),
            itemName = "كهرباء",
            itemKey = "كهرباء",
            beneficiary = "البيت",
            amountMinor = 650_000L,
            currency = "YER",
            categoryGroup = "فواتير",
            notes = "ملاحظة قديمة",
            spentAtMillis = now,
            createdAtMillis = now,
            createdBy = "owner",
            createdByName = "المدير",
            updatedBy = "editor",
            version = 2L,
            hidden = false,
            editedManually = true,
            contentSig = "sig-r2",
            createdAt = Timestamp(Date(now)),
            updatedAt = Timestamp(Date(now + 2_000L))
        )

        val (merged, isConflict) = engine.mergeExpense(localEditedNotes, remoteEditedAmount)
        assertFalse(isConflict)
        assertEquals("تم السداد نقداً", merged.notes)
        assertEquals(650_000L, merged.amountMinor)
        assertEquals(SyncState.PENDING, merged.syncState)
        assertNull(merged.conflictPayloadJson)

        // True conflict: both local and remote edit amountMinor differently from base.
        val localEditedAmount = baseEntity.copy(
            amountMinor = 700_000L,
            version = 2L,
            baseVersion = 1L,
            baseSnapshotJson = ancestorJson,
            syncState = SyncState.PENDING
        )
        val (conflicted, flagged) = engine.mergeExpense(localEditedAmount, remoteEditedAmount)
        assertTrue(flagged)
        assertEquals(SyncState.CONFLICT, conflicted.syncState)
        assertNotNull(conflicted.conflictPayloadJson)
        assertTrue(conflicted.conflictPayloadJson!!.contains("amountMinor"))
    }

    @Test
    fun `offline mode preserves queued operations and reconnect stays consistent under concurrent calls`() = runBlocking(Dispatchers.IO) {
        val app = ApplicationProvider.getApplicationContext<FamilyExpensesApp>()
        val repo = app.repository
        val engine = repo.syncEngine

        // 1. Offline-frozen mode keeps local mutations queued without losing data.
        repo.prefs.setSyncMode(SyncMode.OFFLINE_FROZEN)
        repo.prefs.setActiveFamilySession("FAM-OFFLINE", "عائلة تجريبية", "OWNER", "owner-uid")

        val added = repo.addExpense(
            itemName = "ماء",
            beneficiary = "المنزل",
            amountMinor = 300_000L,
            currency = "YER",
            fxRate = null,
            notes = "إدخال أثناء الانقطاع",
            spentAtMillis = System.currentTimeMillis(),
            attachmentUris = emptyList()
        ).getOrThrow()

        val offlineSync = engine.runSyncNow(isManual = true)
        assertTrue(offlineSync.isFailure)
        val queuedWhileOffline = repo.db.syncAndDiagnosticsDao().getAllPendingOpsSync()
        assertTrue(queuedWhileOffline.any { it.entityType == "EXPENSE" && it.entityId == added.id })
        assertEquals(SyncState.PENDING, repo.db.expenseDao().getById(added.id)?.syncState)

        // 2. Switching back to AUTO retains the pending queue until remote sync completes.
        repo.prefs.setSyncMode(SyncMode.AUTO)
        val reconnectAttempts = (1..3).map {
            async { engine.runSyncNow(isManual = false) }
        }.awaitAll()
        assertTrue(reconnectAttempts.all { it.isFailure })
        val queuedAfterRestoreAttempt = repo.db.syncAndDiagnosticsDao().getAllPendingOpsSync()
        assertTrue(queuedAfterRestoreAttempt.any { it.entityType == "EXPENSE" && it.entityId == added.id })
        assertTrue(repo.activeExpenses.first().any { it.id == added.id })
        assertFalse(engine.isSyncRunning())
    }
}
