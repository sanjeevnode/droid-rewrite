package com.sanjeevnode.droid_rewrite.presentation.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.presentation.common.PlaygroundTextField
import com.sanjeevnode.droid_rewrite.presentation.common.withArticle
import com.sanjeevnode.droid_rewrite.presentation.components.ApiKeyField
import com.sanjeevnode.droid_rewrite.presentation.components.ModelDropdown
import com.sanjeevnode.droid_rewrite.presentation.components.ProviderSeal
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButton
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButtonVariant
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteCheck
import com.sanjeevnode.droid_rewrite.presentation.components.StateLayerIndication
import com.sanjeevnode.droid_rewrite.presentation.components.TileSize
import com.sanjeevnode.droid_rewrite.presentation.components.effectsSpec
import com.sanjeevnode.droid_rewrite.presentation.components.spatialSpec
import com.sanjeevnode.droid_rewrite.presentation.settings.ErrorCopies
import com.sanjeevnode.droid_rewrite.presentation.settings.ExternalLink
import com.sanjeevnode.droid_rewrite.presentation.settings.KeyTestState
import com.sanjeevnode.droid_rewrite.presentation.settings.getKeyLabel
import com.sanjeevnode.droid_rewrite.presentation.settings.text
import com.sanjeevnode.droid_rewrite.presentation.settings.toApiKeyStatus
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/** A scrolling page body with the gutter and the step title as a heading. */
@Composable
private fun StepPage(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = RewriteDimens.gutter, vertical = RewriteDimens.space8),
        verticalArrangement = Arrangement.spacedBy(RewriteDimens.space16),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.semantics { heading() },
        )
        content()
    }
}

