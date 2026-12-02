package com.sanjeevnode.droid_rewrite.presentation.components

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Plain JVM tests for the small pieces of logic inside the components. */
class ComponentLogicTest {

    @Test
    fun hapticsUseTheNamedConstantsWhereTheyExist() {
        assertEquals(HapticFeedbackConstants.CONFIRM, HapticKind.Confirm.constantFor(30))
        assertEquals(HapticFeedbackConstants.REJECT, HapticKind.Reject.constantFor(35))
        assertEquals(HapticFeedbackConstants.SEGMENT_TICK, HapticKind.Tick.constantFor(34))
    }

    @Test
    fun hapticsFallBackOnOlderApiLevels() {
        assertEquals(HapticFeedbackConstants.CONTEXT_CLICK, HapticKind.Confirm.constantFor(29))
        assertEquals(HapticFeedbackConstants.LONG_PRESS, HapticKind.Reject.constantFor(26))
        assertEquals(HapticFeedbackConstants.CLOCK_TICK, HapticKind.Tick.constantFor(33))
    }

    @Test
    fun aSelectedSegmentShowsTheCheckInPlaceOfItsIcon() {
        assertEquals(R.drawable.ic_check, segmentIcon(selected = true, icon = R.drawable.ic_dark_mode))
        assertEquals(R.drawable.ic_check, segmentIcon(selected = true, icon = null))
        assertEquals(R.drawable.ic_dark_mode, segmentIcon(selected = false, icon = R.drawable.ic_dark_mode))
        assertNull(segmentIcon(selected = false, icon = null))
    }

    @Test
    fun modelFilterMatchesEveryWordIgnoringCase() {
        val models = listOf("gemini-3.5-flash", "gemini-3.5-flash-lite", "gemini-3.5-pro", "gemma-4-27b-it")
        assertEquals(models, filterModels(models, "  "))
        assertEquals(listOf("gemini-3.5-flash", "gemini-3.5-flash-lite"), filterModels(models, "FLASH"))
        assertEquals(listOf("gemini-3.5-flash-lite"), filterModels(models, "flash lite"))
        assertEquals(emptyList<String>(), filterModels(models, "claude"))
    }

    @Test
    fun linkRowsShowTheAddressWithoutScheme() {
        assertEquals("github.com/sanjeevnode", displayUrl("https://github.com/sanjeevnode/"))
        assertEquals("linkedin.com/in/sanjeevnode", displayUrl("https://www.linkedin.com/in/sanjeevnode/"))
        assertEquals("sanjeevnode.in", displayUrl("https://sanjeevnode.in"))
    }

    @Test
    fun segmentsHaveSquareOuterAndTighterInnerCorners() {
        val outer = CornerSize(4.dp)
        val inner = CornerSize(2.dp)
        val lone = segmentShape(0, 1)
        assertEquals(listOf(outer, outer, outer, outer), listOf(lone.topStart, lone.topEnd, lone.bottomEnd, lone.bottomStart))
        val first = segmentShape(0, 3)
        assertEquals(listOf(outer, inner, inner, outer), listOf(first.topStart, first.topEnd, first.bottomEnd, first.bottomStart))
        val middle = segmentShape(1, 3)
        assertEquals(listOf(inner, inner, inner, inner), listOf(middle.topStart, middle.topEnd, middle.bottomEnd, middle.bottomStart))
        val last = segmentShape(2, 3)
        assertEquals(listOf(inner, outer, outer, inner), listOf(last.topStart, last.topEnd, last.bottomEnd, last.bottomStart))
    }
}
