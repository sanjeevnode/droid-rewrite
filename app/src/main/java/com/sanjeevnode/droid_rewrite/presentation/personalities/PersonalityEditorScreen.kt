package com.sanjeevnode.droid_rewrite.presentation.personalities

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.presentation.common.appContainer
import com.sanjeevnode.droid_rewrite.presentation.components.PromptField
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButton
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButtonVariant
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteIconButton
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteLinearProgress
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteTextField
import com.sanjeevnode.droid_rewrite.presentation.components.rememberHaptics
import com.sanjeevnode.droid_rewrite.presentation.navigation.EditorSharedKey
import com.sanjeevnode.droid_rewrite.presentation.navigation.editorSharedBounds
import com.sanjeevnode.droid_rewrite.presentation.navigation.editorSharedIcon
import com.sanjeevnode.droid_rewrite.presentation.navigation.rememberEditorIconTransition
import com.sanjeevnode.droid_rewrite.presentation.navigation.rememberEditorSharedTransition
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/**
 * The full-screen personality editor for [personalityId], or a new personality when it is null. Save writes
 * it and closes ([onClose]); leaving with unsaved changes (back button, back gesture) asks first.
 */
@Composable
fun PersonalityEditorScreen(personalityId: String?, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val container = appContainer()
    val viewModel: PersonalityEditorViewModel = viewModel(
        key = "editor:${personalityId.orEmpty()}",
        factory = viewModelFactory {
            initializer {
                PersonalityEditorViewModel(
                    personalityId = personalityId,
                    personalities = container.personalityRepository,
                    models = container.modelRepository,
                    refreshModelsUseCase = container.refreshModels,
                    rewriteText = container.rewriteText,
                    savedState = createSavedStateHandle(),
                )
            }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    val close by rememberUpdatedState(onClose)
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                EditorEffect.Close -> {
                    haptics.confirm()
                    close()
                }
                is EditorEffect.TestFinished -> if (effect.success) haptics.confirm() else haptics.reject()
                EditorEffect.WriteFailed -> haptics.reject()
            }
        }
    }
    PersonalityEditorContent(
        state = state,
        actions = viewModel,
        onClose = onClose,
        modifier = modifier.editorSharedBounds(rememberEditorSharedTransition(EditorSharedKey(personalityId))),
        iconModifier = Modifier.editorSharedIcon(rememberEditorIconTransition(personalityId)),
    )
}

/**
 * The stateless editor, for previews and tests. [iconModifier] goes on the tile of the chosen icon, for example
 * to share it with the personality's card as its own element.
 */
@Composable
fun PersonalityEditorContent(
    state: PersonalityEditorUiState,
    actions: PersonalityEditorActions,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
) {
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var confirmReset by rememberSaveable { mutableStateOf(false) }
    var iconSheetOpen by rememberSaveable { mutableStateOf(false) }
    val leave = { if (state.hasChanges) confirmDiscard = true else onClose() }
    BackHandler(enabled = state.hasChanges, onBack = { confirmDiscard = true })

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            EditorTopBar(
                title = stringResource(if (state.isNew) R.string.personalities_editor_title_new else R.string.personalities_editor_title_edit),
                saveEnabled = state.canSave,
                onBack = leave,
                onSave = actions::save,
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { padding ->
        if (state.loading) {
            RewriteLinearProgress(
                Modifier
                    .padding(padding)
                    .fillMaxWidth(),
            )
        } else {
            EditorForm(
                state = state,
                actions = actions,
                onMoreIcons = { iconSheetOpen = true },
                onReset = { confirmReset = true },
                modifier = Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding),
                iconModifier = iconModifier,
            )
        }
    }

    if (iconSheetOpen) {
        IconSheet(
            current = state.draft.icon,
            onPick = { key ->
                actions.setIcon(key)
                iconSheetOpen = false
            },
            onDismiss = { iconSheetOpen = false },
        )
    }
    if (confirmDiscard) {
        EditorConfirmDialog(
            title = stringResource(R.string.personalities_editor_discard_title),
            body = stringResource(R.string.personalities_editor_discard_body),
            confirmLabel = stringResource(R.string.personalities_editor_discard_confirm),
            dismissLabel = stringResource(R.string.personalities_editor_keep_editing),
            onConfirm = {
                confirmDiscard = false
                onClose()
            },
            onDismiss = { confirmDiscard = false },
        )
    }
    if (confirmReset) {
        EditorConfirmDialog(
            title = stringResource(R.string.personalities_editor_reset_title),
            body = stringResource(R.string.personalities_editor_reset_body),
            confirmLabel = stringResource(R.string.personalities_editor_reset_confirm),
            dismissLabel = stringResource(R.string.personalities_cancel),
            onConfirm = {
                confirmReset = false
                actions.resetToDefault()
            },
            onDismiss = { confirmReset = false },
        )
    }
}

