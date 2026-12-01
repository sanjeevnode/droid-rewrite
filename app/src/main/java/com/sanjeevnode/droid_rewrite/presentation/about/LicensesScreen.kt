package com.sanjeevnode.droid_rewrite.presentation.about

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.presentation.common.openUrl
import com.sanjeevnode.droid_rewrite.presentation.components.SectionHeader
import com.sanjeevnode.droid_rewrite.presentation.components.SettingsLinkRow
import com.sanjeevnode.droid_rewrite.presentation.components.StateLayerIndication
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Every runtime dependency and bundled asset with its licence; tapping one opens its project page. */
@Composable
fun LicensesScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    LicensesContent(onBack = onBack, onOpenUrl = { url -> context.openUrl(url) }, modifier = modifier)
}

/** The stateless licences list, with the full licence texts in expandable sections at the end. */
@Composable
fun LicensesContent(onBack: () -> Unit, onOpenUrl: (String) -> Unit, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf<LicenseText?>(null) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface),
    ) {
        DetailTopBar(title = stringResource(R.string.about_licenses), onBack = onBack)
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom).asPaddingValues(),
        ) {
            item {
                Text(
                    text = stringResource(R.string.about_licenses_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = RewriteDimens.gutter),
                )
            }
            item { SectionHeader(stringResource(R.string.about_licenses_libraries)) }
            items(OpenSourceProjects.all, key = { it.nameRes }) { project ->
                SettingsLinkRow(
                    title = stringResource(project.nameRes),
                    url = project.url,
                    onOpenUrl = onOpenUrl,
                    summary = stringResource(R.string.about_license_summary, project.artifact, stringResource(project.license.nameRes)),
                )
            }
            item { SectionHeader(stringResource(R.string.about_licenses_texts)) }
            LicenseText.entries.forEach { license ->
                val open = expanded == license
                item(key = license.name) {
                    LicenseTextHeader(license, open, onToggle = { expanded = if (open) null else license })
                }
                if (open) {
                    item(key = "${license.name}-text") { LicenseTextBody(license) }
                }
            }
        }
    }
}

@Composable
private fun LicenseTextHeader(license: LicenseText, open: Boolean, onToggle: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val stateText = stringResource(if (open) R.string.components_expanded else R.string.components_collapsed)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_MIN_HEIGHT)
            .clickable(
                role = Role.Button,
                interactionSource = null,
                indication = StateLayerIndication(scheme.onSurface),
                onClick = onToggle,
            )
            .semantics { stateDescription = stateText }
            .padding(horizontal = RewriteDimens.gutter, vertical = RewriteDimens.space12),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_description),
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(RewriteDimens.icon),
        )
        Text(stringResource(license.nameRes), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Icon(
            painter = painterResource(R.drawable.ic_expand_more),
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.rotate(if (open) HALF_TURN else 0f),
        )
    }
}

/** The full text of [license], read from res/raw off the main thread. */
@Composable
private fun LicenseTextBody(license: LicenseText) {
    val resources = LocalResources.current
    val paragraphs by produceState<List<String>?>(initialValue = null, license, resources) {
        value = withContext(Dispatchers.IO) {
            resources.openRawResource(license.textRes).bufferedReader().use { paragraphsOf(it.readText()) }
        }
    }
    val text = paragraphs
    SelectionContainer {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = RewriteDimens.gutter, end = RewriteDimens.gutter, bottom = RewriteDimens.space16),
            verticalArrangement = Arrangement.spacedBy(RewriteDimens.space12),
        ) {
            if (text == null) {
                Text(stringResource(R.string.about_license_loading), style = MaterialTheme.typography.bodySmall)
            } else {
                text.forEach { paragraph ->
                    Text(paragraph, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

private val ROW_MIN_HEIGHT = 56.dp
private const val HALF_TURN = 180f

@Preview(name = "Licences, light", showBackground = true, widthDp = 360, heightDp = 1000)
@Composable
private fun LicensesLightPreview() = RewriteTheme(themeMode = ThemeMode.LIGHT) {
    LicensesContent(onBack = {}, onOpenUrl = {})
}

@Preview(name = "Licences, dark", showBackground = true, widthDp = 360, heightDp = 1000)
@Composable
private fun LicensesDarkPreview() = RewriteTheme(themeMode = ThemeMode.DARK) {
    LicensesContent(onBack = {}, onOpenUrl = {})
}
