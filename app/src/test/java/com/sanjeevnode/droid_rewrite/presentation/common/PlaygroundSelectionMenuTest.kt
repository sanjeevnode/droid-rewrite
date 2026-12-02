package com.sanjeevnode.droid_rewrite.presentation.common

import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.provider.Settings
import android.view.ActionMode
import android.view.Menu
import android.view.MenuInflater
import android.view.MenuItem
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.PopupMenu
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.rewrite.RewriteActivity
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/**
 * The playground's selection menu as Android's Editor really builds it: Editor's own action mode callback (hidden
 * API, reached by reflection) fills a real menu around [PlaygroundRewriteCallback], lists this app's PROCESS_TEXT
 * activity from the manifest, and handles the tap. Only the floating toolbar itself is left out.
 */
@RunWith(RobolectricTestRunner::class)
class PlaygroundSelectionMenuTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var text by mutableStateOf(SAMPLE)
    private val changes = mutableListOf<String>()

    @Before
    fun setUp() {
        // Android offers text actions such as PROCESS_TEXT only once the device is set up.
        Settings.Global.putInt(compose.activity.contentResolver, Settings.Global.DEVICE_PROVISIONED, 1)
    }

    private fun showSelectedField(): EditText {
        compose.setContent {
            RewriteTheme {
                PlaygroundTextField(
                    text = text,
                    onTextChange = { value ->
                        changes += value
                        text = value
                    },
                    hint = HINT,
                )
            }
        }
        compose.waitForIdle()
        val field = editTextsIn(compose.activity.window.decorView).single()
        compose.runOnUiThread {
            field.requestFocus()
            field.setSelection(0, SELECTED.length)
        }
        return field
    }

    /** Editor's selection menu for [field]: created, then prepared, as Android does before it shows the toolbar. */
    private fun selectionMenu(field: TextView): SelectionMenu {
        lateinit var menu: SelectionMenu
        compose.runOnUiThread {
            val editor = TextView::class.java.getDeclaredField("mEditor").apply { isAccessible = true }.get(field)
            val callback = Class.forName("android.widget.Editor\$TextActionModeCallback")
                .getDeclaredConstructor(editor.javaClass, Int::class.javaPrimitiveType)
                .apply { isAccessible = true }
                .newInstance(editor, TEXT_ACTION_MODE_SELECTION) as ActionMode.Callback
            val items = PopupMenu(compose.activity, field).menu
            val mode = MenuActionMode(items, MenuInflater(compose.activity))
            assertTrue(callback.onCreateActionMode(mode, items))
            callback.onPrepareActionMode(mode, items)
            menu = SelectionMenu(callback, mode, items)
        }
        return menu
    }

    private class SelectionMenu(val callback: ActionMode.Callback, val mode: ActionMode, val menu: Menu) {
        val items: List<MenuItem> get() = (0 until menu.size()).map { menu.getItem(it) }

        /** The visible items in the floating toolbar's order: action buttons first, then in menu order. */
        val toolbar: List<MenuItem> get() = items.filter { it.isVisible }.sortedBy { if (it.requiresActionButton()) 0 else 1 }

        private fun MenuItem.requiresActionButton(): Boolean = javaClass.getMethod("requiresActionButton").invoke(this) as Boolean
    }

    @Test
    fun rewriteComesFirstAndOnlyOnce() {
        val field = showSelectedField()

        val menu = selectionMenu(field)

        val toolbar = menu.toolbar
        assertEquals(R.id.playground_rewrite, toolbar.first().itemId)
        assertEquals("Rewrite", toolbar.first().title.toString())
        assertEquals(1, toolbar.count { it.title.toString() == "Rewrite" })
        assertTrue(toolbar.any { it.itemId == android.R.id.cut })
        // Android did list this app's activity (the field has an id); that item is hidden, not removed.
        val listedByAndroid = menu.items.single { it.itemId == Menu.NONE && it.intent?.component == rewriteActivity() }
        assertFalse(listedByAndroid.isVisible)
    }

    @Test
    fun tappingRewriteStartsTheSheetForTheSelectionAndTheResultReplacesIt() {
        val field = showSelectedField()
        val menu = selectionMenu(field)

        compose.runOnUiThread {
            val rewrite = menu.menu.findItem(R.id.playground_rewrite)
            assertTrue(menu.callback.onActionItemClicked(menu.mode, rewrite))
        }

        val started = shadowOf(compose.activity).nextStartedActivityForResult
        assertEquals(PROCESS_TEXT_REQUEST_CODE, started.requestCode)
        assertEquals(Intent.ACTION_PROCESS_TEXT, started.intent.action)
        assertEquals(rewriteActivity(), started.intent.component)
        assertEquals(SELECTED, started.intent.getStringExtra(Intent.EXTRA_PROCESS_TEXT))
        assertFalse(started.intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true))

        // The sheet's Replace: Android hands the result back to the field that asked for it.
        compose.runOnUiThread {
            shadowOf(compose.activity).receiveResult(
                started.intent,
                Activity.RESULT_OK,
                Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, REWRITTEN),
            )
        }
        compose.waitForIdle()

        val expected = REWRITTEN + SAMPLE.removePrefix(SELECTED)
        assertEquals(expected, field.text.toString())
        assertEquals(listOf(expected), changes)
    }

    private fun rewriteActivity() = ComponentName(compose.activity, RewriteActivity::class.java)

    private fun editTextsIn(view: View): List<EditText> = when (view) {
        is EditText -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { editTextsIn(view.getChildAt(it)) }
        else -> emptyList()
    }

    /** The parts of an action mode Editor's callback uses: its menu and title. */
    private class MenuActionMode(private val menu: Menu, private val inflater: MenuInflater) : ActionMode() {
        override fun setTitle(title: CharSequence?) = Unit
        override fun setTitle(resId: Int) = Unit
        override fun setSubtitle(subtitle: CharSequence?) = Unit
        override fun setSubtitle(resId: Int) = Unit
        override fun setCustomView(view: View?) = Unit
        override fun invalidate() = Unit
        override fun finish() = Unit
        override fun getMenu(): Menu = menu
        override fun getTitle(): CharSequence? = null
        override fun getSubtitle(): CharSequence? = null
        override fun getCustomView(): View? = null
        override fun getMenuInflater(): MenuInflater = inflater
    }

    private companion object {
        const val HINT = "Type or paste some text"
        const val SELECTED = "Hi all, I just wanted to let you know that"
        const val SAMPLE = "$SELECTED the office is closed on Monday."
        const val REWRITTEN = "Note:"

        /** `Editor.TextActionMode.SELECTION`. */
        const val TEXT_ACTION_MODE_SELECTION = 0

        /** `TextView.PROCESS_TEXT_REQUEST_CODE`. */
        const val PROCESS_TEXT_REQUEST_CODE = 100
    }
}
