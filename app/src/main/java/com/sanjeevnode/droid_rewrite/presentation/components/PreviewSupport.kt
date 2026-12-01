package com.sanjeevnode.droid_rewrite.presentation.components

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/** Shows a component preview twice: in the light and in the dark Rewrite theme. */
@Preview(name = "Light", showBackground = true, widthDp = 360)
@Preview(
    name = "Dark",
    showBackground = true,
    widthDp = 360,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
internal annotation class ThemePreviews

/** Wraps preview content in [RewriteTheme] on the app's paper surface with a gutter. */
@Composable
internal fun PreviewSurface(content: @Composable ColumnScope.() -> Unit) {
    RewriteTheme {
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(
                modifier = Modifier.padding(RewriteDimens.gutter),
                verticalArrangement = Arrangement.spacedBy(RewriteDimens.space12),
                content = content,
            )
        }
    }
}
