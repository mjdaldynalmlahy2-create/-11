package com.example

import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.core.ai.configureAppCheck
import com.example.core.audio.LocalSoundManager
import com.example.core.common.OrientationLock
import com.example.ui.screens.MainAppRoot
import com.example.ui.theme.FamilyExpensesTheme
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : FragmentActivity() {

    private var pendingUpdateApk: File? = null
    private var shortcutAction by mutableStateOf<String?>(null)
    private var shortcutSeq by mutableIntStateOf(0)

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory(application as FamilyExpensesApp)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as FamilyExpensesApp
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        if (savedInstanceState == null) {
            app.soundManager.playStartupSignatureColdStart()
        }

        handleIntent(intent)

        val openAddShortcut = isAddExpenseAction(intent?.action)
        val openExpensesShortcut = isViewExpensesAction(intent?.action)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val flagSecure by viewModel.flagSecureEnabled.collectAsStateWithLifecycle()
            val authState by viewModel.authState.collectAsStateWithLifecycle()

            LaunchedEffect(Unit) {
                viewModel.attemptAutoSignIn(this@MainActivity)
            }

            LaunchedEffect(flagSecure) {
                if (flagSecure) {
                    window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            LaunchedEffect(settings.orientationLock) {
                requestedOrientation = when (settings.orientationLock) {
                    OrientationLock.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    OrientationLock.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                    OrientationLock.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                }
            }

            LaunchedEffect(settings.fullscreenMode) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                if (settings.fullscreenMode) {
                    controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }

            CompositionLocalProvider(LocalSoundManager provides (application as FamilyExpensesApp).soundManager) {
                FamilyExpensesTheme(
                    themeId = settings.themeId,
                    darkMode = settings.darkMode,
                    dynamicColor = settings.useDynamicColor,
                    fontScale = settings.fontScale,
                    uiZoom = settings.uiZoom
                ) {
                    val authKey = authState.firebaseUid ?: when {
                        authState.isSecretSingleUserMode -> "secret_local"
                        authState.isOfflineLocalMode -> "offline"
                        else -> "signed_out"
                    }
                    key(authKey) {
                        MainAppRoot(
                            vm = viewModel,
                            initialOpenAdd = openAddShortcut,
                            initialOpenExpenses = openExpensesShortcut,
                            shortcutAction = shortcutAction,
                            shortcutSeq = shortcutSeq
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        val pendingApk = pendingUpdateApk ?: return
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            packageManager.canRequestPackageInstalls()
        ) {
            pendingUpdateApk = null
            launchUpdateInstaller(pendingApk)
        }
    }

    /**
     * Opens Android's official PackageInstaller session. The user must confirm the update.
     * On Android 8+, the user may first need to allow installs from this app.
     */
    fun installDownloadedUpdate(apkFile: File): Boolean {
        if (!apkFile.isFile) {
            Toast.makeText(this, "ملف التحديث غير موجود", Toast.LENGTH_LONG).show()
            return false
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !packageManager.canRequestPackageInstalls()
        ) {
            pendingUpdateApk = apkFile
            val settingsIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:$packageName")
            )
            startActivity(settingsIntent)
            Toast.makeText(
                this,
                "اسمح لهذا التطبيق بتثبيت التحديث، ثم ارجع لإكمال العملية",
                Toast.LENGTH_LONG
            ).show()
            return false
        }

        return launchUpdateInstaller(apkFile)
    }

    private fun launchUpdateInstaller(apkFile: File): Boolean {
        lifecycleScope.launch {
            var sessionId = -1
            val error = withContext(Dispatchers.IO) {
                runCatching {
                    val installer = packageManager.packageInstaller
                    val apkLength = apkFile.length()
                    val params = PackageInstaller.SessionParams(
                        PackageInstaller.SessionParams.MODE_FULL_INSTALL
                    ).apply {
                        setAppPackageName(packageName)
                        if (apkLength > 0L) setSize(apkLength)
                    }
                    sessionId = installer.createSession(params)
                    installer.openSession(sessionId).use { session ->
                        session.openWrite("base.apk", 0, apkLength).use { output ->
                            val buffer = ByteArray(64 * 1024)
                            apkFile.inputStream().buffered(64 * 1024).use { input ->
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read <= 0) break
                                    output.write(buffer, 0, read)
                                }
                            }
                            session.fsync(output)
                        }

                        val callbackIntent = Intent(this@MainActivity, MainActivity::class.java).apply {
                            action = ACTION_INSTALL_SESSION_STATUS
                            putExtra(PackageInstaller.EXTRA_SESSION_ID, sessionId)
                            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                PendingIntent.FLAG_MUTABLE
                            } else {
                                0
                            }
                        val callback = PendingIntent.getActivity(
                            this@MainActivity,
                            sessionId,
                            callbackIntent,
                            pendingFlags
                        )
                        session.commit(callback.intentSender)
                    }
                }.exceptionOrNull()
            }
            if (error != null) {
                if (sessionId >= 0) {
                    runCatching { packageManager.packageInstaller.abandonSession(sessionId) }
                }
                Toast.makeText(
                    this@MainActivity,
                    "تعذر بدء تثبيت التحديث: ${error.message ?: "خطأ غير معروف"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
        return true
    }

    @Suppress("DEPRECATION")
    private fun handleInstallSessionStatus(intent: Intent?) {
        if (intent?.action != ACTION_INSTALL_SESSION_STATUS) return

        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val confirmationIntent = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (confirmationIntent != null) {
                    confirmationIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(confirmationIntent)
                } else {
                    Toast.makeText(this, "افتح إشعار النظام لإكمال تثبيت التحديث", Toast.LENGTH_LONG).show()
                }
            }
            PackageInstaller.STATUS_SUCCESS -> {
                Toast.makeText(this, "تم تثبيت التحديث بنجاح", Toast.LENGTH_LONG).show()
            }
            else -> {
                val message = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE)
                Toast.makeText(
                    this,
                    "لم يكتمل تثبيت التحديث: ${message ?: "تحقق من توافق التوقيع والإصدار"}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    companion object {
        private const val ACTION_INSTALL_SESSION_STATUS =
            "com.aistudio.familyexpenses.ACTION_INSTALL_SESSION_STATUS"
    }

    override fun onStart() {
        super.onStart()
        (application as FamilyExpensesApp).soundManager.setAppForeground(true)
        viewModel.onEnterForeground()
    }

    override fun onStop() {
        super.onStop()
        (application as FamilyExpensesApp).soundManager.setAppForeground(false)
        viewModel.onEnterBackground()
    }

    private fun isAddExpenseAction(action: String?): Boolean =
        action == "com.aistudio.familyexpenses.ACTION_ADD_EXPENSE" ||
            action == "com.example.ACTION_ADD_EXPENSE"

    private fun isViewExpensesAction(action: String?): Boolean =
        action == "com.aistudio.familyexpenses.ACTION_VIEW_EXPENSES" ||
            action == "com.example.ACTION_VIEW_EXPENSES"

    private fun handleIntent(intent: Intent?) {
        handleInstallSessionStatus(intent)
        val action = intent?.action
        if (isAddExpenseAction(action)) {
            shortcutAction = "ADD_EXPENSE"
            shortcutSeq++
        } else if (isViewExpensesAction(action)) {
            shortcutAction = "VIEW_EXPENSES"
            shortcutSeq++
        }
        intent?.data?.let { uri ->
            viewModel.handleIncomingDeepLink(uri)
        }
    }
}
