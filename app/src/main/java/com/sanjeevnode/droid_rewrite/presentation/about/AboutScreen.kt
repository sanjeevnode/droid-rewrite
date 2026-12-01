package com.sanjeevnode.droid_rewrite.presentation.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.BuildConfig
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.presentation.common.openUrl
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteCard
import com.sanjeevnode.droid_rewrite.presentation.components.SettingsActionRow
import com.sanjeevnode.droid_rewrite.presentation.components.SettingsLinkRow
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/** About Rewrite: version, who made it, the project links and the open-source licences. */
@Composable
fun AboutScreen(onBack: () -> Unit, onOpenLicenses: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    AboutContent(
        versionName = BuildConfig.VERSION_NAME,
        onBack = onBack,
        onOpenLicenses = onOpenLicenses,
        onOpenUrl = { url -> context.openUrl(url) },
        modifier = modifier,
    )
}

/** The stateless About screen. [onOpenUrl] receives every external link the user taps. */
@Composable
fun AboutContent(
    versionName: String,
    onBack: () -> Unit,
    onOpenLicenses: () -> Unit,
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        DetailTopBar(title = stringResource(R.string.about_title), onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RewriteDimens.gutter),
            verticalArrangement = Arrangement.spacedBy(RewriteDimens.space16),
        ) {
            AboutHeader(versionName)
            AboutCard {
                CardHeading(label = stringResource(R.string.about_made_by), title = stringResource(R.string.about_developer))
                SettingsLinkRow(stringResource(R.string.about_website), AboutLinks.WEBSITE, onOpenUrl, icon = R.drawable.ic_language)
                SettingsLinkRow(stringResource(R.string.about_github), AboutLinks.GITHUB, onOpenUrl, icon = R.drawable.ic_code)
                SettingsLinkRow(stringResource(R.string.about_linkedin), AboutLinks.LINKEDIN, onOpenUrl, icon = R.drawable.ic_person)
            }
            AboutCard {
                CardHeading(label = null, title = stringResource(R.string.about_project))
                SettingsLinkRow(stringResource(R.string.about_source_code), AboutLinks.SOURCE_CODE, onOpenUrl, icon = R.drawable.ic_terminal)
                SettingsLinkRow(stringResource(R.string.about_report_problem), AboutLinks.ISSUES, onOpenUrl, icon = R.drawable.ic_forum)
                SettingsActionRow(
                    title = stringResource(R.string.about_licenses),
                    onClick = onOpenLicenses,
                    icon = R.drawable.ic_description,
                )
            }
            Text(
                text = stringResource(R.string.about_footer),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = RewriteDimens.space16, vertical = RewriteDimens.space8),
            )
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.safeDrawing))
        }
    }
}

@Composable
private fun AboutHeader(versionName: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = RewriteDimens.space8),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
    ) {
        AppSeal()
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier
                .padding(top = RewriteDimens.space8)
                .semantics { heading() },
        )
        Text(
            text = stringResource(R.string.about_version, versionName),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = stringResource(R.string.about_tagline),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * The app's seal: the launcher foreground on the seal colour, square. The foreground is drawn at the adaptive
 * icon's full 108/72 size and clipped, exactly as launchers show it. Decorative: the name follows.
 */
@Composable
private fun AppSeal() {
    Box(
        modifier = Modifier
            .size(SEAL_SIZE)
            .clip(RewriteShapes.seal)
            .background(RewriteTheme.colors.seal),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.requiredSize(SEAL_SIZE * ADAPTIVE_ICON_SCALE),
        )
    }
}

@Composable
private fun AboutCard(content: @Composable ColumnScope.() -> Unit) {
    RewriteCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = RewriteDimens.space8),
        content = content,
    )
}

@Composable
private fun CardHeading(label: String?, title: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = RewriteDimens.gutter, vertical = RewriteDimens.space8)
            .semantics(mergeDescendants = true) { heading() },
    ) {
        if (label != null) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(title, style = MaterialTheme.typography.titleMedium)
    }
}

private val SEAL_SIZE = 72.dp

/** An adaptive icon layer is 108dp, of which launchers show the middle 72dp. */
private const val ADAPTIVE_ICON_SCALE = 1.5f

@Preview(name = "About, light", showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun AboutLightPreview() = RewriteTheme(themeMode = ThemeMode.LIGHT) {
    AboutContent(versionName = "1.0.42", onBack = {}, onOpenLicenses = {}, onOpenUrl = {})
}

@Preview(name = "About, dark", showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun AboutDarkPreview() = RewriteTheme(themeMode = ThemeMode.DARK) {
    AboutContent(versionName = "1.0.42", onBack = {}, onOpenLicenses = {}, onOpenUrl = {})
}

@Preview(name = "About, 200% text", showBackground = true, widthDp = 360, heightDp = 1500, fontScale = 2f)
@Composable
private fun AboutLargeTextPreview() = RewriteTheme(themeMode = ThemeMode.LIGHT) {
    AboutContent(versionName = "1.0.42", onBack = {}, onOpenLicenses = {}, onOpenUrl = {})
}
