package com.sanjeevnode.droid_rewrite.presentation.personalities

import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.repository.PersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.usecase.DeletePersonalityUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A destructive action waiting for the user's confirmation. */
sealed interface PersonalityConfirmation {
    data class Delete(val personality: Personality) : PersonalityConfirmation

    data class Reset(val personality: Personality) : PersonalityConfirmation
}

/** What the Personalities list shows. */
data class PersonalitiesUiState(
    val loading: Boolean = true,
    /** In the user's order. */
    val personalities: List<Personality> = emptyList(),
    val activeId: String = DefaultPersonalities.PLAIN_ENGLISH_ID,
    val confirmation: PersonalityConfirmation? = null,
)

/** What the Personalities screen can ask for. [PersonalitiesViewModel] implements it. */
@Stable
interface PersonalitiesActions {
    fun activate(id: String)

    /** Saves the order after a drag: [orderedIds] is the whole list as the user left it. */
    fun reorder(orderedIds: List<String>)
    fun moveUp(id: String)
    fun moveDown(id: String)
    fun duplicate(id: String)
    fun requestDelete(id: String)
    fun requestReset(id: String)
    fun confirm()
    fun dismissConfirmation()
}

/**
 * The Personalities tab: activate, reorder, duplicate, delete (through [DeletePersonalityUseCase], so the active
 * personality stays valid) and reset the built-in one. Deleting and resetting ask first ([PersonalitiesUiState.confirmation]).
 */
class PersonalitiesViewModel(
    private val personalities: PersonalityRepository,
    private val settings: SettingsRepository,
    private val deletePersonality: DeletePersonalityUseCase,
) : ViewModel(), PersonalitiesActions {

    private val confirmation = MutableStateFlow<PersonalityConfirmation?>(null)

    val uiState: StateFlow<PersonalitiesUiState> =
        combine(personalities.personalities, settings.settings, confirmation) { list, current, pending ->
            PersonalitiesUiState(
                loading = false,
                personalities = list,
                activeId = list.firstOrNull { it.id == current.activePersonalityId }?.id ?: DefaultPersonalities.PLAIN_ENGLISH_ID,
                confirmation = pending,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), PersonalitiesUiState())

    override fun activate(id: String) {
        viewModelScope.launch { settings.update { it.copy(activePersonalityId = id) } }
    }

    override fun reorder(orderedIds: List<String>) {
        viewModelScope.launch { personalities.reorder(orderedIds) }
    }

    override fun moveUp(id: String) = moveBy(id, -1)

    override fun moveDown(id: String) = moveBy(id, 1)

    private fun moveBy(id: String, offset: Int) {
        val ids = uiState.value.personalities.map { it.id }
        val from = ids.indexOf(id)
        if (from < 0) return
        val moved = ids.moved(from, from + offset)
        if (moved !== ids) reorder(moved)
    }

    override fun duplicate(id: String) {
        viewModelScope.launch { personalities.duplicate(id) }
    }

    override fun requestDelete(id: String) {
        val target = find(id) ?: return
        if (!target.builtIn) confirmation.value = PersonalityConfirmation.Delete(target)
    }

    override fun requestReset(id: String) {
        val target = find(id) ?: return
        if (target.builtIn) confirmation.value = PersonalityConfirmation.Reset(target)
    }

    override fun confirm() {
        val pending = confirmation.value ?: return
        confirmation.value = null
        viewModelScope.launch {
            when (pending) {
                is PersonalityConfirmation.Delete -> deletePersonality(pending.personality.id)
                is PersonalityConfirmation.Reset -> personalities.resetBuiltIn()
            }
        }
    }

    override fun dismissConfirmation() {
        confirmation.value = null
    }

    private fun find(id: String): Personality? = uiState.value.personalities.firstOrNull { it.id == id }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
