package com.example

import android.app.Application
import androidx.work.Configuration
import com.example.core.audio.SoundManager
import com.example.core.common.AppPreferences
import com.example.core.database.AppDatabase
import com.example.core.database.ErrorLevel
import com.example.core.database.ErrorLogEntity
import com.example.core.network.FirestoreErrorHandler
import com.example.core.network.FirestoreRemoteDataSource
import com.example.core.security.SecurityManager
import com.example.core.sync.NotificationChannels
import com.example.core.sync.SyncEngine
import com.example.core.sync.WorkScheduler
import com.example.data.FamilyExpensesRepository
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.UUID

open class FamilyExpensesApp : Application(), Configuration.Provider {

    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().build()

    val database by lazy { AppDatabase.getInstance(this) }
    val preferences by lazy { AppPreferences(this) }
    val soundManager by lazy { SoundManager(this, preferences) }
    val securityManager by lazy { SecurityManager(this) }
    val remoteDataSource by lazy { FirestoreRemoteDataSource(this) }
    val syncEngine by lazy { SyncEngine(database, remoteDataSource, preferences) }
    val repository by lazy {
        FamilyExpensesRepository(
            context = this,
            db = database,
            prefs = preferences,
            remote = remoteDataSource,
            syncEngine = syncEngine,
            securityManager = securityManager,
            soundManager = soundManager
        )
    }

    override fun onCreate() {
        super.onCreate()
        LauncherIconRotation.initialize(this)
        if (FirebaseApp.getApps(this).isEmpty()) {
            runCatching { FirebaseApp.initializeApp(this) }
        }
        soundManager // Eagerly initialize & preload QUIET sounds asynchronously
        installUncaughtExceptionLogger()
        appScope.launch {
            launch { runCatching { preferences.settingsFlow.first() } }
            launch { runCatching { securityManager.warmUp() } }
            launch { runCatching { NotificationChannels.createAll(this@FamilyExpensesApp) } }
            launch { runCatching { FirestoreErrorHandler.attachDao(database.syncAndDiagnosticsDao()) } }
            launch { runCatching { repository.seedDefaultCurrenciesIfEmpty() } }
            launch { runCatching { WorkScheduler.scheduleAll(this@FamilyExpensesApp) } }
        }
    }

    private fun installUncaughtExceptionLogger() {
        val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val entry = ErrorLogEntity(
                    id = "ERR-" + UUID.randomUUID().toString().take(8),
                    level = ErrorLevel.ERROR,
                    message = "Uncaught[${thread.name}]: ${throwable.message ?: throwable.javaClass.simpleName}",
                    stack = throwable.stackTraceToString().take(4000),
                    at = System.currentTimeMillis()
                )
                appScope.launch {
                    database.syncAndDiagnosticsDao().insertErrorLog(entry)
                    database.syncAndDiagnosticsDao().trimErrorLogs()
                }
            } catch (_: Exception) {
            } finally {
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }
    }
}
