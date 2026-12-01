package com.sanjeevnode.droid_rewrite.presentation.main

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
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
 * sheet's error) opens the Settings tab, in [onCreate] and in [onNewIntent].
 */
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels {
        viewModelFactory {
            initializer {
                val container = (application as RewriteApplication).container
                MainViewModel(container.settingsRepository, container.storageReset, container::acknowledgeStorageReset)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // A recreated activity already handled its intent; handling it again would undo the user's navigation.
        if (savedInstanceState == null) viewModel.onOpenExtra(intent?.getStringExtra(MainIntentExtras.OPEN))
        holdFirstFrameUntilReady()
        setContent { MainApp(viewModel) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.onOpenExtra(intent.getStringExtra(MainIntentExtras.OPEN))
    }

    /** Keeps the splash (or window background) on screen until the settings, and so the theme, are known. */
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
