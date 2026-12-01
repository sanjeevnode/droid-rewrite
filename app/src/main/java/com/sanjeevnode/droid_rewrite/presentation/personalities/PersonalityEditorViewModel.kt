package com.sanjeevnode.droid_rewrite.presentation.personalities

import androidx.compose.runtime.Stable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import com.sanjeevnode.droid_rewrite.domain.repository.PersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.text.ModelSuggester
import com.sanjeevnode.droid_rewrite.domain.usecase.RefreshModelsUseCase
import com.sanjeevnode.droid_rewrite.domain.usecase.RewriteProgress
import com.sanjeevnode.droid_rewrite.domain.usecase.RewriteTextUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

/** The "Test on sample" run. */
sealed interface SampleTest {
    data object Idle : SampleTest

    /** Running; [modelName] is known once the request starts and [text] grows as the answer streams in. */
    data class Running(val modelName: String? = null, val text: String = "") : SampleTest

    data class Done(val text: String, val modelName: String?) : SampleTest

    /** Failed with [error]; null for an unexpected failure. */
    data class Failed(val error: RewriteError?) : SampleTest
}

/** What the personality editor shows. */
data class PersonalityEditorUiState(
    val loading: Boolean = true,
    val isNew: Boolean = true,
    val builtIn: Boolean = false,
    val draft: EditorDraft = EditorDraft(),
    /** The draft as last loaded or saved, to tell whether there are unsaved changes. */
    val baseline: EditorDraft = EditorDraft(),
    val modelsByProvider: Map<Provider, List<String>> = emptyMap(),
    /** The providers whose model list is being loaded. */
    val loadingModels: Set<Provider> = emptySet(),
    /** Why each provider's last model-list load failed. */
    val modelLoadErrors: Map<Provider, ModelLoadFailure> = emptyMap(),
    val test: SampleTest = SampleTest.Idle,
    val saving: Boolean = false,
    /** True when the last save or reset could not be written; cleared by the next edit or attempt. */
    val writeFailed: Boolean = false,
) {
    val hasChanges: Boolean get() = !loading && draft != baseline
    val canSave: Boolean get() = !loading && !saving && draft.isValid
    val canTest: Boolean get() = !loading && draft.promptValid && test !is SampleTest.Running

    /** True while the override provider's model list is loading. */
    val modelsLoading: Boolean get() = draft.providerOverride in loadingModels

    /** Why the override provider's last model-list load failed; another provider's failure is never shown here. */
    val modelLoadError: ModelLoadFailure? get() = draft.providerOverride?.let { modelLoadErrors[it] }

    /** The cached models of the override provider (empty without one). */
    val models: List<String> get() = draft.providerOverride?.let { modelsByProvider[it] }.orEmpty()

    /** The model the app suggests for the override provider; only a suggestion, the user picks the model. */
    val suggestedModel: String? get() = draft.providerOverride?.let { ModelSuggester.suggest(it, models) }
}

/** A failed model-list reload. [error] is null for an unexpected failure. */
data class ModelLoadFailure(val error: RewriteError?)

/** One-off editor events. */
sealed interface EditorEffect {
    /** Saved: leave the editor. */
    data object Close : EditorEffect

    /** "Test on sample" finished, with a result ([success]) or an error. */
    data class TestFinished(val success: Boolean) : EditorEffect

    /** Saving or resetting failed; the draft is kept and [PersonalityEditorUiState.writeFailed] explains. */
    data object WriteFailed : EditorEffect
}

/** What the editor screen can ask for. [PersonalityEditorViewModel] implements it. */
@Stable
interface PersonalityEditorActions {
    fun setName(name: String)
    fun setIcon(icon: String)
    fun setPrompt(prompt: String)

    /** Sets the provider override; null ("Use global") also clears the model. */
    fun setProvider(provider: Provider?)
    fun setModel(model: String)
    fun refreshModels()

    /** Rewrites [sample] with the unsaved draft. */
    fun testOnSample(sample: String)
    fun save()
    fun resetToDefault()
}

/**
 * Edits one personality ([personalityId]), or a new one when it is null or no longer exists. Nothing is
 * written until [save]; the built-in personality can also be [resetToDefault]. "Test on sample" uses
 * [RewriteTextUseCase.withDraft], so it runs the unsaved prompt and overrides and never touches history.
 * The unsaved draft is kept in [savedState], so it survives the process being stopped in the background.
 */