@Composable
private fun EditorForm(
    state: PersonalityEditorUiState,
    actions: PersonalityEditorActions,
    onMoreIcons: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    iconModifier: Modifier = Modifier,
) {
    val draft = state.draft
    // Errors show only once the user has typed in a field and left it invalid, never on a fresh form.
    var nameTouched by rememberSaveable { mutableStateOf(false) }
    var promptTouched by rememberSaveable { mutableStateOf(false) }
    val sample = stringResource(R.string.personalities_editor_sample_text)
    val scroll = rememberScrollState()
    // Save is in the top bar, so a failed save scrolls back up to where the form says so.
    LaunchedEffect(state.writeFailed) {
        if (state.writeFailed) scroll.animateScrollTo(0)
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = RewriteDimens.gutter, vertical = RewriteDimens.space16),
        verticalArrangement = Arrangement.spacedBy(RewriteDimens.space24),
    ) {
        if (state.writeFailed) {
            FieldHelp(
                text = stringResource(R.string.personalities_editor_write_failed),
                isError = true,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
        }
        IconPickerRow(
            icon = draft.icon,
            savedIcon = state.baseline.icon,
            onIconChange = actions::setIcon,
            onMoreIcons = onMoreIcons,
            selectedIconModifier = iconModifier,
        )
        Column(verticalArrangement = Arrangement.spacedBy(RewriteDimens.space4)) {
            val nameError = nameTouched && !draft.nameValid
            RewriteTextField(
                value = draft.name,
                onValueChange = {
                    nameTouched = true
                    actions.setName(it)
                },
                label = stringResource(R.string.personalities_editor_name),
                isError = nameError,
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (nameError) {
                    FieldHelp(
                        text = stringResource(R.string.personalities_editor_name_required),
                        isError = true,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                Text(
                    text = stringResource(R.string.personalities_editor_name_count, draft.name.length, EditorDraft.MAX_NAME_LENGTH),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = RewriteDimens.space16),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(RewriteDimens.space4)) {
            val promptError = promptTouched && !draft.promptValid
            PromptField(
                value = draft.prompt,
                onValueChange = {
                    promptTouched = true
                    actions.setPrompt(it)
                },
                placeholder = stringResource(R.string.personalities_editor_prompt_placeholder),
                isError = promptError,
                modifier = Modifier.fillMaxWidth(),
            )
            FieldHelp(
                text = stringResource(if (promptError) R.string.personalities_editor_prompt_required else R.string.personalities_editor_prompt_help),
                isError = promptError,
            )
        }
        ModelOverrideFields(state = state, actions = actions)
        SampleTestSection(sample = sample, test = state.test, canTest = state.canTest, onTest = { actions.testOnSample(sample) })
        if (state.builtIn) {
            RewriteButton(
                text = stringResource(R.string.personalities_editor_reset),
                onClick = onReset,
                variant = RewriteButtonVariant.Danger,
                leadingIcon = R.drawable.ic_restart_alt,
            )
        }
    }
}

@Composable
private fun EditorTopBar(title: String, saveEnabled: Boolean, onBack: () -> Unit, onSave: () -> Unit) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .heightIn(min = TOP_BAR_HEIGHT)
            .padding(start = RewriteDimens.space4, end = RewriteDimens.gutter),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RewriteIconButton(
            iconRes = R.drawable.ic_arrow_back,
            contentDescription = stringResource(R.string.personalities_editor_back),
            onClick = onBack,
            // The bundled arrow does not auto-mirror.
            modifier = Modifier.graphicsLayer { scaleX = if (rtl) -1f else 1f },
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        RewriteButton(text = stringResource(R.string.personalities_editor_save), onClick = onSave, enabled = saveEnabled)
    }
}

@Composable
private fun EditorConfirmDialog(
    title: String,
    body: String,
    confirmLabel: String,
    dismissLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RewriteShapes.lg,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { RewriteButton(text = confirmLabel, onClick = onConfirm, variant = RewriteButtonVariant.Danger) },
        dismissButton = { RewriteButton(text = dismissLabel, onClick = onDismiss, variant = RewriteButtonVariant.Text) },
    )
}

private val TOP_BAR_HEIGHT = 64.dp

/** No-op actions for previews. */
private val previewActions = object : PersonalityEditorActions {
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

private val previewState = PersonalityEditorUiState(
    loading = false,
    isNew = false,
    builtIn = true,
    draft = EditorDraft.from(DefaultPersonalities.plainEnglish).copy(providerOverride = Provider.ANTHROPIC, modelOverride = "claude-sonnet-5-5"),
    baseline = EditorDraft.from(DefaultPersonalities.plainEnglish),
    modelsByProvider = mapOf(Provider.ANTHROPIC to listOf("claude-haiku-5-5", "claude-opus-5-5", "claude-sonnet-5-5")),
    test = SampleTest.Done("The meeting tomorrow is at 3 PM, not 10 AM. Many people cannot come in the morning. Please bring your slides.", "Claude Sonnet 5.5"),
)

@Composable
private fun EditorPreview(themeMode: ThemeMode) {
    RewriteTheme(themeMode = themeMode) { PersonalityEditorContent(previewState, previewActions, onClose = {}) }
}

@Preview(name = "Editor, light", showBackground = true, widthDp = 360, heightDp = 1400)
@Composable
private fun EditorLightPreview() = EditorPreview(ThemeMode.LIGHT)

@Preview(name = "Editor, dark", showBackground = true, widthDp = 360, heightDp = 1400)
@Composable
private fun EditorDarkPreview() = EditorPreview(ThemeMode.DARK)
