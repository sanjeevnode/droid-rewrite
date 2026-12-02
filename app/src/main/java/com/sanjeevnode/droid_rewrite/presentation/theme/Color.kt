// Generated from the Rewrite design system tokens (tokens.json). Do not edit by hand.
// Colours: 日本の伝統色 (Nippon Colors) anchors with Material HCT tonal palettes.
package com.sanjeevnode.droid_rewrite.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** Exact traditional colours from the Nippon Colors list. */
object NipponColors {
    /** 銀朱 Ginshu, "silver vermilion": the editor's correction ink. */
    val ginshu = Color(0xFFC73E3A)
    /** 真朱 Shinshu, "true vermilion". */
    val shinshu = Color(0xFFAB3B3A)
    /** 墨 Sumi, ink. */
    val sumi = Color(0xFF1C1C1C)
    /** 白練 Shironeri, undyed silk white. */
    val shironeri = Color(0xFFFCFAF2)
    /** 利休鼠 Rikyu-nezumi, the grey-green named for tea master Sen no Rikyu. */
    val rikyunezumi = Color(0xFF707C74)
    /** 金茶 Kincha, "gold tea": gold leaf on lacquer. */
    val kincha = Color(0xFFC7802D)
    /** 紅 Kurenai, crimson. */
    val kurenai = Color(0xFFCB1B45)
    /** 常磐 Tokiwa, evergreen. */
    val tokiwa = Color(0xFF1B813E)
}

internal val RewriteLightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFFAB3B3A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFDAD6),
    onPrimaryContainer = Color(0xFF8A1B1B),
    secondary = Color(0xFF55615A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9E6DC),
    onSecondaryContainer = Color(0xFF3E4942),
    tertiary = Color(0xFF8A5100),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCBD),
    onTertiaryContainer = Color(0xFF693C00),
    error = Color(0xFFB8193E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDADB),
    onErrorContainer = Color(0xFF91002B),
    surface = Color(0xFFFCFAF2),
    onSurface = Color(0xFF1C1C1C),
    onSurfaceVariant = Color(0xFF46483F),
    outline = Color(0xFF77786E),
    outlineVariant = Color(0xFFC7C7BC),
    inverseSurface = Color(0xFF30312D),
    inverseOnSurface = Color(0xFFF3F0EA),
    inversePrimary = Color(0xFFFFB3AD),
    scrim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F3ED),
    surfaceContainer = Color(0xFFF0EEE8),
    surfaceContainerHigh = Color(0xFFEAE8E2),
    surfaceContainerHighest = Color(0xFFE5E2DC),
    surfaceVariant = Color(0xFFE5E2DC),
    surfaceDim = Color(0xFFE5E2DC),
    surfaceBright = Color(0xFFFCFAF2),
    background = Color(0xFFFCFAF2),
    onBackground = Color(0xFF1C1C1C),
    surfaceTint = Color(0xFFAB3B3A),
)

internal val RewriteDarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFFFB3AD),
    onPrimary = Color(0xFF680008),
    primaryContainer = Color(0xFF8A1B1B),
    onPrimaryContainer = Color(0xFFFFDAD6),
    secondary = Color(0xFFBDCAC0),
    onSecondary = Color(0xFF28332C),
    secondaryContainer = Color(0xFF3E4942),
    onSecondaryContainer = Color(0xFFD9E6DC),
    tertiary = Color(0xFFFFB86E),
    onTertiary = Color(0xFF492900),
    tertiaryContainer = Color(0xFF693C00),
    onTertiaryContainer = Color(0xFFFFDCBD),
    error = Color(0xFFFFB2B7),
    onError = Color(0xFF67001C),
    errorContainer = Color(0xFF91002B),
    onErrorContainer = Color(0xFFFFDADB),
    surface = Color(0xFF131410),
    onSurface = Color(0xFFE5E2DC),
    onSurfaceVariant = Color(0xFFC7C7BC),
    outline = Color(0xFF919187),
    outlineVariant = Color(0xFF46483F),
    inverseSurface = Color(0xFFE5E2DC),
    inverseOnSurface = Color(0xFF30312D),
    inversePrimary = Color(0xFFAB3330),
    scrim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF0E0E0B),
    surfaceContainerLow = Color(0xFF1B1C18),
    surfaceContainer = Color(0xFF1F201C),
    surfaceContainerHigh = Color(0xFF2A2A26),
    surfaceContainerHighest = Color(0xFF353531),
    surfaceVariant = Color(0xFF353531),
    surfaceDim = Color(0xFF353531),
    surfaceBright = Color(0xFF131410),
    background = Color(0xFF131410),
    onBackground = Color(0xFFE5E2DC),
    surfaceTint = Color(0xFFFFB3AD),
)

/** Brand roles Material 3 does not have. Provided through [LocalRewriteColors]. */
@Immutable
data class RewriteColors(
    val seal: Color,
    val onSeal: Color,
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val diffAdd: Color,
    val onDiffAdd: Color,
    val diffRemove: Color,
)

internal val RewriteLightExtras = RewriteColors(
    seal = Color(0xFFC73E3A),
    onSeal = Color(0xFFFCFAF2),
    success = Color(0xFF156D33),
    onSuccess = Color(0xFFFFFFFF),
    successContainer = Color(0xFFA1F6AD),
    onSuccessContainer = Color(0xFF005322),
    diffAdd = Color(0xFFFFDAD6),
    onDiffAdd = Color(0xFF410003),
    diffRemove = Color(0xFF5E5F56),
)

internal val RewriteDarkExtras = RewriteColors(
    seal = Color(0xFFC73E3A),
    onSeal = Color(0xFFFCFAF2),
    success = Color(0xFF85D993),
    onSuccess = Color(0xFF003915),
    successContainer = Color(0xFF005322),
    onSuccessContainer = Color(0xFFA1F6AD),
    diffAdd = Color(0xFF8A1B1B),
    onDiffAdd = Color(0xFFFFEDEB),
    diffRemove = Color(0xFFACACA1),
)
