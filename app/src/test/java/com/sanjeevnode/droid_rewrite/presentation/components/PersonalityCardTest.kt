package com.sanjeevnode.droid_rewrite.presentation.components

import android.content.Context
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PersonalityCardTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val delete = context.getString(R.string.components_delete)
    private val reset = context.getString(R.string.components_reset)
    private val calls = mutableListOf<String>()

    private fun setCard(personality: Personality, active: Boolean = false) {
        compose.setContent {
            RewriteTheme {
                PersonalityCard(
                    personality = personality,
                    active = active,
                    onClick = { calls += "click" },
                    onEdit = { calls += "edit" },
                    onDuplicate = { calls += "duplicate" },
                    onDelete = { calls += "delete" },
                    onReset = { calls += "reset" },
                    iconModifier = Modifier.testTag(ICON_TAG),
                )
            }
        }
    }

    @Test
    fun theIconModifierGoesOnTheIconTile() {
        setCard(DefaultPersonalities.plainEnglish)

        val tile = compose.onNodeWithTag(ICON_TAG, useUnmergedTree = true).fetchSemanticsNode()
        val tileSize = with(compose.density) { RewriteDimens.monogram.roundToPx() }
        assertEquals(tileSize, tile.size.width)
        assertEquals(tileSize, tile.size.height)
    }

    private fun openMenu(personality: Personality) {
        compose.onNodeWithContentDescription(context.getString(R.string.components_more_options, personality.name)).performClick()
    }

    @Test
    fun builtInMenuOffersResetAndHidesDelete() {
        val builtIn = DefaultPersonalities.plainEnglish
        setCard(builtIn, active = true)
        openMenu(builtIn)
        compose.onNodeWithText(context.getString(R.string.components_edit)).assertIsDisplayed()
        compose.onNodeWithText(context.getString(R.string.components_duplicate)).assertIsDisplayed()
        compose.onNodeWithText(delete).assertDoesNotExist()
        compose.onNodeWithText(reset).performClick()
        assertEquals(listOf("reset"), calls)
    }

    @Test
    fun starterMenuOffersDeleteAndHidesReset() {
        val starter = DefaultPersonalities.starters.first()
        setCard(starter)
        openMenu(starter)
        compose.onNodeWithText(reset).assertDoesNotExist()
        compose.onNodeWithText(delete).performClick()
        assertEquals(listOf("delete"), calls)
        compose.onNodeWithText(delete).assertDoesNotExist()
    }

    @Test
    fun tagsShowActiveAndBuiltIn() {
        setCard(DefaultPersonalities.plainEnglish, active = true)
        compose.onNodeWithText(context.getString(R.string.components_tag_active), useUnmergedTree = true).assertExists()
        compose.onNodeWithText(context.getString(R.string.components_tag_built_in), useUnmergedTree = true).assertExists()
    }

    @Test
    fun tappingTheCardSelectsIt() {
        val starter = DefaultPersonalities.starters.last()
        setCard(starter)
        compose.onNodeWithText(starter.name).performClick()
        assertEquals(listOf("click"), calls)
    }

    private companion object {
        const val ICON_TAG = "personality.icon"
    }
}
