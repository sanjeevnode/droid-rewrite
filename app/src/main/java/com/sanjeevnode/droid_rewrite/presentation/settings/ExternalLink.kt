package com.sanjeevnode.droid_rewrite.presentation.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.presentation.common.withArticle
import com.sanjeevnode.droid_rewrite.presentation.components.StateLayerIndication
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes

/**
 * A text link that leaves the app, such as "Get a Gemini key": `primary` text with an "open in new" mark,
 * a 48dp touch target, and "Open in browser" as its TalkBack action.
 */
@Composable
fun ExternalLink(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .heightIn(min = RewriteDimens.touch)
            .clip(RewriteShapes.sm)
            .clickable(
                onClickLabel = stringResource(R.string.components_open_in_browser),
                role = Role.Button,
                interactionSource = null,
                indication = StateLayerIndication(color),
                onClick = onClick,
            )
            .padding(horizontal = RewriteDimens.space4),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, color = color, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        Icon(
            painter = painterResource(R.drawable.ic_open_in_new),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(RewriteDimens.iconSmall),
        )
    }
}

/** "Get a Gemini key", "Get an OpenAI key": the article follows how the provider name sounds. */
@StringRes
fun getKeyLabel(provider: Provider): Int = withArticle(provider, R.string.settings_get_key_a, R.string.settings_get_key_an)
