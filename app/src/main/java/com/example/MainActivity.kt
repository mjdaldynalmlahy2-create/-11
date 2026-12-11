package com.example

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ai.configureAppCheck
import com.example.core.audio.LocalSoundManager
import com.example.core.common.OrientationLock
import com.example.ui.components.AppUpdatePrompt
import com.example.ui.screens.MainAppRoot
import com.example.ui.theme.FamilyExpensesTheme
import com.example.ui.viewmodel.MainViewModel
import java.io.File

class MainActivity : FragmentActivity() {

    private var pendingUpdateApk: File? = null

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

        val openAddShortcut = intent?.action == "com.aistudio.familyexpenses.ACTION_ADD_EXPENSE" ||
            intent?.action == "com.example.ACTION_ADD_EXPENSE"
        val openExpensesShortcut = intent?.action == "com.aistudio.familyexpenses.ACTION_VIEW_EXPENSES" ||
            intent?.action == "com.example.ACTION_VIEW_EXPENSES"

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
                            initialOpenExpenses = openExpensesShortcut
                        )
                    }
                    AppUpdatePrompt(activity = this@MainActivity)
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
     * Opens Android's official package installer. The user must confirm the update.
     * On Android 8+, the user may first need to allow installs from this app.
     */
    fun installDownloadedUpdate(apkFile: File) {
        if (!apkFile.isFile) {
            Toast.makeText(this, "ملف التحديث غير موجود", Toast.LENGTH_LONG).show()
            return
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
            return
        }

        launchUpdateInstaller(apkFile)
    }

    private fun launchUpdateInstaller(apkFile: File) {
        runCatching {
            val apkUri = FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                apkFile
            )
            val installIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                data = apkUri
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(installIntent)
        }.onFailure {
            Toast.makeText(
                this,
                "تعذر فتح مثبت Android: ${it.message ?: "خطأ غير معروف"}",
                Toast.LENGTH_LONG
            ).show()
        }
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

    private fun handleIntent(intent: Intent?) {
        intent?.data?.let { uri ->
            viewModel.handleIncomingDeepLink(uri)
        }
    }
}