/** Step 1: the looping demo and what Rewrite does. */
@Composable
internal fun WelcomeStep() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = RewriteDimens.gutter, vertical = RewriteDimens.space8),
        verticalArrangement = Arrangement.spacedBy(RewriteDimens.space12),
    ) {
        WelcomeHero()
        Text(
            text = stringResource(R.string.onboarding_welcome_title),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier
                .padding(top = RewriteDimens.space16)
                .semantics { heading() },
        )
        Text(
            text = stringResource(R.string.onboarding_welcome_body),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Step 2: pick a provider, paste its key, test it and choose a model. A key and a model are optional here. */
@Composable
internal fun ProviderStep(state: OnboardingUiState, actions: OnboardingActions) {
    val provider = state.selectedProvider
    var revealed by rememberSaveable { mutableStateOf(false) }
    StepPage(title = stringResource(R.string.onboarding_provider_title)) {
        Column(
            modifier = Modifier.selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(RewriteDimens.space12),
        ) {
            Provider.entries.forEach { option ->
                ProviderOption(option, selected = option == provider, onSelect = { actions.selectProvider(option) })
            }
        }
        ApiKeyField(
            value = state.keyDraft,
            onValueChange = actions::onKeyChange,
            label = stringResource(R.string.onboarding_key_label, provider.displayName),
            revealed = revealed,
            onToggleReveal = { revealed = !revealed },
            status = state.keyTest.toApiKeyStatus(provider),
            onPaste = actions::pasteKey,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = RewriteDimens.space8),
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            ExternalLink(
                text = stringResource(getKeyLabel(provider), provider.displayName),
                onClick = { actions.openUrl(provider.keyPageUrl) },
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KeyTestMark(state.keyTest)
                RewriteButton(
                    text = stringResource(R.string.settings_test_key),
                    onClick = actions::testKey,
                    variant = RewriteButtonVariant.Tonal,
                    leadingIcon = R.drawable.ic_key,
                    enabled = state.canTestKey,
                )
            }
        }
        if (state.showsSavedKey) {
            Text(
                text = stringResource(R.string.onboarding_key_saved, provider.displayName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.keyDraft.isNotBlank() && state.keyTest == KeyTestState.Idle) {
            // Only a tested key is saved; say so before the user moves on with an untested one.
            Text(
                text = stringResource(R.string.settings_key_unsaved),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.showModelPicker) ModelPicker(state, actions)
        Text(
            text = stringResource(R.string.onboarding_key_privacy, provider.company),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The model of a provider whose key just worked: the live list with the app's suggestion tagged and one tap
 * away. The user picks; Next works without a model too (Home asks for it later).
 */
@Composable
private fun ModelPicker(state: OnboardingUiState, actions: OnboardingActions) {
    val provider = state.selectedProvider
    Column(verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8)) {
        ModelDropdown(
            models = state.models,
            selected = state.selectedModel,
            onSelect = actions::selectModel,
            loading = provider in state.modelsLoading,
            onRefresh = actions::refreshModels,
            error = state.modelErrors[provider]?.let { ErrorCopies.models(it.cause, provider).text() },
            label = stringResource(R.string.onboarding_model_label, provider.displayName),
            suggested = state.suggestedModel,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = stringResource(R.string.onboarding_model_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A large selectable provider card: `primaryContainer` with a 2dp `primary` edge and a check when selected. */
@Composable
private fun ProviderOption(provider: Provider, selected: Boolean, onSelect: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val content = if (selected) scheme.onPrimaryContainer else scheme.onSurface
    val note = if (provider == Provider.GEMINI) R.string.onboarding_gemini_note else R.string.onboarding_paid_note
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RewriteShapes.lg)
            .background(if (selected) scheme.primaryContainer else Color.Transparent)
            .border(
                width = if (selected) SELECTED_EDGE else 1.dp,
                color = if (selected) scheme.primary else scheme.outlineVariant,
                shape = RewriteShapes.lg,
            )
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                interactionSource = null,
                indication = StateLayerIndication(content),
                onClick = onSelect,
            )
            .padding(RewriteDimens.space16),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProviderSeal(provider, size = TileSize.Large)
        Column(Modifier.weight(1f)) {
            Text(provider.displayName, style = MaterialTheme.typography.titleMedium, color = content)
            Text(
                text = stringResource(note),
                style = MaterialTheme.typography.bodyMedium,
                color = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
            )
        }
        RewriteCheck(checked = selected)
    }
}

/**
 * A small mark beside "Test key" that pops in when a test ends: a check on `successContainer` or an error mark
 * on `errorContainer`. Decorative: the key field's status line says the same in words (a live region).
 */
@Composable
private fun KeyTestMark(test: KeyTestState) {
    val spatial = spatialSpec<Float>()
    val effects = effectsSpec<Float>()
    val outcome = when (test) {
        is KeyTestState.Valid -> true
        is KeyTestState.Invalid -> false
        else -> null
    }
    AnimatedContent(
        targetState = outcome,
        transitionSpec = { (scaleIn(spatial, initialScale = MARK_START_SCALE) + fadeIn(effects)) togetherWith fadeOut(effects) },
        label = "keyTestMark",
    ) { passed ->
        if (passed != null) {
            val brand = RewriteTheme.colors
            val scheme = MaterialTheme.colorScheme
            Box(
                modifier = Modifier
                    .size(MARK_SIZE)
                    .clip(RewriteShapes.xs)
                    .background(if (passed) brand.successContainer else scheme.errorContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(if (passed) R.drawable.ic_check else R.drawable.ic_error),
                    contentDescription = null,
                    tint = if (passed) brand.onSuccessContainer else scheme.onErrorContainer,
                    modifier = Modifier.size(RewriteDimens.iconSmall),
                )
            }
        }
    }
}

/**
 * Step 3: a real text field with a wordy sample, how to rewrite it, and where else the menu item can hide. When
 * the rewrite would fail before it starts (no key, no model), a note says so first, with [onFixSetup] one tap away.
 */
@Composable
internal fun TryItStep(state: OnboardingUiState, actions: OnboardingActions, onFixSetup: () -> Unit = actions::fixSetup) {
    StepPage(title = stringResource(R.string.onboarding_try_title)) {
        state.tryItBlocker?.let { SetupNote(it, onFixSetup) }
        PlaygroundTextField(
            text = state.tryItText,
            onTextChange = actions::onTryItTextChange,
            hint = stringResource(R.string.onboarding_try_hint),
            contentDescription = stringResource(R.string.onboarding_try_field),
        )
        Column(verticalArrangement = Arrangement.spacedBy(RewriteDimens.space12)) {
            NumberedStep(1, stringResource(R.string.onboarding_try_step_select))
            NumberedStep(2, stringResource(R.string.onboarding_try_step_tap))
        }
        TipCard()
    }
}

/** What "Try it" still needs (a key or a model) and the button that goes back to the provider step for it. */
@Composable
private fun SetupNote(blocker: TryItBlocker, onFix: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val provider = blocker.provider
    val (message, action) = when (blocker) {
        is TryItBlocker.NoKey ->
            withArticle(provider, R.string.onboarding_try_no_key_a, R.string.onboarding_try_no_key_an) to R.string.onboarding_try_add_key
        is TryItBlocker.NoModel ->
            withArticle(provider, R.string.onboarding_try_no_model_a, R.string.onboarding_try_no_model_an) to R.string.onboarding_try_choose_model
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RewriteShapes.lg)
            .background(scheme.surfaceContainer)
            .padding(RewriteDimens.space16),
        verticalArrangement = Arrangement.spacedBy(RewriteDimens.space12),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space12)) {
            Icon(
                painter = painterResource(R.drawable.ic_info),
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = RewriteDimens.space2)
                    .size(RewriteDimens.iconSmall),
            )
            Text(
                text = stringResource(message, provider.displayName),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
        RewriteButton(
            text = stringResource(action),
            onClick = onFix,
            variant = RewriteButtonVariant.Tonal,
            leadingIcon = if (blocker is TryItBlocker.NoKey) R.drawable.ic_key else null,
        )
    }
}

@Composable
private fun NumberedStep(number: Int, text: String) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space12),
    ) {
        Box(
            modifier = Modifier
                .sizeIn(minWidth = NUMBER_SIZE, minHeight = NUMBER_SIZE)
                .clip(RewriteShapes.xs)
                .background(scheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Text(number.toString(), style = MaterialTheme.typography.titleSmall, color = scheme.onSecondaryContainer)
        }
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun TipCard() {
    val scheme = MaterialTheme.colorScheme
    val title = stringResource(R.string.onboarding_tip_title)
    val body = stringResource(R.string.onboarding_tip_body)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RewriteShapes.lg)
            .background(scheme.surfaceContainer)
            .padding(RewriteDimens.space16),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space12),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_more_vert),
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier
                .padding(top = RewriteDimens.space2)
                .size(RewriteDimens.iconSmall),
        )
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Medium, color = scheme.onSurface)) { append(title) }
                append(" ")
                append(body)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = scheme.onSurfaceVariant,
        )
    }
}

private val SELECTED_EDGE = 2.dp
private val MARK_SIZE = 32.dp
private val NUMBER_SIZE = 24.dp
private const val MARK_START_SCALE = 0.4f
