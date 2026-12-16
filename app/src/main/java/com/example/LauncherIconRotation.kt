package com.example

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.SystemClock

/**
 * Rotates the launcher alias icon on a best-effort 10-minute cadence.
 *
 * Repeating alarms are intentionally inexact: Android may defer them while
 * the device is idle or under battery restrictions. No exact-alarm permission
 * or permanent foreground service is required for this cosmetic feature.
 */
internal object LauncherIconRotation {
    const val ACTION_ROTATE = "com.aistudio.familyexpenses.ACTION_ROTATE_LAUNCHER_ICON"

    private const val PREFS_NAME = "masar_launcher_icon_rotation"
    private const val KEY_ACTIVE_INDEX = "active_icon_index"
    private const val REQUEST_CODE = 17041
    private const val INTERVAL_MILLIS = 10 * 60 * 1000L
    private const val COMPONENT_CLASS_PACKAGE = "com.example"

    private val aliases = listOf(
        "LauncherIconGreen",
        "LauncherIconBlue",
        "LauncherIconIvory"
    )

    fun initialize(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val activeIndex = prefs.getInt(KEY_ACTIVE_INDEX, 0).coerceIn(0, aliases.lastIndex)
        setActiveAlias(context, activeIndex)
        schedule(context)
    }

    fun rotate(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val currentIndex = prefs.getInt(KEY_ACTIVE_INDEX, 0).coerceIn(0, aliases.lastIndex)
        val nextIndex = (currentIndex + 1) % aliases.size
        val packageManager = context.packageManager

        // Enable the next launcher entry before disabling the current one,
        // avoiding a moment in which the device has no launcher entry.
        packageManager.setComponentEnabledSetting(
            component(context, nextIndex),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )
        packageManager.setComponentEnabledSetting(
            component(context, currentIndex),
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
        prefs.edit().putInt(KEY_ACTIVE_INDEX, nextIndex).apply()
    }

    private fun setActiveAlias(context: Context, activeIndex: Int) {
        val packageManager = context.packageManager
        aliases.indices.forEach { index ->
            val desiredState = if (index == activeIndex) {
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            packageManager.setComponentEnabledSetting(
                component(context, index),
                desiredState,
                PackageManager.DONT_KILL_APP
            )
        }
    }

    private fun component(context: Context, index: Int): ComponentName =
        ComponentName(
            context.packageName,
            "$COMPONENT_CLASS_PACKAGE.${aliases[index]}"
        )

    private fun schedule(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, LauncherIconRotationReceiver::class.java).apply {
            action = ACTION_ROTATE
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setInexactRepeating(
            AlarmManager.ELAPSED_REALTIME_WAKEUP,
            SystemClock.elapsedRealtime() + INTERVAL_MILLIS,
            INTERVAL_MILLIS,
            pendingIntent
        )
    }
}

class LauncherIconRotationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            LauncherIconRotation.ACTION_ROTATE -> LauncherIconRotation.rotate(context)
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> LauncherIconRotation.initialize(context)
        }
    }
}
