package com.sanjeevnode.droid_rewrite.presentation.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteSegmentedToggle
import com.sanjeevnode.droid_rewrite.presentation.components.SettingsActionRow
import com.sanjeevnode.droid_rewrite.presentation.components.SettingsSwitchRow
import com.sanjeevnode.droid_rewrite.presentation.components.SettingsValueRow
import com.sanjeevnode.droid_rewrite.presentation.components.rememberHaptics
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes

/** Ask each time, Auto-replace, Keep history, Timeout and Clear history. */
@Composable
internal fun BehaviorSection(state: SettingsUiState, actions: SettingsActions) {
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    Column {
        SettingsSwitchRow(
            title = stringResource(R.string.settings_ask_each_time),
            checked = state.askEachTime,
            onCheckedChange = actions::setAskEachTime,
            summary = stringResource(R.string.settings_ask_each_time_summary),
            icon = R.drawable.ic_theater_comedy,
        )
        SettingsSwitchRow(
            title = stringResource(R.string.settings_auto_replace),
            checked = state.autoReplace,
            onCheckedChange = actions::setAutoReplace,
            summary = stringResource(R.string.settings_auto_replace_summary),
            icon = R.drawable.ic_bolt,
        )
        SettingsSwitchRow(
            title = stringResource(R.string.settings_keep_history),
            checked = state.historyEnabled,
            onCheckedChange = actions::setHistoryEnabled,
            summary = stringResource(R.string.settings_keep_history_summary),
            icon = R.drawable.ic_history,
        )
        TimeoutRow(seconds = state.timeoutSeconds, choices = state.timeoutChoices, onSelect = actions::setTimeout)
        SettingsActionRow(
            title = stringResource(R.string.settings_clear_history),
            onClick = { confirmClear = true },
            summary = if (state.historyEmpty) stringResource(R.string.settings_clear_history_empty) else null,
            icon = R.drawable.ic_delete_sweep,
            destructive = true,
            enabled = !state.historyEmpty,
        )
    }
    if (confirmClear) {
        ConfirmDialog(
            title = stringResource(R.string.settings_clear_history_title),
            body = stringResource(R.string.settings_clear_history_body),
            confirmLabel = stringResource(R.string.settings_clear),
            onConfirm = actions::clearHistory,
            onDismiss = { confirmClear = false },
        )
    }
}

/** The timeout as a value row; tapping it opens a menu of the allowed choices. */
@Composable
private fun TimeoutRow(seconds: Int, choices: List<Int>, onSelect: (Int) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box {
        SettingsValueRow(
            title = stringResource(R.string.settings_timeout),
            value = pluralStringResource(R.plurals.settings_timeout_value, seconds, seconds),
            onClick = { open = true },
            icon = R.drawable.ic_schedule,
        )
        DropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
            offset = DpOffset(RewriteDimens.space48 + RewriteDimens.space8, 0.dp),
            shape = RewriteShapes.sm,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            choices.forEach { choice ->
                val isCurrent = choice == seconds
                DropdownMenuItem(
                    text = { Text(pluralStringResource(R.plurals.settings_timeout_value, choice, choice)) },
                    onClick = {
                        open = false
                        onSelect(choice)
                    },
                    trailingIcon = if (isCurrent) {
                        { Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                    } else {
                        null
                    },
                    modifier = Modifier.semantics { selected = isCurrent },
                )
            }
        }
    }
}

/** Theme (System, Light, Dark) and, on Android 12+, Match wallpaper colours. */
@Composable
internal fun AppearanceSection(state: SettingsUiState, actions: SettingsActions, showWallpaperColors: Boolean) {
    val haptics = rememberHaptics()
    Column {
        // Laid out like a settings row (icon, then title), so it lines up with the rows around it.
        Row(
            modifier = Modifier.padding(horizontal = RewriteDimens.gutter, vertical = RewriteDimens.space12),
            horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space16),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_brightness_auto),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(RewriteDimens.icon),
            )
            Text(text = stringResource(R.string.settings_theme), style = MaterialTheme.typography.bodyLarge)
        }
        RewriteSegmentedToggle(
            options = listOf(
                stringResource(R.string.settings_theme_system),
                stringResource(R.string.settings_theme_light),
                stringResource(R.string.settings_theme_dark),
            ),
            selectedIndex = THEME_ORDER.indexOf(state.themeMode),
            onSelect = { index ->
                val mode = THEME_ORDER[index]
                if (mode != state.themeMode) {
                    haptics.tick()
                    actions.setThemeMode(mode)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = RewriteDimens.gutter, end = RewriteDimens.gutter, bottom = RewriteDimens.space8),
            icons = THEME_ORDER.map(::themeIcon),
        )
        if (showWallpaperColors) {
            SettingsSwitchRow(
                title = stringResource(R.string.settings_match_wallpaper),
                checked = state.matchWallpaperColors,
                onCheckedChange = actions::setMatchWallpaperColors,
                summary = stringResource(R.string.settings_match_wallpaper_summary),
                icon = R.drawable.ic_palette,
            )
        }
    }
}

private val THEME_ORDER = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK)

/** The icon beside a theme choice in the toggle. */
@DrawableRes
internal fun themeIcon(mode: ThemeMode): Int = when (mode) {
    ThemeMode.SYSTEM -> R.drawable.ic_brightness_auto
    ThemeMode.LIGHT -> R.drawable.ic_light_mode
    ThemeMode.DARK -> R.drawable.ic_dark_mode
}
