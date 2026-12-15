package com.example.core.sync

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.core.common.AppPreferences
import com.example.core.common.DateTimeUtils
import com.example.core.common.SyncMode
import com.example.core.database.AppDatabase
import com.example.core.network.FirestoreRemoteDataSource
import com.example.domain.ImportExportManager
import kotlinx.coroutines.flow.first
import java.io.File
import java.util.Calendar
import java.util.concurrent.TimeUnit

import android.media.AudioAttributes
import com.example.core.audio.SoundManager

object NotificationChannels {
    const val REMINDERS = "reminders_v1"
    const val BUDGET = "budget_v1"
    const val SYNC = "sync"
    const val NOTES = "notes_v1"
    const val ACTIVITY = "activity_v1"

    fun createAll(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        listOf("reminders", "budget", "notes", "activity").forEach { legacyId ->
            runCatching { nm.deleteNotificationChannel(legacyId) }
        }
        val notifAudio = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val channels = listOf(
            NotificationChannel(REMINDERS, "التذكيرات اليومية والمتكررة", NotificationManager.IMPORTANCE_DEFAULT).apply {
                enableVibration(true)
                vibrationPattern = longArrayOf(100, 50, 100)
                setSound(SoundManager.rawUri(context, R.raw.notify_reminder), notifAudio)
            },
            NotificationChannel(BUDGET, "تنبيهات الميزانية", NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
                vibrationPattern = longArrayOf(100, 50, 100)
                setSound(SoundManager.rawUri(context, R.raw.budget_warning), notifAudio)
            },
            NotificationChannel(SYNC, "حالة المزامنة والنسخ الاحتياطي", NotificationManager.IMPORTANCE_LOW),
            NotificationChannel(NOTES, "الملاحظات والردود", NotificationManager.IMPORTANCE_DEFAULT).apply {
                enableVibration(true)
                vibrationPattern = longArrayOf(100, 50, 100)
                setSound(SoundManager.rawUri(context, R.raw.notify_note), notifAudio)
            },
            NotificationChannel(ACTIVITY, "تنبيهات دخول المشاهدين والأعضاء", NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
                vibrationPattern = longArrayOf(100, 60, 120)
                setSound(SoundManager.rawUri(context, R.raw.notify_note), notifAudio)
            }
        )
        runCatching { nm.createNotificationChannels(channels) }
    }

    fun postNotification(context: Context, channelId: String, notificationId: Int, title: String, body: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                return
            }
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pi = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pi)
            .setVibrate(longArrayOf(100, 50, 100))
            .build()
        NotificationManagerCompat.from(context).notify(notificationId, notif)
    }
}

data class NotificationCopy(
    val title: String,
    val body: String
)

object DailyNotificationContent {
    fun buildDailyReminderCopy(
        role: String,
        visitorName: String = "",
        familyName: String = ""
    ): NotificationCopy {
        val cleanName = visitorName.trim()
        val cleanFamily = familyName.trim()
        val greeting = if (cleanName.isNotBlank()) "أهلاً $cleanName، " else ""
        return when (role.uppercase()) {
            "VIEWER" -> NotificationCopy(
                title = "✨ مستجدات مصاريف ${cleanFamily.ifBlank { "العائلة" }} بانتظارك",
                body = "${greeting}اطّلع الآن على أحدث المصاريف وتفاصيل الميزانية وتابع حركة الصرف العائلية بكل وضوح."
            )
            else -> NotificationCopy(
                title = "💼 تذكير الإدارة: أضف مصاريف اليوم",
                body = "${greeting}حان وقت تسجيل ومراجعة مصاريف اليوم للمحافظة على دقة وترتيب سجل العائلة."
            )
        }
    }

    fun buildViewerEntryCopy(
        visitorName: String,
        role: String,
        atMillis: Long,
        useArabicDigits: Boolean = false
    ): NotificationCopy {
        val display = visitorName.trim().ifBlank { "أحد أفراد العائلة" }
        val roleLabel = when (role.uppercase()) {
            "VIEWER" -> "مشاهد"
            "EDITOR" -> "محرر"
            else -> role
        }
        val timeLabel = DateTimeUtils.formatYemenTime(atMillis, useArabicDigits)
        return NotificationCopy(
            title = "👁️ دخول $roleLabel إلى السجل",
            body = "دخل $display ($roleLabel) للاطلاع على مصاريف العائلة الآن • الساعة $timeLabel"
        )
    }

