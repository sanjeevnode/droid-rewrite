package com.sanjeevnode.droid_rewrite.presentation.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButton
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButtonVariant
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteTag
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTextStyles

/**
 * The app's model suggestion under a model picker: a "Suggested" tag, the model id and "Use suggested", which
 * picks it in one tap. The app never picks a model by itself, so show this only while the user's choice
 * differs from [suggested]. It wraps onto more lines at large text sizes.
 */
@Composable
internal fun SuggestedModelRow(suggested: String, onUse: () -> Unit, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
        verticalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        RewriteTag(stringResource(R.string.main_model_suggested))
        Text(text = suggested, style = RewriteTextStyles.modelId, color = MaterialTheme.colorScheme.onSurfaceVariant)
        RewriteButton(
            text = stringResource(R.string.main_model_use_suggested),
            onClick = onUse,
            variant = RewriteButtonVariant.Tonal,
        )
    }
}
