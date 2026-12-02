package com.sanjeevnode.droid_rewrite.presentation.tile

import android.content.Context
import android.content.Intent
import android.service.quicksettings.Tile
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.rewrite.RewriteActivity
import com.sanjeevnode.droid_rewrite.presentation.rewrite.RewriteRequest
import com.sanjeevnode.droid_rewrite.presentation.rewrite.toRewriteRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class RewriteTileServiceTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun intentOpensAFreshSheetForTheClipboardInANewTask() {
        val intent = RewriteTileService.rewriteClipboardIntent(context)

        assertEquals(RewriteRequest.ACTION_REWRITE_CLIPBOARD, intent.action)
        assertEquals(RewriteActivity::class.java.name, intent.component?.className)
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        // A sheet left in the background must not come back with an old result.
        assertTrue(intent.flags and Intent.FLAG_ACTIVITY_CLEAR_TASK != 0)
        assertTrue(intent.toRewriteRequest().needsClipboard)
    }

    @Test
    fun pendingIntentIsImmutableAndStartsTheSheet() {
        val pending = RewriteTileService.rewriteClipboardPendingIntent(context)
        val shadow = shadowOf(pending)

        assertTrue(shadow.isActivity)
        assertTrue(shadow.isImmutable)
        assertEquals(RewriteRequest.ACTION_REWRITE_CLIPBOARD, shadow.savedIntent.action)
    }

    @Test
    fun tileIsAnInactiveRewriteClipboardAction() {
        val service = Robolectric.setupService(RewriteTileService::class.java)

        service.onStartListening()

        val tile = service.qsTile
        assertEquals(context.getString(R.string.tile_label), tile.label)
        assertEquals("Rewrite clipboard", tile.label)
        assertEquals(Tile.STATE_INACTIVE, tile.state)
    }
}
