package com.sanjeevnode.droid_rewrite.presentation.common

import android.graphics.Typeface
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes

/**
 * A real platform text field (EditText), so Android's own selection menu appears and PROCESS_TEXT replaces the
 * selection exactly as it does in other apps. Compose text fields do not reliably list other apps' selection
 * items, which is why the playground (Home) and onboarding's "Try it" use this. [PlaygroundRewriteCallback]
 * puts "Rewrite" first in the menu, before Cut and Copy; other apps' items stay where Android puts them, under ⋮.
 *
 * The EditText needs a view id: Android adds PROCESS_TEXT items to the selection menu, and to TalkBack's actions
 * for the field, only for a TextView that has one (`TextView#canProcessText` is false for `View.NO_ID`). The id
 * is generated, not a resource id, because two of these fields can be in one window at once: leaving onboarding
 * from "Try it" shows Home while onboarding animates away. Nothing looks the field up by its id.
 *
 * It saves no view state (`isSaveEnabled = false`). With an id, AndroidView would save the EditText's text and
 * restore it into the field it recreates (after process death a new process generates the same ids); the text
 * watcher would then send that old text to [onTextChange] over the caller's state. [text] is the only source
 * of the field's text.
 *
 * [onTextChange] fires for typing and for replacements made by Rewrite; onboarding uses it to detect success.
 * Styled with the theme: square 4dp outline, theme colours, 16sp body text. [hint] is its label for TalkBack too:
 * it takes no content description, because on an editable field TalkBack reads that instead of the text.
 */
@Composable
fun PlaygroundTextField(
    text: String,
    onTextChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier,
    minHeight: Dp = 112.dp,
) {
    val colors = MaterialTheme.colorScheme
    val textColor = colors.onSurface.toArgb()
    val hintColor = colors.onSurfaceVariant.toArgb()
    val highlight = colors.primary.copy(alpha = 0.28f).toArgb()
    val padding = with(LocalDensity.current) { RewriteDimens.space16.roundToPx() }
    AndroidView(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .background(colors.surfaceContainerLowest, RewriteShapes.sm)
            .border(1.dp, colors.outlineVariant, RewriteShapes.sm),
        factory = { context ->
            EditText(context).apply {
                id = View.generateViewId()
                isSaveEnabled = false
                customSelectionActionModeCallback = PlaygroundRewriteCallback(context)
                background = null
                gravity = Gravity.TOP or Gravity.START
                setPadding(padding, padding, padding, padding)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                typeface = Typeface.DEFAULT
                setLineSpacing(0f, 1.25f)
                minLines = 3
                setTextIsSelectable(true)
                setText(text)
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                    override fun afterTextChanged(s: Editable?) {
                        val value = s?.toString().orEmpty()
                        if (value != tag) {
                            tag = value
                            onTextChange(value)
                        }
                    }
                })
            }
        },
        update = { view ->
            view.setTextColor(textColor)
            view.setHintTextColor(hintColor)
            view.highlightColor = highlight
            view.hint = hint
            if (view.text.toString() != text) {
                view.tag = text
                view.setText(text)
                view.setSelection(text.length)
            }
        },
    )
}
