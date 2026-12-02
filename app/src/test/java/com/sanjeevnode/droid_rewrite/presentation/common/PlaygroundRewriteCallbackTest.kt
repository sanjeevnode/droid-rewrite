package com.sanjeevnode.droid_rewrite.presentation.common

import android.content.ComponentName
import android.content.Intent
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.PopupMenu
import androidx.activity.ComponentActivity
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.rewrite.RewriteActivity
import com.sanjeevnode.droid_rewrite.presentation.rewrite.RewriteSource
import com.sanjeevnode.droid_rewrite.presentation.rewrite.toRewriteRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner

/**
 * The playground's selection menu on a real Menu, filled the way Android's Editor fills it: Cut and Copy before
 * our callback's onCreateActionMode, the PROCESS_TEXT items of installed apps after it, then onPrepareActionMode.
 */
@RunWith(RobolectricTestRunner::class)
class PlaygroundRewriteCallbackTest {
    private val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
    private val callback = PlaygroundRewriteCallback(activity)
    private val menu: Menu = PopupMenu(activity, View(activity)).menu
    private val rewriteActivity = ComponentName(activity, RewriteActivity::class.java)

    /** Editor's own items, added before the custom callback is asked. */
    private fun addEditorItems() {
        menu.add(Menu.NONE, android.R.id.cut, ORDER_CUT, "Cut").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
        menu.add(Menu.NONE, android.R.id.copy, ORDER_COPY, "Copy").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
    }

