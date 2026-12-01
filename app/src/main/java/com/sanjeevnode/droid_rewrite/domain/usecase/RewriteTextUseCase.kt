package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.repository.HistoryRepository
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import com.sanjeevnode.droid_rewrite.domain.repository.PersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.repository.RewriteRepository
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.text.DefaultModelSelector
import com.sanjeevnode.droid_rewrite.domain.text.ModelNames
import com.sanjeevnode.droid_rewrite.domain.text.OutputCleaner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

/**
 * Rewrites text with a personality and reports progress as a cold [Flow].
 *
 * The personality is the one with the given id, else the active one, else the built-in. The provider is the
 * personality's override, else the active provider. The model is the personality's override, else the model
 * selected for that provider, else the default picked from its cached model list.
 *
 * Emits [RewriteProgress.Started], then [RewriteProgress.Streaming] as text arrives, then
 * [RewriteProgress.Completed] with the cleaned text. Fails with [RewriteError.MissingKey] when the provider has no
 * key, [RewriteError.NoModel] when no model can be chosen, [RewriteError.EmptyResponse] when the cleaned result is
 * blank, and with the repositories' own errors unchanged. Cancelling the collector cancels the request.
 * A finished rewrite is saved to history only when history is turned on; a failed save does not fail the rewrite.
 */
class RewriteTextUseCase(
    private val settings: SettingsRepository,
    private val personalities: PersonalityRepository,
    private val apiKeys: ApiKeyRepository,
    private val models: ModelRepository,
    private val rewrite: RewriteRepository,
    private val history: HistoryRepository,
    private val clock: Clock = Clock.System,
    private val idGenerator: () -> String = { UUID.randomUUID().toString() },
) {
    /** Rewrites [text] with the personality [personalityId], or the active personality when it is null. */
    operator fun invoke(text: String, personalityId: String? = null): Flow<RewriteProgress> =
        run(text) { current -> resolvePersonality(personalityId, current) }

    /**
     * Rewrites [text] with an unsaved [draft] personality (the editor's "Test on sample"). The draft's prompt and
     * overrides are used as they are. Nothing is saved to history.
     */
    fun withDraft(text: String, draft: Personality): Flow<RewriteProgress> = run(text, saveToHistory = false) { draft }

    private fun run(
        text: String,
        saveToHistory: Boolean = true,
        personalityFor: suspend (AppSettings) -> Personality,
    ): Flow<RewriteProgress> = flow {
        val current = settings.settings.first()
        val personality = personalityFor(current)
        val provider = SetupRules.provider(personality, current)
        val apiKey = apiKeys.getKey(provider)?.takeIf { it.isNotBlank() } ?: throw RewriteError.MissingKey(provider)
        val model = SetupRules.chosenModel(personality, current, provider)
            ?: DefaultModelSelector.choose(provider, models.cachedModels(provider).first())
            ?: throw RewriteError.NoModel(provider)

        emit(RewriteProgress.Started(provider, model, ModelNames.display(provider, model), personality))

        val raw = StringBuilder()
        var shown = ""
        rewrite.rewrite(provider, apiKey, model, personality.prompt, text, current.timeoutSeconds).collect { delta ->
            raw.append(delta)
            val preview = OutputCleaner.streamingPreview(raw.toString())
            if (preview != shown) {
                shown = preview
                emit(RewriteProgress.Streaming(preview))
            }
        }

        val result = OutputCleaner.clean(raw.toString())
        if (result.isBlank()) throw RewriteError.EmptyResponse(provider)
        // Saved before Completed is emitted, so a collector that stops at Completed still gets the entry saved.
        // History is best effort: a failed save (for example a full disk) never costs the user their result.
        if (saveToHistory && current.historyEnabled) {
            saveHistory(
                HistoryEntry(
                    id = idGenerator(),
                    original = text,
                    result = result,
                    personalityName = personality.name,
                    personalityIcon = personality.icon,
                    provider = provider,
                    model = model,
                    timestampMillis = clock.nowMillis(),
                ),
            )
        }
        emit(RewriteProgress.Completed(result))
    }

    private suspend fun saveHistory(entry: HistoryEntry) {
        try {
            history.add(entry)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Keep the rewrite; losing one history entry is better than losing the result.
        }
    }

    private suspend fun resolvePersonality(requestedId: String?, current: AppSettings): Personality =
        requestedId?.let { personalities.get(it) }
            ?: personalities.get(current.activePersonalityId)
            ?: personalities.get(DefaultPersonalities.PLAIN_ENGLISH_ID)
            ?: DefaultPersonalities.plainEnglish
}
