package com.meoify.music.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.min

val MeoifyShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

/**
 * Continuous corners. The cubic segments start before each
 * corner instead of turning on the radius itself, giving the capsule a softer,
 * more even curvature. [smoothness] is the fraction of the radius spent on
 * that approach; 0 reproduces a regular rounded corner.
 */
class SmoothCornerShape(
    private val radius: Dp,
    private val smoothness: Float = 0.6f,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val r = with(density) { min(radius.toPx(), min(size.width, size.height) / 2f) }
        if (r <= 0f) return Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))

        val approach = r * smoothness.coerceIn(0f, 1f)
        val path = Path().apply {
            moveTo(0f, r)
            cubicTo(0f, r - approach, r - approach, 0f, r, 0f)
            lineTo(size.width - r, 0f)
            cubicTo(size.width - r + approach, 0f, size.width, r - approach, size.width, r)
            lineTo(size.width, size.height - r)
            cubicTo(
                size.width, size.height - r + approach,
                size.width - r + approach, size.height,
                size.width - r, size.height,
            )
            lineTo(r, size.height)
            cubicTo(
                r - approach, size.height,
                0f, size.height - r + approach,
                0f, size.height - r,
            )
            close()
        }
        return Outline.Generic(path)
    }
}
