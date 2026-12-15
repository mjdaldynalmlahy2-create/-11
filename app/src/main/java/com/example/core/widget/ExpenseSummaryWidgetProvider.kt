package com.example.core.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.core.common.AppPreferences
import com.example.core.common.DateTimeUtils
import com.example.core.common.MoneyUtils
import com.example.core.database.AppDatabase
import com.example.core.security.SecurityManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ExpenseSummaryWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val views = buildRemoteViews(context)
                appWidgetIds.forEach { widgetId ->
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        fun requestRefresh(context: Context) {
            runCatching {
                val mgr = AppWidgetManager.getInstance(context) ?: return@runCatching
                val component = ComponentName(context, ExpenseSummaryWidgetProvider::class.java)
                val ids = mgr.getAppWidgetIds(component)
                if (ids.isEmpty()) return@runCatching
                val intent = Intent(context, ExpenseSummaryWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }

        internal suspend fun buildRemoteViews(context: Context): RemoteViews {
            val prefs = AppPreferences(context)
            val security = SecurityManager(context)
            val settings = runCatching { prefs.settingsFlow.first() }.getOrNull()
            val appLocked = runCatching { security.appLockEnabledFlow.first() }.getOrDefault(false)

            val viewIntent = Intent(context, MainActivity::class.java).apply {
                action = "com.aistudio.familyexpenses.ACTION_VIEW_EXPENSES"
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val addIntent = Intent(context, MainActivity::class.java).apply {
                action = "com.aistudio.familyexpenses.ACTION_ADD_EXPENSE"
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
            val viewPending = PendingIntent.getActivity(context, 1001, viewIntent, pendingFlags)
            val addPending = PendingIntent.getActivity(context, 1002, addIntent, pendingFlags)

            val (amountText, subText) = when {
                appLocked -> {
                    "🔒 محمي بقفل التطبيق" to "افتح التطبيق لعرض تفاصيل المصاريف"
                }
                settings == null || (settings.activeFamilyId.isBlank() && !settings.isOfflineLocalMode && !settings.isSecretSingleUserMode) -> {
                    "مصاريف العائلة" to "سجّل الدخول لعرض الملخص"
                }
                settings.activeRole == "VIEWER" && settings.blockViewers -> {
                    "🚫 وصول مقيد" to "تم تقييد العرض من المدير"
                }
                else -> {
                    val db = AppDatabase.getInstance(context)
                    val active = runCatching { db.expenseDao().getAllActiveSync() }.getOrDefault(emptyList())
                    val now = System.currentTimeMillis()
                    val currentYm = DateTimeUtils.yearMonthKey(now)
                    val hiddenKeys = settings.hiddenItemsSet
                    val isViewer = settings.activeRole == "VIEWER"
                    val monthVisible = active.filter { exp ->
                        DateTimeUtils.yearMonthKey(exp.spentAt) == currentYm &&
                            !(isViewer && (exp.hidden || exp.itemKey in hiddenKeys))
                    }
                    val totalMinor = monthVisible.sumOf { it.amountMinor }
                    val formatted = MoneyUtils.formatAmount(totalMinor, settings.useArabicDigits)
                    val countFormatted = MoneyUtils.formatCount(monthVisible.size, settings.useArabicDigits)
                    val monthLabel = DateTimeUtils.formatYearMonthLabel(currentYm)
                    formatted to "$monthLabel • $countFormatted عملية"
                }
            }

            return RemoteViews(context.packageName, R.layout.widget_expense_summary).apply {
                setTextViewText(R.id.widget_title, context.getString(R.string.app_name))
                setTextViewText(R.id.widget_amount, amountText)
                setTextViewText(R.id.widget_subtitle, subText)
                setOnClickPendingIntent(R.id.widget_root, viewPending)
                setOnClickPendingIntent(R.id.widget_add_button, addPending)
            }
        }
    }
}
