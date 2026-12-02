package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.invalidateDraw
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteAlpha
import kotlinx.coroutines.launch

/**
 * Rewrite's press feedback: a flat state layer of [color] drawn over the clipped component instead of a
 * ripple, so nothing grows or changes shape. Hover draws it at [RewriteAlpha.HOVER]; focus and press at
 * [RewriteAlpha.PRESSED]. Use the ink colour (`scrim`) on filled containers so a press reads darker, and
 * the content colour on transparent ones.
 */
internal data class StateLayerIndication(private val color: Color) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = StateLayerNode(interactionSource, color)
}

private class StateLayerNode(
    private val interactionSource: InteractionSource,
    private val color: Color,
) : Modifier.Node(), DrawModifierNode {
    private var presses = 0
    private var hovers = 0
    private var focuses = 0

    override fun onAttach() {
        coroutineScope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> presses++
                    is PressInteraction.Release, is PressInteraction.Cancel -> presses = (presses - 1).coerceAtLeast(0)
                    is HoverInteraction.Enter -> hovers++
                    is HoverInteraction.Exit -> hovers = (hovers - 1).coerceAtLeast(0)
                    is FocusInteraction.Focus -> focuses++
                    is FocusInteraction.Unfocus -> focuses = (focuses - 1).coerceAtLeast(0)
                }
                invalidateDraw()
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val alpha = when {
            presses > 0 || focuses > 0 -> RewriteAlpha.PRESSED
            hovers > 0 -> RewriteAlpha.HOVER
            else -> 0f
        }
        if (alpha > 0f) drawRect(color = color, alpha = alpha)
    }
}
