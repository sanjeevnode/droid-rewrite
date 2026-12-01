package com.sanjeevnode.droid_rewrite.presentation.rewrite

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sanjeevnode.droid_rewrite.RewriteApplication
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.domain.text.RewriteLimits
import com.sanjeevnode.droid_rewrite.presentation.main.MainActivity
import com.sanjeevnode.droid_rewrite.presentation.navigation.MainIntentExtras
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * The product's entry point: "Rewrite" in Android's text-selection menu (PROCESS_TEXT), the share sheet (SEND)
 * and the "Rewrite clipboard" shortcut and tile. A translucent window that shows only [RewriteSheet] over the
 * source app; the sheet animates in and out, the window itself does not.
 *
 * Replace returns the result with `RESULT_OK` and `EXTRA_PROCESS_TEXT`; every other way out returns `RESULT_CANCELED`.
 * A selection from a caller that did not ask for a result is read-only (see [RewriteRequest.forCaller]).
 * The clipboard is read once the window has focus, because Android 10+ only lets the focused app read it; a clip
 * marked private (a password) is not read at all, and a copied image or file has no text to rewrite. Text behind a
 * copied link is read off the main thread.
 */
class RewriteActivity : ComponentActivity() {

    private val container by lazy { (application as RewriteApplication).container }

    private val viewModel: RewriteViewModel by viewModels {
        viewModelFactory {
            initializer {
                RewriteViewModel(
                    rewriteText = container.rewriteText,
                    settings = container.settingsRepository,
                    personalityRepository = container.personalityRepository,
                    storageStatus = container.storageStatus,
                )
            }
        }
    }

    private lateinit var request: RewriteRequest

    /** Reading the text behind a copied link, once started. */
    private var clipboardRead: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        skipWindowAnimations()
        setResult(Activity.RESULT_CANCELED)
        // Only a caller that started the sheet for a result can take the rewrite back in place of its selection.
        request = intent.toRewriteRequest().forCaller(callingPackage)
        // Recreated while the sheet was animating away: the previous instance never got to close.
        viewModel.closing?.let { closing ->
            close(closing)
            return
        }
        if (!request.needsClipboard) viewModel.start(request)

        setContent {
            // The sheet waits for the settings so it opens in the user's theme instead of flashing the default one.
            // When they cannot be read (the key store does not answer) it opens in the system's theme to say so.
            val settings: AppSettings? by container.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = null)
            val storage by container.storageStatus.collectAsStateWithLifecycle()
            val current = settings
            if (current != null || storage == StorageStatus.UNAVAILABLE) {
                RewriteTheme(
                    themeMode = current?.themeMode ?: ThemeMode.SYSTEM,
                    matchWallpaperColors = current?.matchWallpaperColors ?: false,
                ) {
                    RewriteSheet(viewModel = viewModel, onClose = ::close)
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus || !request.needsClipboard || viewModel.isStarted || viewModel.closing != null || clipboardRead != null) return
        // A copied password must not reach the provider: a private clip is not even read.
        if (clipboardIsPrivate()) {
            viewModel.start(request.withPrivateClip())
            return
        }
        when (val clip = clipboardText()) {
            is ClipboardText.Inline -> viewModel.start(request.withText(clip.text))
            // A copied text document is read off the main thread, capped just past what one rewrite takes.
            is ClipboardText.Linked -> clipboardRead = lifecycleScope.launch {
                viewModel.start(request.withText(readLinkedText(clip.uri, RewriteLimits.MAX_INPUT_CHARS)))
            }
            null -> viewModel.start(request.withText(null))
        }
    }

    private fun close(closing: RewriteEffect.Close) = when (closing) {
        is RewriteEffect.Finish -> finishWith(closing.result)
        RewriteEffect.OpenSettings -> openSettings()
        RewriteEffect.OpenApp -> openApp()
    }

    /** Closes the sheet's window. A non-null [result] replaces the selection in the source app. */
    private fun finishWith(result: String?) {
        if (isFinishing) return
        if (result != null) {
            setResult(Activity.RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, result))
            // Onboarding's "Try it" tells a real rewrite from typing by this, not by guessing from the edit.
            if (callingPackage == packageName) container.recordInAppReplacement(result)
        } else {
            setResult(Activity.RESULT_CANCELED)
        }
        finish()
        skipCloseAnimationBeforeU()
    }

    /** Opens the app on its Settings tab, in the app's own task, and closes the sheet. */
    private fun openSettings() {
        startActivity(openSettingsIntent(this))
        finishWith(null)
    }

    /** Opens the app in its own task, where saved data that cannot be opened can be reset, and closes the sheet. */
    private fun openApp() {
        startActivity(openAppIntent(this))
        finishWith(null)
    }

    /** The sheet animates itself; the translucent window appears and leaves without a window animation. */
    private fun skipWindowAnimations() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            overridePendingTransitionCompat()
        }
    }

    private fun skipCloseAnimationBeforeU() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) overridePendingTransitionCompat()
    }

    // The only way to skip the transition before Android 14; replaced there by overrideActivityTransition.
    @Suppress("DEPRECATION")
    private fun overridePendingTransitionCompat() = overridePendingTransition(0, 0)

    companion object {
        /**
         * Opens the app on its Settings tab. NEW_TASK finds the app's own task (or starts one when the app is not
         * running); CLEAR_TOP with SINGLE_TOP hands the request to the MainActivity already there through
         * onNewIntent, so whatever the user had open (an unsaved personality edit, onboarding halfway through)
         * is kept. Clearing the task instead would throw all of that away.
         */
        internal fun openSettingsIntent(context: Context): Intent =
            openAppIntent(context).putExtra(MainIntentExtras.OPEN, MainIntentExtras.OPEN_SETTINGS)

        /** Opens the app where it is, in its own task, the same way as [openSettingsIntent] but on no particular tab. */
        internal fun openAppIntent(context: Context): Intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }
}
