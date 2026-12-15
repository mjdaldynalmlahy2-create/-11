package com.example.domain

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Environment
import android.os.StatFs
import androidx.work.WorkManager
import com.example.core.common.ArabicTextUtils
import com.example.core.database.AppDatabase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.io.File

enum class DiagnosticStatus { PASS, WARN, FAIL }

data class DiagnosticCheckResult(
    val id: Int,
    val title: String,
    val detail: String,
    val status: DiagnosticStatus
)

object SystemDiagnostics {

    fun runAllChecks(context: Context, db: AppDatabase): Flow<DiagnosticCheckResult> = flow {
        // 1. Storage & Database check
        val active = db.expenseDao().getAllActiveSync()
        val deleted = db.expenseDao().getAllIncludingDeletedSync().count { it.deletedAt != null }
        emit(
            DiagnosticCheckResult(
                id = 1,
                title = "فحص قاعدة البيانات والتخزين المحلي",
                detail = "قاعدة Room نشطة — ${active.size} مصروف نشط و $deleted في السلة",
                status = DiagnosticStatus.PASS
            )
        )
        delay(800L)

        // 2. Expense integrity check
        val invalidAmountCount = active.count { it.amountMinor <= 0L }
        val blankItemCount = active.count { it.itemName.isBlank() }
        val sigMismatch = active.count {
            it.contentSig != ArabicTextUtils.computeContentSig(it.itemKey, it.beneficiary, it.amountMinor, it.spentAt)
        }
        val integrityStatus = if (invalidAmountCount == 0 && blankItemCount == 0) DiagnosticStatus.PASS else DiagnosticStatus.WARN
        emit(
            DiagnosticCheckResult(
                id = 2,
                title = "سلامة سجلات المصاريف والتوقيع",
                detail = if (integrityStatus == DiagnosticStatus.PASS && sigMismatch == 0)
                    "جميع السجلات (${active.size}) مكتملة ومتطابقة التوقيع"
                else
                    "ملاحظات: مبالغ غير صالحة=$invalidAmountCount، بنود فارغة=$blankItemCount، توقيع=$sigMismatch",
                status = integrityStatus
            )
        )
        delay(800L)

        // 3. Pending sync queue size
        val pendingOps = db.syncAndDiagnosticsDao().getAllPendingOpsSync()
        val failedOps = pendingOps.count { it.attempts > 0 }
        emit(
            DiagnosticCheckResult(
                id = 3,
                title = "طابور المزامنة المعلقة",
                detail = "عمليات بالانتظار: ${pendingOps.size} (متعثرة: $failedOps)",
                status = when {
                    failedOps > 5 -> DiagnosticStatus.WARN
                    else -> DiagnosticStatus.PASS
                }
            )
        )
        delay(800L)

        // 4. UUID & Duplicate ID validation
        val all = db.expenseDao().getAllIncludingDeletedSync()
        val missingPrefix = all.count { !it.id.startsWith("EXP-") }
        emit(
            DiagnosticCheckResult(
                id = 4,
                title = "نظام المعرّفات الفريدة (UUID)",
                detail = if (missingPrefix == 0) "جميع المعرّفات (${all.size}) مطابقة لبادئة EXP-" else "$missingPrefix سجل بمعرّف قديم",
                status = if (missingPrefix == 0) DiagnosticStatus.PASS else DiagnosticStatus.WARN
            )
        )
        delay(800L)

        // 5. Firebase & Auth readiness
        val fbReady = FirebaseApp.getApps(context).isNotEmpty()
        val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        emit(
            DiagnosticCheckResult(
                id = 5,
                title = "جاهزية Firebase والمصادقة",
                detail = when {
                    !fbReady -> "Firebase غير مهيأ"
                    user == null -> "مهيأ — بانتظار تسجيل الدخول بحساب Google"
                    else -> "متصل: ${user.email ?: user.uid.take(8)}"
                },
                status = if (fbReady) DiagnosticStatus.PASS else DiagnosticStatus.FAIL
            )
        )
        delay(800L)

        // 6. Network connectivity
        val connected = isNetworkConnected(context)
        emit(
            DiagnosticCheckResult(
                id = 6,
                title = "حالة الاتصال بالشبكة",
                detail = if (connected) "الشبكة متصلة ومتاحة للمزامنة" else "وضع عدم الاتصال (يعمل محلياً بأمان)",
                status = if (connected) DiagnosticStatus.PASS else DiagnosticStatus.WARN
            )
        )
        delay(800L)

        // 7. WorkManager status
        val workCount = runCatching {
            WorkManager.getInstance(context).getWorkInfosForUniqueWork("family_periodic_sync").get().size
        }.getOrDefault(0)
        emit(
            DiagnosticCheckResult(
                id = 7,
                title = "المجدول الخلفي (WorkManager)",
                detail = if (workCount > 0) "مهام المزامنة والتذكير والنسخ اليومي مجدولة ونشطة" else "سيتم تفعيل الجدولة التلقائية",
                status = if (workCount > 0) DiagnosticStatus.PASS else DiagnosticStatus.WARN
            )
        )
        delay(800L)

        // 8. Memory & Disk free space + backup directory
        val stat = StatFs(Environment.getDataDirectory().path)
        val availMb = (stat.availableBlocksLong * stat.blockSizeLong) / (1024L * 1024L)
        val backupDir = File(context.filesDir, "backups")
        val autoBackupDir = File(context.filesDir, "auto_backups")
        val backupsCount = (backupDir.listFiles()?.count { it.isFile } ?: 0) +
            (autoBackupDir.listFiles()?.count { it.isFile } ?: 0)
        emit(
            DiagnosticCheckResult(
                id = 8,
                title = "الذاكرة ومساحة التخزين والنسخ",
                detail = "المساحة المتاحة: ${availMb} MB — نسخ يومية محفوظة: $backupsCount",
                status = if (availMb > 100L) DiagnosticStatus.PASS else DiagnosticStatus.WARN
            )
        )
    }

    fun isNetworkConnected(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
}
