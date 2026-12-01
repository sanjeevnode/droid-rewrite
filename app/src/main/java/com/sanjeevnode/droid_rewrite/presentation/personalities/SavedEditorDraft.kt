package com.sanjeevnode.droid_rewrite.presentation.personalities

import androidx.lifecycle.SavedStateHandle
import com.sanjeevnode.droid_rewrite.domain.model.PersonalityIcons
import com.sanjeevnode.droid_rewrite.domain.model.Provider

/**
 * Keeps the editor's unsaved draft in the destination's [SavedStateHandle], so the edits survive Android
 * stopping the app's process while it is in the background (for example while the user copies a prompt from
 * another app). The handle lives only in the system's saved instance state, never on disk.
 */
internal class SavedEditorDraft(private val handle: SavedStateHandle) {

    /** The draft saved before the process was stopped, or null when there is none. */
    fun restore(): EditorDraft? {
        val name = handle.get<String>(KEY_NAME) ?: return null
        return EditorDraft(
            name = name,
            icon = handle.get<String>(KEY_ICON)?.takeIf { it in PersonalityIcons.ALL } ?: PersonalityIcons.DEFAULT,
            prompt = handle.get<String>(KEY_PROMPT).orEmpty(),
            providerOverride = handle.get<String>(KEY_PROVIDER)?.let { saved -> Provider.entries.firstOrNull { it.name == saved } },
            modelOverride = handle.get<String>(KEY_MODEL),
        )
    }

    fun save(draft: EditorDraft) {
        handle[KEY_NAME] = draft.name
        handle[KEY_ICON] = draft.icon
        handle[KEY_PROMPT] = draft.prompt
        handle[KEY_PROVIDER] = draft.providerOverride?.name
        handle[KEY_MODEL] = draft.modelOverride
    }

    private companion object {
        const val KEY_NAME = "editor.draft.name"
        const val KEY_ICON = "editor.draft.icon"
        const val KEY_PROMPT = "editor.draft.prompt"
        const val KEY_PROVIDER = "editor.draft.provider"
        const val KEY_MODEL = "editor.draft.model"
    }
}
