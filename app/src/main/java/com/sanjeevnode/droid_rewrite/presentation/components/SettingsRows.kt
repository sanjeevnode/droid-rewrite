package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteAlpha
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens

/** A settings group title: `titleSmall` in `primary`, marked as a heading for TalkBack. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = RewriteDimens.gutter,
                end = RewriteDimens.gutter,
                top = RewriteDimens.space24,
                bottom = RewriteDimens.space8,
            )
            .semantics { heading() },
    )
}

/** An on/off setting. The whole row toggles (it carries the [Role.Switch] semantics), not just the switch. */
@Composable
fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
) {
    SettingsRowLayout(
        title = title,
        summary = summary,
        icon = icon,
        enabled = enabled,
        modifier = modifier.toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            interactionSource = null,
            indication = StateLayerIndication(MaterialTheme.colorScheme.onSurface),
            onValueChange = onCheckedChange,
        ),
    ) {
        RewriteSwitch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** A setting with a current [value] shown under its title; tapping opens a picker ([onClick]). */
@Composable
fun SettingsValueRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
) {
    SettingsRowLayout(
        title = title,
        summary = value,
        icon = icon,
        enabled = enabled,
        modifier = modifier.settingsClickable(
            enabled = enabled,
            onClickLabel = null,
            stateLayer = MaterialTheme.colorScheme.onSurface,
            onClick = onClick,
        ),
    )
}

/**
 * A row that does something when tapped, for example "Clear history". [destructive] colours the title and
 * icon with `error`; keep the icon so the meaning never rests on colour alone.
 */
@Composable
fun SettingsActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    @DrawableRes icon: Int? = null,
    destructive: Boolean = false,
    enabled: Boolean = true,
) {
    SettingsRowLayout(
        title = title,
        summary = summary,
        icon = icon,
        enabled = enabled,
        accent = if (destructive) MaterialTheme.colorScheme.error else null,
        modifier = modifier.settingsClickable(
            enabled = enabled,
            onClickLabel = null,
            stateLayer = MaterialTheme.colorScheme.onSurface,
            onClick = onClick,
        ),
    )
}

/**
 * A row that opens [url] in the browser through [onOpenUrl] (the caller owns the intent). [summary]
 * defaults to the address without its scheme. An "open in new" mark shows it leaves the app.
 */
@Composable
fun SettingsLinkRow(
    title: String,
    url: String,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = displayUrl(url),
    @DrawableRes icon: Int? = null,
) {
    SettingsRowLayout(
        title = title,
        summary = summary,
        icon = icon,
        enabled = true,
        modifier = modifier.settingsClickable(
            enabled = true,
            onClickLabel = stringResource(R.string.components_open_in_browser),
            stateLayer = MaterialTheme.colorScheme.onSurface,
            onClick = { onOpenUrl(url) },
        ),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_open_in_new),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(RewriteDimens.iconSmall),
        )
    }
}

/** "https://github.com/sanjeevnode/" becomes "github.com/sanjeevnode". */
internal fun displayUrl(url: String): String = url.substringAfter("://").removePrefix("www.").trimEnd('/')

private fun Modifier.settingsClickable(enabled: Boolean, onClickLabel: String?, stateLayer: Color, onClick: () -> Unit): Modifier =
    clickable(
        enabled = enabled,
        onClickLabel = onClickLabel,
        role = Role.Button,
        interactionSource = null,
        indication = StateLayerIndication(stateLayer),
        onClick = onClick,
    )

@Composable
private fun SettingsRowLayout(
    title: String,
    summary: String?,
    @DrawableRes icon: Int?,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    accent: Color? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = ROW_MIN_HEIGHT)
            .padding(horizontal = RewriteDimens.gutter, vertical = RewriteDimens.space12)
            .alpha(if (enabled) 1f else RewriteAlpha.DISABLED),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = accent ?: scheme.onSurfaceVariant,
                modifier = Modifier.size(RewriteDimens.icon),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RewriteDimens.space2)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = accent ?: scheme.onSurface)
            if (summary != null) {
                Text(summary, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
        trailing?.invoke(this)
    }
}

private val ROW_MIN_HEIGHT = 56.dp

@ThemePreviews
@Composable
private fun SettingsRowsPreview() = PreviewSurface {
    var history by remember { mutableStateOf(true) }
    Column {
        SectionHeader("Rewriting")
        SettingsSwitchRow("Keep history", history, { history = it }, summary = "Your last 20 rewrites, on this device only.", icon = R.drawable.ic_history)
        SettingsValueRow("Timeout", "30 seconds", onClick = {}, icon = R.drawable.ic_schedule)
        SettingsActionRow("Clear history", onClick = {}, icon = R.drawable.ic_delete_sweep, destructive = true)
        SettingsLinkRow("Source code", "https://github.com/sanjeevnode/droid-rewrite", onOpenUrl = {}, icon = R.drawable.ic_code)
    }
}
