package com.sanjeevnode.droid_rewrite.presentation.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.components.effectsSpec
import com.sanjeevnode.droid_rewrite.presentation.components.spatialSpec
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * "You're all set.": a seal stamp with a check that stamps in on a fast spring, paper-square confetti in seal,
 * gold and ink (none under reduced motion) and the user's rewritten text.
 */
@Composable
internal fun SuccessPage(rewrittenText: String, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize()) {
        Confetti(Modifier.fillMaxSize())
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = RewriteDimens.space24, vertical = RewriteDimens.space16),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RewriteDimens.space16, Alignment.CenterVertically),
        ) {
            SuccessStamp()
            Column(
                modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(RewriteDimens.space12),
            ) {
                Text(
                    text = stringResource(R.string.onboarding_success_title),
                    style = MaterialTheme.typography.headlineMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = stringResource(R.string.onboarding_success_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (rewrittenText.isNotBlank()) {
                Text(
                    text = rewrittenText,
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .padding(top = RewriteDimens.space8)
                        .fillMaxWidth()
                        .clip(RewriteShapes.sm)
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RewriteShapes.sm)
                        .padding(RewriteDimens.space16),
                )
            }
        }
    }
}

/** The seal-coloured square with a check. It stamps in: large and clear, then down to size on a fast spring. */
@Composable
private fun SuccessStamp() {
    val reduced = RewriteTheme.reducedMotion
    val scale = remember { Animatable(if (reduced) 1f else STAMP_START_SCALE) }
    val alpha = remember { Animatable(if (reduced) 1f else 0f) }
    val spatial = spatialSpec<Float>()
    val effects = effectsSpec<Float>()
    LaunchedEffect(Unit) {
        launch { alpha.animateTo(1f, effects) }
        scale.animateTo(1f, spatial)
    }
    Box(
        modifier = Modifier
            .size(STAMP_SIZE)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
                this.alpha = alpha.value
            }
            .clip(RewriteShapes.sm)
            .background(RewriteTheme.colors.seal),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_check),
            contentDescription = null,
            tint = RewriteTheme.colors.onSeal,
            modifier = Modifier.size(STAMP_ICON),
        )
    }
}

/** One paper square or strip of confetti. Positions are fractions of the page; sizes are in dp. */
@Immutable
internal data class ConfettiPiece(
    val x: Float,
    val startY: Float,
    val fall: Float,
    val drift: Float,
    val widthDp: Float,
    val heightDp: Float,
    val rotation: Float,
    val spin: Float,
    /** 0 = seal, 1 = gold (tertiary), 2 = ink (onSurface). */
    val colorIndex: Int,
)

/** [count] pieces from a fixed [seed], so the burst looks the same every time. */
internal fun confettiPieces(count: Int, seed: Int): List<ConfettiPiece> {
    val random = Random(seed)
    return List(count) {
        val square = random.nextBoolean()
        val width = if (square) 7f + random.nextFloat() * 3f else 16f + random.nextFloat() * 8f
        ConfettiPiece(
            x = random.nextFloat(),
            startY = -0.05f - random.nextFloat() * 0.35f,
            fall = 0.7f + random.nextFloat() * 0.6f,
            drift = (random.nextFloat() - 0.5f) * 0.15f,
            widthDp = width,
            heightDp = if (square) width else 7f + random.nextFloat(),
            rotation = random.nextFloat() * FULL_TURN,
            spin = (random.nextFloat() - 0.5f) * FULL_TURN,
            colorIndex = random.nextInt(CONFETTI_COLORS),
        )
    }
}

/** A single burst of falling paper confetti that fades out at the end. Nothing under reduced motion. */
@Composable
private fun Confetti(modifier: Modifier = Modifier) {
    if (RewriteTheme.reducedMotion) return
    val colors = listOf(RewriteTheme.colors.seal, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.onSurface)
    val pieces = remember { confettiPieces(CONFETTI_COUNT, CONFETTI_SEED) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(CONFETTI_MILLIS, easing = LinearOutSlowInEasing))
    }
    Canvas(modifier.clearAndSetSemantics {}) {
        val p = progress.value
        val fade = 1f - ((p - FADE_FROM) / (1f - FADE_FROM)).coerceIn(0f, 1f)
        if (fade <= 0f) return@Canvas
        pieces.forEach { piece ->
            val center = Offset((piece.x + piece.drift * p) * size.width, (piece.startY + piece.fall * p) * size.height)
            val pieceSize = Size(piece.widthDp.dp.toPx(), piece.heightDp.dp.toPx())
            rotate(piece.rotation + piece.spin * p, pivot = center) {
                drawRect(
                    color = colors[piece.colorIndex],
                    topLeft = Offset(center.x - pieceSize.width / 2f, center.y - pieceSize.height / 2f),
                    size = pieceSize,
                    alpha = fade,
                )
            }
        }
    }
}

private val STAMP_SIZE = 96.dp
private val STAMP_ICON = 48.dp
private const val STAMP_START_SCALE = 1.8f
private const val CONFETTI_COUNT = 36
private const val CONFETTI_SEED = 7
private const val CONFETTI_COLORS = 3
private const val CONFETTI_MILLIS = 2_600
private const val FADE_FROM = 0.75f
private const val FULL_TURN = 360f
