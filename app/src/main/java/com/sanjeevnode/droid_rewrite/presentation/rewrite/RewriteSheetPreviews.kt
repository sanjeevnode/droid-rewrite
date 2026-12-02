package com.sanjeevnode.droid_rewrite.presentation.rewrite

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.text.WordDiff
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/** The sheet's content in light and dark, on the sheet's own surface. */
@Preview(name = "Light", showBackground = true, widthDp = 360)
@Preview(name = "Dark", showBackground = true, widthDp = 360, uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL)
private annotation class SheetPreviews

/** The sheet at 200% font size on a small phone: nothing may be cut or squeezed. */
@Preview(name = "Light, 200% text", showBackground = true, widthDp = 360, fontScale = 2f)
@Preview(
    name = "Dark, 200% text",
    showBackground = true,
    widthDp = 360,
    fontScale = 2f,
    uiMode = Configuration.UI_MODE_NIGHT_YES or Configuration.UI_MODE_TYPE_NORMAL,
)
private annotation class LargeTextPreviews

@Composable
private fun SheetPreviewSurface(state: RewriteUiState) {
    RewriteTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RewriteShapes.sheet) {
            Column(Modifier.padding(top = RewriteDimens.space24)) {
                RewriteSheetContent(state = state, events = PreviewEvents)
            }
        }
    }
}

private object PreviewEvents : RewriteSheetEvents {
    override fun pick(personalityId: String) = Unit
    override fun retry() = Unit
    override fun switchPersonality(personalityId: String) = Unit
    override fun toggleCompare() = Unit
    override fun replace() = Unit
    override fun copy() = Unit
    override fun share() = Unit
    override fun openSettings() = Unit
    override fun openApp() = Unit
    override fun dismiss() = Unit
}

private const val ORIGINAL = "hey can u send me the report by tmrw, need it for the meeting thx"
private const val RESULT = "Hi, can you send me the report by tomorrow? I need it for the meeting. Thanks."
private val personalities = DefaultPersonalities.initial
private val plainEnglish = DefaultPersonalities.plainEnglish

private fun result(editable: Boolean = true, streaming: Boolean = false, note: Boolean = false, compare: Boolean = false) =
    RewriteUiState.Result(
        original = ORIGINAL,
        text = if (streaming) RESULT.take(RESULT.length / 2) else RESULT,
        streaming = streaming,
        personality = plainEnglish,
        modelId = "gemini-3.8-flash-lite",
        personalities = personalities,
        editable = editable,
        showReadOnlyNote = note,
        compare = compare,
        diff = if (compare) WordDiff.diff(ORIGINAL, RESULT) else null,
    )

@SheetPreviews
@Composable
private fun PickingPreview() = SheetPreviewSurface(
    RewriteUiState.Picking(ORIGINAL, personalities, DefaultPersonalities.PLAIN_ENGLISH_ID),
)

@SheetPreviews
@Composable
private fun LoadingPreview() = SheetPreviewSurface(
    RewriteUiState.Loading(
        original = ORIGINAL,
        personality = plainEnglish,
        modelDisplayName = "Gemini 3.8 Flash Lite",
        personalities = personalities,
        editable = true,
        showReadOnlyNote = false,
    ),
)

@SheetPreviews
@Composable
private fun StreamingPreview() = SheetPreviewSurface(result(streaming = true))

@SheetPreviews
@LargeTextPreviews
@Composable
private fun ResultEditablePreview() = SheetPreviewSurface(result())

@SheetPreviews
@LargeTextPreviews
@Composable
private fun ResultReadOnlyPreview() = SheetPreviewSurface(result(editable = false, note = true))

@SheetPreviews
@Composable
private fun ComparePreview() = SheetPreviewSurface(result(compare = true))

@SheetPreviews
@LargeTextPreviews
@Composable
private fun ErrorPreview() = SheetPreviewSurface(
    RewriteUiState.Error(
        copy = ErrorCopy(
            title = UiText.Res(R.string.rewrite_error_overloaded_title, listOf("Gemini")),
            message = UiText.Res(R.string.rewrite_error_overloaded_message),
            details = "HTTP 503 · gemini-3.8-flash-lite\nThe model is overloaded. Please try again later.",
        ),
    ),
)

@SheetPreviews
@LargeTextPreviews
@Composable
private fun StorageUnavailablePreview() = SheetPreviewSurface(RewriteUiState.StorageUnavailable)

@SheetPreviews
@Composable
private fun EmptyPreview() = SheetPreviewSurface(RewriteUiState.Empty(RewriteSource.Clipboard))

@SheetPreviews
@Composable
private fun TooLongPreview() = SheetPreviewSurface(RewriteUiState.TooLong(length = 48_210, limit = 20_000))

@SheetPreviews
@Composable
private fun PrivateClipboardPreview() = SheetPreviewSurface(RewriteUiState.Empty(RewriteSource.Clipboard, privateClip = true))
