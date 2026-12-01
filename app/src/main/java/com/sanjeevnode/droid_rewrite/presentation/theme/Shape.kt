package com.sanjeevnode.droid_rewrite.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/** A square system: softened corners, never round. No pills, no circles. */
object RewriteShapes {
    /** radius-xs: tags, seals, personality icon tiles, checkboxes, the switch thumb, diff highlights. */
    val xs = RoundedCornerShape(2.dp)
    /** radius-sm: buttons, chips, text fields, switch track, nav indicator, FAB, menus. */
    val sm = RoundedCornerShape(4.dp)
    /** radius-md: the quote block in the sheet, the error mark. */
    val md = RoundedCornerShape(6.dp)
    /** radius-lg: cards, dialogs, the onboarding hero. The largest radius in the app. */
    val lg = RoundedCornerShape(8.dp)
    /** The bottom sheet's top corners. */
    val sheet = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)

    val seal = xs
    val button = sm
    val card = lg
}

/** Material's shape scale mapped onto the square system so themed components never round. */
val RewriteShapeScheme = Shapes(
    extraSmall = RewriteShapes.xs,
    small = RewriteShapes.sm,
    medium = RewriteShapes.md,
    large = RewriteShapes.lg,
    extraLarge = RewriteShapes.lg,
    largeIncreased = RewriteShapes.lg,
    extraLargeIncreased = RewriteShapes.lg,
    extraExtraLarge = RewriteShapes.lg,
)