    /** A PROCESS_TEXT item as Editor adds it for an installed app: id 0, order 100 and up, under ⋮ (Android 9+). */
    private fun addProcessTextItem(
        label: String,
        component: ComponentName,
        order: Int = ORDER_PROCESS_TEXT,
        showAsAction: Int = MenuItem.SHOW_AS_ACTION_NEVER,
    ): MenuItem = menu.add(Menu.NONE, Menu.NONE, order, label)
        .setIntent(
            Intent()
                .setAction(Intent.ACTION_PROCESS_TEXT)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)
                .setClassName(component.packageName, component.className),
        )
        .also { it.setShowAsAction(showAsAction) }

    private fun ourItem(): MenuItem = checkNotNull(menu.findItem(R.id.playground_rewrite)) { "Rewrite is not in the menu" }

    private fun ourIntent(): Intent = checkNotNull(ourItem().intent) { "Rewrite has no intent" }

    private fun visibleTitles(): List<String> =
        (0 until menu.size()).map { menu.getItem(it) }.filter { it.isVisible }.map { it.title.toString() }

    /** MenuItem#requiresActionButton (hidden): true for SHOW_AS_ACTION_ALWAYS, which the floating toolbar puts first. */
    private fun MenuItem.requiresActionButton(): Boolean = javaClass.getMethod("requiresActionButton").invoke(this) as Boolean

    @Test
    fun rewriteIsAnActionButtonBeforeCut() {
        addEditorItems()

        assertTrue(callback.onCreateActionMode(null, menu))

        val item = ourItem()
        assertEquals(1, item.order)
        assertEquals("Rewrite", item.title.toString())
        assertEquals(activity.getString(R.string.process_text_label), item.title.toString())
        assertTrue(item.requiresActionButton())
        assertNull(item.icon)
        assertTrue(item.isVisible)
        assertEquals(listOf("Rewrite", "Cut", "Copy"), visibleTitles())
        assertEquals(R.id.playground_rewrite, menu.getItem(0).itemId)
    }

    @Test
    fun rewriteOpensTheSheetForAnEditableSelection() {
        callback.onCreateActionMode(null, menu)

        val intent = ourIntent()
        assertEquals(Intent.ACTION_PROCESS_TEXT, intent.action)
        assertEquals("text/plain", intent.type)
        assertEquals(rewriteActivity, intent.component)
        assertTrue(intent.hasExtra(Intent.EXTRA_PROCESS_TEXT_READONLY))
        assertFalse(intent.getBooleanExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true))
    }

    @Test
    fun theSheetReadsTheSelectionEditorPutsInAndOffersReplace() {
        callback.onCreateActionMode(null, menu)
        // What Editor does when the item is tapped, before it starts the sheet for a result from this app.
        val intent = ourIntent().putExtra(Intent.EXTRA_PROCESS_TEXT, "the office is closed")

        val request = intent.toRewriteRequest().forCaller(activity.packageName)

        assertEquals(RewriteSource.Selection, request.source)
        assertEquals("the office is closed", request.text)
        assertTrue(request.canReplace)
    }

    @Test
    fun prepareHidesAndroidsOwnRewriteItemAndKeepsOtherApps() {
        addEditorItems()
        callback.onCreateActionMode(null, menu)
        val systemRewrite = addProcessTextItem("Rewrite", rewriteActivity)
        val translate = addProcessTextItem("Translate", TRANSLATE, order = ORDER_PROCESS_TEXT + 1)

        assertTrue(callback.onPrepareActionMode(null, menu))

        assertFalse(systemRewrite.isVisible)
        assertTrue(translate.isVisible)
        assertTrue(ourItem().isVisible)
        assertEquals(listOf("Rewrite", "Cut", "Copy", "Translate"), visibleTitles())
    }

    @Test
    fun prepareIsIdempotentAndRemovesNothing() {
        addEditorItems()
        callback.onCreateActionMode(null, menu)
        addProcessTextItem("Rewrite", rewriteActivity)
        addProcessTextItem("Translate", TRANSLATE, order = ORDER_PROCESS_TEXT + 1)
        callback.onPrepareActionMode(null, menu)
        val once = visibleTitles()
        val size = menu.size()

        callback.onPrepareActionMode(null, menu)

        assertEquals(once, visibleTitles())
        assertEquals(size, menu.size())
        assertEquals(5, size)
    }

    @Test
    fun createTwiceAddsRewriteOnce() {
        callback.onCreateActionMode(null, menu)
        callback.onCreateActionMode(null, menu)

        assertEquals(1, (0 until menu.size()).count { menu.getItem(it).itemId == R.id.playground_rewrite })
    }

    @Test
    fun onAndroid8TheIfRoomRewriteItemIsHiddenToo() {
        // Android 8.0 and 8.1 add PROCESS_TEXT items as IF_ROOM, at every other order from 100.
        addEditorItems()
        callback.onCreateActionMode(null, menu)
        val systemRewrite = addProcessTextItem("Rewrite", rewriteActivity, order = 102, showAsAction = MenuItem.SHOW_AS_ACTION_IF_ROOM)

        callback.onPrepareActionMode(null, menu)

        assertFalse(systemRewrite.isVisible)
        assertEquals(listOf("Rewrite", "Cut", "Copy"), visibleTitles())
    }

    @Test
    fun anotherAppsItemCalledRewriteStays() {
        callback.onCreateActionMode(null, menu)
        val other = addProcessTextItem("Rewrite", ComponentName("com.example.writer", "com.example.writer.RewriteActivity"))

        callback.onPrepareActionMode(null, menu)

        assertTrue(other.isVisible)
    }

    @Test
    fun tapsAreLeftToEditor() {
        addEditorItems()
        callback.onCreateActionMode(null, menu)

        // Editor fires our item's PROCESS_TEXT intent itself and handles Cut and Copy.
        assertFalse(callback.onActionItemClicked(null, ourItem()))
        assertFalse(callback.onActionItemClicked(null, menu.findItem(android.R.id.cut)))
    }

    private companion object {
        /** Editor's orders: Cut 4, Copy 5, PROCESS_TEXT items from 100. */
        const val ORDER_CUT = 4
        const val ORDER_COPY = 5
        const val ORDER_PROCESS_TEXT = 100
        val TRANSLATE = ComponentName("com.google.android.apps.translate", "com.google.android.apps.translate.TranslateActivity")
    }
}