    fun formatReminderTimeArabic(hhMm: String, useArabicDigits: Boolean = false): String {
        val parts = hhMm.trim().split(":")
        val h24 = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 22
        val min = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        val period = if (h24 < 12) "صباحاً" else "مساءً"
        val h12 = when {
            h24 == 0 -> 12
            h24 > 12 -> h24 - 12
            else -> h24
        }
        val raw = "%02d:%02d %s".format(h12, min, period)
        return if (useArabicDigits) com.example.core.common.MoneyUtils.toArabicDigits(raw) else raw
    }
}

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = AppPreferences(applicationContext)
        val settings = prefs.settingsFlow.first()
        val db = AppDatabase.getInstance(applicationContext)
        val remote = FirestoreRemoteDataSource(applicationContext)
        val engine = SyncEngine(db, remote, prefs)

        // Purge trash older than 30 days
        val thirtyDaysAgo = System.currentTimeMillis() - 30L * 86_400_000L
        db.expenseDao().purgeOlderThan(thirtyDaysAgo)

        // Keep local housekeeping active in MANUAL/OFFLINE modes, but never sync remotely.
        if (settings.syncMode != SyncMode.AUTO) return Result.success()

        return if (engine.runSyncNow(isManual = false).isSuccess) Result.success() else Result.retry()
    }
}

class DailyTasksWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = AppPreferences(applicationContext)
        val settings = prefs.settingsFlow.first()
        val db = AppDatabase.getInstance(applicationContext)
        val now = System.currentTimeMillis()
        val todayKey = DateTimeUtils.dayKey(now)
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)

        val isViewer = settings.activeRole.equals("VIEWER", ignoreCase = true)

        // 1. Daily Reminder (default 22:00, customizable by both Viewer & Manager)
        val targetParts = settings.reminderTime.split(":")
        val targetHour = targetParts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 22
        val targetMin = targetParts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        if (settings.notificationsEnabled &&
            settings.lastDailyReminderDate != todayKey &&
            (hour > targetHour || (hour == targetHour && minute >= targetMin))
        ) {
            val todayExpenses = if (isViewer) false else {
                db.expenseDao().getAllActiveSync().any { DateTimeUtils.isSameDay(it.spentAt, now) }
            }
            val shouldSkipForLoggedToday = !isViewer && settings.skipReminderIfLoggedToday && todayExpenses
            if (!shouldSkipForLoggedToday) {
                val copy = DailyNotificationContent.buildDailyReminderCopy(
                    role = settings.activeRole,
                    visitorName = settings.visitorName,
                    familyName = settings.activeFamilyName
                )
                NotificationChannels.postNotification(
                    applicationContext,
                    NotificationChannels.REMINDERS,
                    1001,
                    copy.title,
                    copy.body
                )
            }
            prefs.setLastDailyReminderDate(todayKey)
        }

        // 2. Daily Auto CSV Backup at 23:00 (23:00..23:59) for expenses older than today, keep last 14
        if (hour == 23 && settings.lastAutoExportDate != todayKey) {
            val startOfToday = DateTimeUtils.startOfDayMillis(now)
            val olderExpenses = db.expenseDao().getAllActiveSync().filter { it.spentAt < startOfToday }
            if (olderExpenses.isNotEmpty()) {
                val backupDir = File(applicationContext.filesDir, "auto_backups").apply { mkdirs() }
                val outFile = File(backupDir, "مصاريف_احتياطي_$todayKey.csv")
                outFile.writeText(ImportExportManager.exportCsvForExpenses(olderExpenses), Charsets.UTF_8)
                val existingFiles = backupDir.listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
                existingFiles.drop(14).forEach { it.delete() }
                prefs.setLastAutoExportDate(todayKey)
                if (settings.notificationsEnabled && !isViewer) {
                    NotificationChannels.postNotification(
                        applicationContext,
                        NotificationChannels.SYNC,
                        1002,
                        "📤 نسخ احتياطي يومي",
                        "تم حفظ نسخة احتياطية CSV (${olderExpenses.size} مصروف)"
                    )
                }
            }
        }

        // 3. Recurring expense templates due (Managers / Editors only)
        if (!isViewer) {
            val dueTemplates = db.syncAndDiagnosticsDao().getEnabledRecurringSync().filter { it.nextDueMillis <= now }
            for (tpl in dueTemplates) {
                if (settings.notificationsEnabled) {
                    NotificationChannels.postNotification(
                        applicationContext,
                        NotificationChannels.REMINDERS,
                        2000 + tpl.id.hashCode(),
                        "حان موعد: ${tpl.itemName}",
                        "المبلغ المعتاد: ${tpl.amountMinor / 100} ر.ي — أضفه الآن؟"
                    )
                }
            }
        }

        return Result.success()
    }
}

object WorkScheduler {
    fun scheduleAll(context: Context) {
        val wm = WorkManager.getInstance(context)
        val syncReq = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniquePeriodicWork("family_periodic_sync", ExistingPeriodicWorkPolicy.KEEP, syncReq)

        val dailyReq = PeriodicWorkRequestBuilder<DailyTasksWorker>(30, TimeUnit.MINUTES).build()
        wm.enqueueUniquePeriodicWork("family_daily_tasks", ExistingPeriodicWorkPolicy.KEEP, dailyReq)
    }

    fun triggerImmediateSync(context: Context) {
        val req = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork("family_oneshot_sync", ExistingWorkPolicy.REPLACE, req)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            NotificationChannels.createAll(context)
            WorkScheduler.scheduleAll(context)
        }
    }
}
