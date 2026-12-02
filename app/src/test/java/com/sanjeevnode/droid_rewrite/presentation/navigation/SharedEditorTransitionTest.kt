package com.sanjeevnode.droid_rewrite.presentation.navigation

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.presentation.personalities.EditorDraft
import com.sanjeevnode.droid_rewrite.presentation.personalities.PersonalitiesActions
import com.sanjeevnode.droid_rewrite.presentation.personalities.PersonalitiesContent
import com.sanjeevnode.droid_rewrite.presentation.personalities.PersonalitiesUiState
import com.sanjeevnode.droid_rewrite.presentation.personalities.PersonalityEditorActions
import com.sanjeevnode.droid_rewrite.presentation.personalities.PersonalityEditorContent
import com.sanjeevnode.droid_rewrite.presentation.personalities.PersonalityEditorUiState
import com.sanjeevnode.droid_rewrite.presentation.theme.LocalReducedMotion
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Runs the card-to-editor container transform the way AppNavHost wires it (SharedTransitionLayout, the
 * destination's animation scope, the same keys on both sides) through a full open-and-back cycle.
 */
@RunWith(RobolectricTestRunner::class)
class SharedEditorTransitionTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var navController: NavHostController

    private val listActions = object : PersonalitiesActions {
        override fun activate(id: String) = Unit
        override fun reorder(orderedIds: List<String>) = Unit
        override fun moveUp(id: String) = Unit
        override fun moveDown(id: String) = Unit
        override fun duplicate(id: String) = Unit
        override fun requestDelete(id: String) = Unit
        override fun requestReset(id: String) = Unit
        override fun confirm() = Unit
        override fun dismissConfirmation() = Unit
    }

    private val editorActions = object : PersonalityEditorActions {
        override fun setName(name: String) = Unit
        override fun setIcon(icon: String) = Unit
        override fun setPrompt(prompt: String) = Unit
        override fun setProvider(provider: Provider?) = Unit
        override fun setModel(model: String) = Unit
        override fun refreshModels() = Unit
        override fun testOnSample(sample: String) = Unit
        override fun save() = Unit
        override fun resetToDefault() = Unit
    }

    private fun setHost() {
        compose.setContent {
            RewriteTheme {
                navController = rememberNavController()
                SharedTransitionLayout {
                    CompositionLocalProvider(LocalSharedTransitionScope provides this) {
                        NavHost(navController, startDestination = Routes.PERSONALITIES) {
                            composable(Routes.PERSONALITIES) { entry ->
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    PersonalitiesContent(
                                        state = PersonalitiesUiState(loading = false, personalities = DefaultPersonalities.initial),
                                        actions = listActions,
                                        onOpenEditor = { id -> navController.openEditor(from = entry, personalityId = id) },
                                    )
                                }
                            }
                            composable(Routes.EDITOR, arguments = listOf(navArgument(Routes.EDITOR_ARG_ID) { type = NavType.StringType })) { entry ->
                                val id = NavigationRules.editorPersonalityId(entry.arguments?.getString(Routes.EDITOR_ARG_ID))
                                val personality = DefaultPersonalities.initial.firstOrNull { it.id == id }
                                CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                                    val draft = personality?.let(EditorDraft::from) ?: EditorDraft()
                                    PersonalityEditorContent(
                                        state = PersonalityEditorUiState(loading = false, isNew = personality == null, draft = draft, baseline = draft),
                                        actions = editorActions,
                                        onClose = { navController.popBackStack() },
                                        modifier = Modifier.editorSharedBounds(rememberEditorSharedTransition(EditorSharedKey(id))),
                                        iconModifier = Modifier.editorSharedIcon(rememberEditorIconTransition(id)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun aCardOpensTheEditorAndComesBack() {
        setHost()
        val starter = DefaultPersonalities.starters.first()
        compose.onNodeWithContentDescription(context.getString(R.string.components_more_options, starter.name)).performClick()
        compose.onNodeWithText(context.getString(R.string.components_edit)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(context.getString(R.string.personalities_editor_title_edit)).assertIsDisplayed()
        assertEquals(Routes.EDITOR, navController.currentDestination?.route)

        compose.onNodeWithContentDescription(context.getString(R.string.personalities_editor_back)).performClick()
        compose.waitForIdle()
        assertEquals(Routes.PERSONALITIES, navController.currentDestination?.route)
        compose.onNodeWithText(context.getString(R.string.personalities_title)).assertIsDisplayed()
    }

    @Test
    fun aDoubleTapOpensOneEditor() {
        setHost()
        compose.runOnIdle {
            val list = requireNotNull(navController.currentBackStackEntry)
            navController.openEditor(from = list, personalityId = null)
            navController.openEditor(from = list, personalityId = DefaultPersonalities.starters.first().id)
        }
        compose.waitForIdle()
        val routes = navController.currentBackStack.value.mapNotNull { it.destination.route }
        assertEquals(listOf(Routes.PERSONALITIES, Routes.EDITOR), routes)
        compose.onNodeWithText(context.getString(R.string.personalities_editor_title_new)).assertIsDisplayed()
    }

    @Test
    fun theIconTileIsSharedOnlyForAnExistingPersonalityWithMotionOn() {
        val transitions = mutableMapOf<String, EditorSharedTransition?>()
        compose.setContent {
            RewriteTheme {
                SharedTransitionLayout {
                    AnimatedVisibility(visible = true) {
                        CompositionLocalProvider(
                            LocalSharedTransitionScope provides this@SharedTransitionLayout,
                            LocalNavAnimatedVisibilityScope provides this,
                        ) {
                            transitions["existing"] = rememberEditorIconTransition("starter-shorter")
                            transitions["new"] = rememberEditorIconTransition(null)
                            CompositionLocalProvider(LocalReducedMotion provides true) {
                                transitions["reduced"] = rememberEditorIconTransition("starter-shorter")
                            }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()

        assertNotNull(transitions["existing"])
        assertNull(transitions["new"])
        assertNull(transitions["reduced"])
        assertTrue(transitions.keys.containsAll(listOf("existing", "new", "reduced")))
    }

    @Test
    fun theNewButtonOpensAnEmptyEditor() {
        setHost()
        compose.onNodeWithText(context.getString(R.string.personalities_new)).performClick()
        compose.waitForIdle()
        compose.onNodeWithText(context.getString(R.string.personalities_editor_title_new)).assertIsDisplayed()
    }
}
