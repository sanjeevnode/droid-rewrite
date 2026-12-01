package com.sanjeevnode.droid_rewrite.presentation.personalities

import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.PersonalityIcons
import com.sanjeevnode.droid_rewrite.domain.model.Provider

/** The editable fields of a personality, and the editor's validation rules. */
data class EditorDraft(
    val name: String = "",
    val icon: String = PersonalityIcons.DEFAULT,
    val prompt: String = "",
    val providerOverride: Provider? = null,
    val modelOverride: String? = null,
) {
    val nameValid: Boolean get() = name.isNotBlank() && name.trim().length <= MAX_NAME_LENGTH
    val promptValid: Boolean get() = prompt.isNotBlank()

    /** The override is all or nothing: a provider needs a model, and a model never stands without its provider. */
    val overrideValid: Boolean get() = (providerOverride == null) == modelOverride.isNullOrBlank()

    val isValid: Boolean get() = nameValid && promptValid && overrideValid

    /** The personality this draft saves as, with [id] and [builtIn] kept from the original. */
    fun toPersonality(id: String, builtIn: Boolean): Personality = Personality(
        id = id,
        name = name.trim(),
        icon = icon,
        prompt = prompt.trim(),
        providerOverride = providerOverride,
        modelOverride = modelOverride?.takeIf { providerOverride != null && it.isNotBlank() },
        builtIn = builtIn,
    )

    companion object {
        /** The longest name the editor accepts. */
        const val MAX_NAME_LENGTH = 40

        fun from(personality: Personality) = EditorDraft(
            name = personality.name,
            icon = personality.icon,
            prompt = personality.prompt,
            providerOverride = personality.providerOverride,
            modelOverride = personality.modelOverride?.takeIf { personality.providerOverride != null },
        )
    }
}

/**
 * The editor's quick icon choices: the icon the personality had when the editor opened ([saved]), then the first
 * four other icons of [PersonalityIcons.ALL]. The order stays put while the user taps through them, so a tap
 * only moves the stamp; an icon picked under "More icons" that is not among them takes the first slot.
 */
fun quickIconChoices(current: String, saved: String): List<String> {
    val choices = listOf(saved) + PersonalityIcons.ALL.filter { it != saved }.take(QUICK_ICON_COUNT)
    return if (current in choices) choices else listOf(current) + choices.dropLast(1)
}

private const val QUICK_ICON_COUNT = 4