class PersonalityEditorViewModel(
    private val personalityId: String?,
    private val personalities: PersonalityRepository,
    models: ModelRepository,
    private val refreshModelsUseCase: RefreshModelsUseCase,
    private val rewriteText: RewriteTextUseCase,
    savedState: SavedStateHandle,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel(), PersonalityEditorActions {

    private val savedDraft = SavedEditorDraft(savedState)

    private val state = MutableStateFlow(PersonalityEditorUiState())
    val uiState: StateFlow<PersonalityEditorUiState> = state.asStateFlow()

    private val effectChannel = Channel<EditorEffect>(Channel.BUFFERED)

    /** One-off effects (close the editor). */
    val effects: Flow<EditorEffect> = effectChannel.receiveAsFlow()

    private var original: Personality? = null
    private var testJob: Job? = null

    init {
        viewModelScope.launch {
            val existing = personalityId?.let { personalities.get(it) }
            original = existing
            val baseline = existing?.let(EditorDraft::from) ?: EditorDraft()
            val draft = savedDraft.restore() ?: baseline
            state.update {
                it.copy(loading = false, isNew = existing == null, builtIn = existing?.builtIn == true, draft = draft, baseline = baseline)
            }
        }
        viewModelScope.launch {
            combine(Provider.entries.map { provider -> models.cachedModels(provider).map { provider to it } }) { it.toMap() }
                .collect { cached -> state.update { it.copy(modelsByProvider = cached) } }
        }
    }

    override fun setName(name: String) = editDraft { it.copy(name = name.take(EditorDraft.MAX_NAME_LENGTH)) }

    override fun setIcon(icon: String) = editDraft { it.copy(icon = icon) }

    override fun setPrompt(prompt: String) = editDraft { it.copy(prompt = prompt) }

    override fun setProvider(provider: Provider?) {
        val current = state.value
        if (provider == current.draft.providerOverride) return
        // The model belongs to the provider, so it is cleared with it. The user picks the new one (the app only
        // suggests); without a cached list for the new provider, it is loaded so there is something to pick.
        editDraft { it.copy(providerOverride = provider, modelOverride = null) }
        if (provider != null && current.modelsByProvider[provider].isNullOrEmpty()) refreshModels()
    }

    override fun setModel(model: String) {
        if (state.value.draft.providerOverride == null) return
        editDraft { it.copy(modelOverride = model) }
    }

    /**
     * Loads the override provider's model list. Loads are tracked per provider: switching provider while one runs
     * starts the new provider's own load, and each result (or failure) stays with the provider it was for.
     */
    override fun refreshModels() {
        val provider = state.value.draft.providerOverride ?: return
        if (provider in state.value.loadingModels) return
        state.update { it.copy(loadingModels = it.loadingModels + provider, modelLoadErrors = it.modelLoadErrors - provider) }
        viewModelScope.launch {
            val failure = try {
                refreshModelsUseCase(provider)
                null
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: RewriteError) {
                ModelLoadFailure(error)
            } catch (_: Exception) {
                ModelLoadFailure(null)
            }
            state.update { now ->
                now.copy(
                    loadingModels = now.loadingModels - provider,
                    modelLoadErrors = if (failure != null) now.modelLoadErrors + (provider to failure) else now.modelLoadErrors - provider,
                )
            }
        }
    }

    override fun testOnSample(sample: String) {
        val current = state.value
        if (!current.canTest) return
        val draft = current.draft.toPersonality(id = original?.id ?: DRAFT_ID, builtIn = current.builtIn)
        testJob?.cancel()
        state.update { it.copy(test = SampleTest.Running()) }
        testJob = viewModelScope.launch {
            var modelName: String? = null
            val outcome = try {
                var finished: SampleTest = SampleTest.Failed(null)
                rewriteText.withDraft(sample, draft).collect { progress ->
                    when (progress) {
                        is RewriteProgress.Started -> {
                            modelName = progress.modelDisplayName
                            state.update { it.copy(test = SampleTest.Running(modelName)) }
                        }
                        is RewriteProgress.Streaming -> state.update { it.copy(test = SampleTest.Running(modelName, progress.text)) }
                        is RewriteProgress.Completed -> finished = SampleTest.Done(progress.text, modelName)
                    }
                }
                finished
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: RewriteError) {
                SampleTest.Failed(error)
            } catch (_: Exception) {
                SampleTest.Failed(null)
            }
            state.update { it.copy(test = outcome) }
            effectChannel.send(EditorEffect.TestFinished(success = outcome is SampleTest.Done))
        }
    }

    override fun save() {
        val current = state.value
        if (!current.canSave) return
        state.update { it.copy(saving = true, writeFailed = false) }
        val saved = current.draft.toPersonality(id = original?.id ?: newId(), builtIn = original?.builtIn == true)
        viewModelScope.launch {
            if (!write { personalities.upsert(saved) }) {
                state.update { it.copy(saving = false) }
                return@launch
            }
            original = saved
            val draft = EditorDraft.from(saved)
            state.update { it.copy(saving = false, isNew = false, draft = draft, baseline = draft) }
            savedDraft.save(draft)
            effectChannel.send(EditorEffect.Close)
        }
    }

    override fun resetToDefault() {
        if (!state.value.builtIn) return
        state.update { it.copy(writeFailed = false) }
        viewModelScope.launch {
            if (!write { personalities.resetBuiltIn() }) return@launch
            val restored = personalities.get(DefaultPersonalities.PLAIN_ENGLISH_ID) ?: DefaultPersonalities.plainEnglish
            original = restored
            val draft = EditorDraft.from(restored)
            state.update { it.copy(draft = draft, baseline = draft) }
            savedDraft.save(draft)
        }
    }

    /**
     * Runs a repository write. A failure (for example a full disk) keeps the editor open with the draft intact
     * and reports it, instead of crashing and losing the edits.
     */
    private suspend fun write(block: suspend () -> Unit): Boolean = try {
        block()
        true
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        state.update { it.copy(writeFailed = true) }
        effectChannel.send(EditorEffect.WriteFailed)
        false
    }

    private fun editDraft(transform: (EditorDraft) -> EditorDraft) {
        state.update { it.copy(draft = transform(it.draft), writeFailed = false) }
        savedDraft.save(state.value.draft)
    }

    private companion object {
        /** The id a draft of a new personality runs under in "Test on sample"; it is never saved. */
        const val DRAFT_ID = "draft"
    }
}
