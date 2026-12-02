package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.domain.model.PersonalityIcons
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.presentation.theme.Manrope
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/** Size of a [ProviderSeal] or [PersonalityIconTile]. */
enum class TileSize(val size: Dp, internal val iconSize: Dp) {
    /** 40dp: lists, cards and chips rows. */
    Standard(RewriteDimens.monogram, RewriteDimens.icon),

    /** 56dp: onboarding and the provider picker. */
    Large(56.dp, 32.dp),
}

/**
 * A provider's seal: a square tile ([RewriteShapes.xs]) in the provider's `*Container` colour with a 1.5dp
 * inner edge in the strong colour and the initial letter in Manrope bold. Gemini uses the primary family,
 * OpenAI the secondary family, Anthropic the tertiary family. No company logos.
 *
 * The letter does not grow with the font scale (the tile is a fixed-size mark). The seal is decorative
 * unless a [contentDescription] is given.
 */
@Composable
fun ProviderSeal(
    provider: Provider,
    modifier: Modifier = Modifier,
    size: TileSize = TileSize.Standard,
    contentDescription: String? = null,
) {
    val colors = sealColors(provider)
    val letterSize = with(LocalDensity.current) { (size.size * LETTER_FRACTION).toSp() }
    Box(
        modifier = modifier
            .size(size.size)
            .clip(RewriteShapes.xs)
            .background(colors.container)
            .border(SEAL_EDGE, colors.edge, RewriteShapes.xs)
            .clearAndSetSemantics { contentDescription?.let { this.contentDescription = it } },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = provider.displayName.take(1),
            color = colors.letter,
            style = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Bold, fontSize = letterSize, lineHeight = letterSize),
        )
    }
}

private class SealColors(val container: Color, val edge: Color, val letter: Color)

@Composable
private fun sealColors(provider: Provider): SealColors {
    val scheme = MaterialTheme.colorScheme
    return when (provider) {
        Provider.GEMINI -> SealColors(scheme.primaryContainer, scheme.primary, scheme.onPrimaryContainer)
        Provider.OPENAI -> SealColors(scheme.secondaryContainer, scheme.secondary, scheme.onSecondaryContainer)
        Provider.ANTHROPIC -> SealColors(scheme.tertiaryContainer, scheme.tertiary, scheme.onTertiaryContainer)
    }
}

/**
 * A personality's icon on a square tile ([RewriteShapes.xs]): ink on `surfaceContainerHighest`, or
 * "stamped" (`seal` fill, `onSeal` icon) when [stamped] marks the active personality. Decorative: the
 * personality's name sits next to it.
 */
@Composable
fun PersonalityIconTile(
    iconKey: String,
    modifier: Modifier = Modifier,
    stamped: Boolean = false,
    size: TileSize = TileSize.Standard,
) {
    val container = if (stamped) RewriteTheme.colors.seal else MaterialTheme.colorScheme.surfaceContainerHighest
    val ink = if (stamped) RewriteTheme.colors.onSeal else MaterialTheme.colorScheme.onSurface
    Box(
        modifier = modifier
            .size(size.size)
            .clip(RewriteShapes.xs)
            .background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(personalityIconRes(iconKey)),
            contentDescription = null,
            tint = ink,
            modifier = Modifier.size(size.iconSize),
        )
    }
}

private val SEAL_EDGE = 1.5.dp
private const val LETTER_FRACTION = 0.45f

@ThemePreviews
@Composable
private fun TilesPreview() = PreviewSurface {
    Row(horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8)) {
        Provider.entries.forEach { ProviderSeal(it) }
        ProviderSeal(Provider.ANTHROPIC, size = TileSize.Large)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8)) {
        PersonalityIconTile(PersonalityIcons.DEFAULT, stamped = true)
        PersonalityIconTile("work")
        PersonalityIconTile("spellcheck", size = TileSize.Large)
    }
}
