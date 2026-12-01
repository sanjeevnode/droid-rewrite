package com.sanjeevnode.droid_rewrite.presentation.main

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sanjeevnode.droid_rewrite.RewriteApplication
import com.sanjeevnode.droid_rewrite.presentation.navigation.MainIntentExtras

/**
 * The launcher activity: Home, Personalities and Settings, plus onboarding on first run.
 *
 * The first frame waits until settings are loaded so the app never flashes the wrong theme. A launch intent
 * with [MainIntentExtras.OPEN] = [MainIntentExtras.OPEN_SETTINGS] (for example "Settings" on the rewrite
 * sheet's error) opens the Settings tab, in [onCreate] and in [onNewIntent]. While saved data cannot be opened it
 * shows a notice instead, whose "Reset app data" ends by restarting the app ([restartApp]).
 */
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels {
        viewModelFactory {
            initializer {
                val container = (application as RewriteApplication).container
                MainViewModel(
                    settingsRepository = container.settingsRepository,
                    storageStatus = container.storageStatus,
                    storageResetter = container.storageResetter,
                    storageReset = container.storageReset,
                    acknowledgeStorageReset = container::acknowledgeStorageReset,
                )
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        resizeForKeyboard()
        // A recreated activity already handled its intent; handling it again would undo the user's navigation.
        if (savedInstanceState == null) viewModel.onOpenExtra(intent?.getStringExtra(MainIntentExtras.OPEN))
        holdFirstFrameUntilReady()
        setContent { MainApp(viewModel, onRestart = { restartApp() }) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.onOpenExtra(intent.getStringExtra(MainIntentExtras.OPEN))
    }

    /**
     * Lets the keyboard's height reach Compose as IME insets (imePadding on Home's "Try it", the editor's
     * fields) instead of the system panning the whole window, which would also push the app bar off screen.
     * The manifest entry for this activity sets no soft-input mode, so it is set here.
     */
    private fun resizeForKeyboard() {
        // Deprecated from API 30 in favour of handling IME insets yourself, which Compose does; Compose's IME
        // insets still rely on this mode on the older versions this app supports (minSdk 26).
        @Suppress("DEPRECATION")
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }

    /**
     * Keeps the splash (or window background) on screen until the settings, and so the theme, are known, or until
     * it is clear that saved data cannot be opened.
     */
    private fun holdFirstFrameUntilReady() {
        val content: View = findViewById(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (!viewModel.isReady) return false
                    content.viewTreeObserver.removeOnPreDrawListener(this)
                    return true
                }
            },
        )
    }
}
