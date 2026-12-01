package com.sanjeevnode.droid_rewrite.presentation.components

import android.view.HapticFeedbackConstants
import org.junit.Assert.assertEquals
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
        assertEquals(segmentShape(0, 1).topStart, segmentShape(0, 1).topEnd)
        assertEquals(segmentShape(0, 3).bottomEnd, segmentShape(1, 3).topStart)
        assertEquals(segmentShape(0, 3).topStart, segmentShape(2, 3).topEnd)
    }
}
