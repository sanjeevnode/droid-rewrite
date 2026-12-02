package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes

/**
 * The personality prompt editor: a multi-line outlined field ([RewriteShapes.sm]) that starts at [minLines]
 * and grows with its text, with a character count under it.
 */
@Composable
fun PromptField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.components_prompt_label),
    placeholder: String? = null,
    isError: Boolean = false,
    minLines: Int = DEFAULT_MIN_LINES,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        supportingText = {
            Text(
                text = pluralStringResource(R.plurals.components_character_count, value.length, value.length),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.End,
            )
        },
        isError = isError,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        singleLine = false,
        minLines = minLines,
        maxLines = Int.MAX_VALUE,
        shape = RewriteShapes.sm,
        colors = rewriteTextFieldColors(),
    )
}

private const val DEFAULT_MIN_LINES = 5

@ThemePreviews
@Composable
private fun PromptFieldPreview() = PreviewSurface {
    var prompt by remember { mutableStateOf(DefaultPersonalities.starters.first().prompt) }
    PromptField(prompt, { prompt = it }, Modifier.fillMaxWidth())
}
