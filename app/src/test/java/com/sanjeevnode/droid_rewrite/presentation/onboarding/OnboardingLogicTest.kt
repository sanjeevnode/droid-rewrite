package com.sanjeevnode.droid_rewrite.presentation.onboarding

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingLogicTest {

    @Test
    fun typingDeletingAndAutocorrectAreNotRewrites() {
        assertFalse(TryItDetector.isRewrite("Hello", "Hello"))
        assertFalse(TryItDetector.isRewrite("Hello", "Hello!"))
        assertFalse(TryItDetector.isRewrite("Hello there", "Hello"))
        assertFalse(TryItDetector.isRewrite("I recieve it", "I receive it"))
        assertFalse(TryItDetector.isRewrite("Hello", "   "))
    }

    @Test
    fun keyboardCorrectionsOfOneWordAreNotRewrites() {
        // Autocorrect on space replaces the word and adds the space in one edit.
        assertFalse(TryItDetector.isRewrite("It is closed becuase", "It is closed because "))
        // Gesture typing swaps the whole word for another suggestion.
        assertFalse(TryItDetector.isRewrite("We need something", "We need sometimes"))
        assertFalse(TryItDetector.isRewrite("Please acknowledgement", "Please acknowledgment "))
    }

    @Test
    fun deletingASelectedSentenceIsNotARewrite() {
        assertFalse(TryItDetector.isRewrite("The office will actually be closed.", "The office ."))
    }

    @Test
    fun replacingASelectionIsARewrite() {
        val before = "Hi all,\nI just wanted to let everyone know that the office is closed.\nBye."
        val after = "Hi all,\nThe office is closed.\nBye."

        assertTrue(TryItDetector.isRewrite(before, after))
    }

    @Test
    fun shortReplacementThatSharesWordsIsStillARewrite() {
        assertTrue(TryItDetector.isRewrite("closed due to the holiday.", "closed for the holiday."))
        assertTrue(TryItDetector.isRewrite("We utilize it.", "We make use of it."))
    }

    @Test
    fun heroStartsPlainSelectsPressesAndMorphs() {
        assertEquals(HeroFrame(0f, 0f, 0f, 0f), HeroTimeline.frameAt(0f))

        val toolbarShown = HeroTimeline.frameAt(1_800f)
        assertEquals(1f, toolbarShown.selection)
        assertEquals(1f, toolbarShown.toolbar)
        assertEquals(0f, toolbarShown.pressed)

        assertEquals(1f, HeroTimeline.frameAt(2_400f).pressed)

        val rewritten = HeroTimeline.frameAt(4_000f)
        assertEquals(HeroFrame(selection = 0f, toolbar = 0f, pressed = 0f, result = 1f), rewritten)
    }

    @Test
    fun heroLoops() {
        assertEquals(HeroTimeline.frameAt(1_800f), HeroTimeline.frameAt(HeroTimeline.LOOP_MILLIS + 1_800f))
        assertEquals(HeroFrame(0f, 0f, 0f, 0f), HeroTimeline.frameAt(HeroTimeline.LOOP_MILLIS - 1f))
    }

    @Test
    fun reducedMotionFrameIsTheRewrittenSentence() {
        assertEquals(1f, HeroFrame.Final.result)
        assertEquals(0f, HeroFrame.Final.toolbar)
    }

    @Test
    fun confettiIsTheSameEveryTimeAndUsesThreeInks() {
        val first = confettiPieces(count = 36, seed = 7)

        assertEquals(first, confettiPieces(count = 36, seed = 7))
        assertEquals(36, first.size)
        assertTrue(first.all { it.colorIndex in 0..2 })
        assertTrue(first.all { it.x in 0f..1f && it.widthDp > 0f && it.heightDp > 0f })
    }
}
