package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/** Where testing an API key stands, as shown under [ApiKeyField]. */
@Immutable
sealed interface ApiKeyStatus {
    /** Not tested yet: the helper text shows. */
    data object Idle : ApiKeyStatus

    /** A test call is running. */
    data object Testing : ApiKeyStatus

    /** The key works and listed [modelCount] models. */
    data class Valid(val modelCount: Int) : ApiKeyStatus

    /** The key failed; [message] says what happened and what to do. */
    data class Invalid(val message: String) : ApiKeyStatus
}

/**
 * The API key field: masked by default, monospace, with a Paste chip while empty and a show/hide toggle
 * once filled. The border and the status line under it take the colour of [status] (success, error, or
 * `primary` while testing); the status line is a polite live region so TalkBack announces the result.
 * [helperText] (for example where the key is sent) shows under the status.
 */
@Composable
fun ApiKeyField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    revealed: Boolean,
    onToggleReveal: () -> Unit,
    status: ApiKeyStatus,
    onPaste: () -> Unit,
    modifier: Modifier = Modifier,
    helperText: String? = null,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val statusColor: Color? = when (status) {
        ApiKeyStatus.Idle -> null
        ApiKeyStatus.Testing -> scheme.primary
        is ApiKeyStatus.Valid -> RewriteTheme.colors.success
        is ApiKeyStatus.Invalid -> scheme.error
    }
    val colors = if (statusColor == null) {
        rewriteTextFieldColors()
    } else {
        OutlinedTextFieldDefaults.colors(
            focusedBorderColor = statusColor,
            unfocusedBorderColor = statusColor,
            focusedLabelColor = statusColor,
            unfocusedLabelColor = statusColor,
            cursorColor = scheme.primary,
            errorBorderColor = statusColor,
            errorLabelColor = statusColor,
        )
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Monospace),
        label = { Text(label) },
        trailingIcon = {
            if (value.isEmpty()) {
                PasteChip(onPaste, enabled)
            } else {
                RewriteIconButton(
                    iconRes = if (revealed) R.drawable.ic_visibility_off else R.drawable.ic_visibility,
                    contentDescription = stringResource(if (revealed) R.string.components_hide_key else R.string.components_show_key),
                    onClick = onToggleReveal,
                    enabled = enabled,
                )
            }
        },
        supportingText = if (status == ApiKeyStatus.Idle && helperText == null) {
            null
        } else {
            { KeyStatusLines(status, statusColor, helperText) }
        },
        isError = status is ApiKeyStatus.Invalid,
        visualTransformation = keyMask(revealed),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            autoCorrectEnabled = false,
            imeAction = ImeAction.Done,
        ),
        singleLine = true,
        shape = RewriteShapes.sm,
        colors = colors,
    )
}

/**
 * Masks the key unless [revealed]. String-valued fields still take a VisualTransformation; the state-based
 * SecureTextField would force every screen to hoist a TextFieldState instead of a plain string.
 */
@Suppress("DEPRECATION")
private fun keyMask(revealed: Boolean): VisualTransformation =
    if (revealed) VisualTransformation.None else PasswordVisualTransformation()

@Composable
private fun KeyStatusLines(status: ApiKeyStatus, statusColor: Color?, helperText: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(RewriteDimens.space4)) {
        val line: Pair<Int?, String>? = when (status) {
            ApiKeyStatus.Idle -> null
            ApiKeyStatus.Testing -> null to stringResource(R.string.components_testing_key)
            is ApiKeyStatus.Valid -> R.drawable.ic_check_circle to
                pluralStringResource(R.plurals.components_key_valid, status.modelCount, status.modelCount)
            is ApiKeyStatus.Invalid -> R.drawable.ic_error to status.message
        }
        if (status == ApiKeyStatus.Testing) RewriteLinearProgress(Modifier.fillMaxWidth())
        if (line != null && statusColor != null) {
            StatusLine(icon = line.first, text = line.second, color = statusColor)
        }
        if (helperText != null) Text(helperText)
    }
}

@Composable
private fun StatusLine(@DrawableRes icon: Int?, text: String, color: Color) {
    Row(
        modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = color, modifier = Modifier.size(RewriteDimens.iconSmall))
        }
        Text(text = text, color = color)
    }
}

@Composable
private fun PasteChip(onPaste: () -> Unit, enabled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .padding(end = RewriteDimens.space8)
            .minimumInteractiveComponentSize()
            .heightIn(min = RewriteDimens.space32)
            .clip(RewriteShapes.sm)
            .background(scheme.secondaryContainer)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = null,
                indication = StateLayerIndication(scheme.scrim),
                onClick = onPaste,
            )
            .padding(horizontal = RewriteDimens.space8, vertical = RewriteDimens.space4),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_content_paste),
            contentDescription = null,
            tint = scheme.onSecondaryContainer,
            modifier = Modifier.size(RewriteDimens.iconSmall),
        )
        Text(stringResource(R.string.components_paste), color = scheme.onSecondaryContainer, style = MaterialTheme.typography.labelLarge)
    }
}

@ThemePreviews
@Composable
private fun ApiKeyFieldPreview() = PreviewSurface {
    var revealed by remember { mutableStateOf(false) }
    ApiKeyField(
        value = "",
        onValueChange = {},
        label = "Gemini API key",
        revealed = false,
        onToggleReveal = {},
        status = ApiKeyStatus.Idle,
        onPaste = {},
        modifier = Modifier.fillMaxWidth(),
        helperText = "Sent only to Google.",
    )
    ApiKeyField(
        value = "AIzaSyExampleKey000",
        onValueChange = {},
        label = "Gemini API key",
        revealed = revealed,
        onToggleReveal = { revealed = !revealed },
        status = ApiKeyStatus.Testing,
        onPaste = {},
        modifier = Modifier.fillMaxWidth(),
    )
    ApiKeyField(
        value = "sk-example",
        onValueChange = {},
        label = "OpenAI API key",
        revealed = true,
        onToggleReveal = {},
        status = ApiKeyStatus.Valid(modelCount = 42),
        onPaste = {},
        modifier = Modifier.fillMaxWidth(),
    )
    ApiKeyField(
        value = "sk-ant-example",
        onValueChange = {},
        label = "Anthropic API key",
        revealed = false,
        onToggleReveal = {},
        status = ApiKeyStatus.Invalid("Anthropic did not accept this key. Check it and try again."),
        onPaste = {},
        modifier = Modifier.fillMaxWidth(),
    )
}
