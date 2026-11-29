package com.example

import android.content.Intent
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.ai.configureAppCheck
import com.example.core.audio.LocalSoundManager
import com.example.core.common.OrientationLock
import com.example.ui.screens.MainAppRoot
import com.example.ui.theme.FamilyExpensesTheme
import com.example.ui.viewmodel.MainViewModel

class MainActivity : FragmentActivity() {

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
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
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
