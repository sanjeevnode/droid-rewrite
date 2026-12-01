package com.sanjeevnode.droid_rewrite.presentation.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationRulesTest {
    @Test
    fun startsWithOnboardingUntilItIsCompleted() {
        assertEquals(Routes.ONBOARDING, NavigationRules.startDestination(onboardingCompleted = false))
        assertEquals(Routes.HOME, NavigationRules.startDestination(onboardingCompleted = true))
    }

    @Test
    fun barShowsOnTabsOnly() {
        Routes.tabs.forEach { assertTrue(it, NavigationRules.showsNavigationBar(it)) }
        listOf(Routes.ONBOARDING, Routes.EDITOR, Routes.ABOUT, Routes.LICENSES, null).forEach {
            assertFalse("$it", NavigationRules.showsNavigationBar(it))
        }
    }

    @Test
    fun tabIndexFollowsTheTabOrder() {
        assertEquals(0, NavigationRules.tabIndex(Routes.HOME))
        assertEquals(1, NavigationRules.tabIndex(Routes.PERSONALITIES))
        assertEquals(2, NavigationRules.tabIndex(Routes.SETTINGS))
        assertEquals(-1, NavigationRules.tabIndex(Routes.EDITOR))
    }

    @Test
    fun onlyTheSettingsExtraOpensSettings() {
        assertTrue(NavigationRules.opensSettings(MainIntentExtras.OPEN_SETTINGS))
        assertFalse(NavigationRules.opensSettings(null))
        assertFalse(NavigationRules.opensSettings("home"))
    }

    @Test
    fun openSettingsWaitsForOnboardingAndANavigationGraph() {
        assertFalse(NavigationRules.shouldOpenSettings(pending = true, currentRoute = null))
        assertFalse(NavigationRules.shouldOpenSettings(pending = true, currentRoute = Routes.ONBOARDING))
        assertFalse(NavigationRules.shouldOpenSettings(pending = false, currentRoute = Routes.HOME))
        assertTrue(NavigationRules.shouldOpenSettings(pending = true, currentRoute = Routes.HOME))
        assertTrue(NavigationRules.shouldOpenSettings(pending = true, currentRoute = Routes.EDITOR))
    }

    @Test
    fun duringOnboardingItsProviderStepAnswersASettingsRequest() {
        assertTrue(NavigationRules.answersSettingsInOnboarding(pending = true, currentRoute = Routes.ONBOARDING))
        assertFalse(NavigationRules.answersSettingsInOnboarding(pending = false, currentRoute = Routes.ONBOARDING))
        assertFalse(NavigationRules.answersSettingsInOnboarding(pending = true, currentRoute = Routes.HOME))
        assertFalse(NavigationRules.answersSettingsInOnboarding(pending = true, currentRoute = null))
    }

    @Test
    fun editorArgumentNewMeansANewPersonality() {
        assertNull(NavigationRules.editorPersonalityId(Routes.NEW_PERSONALITY))
        assertNull(NavigationRules.editorPersonalityId(null))
        assertNull(NavigationRules.editorPersonalityId(""))
        assertEquals("starter-shorter", NavigationRules.editorPersonalityId("starter-shorter"))
        assertEquals("personality/new", Routes.editor(null))
        assertEquals("personality/abc", Routes.editor("abc"))
    }

    @Test
    fun classifiesTransitions() {
        assertTrue(NavigationRules.isTabSwitch(Routes.HOME, Routes.SETTINGS))
        assertFalse(NavigationRules.isTabSwitch(Routes.SETTINGS, Routes.ABOUT))
        assertTrue(NavigationRules.involvesEditor(Routes.PERSONALITIES, Routes.EDITOR))
        assertTrue(NavigationRules.involvesEditor(Routes.EDITOR, Routes.PERSONALITIES))
        assertFalse(NavigationRules.involvesEditor(Routes.HOME, Routes.PERSONALITIES))
    }
}
