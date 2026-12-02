package com.sanjeevnode.droid_rewrite.presentation.personalities

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.presentation.common.rewriteViewModel
import com.sanjeevnode.droid_rewrite.presentation.components.PersonalityCard
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButton
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButtonVariant
import com.sanjeevnode.droid_rewrite.presentation.components.SkeletonRow
import com.sanjeevnode.droid_rewrite.presentation.components.rememberHaptics
import com.sanjeevnode.droid_rewrite.presentation.navigation.EditorSharedKey
import com.sanjeevnode.droid_rewrite.presentation.navigation.editorSharedBounds
import com.sanjeevnode.droid_rewrite.presentation.navigation.editorSharedIcon
import com.sanjeevnode.droid_rewrite.presentation.navigation.rememberEditorIconTransition
import com.sanjeevnode.droid_rewrite.presentation.navigation.rememberEditorSharedTransition
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * The Personalities tab: every personality as a card. Tap makes one active; long-press and drag reorders
 * (TalkBack users get "Move up" and "Move down" actions); the ⋮ menu edits, duplicates, deletes or resets.
 * [onOpenEditor] opens the editor for an id, or for a new personality with null.
 */
@Composable
fun PersonalitiesScreen(onOpenEditor: (personalityId: String?) -> Unit, modifier: Modifier = Modifier) {
    val viewModel = rewriteViewModel { c -> PersonalitiesViewModel(c.personalityRepository, c.settingsRepository, c.deletePersonality) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val writeFailed = stringResource(R.string.personalities_write_failed)
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                PersonalitiesEffect.WriteFailed -> {
                    haptics.reject()
                    Toast.makeText(context, writeFailed, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    PersonalitiesContent(state = state, actions = viewModel, onOpenEditor = onOpenEditor, modifier = modifier)
}

/** The stateless Personalities screen, for previews and tests. */
@Composable
fun PersonalitiesContent(
    state: PersonalitiesUiState,
    actions: PersonalitiesActions,
    onOpenEditor: (personalityId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
    ) {
        Column(Modifier.fillMaxSize()) {
            PersonalitiesHeader()
            if (state.loading) {
                SkeletonRow(contentDescription = stringResource(R.string.personalities_loading))
                repeat(SKELETON_ROWS - 1) { SkeletonRow() }
            } else {
                PersonalityList(state, actions, onOpenEditor)
            }
        }
        // The content-slot overload: the text-and-icon one hides its label from TalkBack.
        ExtendedFloatingActionButton(
            onClick = { onOpenEditor(null) },
            shape = RewriteShapes.sm,
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(RewriteDimens.gutter)
                .editorSharedBounds(rememberEditorSharedTransition(EditorSharedKey(null))),
        ) {
            Icon(painterResource(R.drawable.ic_add), contentDescription = null)
            Spacer(Modifier.width(RewriteDimens.space12))
            Text(stringResource(R.string.personalities_new))
        }
    }
    state.confirmation?.let { ConfirmationDialog(it, actions) }
}

@Composable
private fun PersonalitiesHeader() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .padding(start = RewriteDimens.gutter, end = RewriteDimens.gutter, top = RewriteDimens.space16, bottom = RewriteDimens.space8),
        verticalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
    ) {
        Text(
            text = stringResource(R.string.personalities_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.personalities_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun PersonalityList(state: PersonalitiesUiState, actions: PersonalitiesActions, onOpenEditor: (String?) -> Unit) {
    val haptics = rememberHaptics()
    // The order shown while (and right after) the user drags: the library needs each move applied at once, and the
    // repository's copy only catches up once the drop is saved. Any later change from the repository wins.
    var dragOrder by remember { mutableStateOf<List<String>?>(null) }
    var dragging by remember { mutableStateOf(false) }
    val shown = dragOrder?.let { order -> state.personalities.orderedBy(order) { it.id } } ?: state.personalities
    val currentShown by rememberUpdatedState(shown)
    val saved by rememberUpdatedState(state.personalities)
    LaunchedEffect(state.personalities) {
        if (!dragging) dragOrder = null
    }
    val onDrop = {
        dragging = false
        val order = dragOrder
        if (order != null && order != saved.map { it.id }) actions.reorder(order) else dragOrder = null
    }

    val listState = rememberLazyListState()
    val reorderState = rememberReorderableLazyListState(listState) { from, to ->
        val ids = currentShown.map { it.id }
        val fromIndex = ids.indexOf(from.key)
        val toIndex = ids.indexOf(to.key)
        if (fromIndex >= 0 && toIndex >= 0) {
            dragOrder = ids.moved(fromIndex, toIndex)
            haptics.tick()
        }
    }
    val moveUp = stringResource(R.string.personalities_move_up)
    val moveDown = stringResource(R.string.personalities_move_down)

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = RewriteDimens.gutter,
            end = RewriteDimens.gutter,
            top = RewriteDimens.space8,
            bottom = FAB_CLEARANCE,
        ),
        verticalArrangement = Arrangement.spacedBy(RewriteDimens.space12),
    ) {
        itemsIndexed(shown, key = { _, personality -> personality.id }) { index, personality ->
            val accessibilityMoves = buildList {
                if (index > 0) {
                    add(
                        CustomAccessibilityAction(moveUp) {
                            actions.moveUp(personality.id)
                            true
                        },
                    )
                }
                if (index < shown.lastIndex) {
                    add(
                        CustomAccessibilityAction(moveDown) {
                            actions.moveDown(personality.id)
                            true
                        },
                    )
                }
            }
            ReorderableItem(reorderState, key = personality.id) { isDragging ->
                PersonalityCard(
                    personality = personality,
                    active = personality.id == state.activeId,
                    onClick = {
                        haptics.tick()
                        actions.activate(personality.id)
                    },
                    onEdit = { onOpenEditor(personality.id) },
                    onDuplicate = { actions.duplicate(personality.id) },
                    onDelete = { actions.requestDelete(personality.id) },
                    onReset = { actions.requestReset(personality.id) },
                    lifted = isDragging,
                    iconModifier = Modifier.editorSharedIcon(rememberEditorIconTransition(personality.id)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .editorSharedBounds(rememberEditorSharedTransition(EditorSharedKey(personality.id)))
                        .longPressDraggableHandle(
                            onDragStarted = {
                                dragging = true
                                haptics.tick()
                            },
                            onDragStopped = onDrop,
                        )
                        .semantics { customActions = accessibilityMoves },
                )
            }
        }
    }
}

@Composable
private fun ConfirmationDialog(confirmation: PersonalityConfirmation, actions: PersonalitiesActions) {
    val (title, body, confirmLabel) = when (confirmation) {
        is PersonalityConfirmation.Delete -> Triple(
            stringResource(R.string.personalities_delete_title, confirmation.personality.name),
            stringResource(R.string.personalities_delete_body),
            stringResource(R.string.personalities_delete_confirm),
        )
        is PersonalityConfirmation.Reset -> Triple(
            stringResource(R.string.personalities_reset_title, confirmation.personality.name),
            stringResource(R.string.personalities_reset_body),
            stringResource(R.string.personalities_reset_confirm),
        )
    }
    AlertDialog(
        onDismissRequest = actions::dismissConfirmation,
        shape = RewriteShapes.lg,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { RewriteButton(text = confirmLabel, onClick = actions::confirm, variant = RewriteButtonVariant.Danger) },
        dismissButton = {
            RewriteButton(
                text = stringResource(R.string.personalities_cancel),
                onClick = actions::dismissConfirmation,
                variant = RewriteButtonVariant.Text,
            )
        },
    )
}

/** Room under the last card for the extended button (56dp) and its 16dp margins. */
private val FAB_CLEARANCE = 56.dp + RewriteDimens.gutter * 2 + RewriteDimens.space8
private const val SKELETON_ROWS = 4

/** No-op actions for previews. */
private val previewActions = object : PersonalitiesActions {
    override fun activate(id: String) = Unit
    override fun reorder(orderedIds: List<String>) = Unit
    override fun moveUp(id: String) = Unit
    override fun moveDown(id: String) = Unit
    override fun duplicate(id: String) = Unit
    override fun requestDelete(id: String) = Unit
    override fun requestReset(id: String) = Unit
    override fun confirm() = Unit
    override fun dismissConfirmation() = Unit
}

private val previewState = PersonalitiesUiState(loading = false, personalities = DefaultPersonalities.initial)

@Composable
private fun PersonalitiesPreview(themeMode: ThemeMode, personalities: List<Personality>) {
    RewriteTheme(themeMode = themeMode) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            PersonalitiesContent(previewState.copy(personalities = personalities), previewActions, onOpenEditor = {})
        }
    }
}

@Preview(name = "Personalities, light", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun PersonalitiesLightPreview() = PersonalitiesPreview(ThemeMode.LIGHT, DefaultPersonalities.initial)

@Preview(name = "Personalities, dark", showBackground = true, widthDp = 360, heightDp = 800)
@Composable
private fun PersonalitiesDarkPreview() = PersonalitiesPreview(ThemeMode.DARK, DefaultPersonalities.initial)
