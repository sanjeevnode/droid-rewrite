package com.sanjeevnode.droid_rewrite.presentation.rewrite

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import com.sanjeevnode.droid_rewrite.domain.model.withAutoReplaceApp
import com.sanjeevnode.droid_rewrite.domain.repository.PersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.text.RewriteLimits
import com.sanjeevnode.droid_rewrite.domain.text.SelectionReplacement
import com.sanjeevnode.droid_rewrite.domain.text.WordDiff
import com.sanjeevnode.droid_rewrite.domain.text.WordDiffResult
import com.sanjeevnode.droid_rewrite.domain.usecase.RewriteProgress
import com.sanjeevnode.droid_rewrite.domain.usecase.RewriteTextUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.cancellation.CancellationException

/**
 * Runs one rewrite for the sheet. [start] takes the request once; the state then moves through
 * [RewriteUiState.Picking] (ask each time) → [RewriteUiState.Loading] → [RewriteUiState.Result] or
 * [RewriteUiState.Error]. Retrying or switching personality cancels the running request first; so does closing.
 * With auto-replace on and an editable source, the sheet closes with the result as soon as it is complete, but
 * only for a caller the user has tapped Replace in before ([AppSettings.autoReplaceApps]): any app can start the
 * sheet with text of its choosing, and without that it would get the user's rewrites back with no tap at all.
 *
 * While [storageStatus] says saved data cannot be opened, a sheet that waits for it (before the text is known, or
 * loading) shows [RewriteUiState.StorageUnavailable] instead of spinning: the reads it waits on only finish once the
 * key store answers. The work goes on underneath, so the sheet carries on by itself if it does; "Open Rewrite"
 * ([openApp]) leads to the app's reset.
 *
 * [diffDispatcher] computes the Compare diff of long texts off the main thread.
 */
