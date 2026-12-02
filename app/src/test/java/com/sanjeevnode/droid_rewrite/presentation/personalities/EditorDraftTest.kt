package com.sanjeevnode.droid_rewrite.presentation.personalities

import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.PersonalityIcons
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorDraftTest {
    private val valid = EditorDraft(name = "Short", prompt = "Be brief.")

    @Test
    fun needsANameAndAPrompt() {
        assertTrue(valid.isValid)
        assertFalse(valid.copy(name = "  ").isValid)
        assertFalse(valid.copy(prompt = "\n").isValid)
        assertFalse(EditorDraft().isValid)
    }

    @Test
    fun nameIsAtMostFortyCharacters() {
        assertTrue(valid.copy(name = "x".repeat(EditorDraft.MAX_NAME_LENGTH)).nameValid)
        assertFalse(valid.copy(name = "x".repeat(EditorDraft.MAX_NAME_LENGTH + 1)).nameValid)
    }

    @Test
    fun overrideNeedsBothProviderAndModel() {
        assertTrue(valid.copy(providerOverride = Provider.OPENAI, modelOverride = "gpt-6.2-astra").isValid)
        assertFalse(valid.copy(providerOverride = Provider.OPENAI).isValid)
        assertFalse(valid.copy(modelOverride = "gpt-6.2-astra").isValid)
    }

    @Test
    fun savesTrimmedFieldsAndKeepsIdentity() {
        val draft = EditorDraft(name = "  Short ", icon = "bolt", prompt = " Be brief. \n", providerOverride = Provider.ANTHROPIC, modelOverride = "claude-opus-5-5")
        assertEquals(
            Personality("id-1", "Short", "bolt", "Be brief.", Provider.ANTHROPIC, "claude-opus-5-5", builtIn = true),
            draft.toPersonality("id-1", builtIn = true),
        )
    }

    @Test
    fun aModelWithoutAProviderIsNeverLoaded() {
        val orphan = DefaultPersonalities.starters.first().copy(modelOverride = "gpt-6.2-astra")
        val draft = EditorDraft.from(orphan)
        assertNull(draft.modelOverride)
        assertTrue(draft.overrideValid)
    }

    @Test
    fun quickChoicesStartWithTheSavedIconAndNeverRepeatIt() {
        assertEquals(listOf("bolt") + PersonalityIcons.ALL.take(4), quickIconChoices(current = "bolt", saved = "bolt"))
        val forDefault = quickIconChoices(PersonalityIcons.DEFAULT, PersonalityIcons.DEFAULT)
        assertEquals(5, forDefault.size)
        assertEquals(forDefault.distinct(), forDefault)
        assertEquals(PersonalityIcons.DEFAULT, forDefault.first())
    }

    @Test
    fun tappingAQuickChoiceKeepsTheirOrder() {
        val saved = quickIconChoices(current = "work", saved = "work")
        assertEquals(saved, quickIconChoices(current = saved[3], saved = "work"))
    }

    @Test
    fun anIconFromMoreIconsTakesTheFirstSlotAndKeepsTheSavedOne() {
        val choices = quickIconChoices(current = "terminal", saved = "work")
        assertEquals("terminal", choices.first())
        assertEquals("work", choices[1])
        assertEquals(5, choices.size)
        assertEquals(choices.distinct(), choices)
    }
}
