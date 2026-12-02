package com.sanjeevnode.droid_rewrite.presentation.common

import android.app.Activity
import android.content.Intent
import android.os.Parcelable
import android.provider.Settings
import android.util.SparseArray
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.atomic.AtomicInteger

/**
 * The playground is a platform EditText inside Compose. These check what Android's selection menu needs from it:
 * an id (without one, Android lists no PROCESS_TEXT item), the callback that puts Rewrite first, no saved view
 * state, and a Rewrite result replacing the selection.
 */
@RunWith(RobolectricTestRunner::class)
class PlaygroundTextFieldTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var text by mutableStateOf(SAMPLE)
    private val changes = mutableListOf<String>()

    @Before
    fun setUp() {
        // Android offers text actions such as PROCESS_TEXT only once the device is set up.
        Settings.Global.putInt(compose.activity.contentResolver, Settings.Global.DEVICE_PROVISIONED, 1)
    }

    private fun showField(): EditText {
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
        return editTextsIn(compose.activity.window.decorView).single()
    }

    @Test
    fun androidListsSelectionItemsForTheField() {
        val field = showField()

        assertNotEquals(View.NO_ID, field.id)
        assertTrue(field.customSelectionActionModeCallback is PlaygroundRewriteCallback)
        compose.runOnUiThread { field.setSelection(0, SELECTED.length) }

        assertTrue(canProcessText(field))
    }

    @Test
    fun withoutAnIdAndroidWouldListNoSelectionItems() {
        val field = showField()
        compose.runOnUiThread {
            field.setSelection(0, SELECTED.length)
            field.id = View.NO_ID
        }

        // The bug this field had: no id, so no Rewrite in the app's own "Try it" fields.
        assertFalse(canProcessText(field))
    }

    @Test
    fun theFieldSavesNoStateOfItsOwn() {
        val field = showField()

        assertFalse(field.isSaveEnabled)
        val saved = SparseArray<Parcelable>()
        field.saveHierarchyState(saved)
        assertEquals(0, saved.size())
    }

    @Test
    fun aFieldRestoredAfterProcessDeathShowsTheCallersTextNotAnOldOne() {
        // A plain var, not state: the caller's text changes only for the composition built after the restore.
        var restored = false
        val nextGeneratedId = View::class.java.getDeclaredField("sNextGeneratedId").apply { isAccessible = true }.get(null) as AtomicInteger
        val firstId = nextGeneratedId.get()
        val tester = StateRestorationTester(compose)
        tester.setContent {
            RewriteTheme {
                PlaygroundTextField(
                    text = if (restored) SAMPLE else OLD_TEXT,
                    onTextChange = { changes += it },
                    hint = HINT,
                )
            }
        }
        compose.waitForIdle()

        restored = true
        // A new process hands out the same generated ids again, so the new field gets the old field's id.
        nextGeneratedId.set(firstId)
        tester.emulateSavedInstanceStateRestore()

        assertEquals(SAMPLE, editTextsIn(compose.activity.window.decorView).single().text.toString())
        // A restored text would have reached the caller as if the user had typed it.
        assertEquals(emptyList<String>(), changes)
    }

    @Test
    fun twoFieldsInOneWindowHaveDifferentIds() {
        compose.setContent {
            RewriteTheme {
                Column {
                    PlaygroundTextField(text = "One", onTextChange = {}, hint = HINT)
                    PlaygroundTextField(text = "Two", onTextChange = {}, hint = HINT)
                }
            }
        }
        compose.waitForIdle()

        val ids = editTextsIn(compose.activity.window.decorView).map { it.id }
        assertEquals(2, ids.size)
        assertFalse(View.NO_ID in ids)
        assertEquals(2, ids.toSet().size)
    }

    @Test
    fun aRewriteResultReplacesTheSelectionAndReachesTheCaller() {
        val field = showField()
        compose.runOnUiThread {
            field.setSelection(0, SELECTED.length)
            // What Android does when the sheet returns: TextView#onActivityResult for its PROCESS_TEXT request.
            deliverProcessTextResult(field, REWRITTEN)
        }
        compose.waitForIdle()

        val expected = REWRITTEN + SAMPLE.removePrefix(SELECTED)
        assertEquals(expected, field.text.toString())
        assertEquals(listOf(expected), changes)
        assertEquals(expected, text)
    }

    @Test
    fun aCancelledRewriteLeavesTheText() {
        val field = showField()
        compose.runOnUiThread {
            field.setSelection(0, SELECTED.length)
            onActivityResult(field, Activity.RESULT_CANCELED, null)
        }
        compose.waitForIdle()

        assertEquals(SAMPLE, field.text.toString())
        assertEquals(emptyList<String>(), changes)
    }

    /** `TextView#canProcessText`, package-private: true when Android adds PROCESS_TEXT items to the selection menu. */
    private fun canProcessText(field: TextView): Boolean {
        var result = false
        compose.runOnUiThread {
            result = TextView::class.java.getDeclaredMethod("canProcessText").apply { isAccessible = true }.invoke(field) as Boolean
        }
        return result
    }

    private fun deliverProcessTextResult(field: TextView, result: String) =
        onActivityResult(field, Activity.RESULT_OK, Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, result))

    /** `TextView#onActivityResult` (hidden): how Android hands a PROCESS_TEXT result back to the field. */
    private fun onActivityResult(field: TextView, resultCode: Int, data: Intent?) {
        TextView::class.java
            .getMethod("onActivityResult", Int::class.javaPrimitiveType, Int::class.javaPrimitiveType, Intent::class.java)
            .invoke(field, PROCESS_TEXT_REQUEST_CODE, resultCode, data)
    }

    private fun editTextsIn(view: View): List<EditText> = when (view) {
        is EditText -> listOf(view)
        is ViewGroup -> (0 until view.childCount).flatMap { editTextsIn(view.getChildAt(it)) }
        else -> emptyList()
    }

    private companion object {
        const val HINT = "Type or paste some text"
        const val SELECTED = "Hi all, I just wanted to let you know that"
        const val SAMPLE = "$SELECTED the office is closed on Monday."
        const val REWRITTEN = "Note:"
        const val OLD_TEXT = "Text from before"

        /** `TextView.PROCESS_TEXT_REQUEST_CODE`: the request code TextView starts PROCESS_TEXT activities with. */
        const val PROCESS_TEXT_REQUEST_CODE = 100
    }
}