class RewriteViewModel(
    private val rewriteText: RewriteTextUseCase,
    private val settings: SettingsRepository,
    private val personalityRepository: PersonalityRepository,
    storageStatus: StateFlow<StorageStatus>,
    private val diffDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel(), RewriteSheetEvents {

    private val mutableState = MutableStateFlow<RewriteUiState>(RewriteUiState.Waiting)

    /** What the sheet shows. */
    val state: StateFlow<RewriteUiState> = mutableState.asStateFlow()

    private val effectChannel = Channel<RewriteEffect>(Channel.BUFFERED)

    /** One-off effects for the screen, each delivered once. */
    val effects: Flow<RewriteEffect> = effectChannel.receiveAsFlow()

    private var request: RewriteRequest? = null
    private var original = ""
    private var autoReplace = false
    private var personalities: List<Personality> = emptyList()

    /** The personality of the last run: the one picked, or the one the last request used. */
    private var personalityId: String? = null
    private var model: String? = null

    private var rewriteJob: Job? = null
    private var diffJob: Job? = null
    private var copiedJob: Job? = null

    private var storageUnavailable = false

    /** What the sheet shows once storage is available again, while [RewriteUiState.StorageUnavailable] covers it. */
    private var covered: RewriteUiState? = null

    /**
     * How the sheet ends, once it has been told to; null while it is open. The screen gets it once as an effect,
     * hides the sheet and then closes. A screen recreated during that animation (a rotation) never closes on its
     * own, so the new activity reads this and closes at once.
     */
    var closing: RewriteEffect.Close? = null
        private set

    private val finished: Boolean get() = closing != null

    /** True once [start] has been called. The activity reads the clipboard only before that. */
    val isStarted: Boolean get() = request != null

    init {
        viewModelScope.launch {
            storageStatus.collect { status ->
                storageUnavailable = status == StorageStatus.UNAVAILABLE
                if (!finished) show(covered ?: mutableState.value)
            }
        }
    }

    /** Starts the sheet for [request]. Later calls are ignored, so a recreated activity does not rewrite twice. */
    fun start(request: RewriteRequest) {
        if (this.request != null) return
        this.request = request
        val text = request.text
        if (request.privateClip || text.isNullOrBlank()) {
            show(RewriteUiState.Empty(request.source, request.privateClip))
            return
        }
        if (text.length > RewriteLimits.MAX_INPUT_CHARS) {
            show(RewriteUiState.TooLong(text.length, RewriteLimits.MAX_INPUT_CHARS))
            return
        }
        original = text
        launchRewrite {
            val askFirst = try {
                val current = settings.settings.first()
                autoReplace = current.autoReplace && request.callerPackage in current.autoReplaceApps
                personalities = personalityRepository.personalities.first()
                current.activePersonalityId.takeIf { current.askEachTime && personalities.size > 1 }
            } catch (cancelled: CancellationException) {
                ensureActive()
                fail(cancelled)
                return@launchRewrite
            } catch (error: Exception) {
                fail(error)
                return@launchRewrite
            }
            if (askFirst != null) {
                show(RewriteUiState.Picking(original, personalities, askFirst))
            } else {
                // Replaces this job with the rewrite's own; nothing runs here after it.
                run(personalityId = null)
            }
        }
    }

    override fun pick(personalityId: String) {
        if (mutableState.value is RewriteUiState.Picking) run(personalityId)
    }

    override fun retry() {
        if (canRerun()) run(personalityId)
    }

    override fun switchPersonality(personalityId: String) {
        if (canRerun()) run(personalityId)
    }

    override fun toggleCompare() {
        val current = mutableState.value as? RewriteUiState.Result ?: return
        if (current.streaming) return
        val compare = !current.compare
        mutableState.value = current.copy(compare = compare)
        if (compare && current.diff == null) computeDiff(current.text)
    }

    /**
     * Sends the result back. The caller is remembered first as an app the user replaces in, where auto-replace may
     * then apply; that is best effort and never holds the result back.
     */
    override fun replace() {
        val current = mutableState.value as? RewriteUiState.Result ?: return
        if (finished || !current.editable || current.streaming) return
        val caller = request?.callerPackage
        close(replacement(current.text)) {
            if (caller != null) settings.update { it.withAutoReplaceApp(caller) }
        }
    }

    override fun copy() {
        completedText()?.let { effectChannel.trySend(RewriteEffect.Copy(it)) }
    }

    override fun share() {
        completedText()?.let { effectChannel.trySend(RewriteEffect.Share(it)) }
    }

    override fun openSettings() = close(RewriteEffect.OpenSettings)

    override fun openApp() = close(RewriteEffect.OpenApp)

    override fun dismiss() = close(RewriteEffect.Finish(null))

    /** Shows the sheet's own "Copied" confirmation for [COPIED_MILLIS] (used where the system shows none). */
    fun showCopied() {
        if (mutableState.value !is RewriteUiState.Result) return
        mutableState.update { if (it is RewriteUiState.Result) it.copy(copied = true) else it }
        copiedJob?.cancel()
        copiedJob = viewModelScope.launch {
            delay(COPIED_MILLIS)
            mutableState.update { if (it is RewriteUiState.Result) it.copy(copied = false) else it }
        }
    }

    private fun canRerun(): Boolean = !finished && when (mutableState.value) {
        is RewriteUiState.Working, is RewriteUiState.Error -> true
        else -> false
    }

    private fun completedText(): String? =
        (mutableState.value as? RewriteUiState.Result)?.takeUnless { it.streaming }?.text

    private fun run(personalityId: String?) {
        if (finished) return
        cancelWork()
        this.personalityId = personalityId
        model = null
        val request = request ?: return
        val known = personalityId?.let { id -> personalities.firstOrNull { it.id == id } }
        show(loading(request, known, modelDisplayName = null))
        launchRewrite {
            var started: RewriteProgress.Started? = null
            try {
                rewriteText(original, personalityId).collect { progress ->
                    when (progress) {
                        is RewriteProgress.Started -> {
                            started = progress
                            this@RewriteViewModel.personalityId = progress.personality.id
                            model = progress.model
                            show(loading(request, progress.personality, progress.modelDisplayName))
                        }
                        is RewriteProgress.Streaming -> if (progress.text.isNotBlank()) {
                            show(result(request, started, known, progress.text, streaming = true))
                        }
                        is RewriteProgress.Completed -> complete(result(request, started, known, progress.text, streaming = false))
                    }
                }
            } catch (cancelled: CancellationException) {
                // Retry, switch and close cancel this job: stop quietly. A cancellation that is not this job's
                // (a timeout inside the request, say) is a failure, so the sheet never stays loading.
                ensureActive()
                fail(cancelled)
            } catch (error: Exception) {
                fail(error)
            }
        }
    }

    /**
     * Runs [block] as the sheet's one rewrite job, cancelling the previous one. The job is recorded before it
     * starts: with an immediate dispatcher [block] runs inside this call, and when it starts the next job itself
     * (start → run) that newer job must stay the one that retry, switch and close cancel.
     */
    private fun launchRewrite(block: suspend CoroutineScope.() -> Unit) {
        rewriteJob?.cancel()
        val job = viewModelScope.launch(start = CoroutineStart.LAZY, block = block)
        rewriteJob = job
        job.start()
    }

    private fun complete(result: RewriteUiState.Result) {
        show(result)
        if (autoReplace && result.editable) {
            close(replacement(result.text))
        } else {
            effectChannel.trySend(RewriteEffect.Succeeded)
        }
    }

    private fun fail(error: Exception) {
        show(RewriteUiState.Error(RewriteErrorCopy.of(error, model = model, userText = original)))
        effectChannel.trySend(RewriteEffect.Failed)
    }

    /**
     * Shows [next], or, while storage is unavailable and [next] waits for it, [RewriteUiState.StorageUnavailable] in
     * its place (rejected with a haptic when it first appears). [next] is kept and shown once storage is back.
     */
    private fun show(next: RewriteUiState) {
        val waitsForStorage = next == RewriteUiState.Waiting || next is RewriteUiState.Loading
        if (storageUnavailable && waitsForStorage) {
            covered = next
            if (mutableState.value != RewriteUiState.StorageUnavailable) {
                mutableState.value = RewriteUiState.StorageUnavailable
                effectChannel.trySend(RewriteEffect.Failed)
            }
        } else {
            covered = null
            mutableState.value = next
        }
    }

    private fun computeDiff(text: String) {
        diffJob?.cancel()
        val original = original
        if (original.length + text.length <= LONG_TEXT_CHARS) {
            setDiff(text, WordDiff.diff(original, text))
            return
        }
        diffJob = viewModelScope.launch {
            val diff = withContext(diffDispatcher) { WordDiff.diff(original, text) }
            setDiff(text, diff)
        }
    }

    private fun setDiff(text: String, diff: WordDiffResult) =
        mutableState.update { if (it is RewriteUiState.Result && it.text == text) it.copy(diff = diff) else it }

    /**
     * The close that sends [result] back in place of the selection, with the selection's own leading and trailing
     * whitespace, so the rewrite does not run into the next word or paragraph. Copy, Share and history keep the
     * trimmed text.
     */
    private fun replacement(result: String) = RewriteEffect.Finish(SelectionReplacement.of(original, result))

    /** Ends the sheet once: cancels any work and sends [effect]; everything after it is ignored. */
    private fun close(effect: RewriteEffect.Close) {
        if (finished) return
        closing = effect
        cancelWork()
        effectChannel.trySend(effect)
    }

    /**
     * Ends the sheet once like [close], sending [effect] after [beforeClosing] has run. A failure of
     * [beforeClosing], or one that takes longer than [BEFORE_CLOSING_TIMEOUT_MILLIS], is ignored: it never keeps
     * the sheet open.
     */
    private fun close(effect: RewriteEffect.Close, beforeClosing: suspend () -> Unit) {
        if (finished) return
        closing = effect
        cancelWork()
        viewModelScope.launch {
            try {
                withTimeoutOrNull(BEFORE_CLOSING_TIMEOUT_MILLIS) { beforeClosing() }
            } catch (_: CancellationException) {
                // Stop if this job was cancelled; a cancellation from inside the write is just another failure.
                ensureActive()
            } catch (_: Exception) {
                // Only a convenience for next time; the result still goes back.
            }
            effectChannel.send(effect)
        }
    }

    private fun cancelWork() {
        rewriteJob?.cancel()
        diffJob?.cancel()
        copiedJob?.cancel()
    }

    private fun loading(request: RewriteRequest, personality: Personality?, modelDisplayName: String?) = RewriteUiState.Loading(
        original = original,
        personality = personality,
        modelDisplayName = modelDisplayName,
        personalities = personalities,
        editable = request.canReplace,
        showReadOnlyNote = request.showsReadOnlyNote,
    )

    private fun result(
        request: RewriteRequest,
        started: RewriteProgress.Started?,
        known: Personality?,
        text: String,
        streaming: Boolean,
    ): RewriteUiState.Result {
        val previous = mutableState.value as? RewriteUiState.Result
        return RewriteUiState.Result(
            original = original,
            text = text,
            streaming = streaming,
            personality = started?.personality ?: known ?: DefaultPersonalities.plainEnglish,
            modelId = started?.model.orEmpty(),
            personalities = personalities,
            editable = request.canReplace,
            showReadOnlyNote = request.showsReadOnlyNote,
            compare = previous?.compare ?: false,
        )
    }

    companion object {
        /** How long the sheet's own "Copied" confirmation stays. */
        const val COPIED_MILLIS = 2_000L

        /** The longest Replace waits to remember its caller before sending the result back anyway. */
        const val BEFORE_CLOSING_TIMEOUT_MILLIS = 1_000L

        /** Above this many characters (original plus result) the Compare diff is computed off the main thread. */
        const val LONG_TEXT_CHARS = 2_000
    }
}
