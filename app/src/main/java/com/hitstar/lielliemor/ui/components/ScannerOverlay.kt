package com.hitstar.lielliemor.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hitstar.lielliemor.ui.theme.WarmGold

/**
 * Full-size composable that draws an animated QR-code target frame over the camera preview.
 *
 * The overlay consists of:
 * - A semi-transparent dark scrim covering everything **outside** the target box,
 *   implemented as four solid rectangles (top, bottom, left, right) rather than
 *   a single transparent hole, to avoid Canvas clip complexity.
 * - Four animated corner brackets (L-shaped arcs) in [bracketColor] at the target box corners.
 *   The brackets pulse their alpha to create a subtle "scanning" animation.
 * - An optional thin border along the entire target box perimeter.
 *
 * @param modifier       Should fill the camera [PreviewView] exactly.
 * @param boxFraction    Fraction of the smaller screen dimension used as the target box side.
 *                       Default 0.72 gives a comfortable card-sized target.
 * @param bracketColor   Colour of the corner L-brackets. Defaults to [WarmGold].
 * @param bracketLength  Length of each bracket arm in dp. Defaults to 36.dp.
 * @param bracketWidth   Stroke width of each bracket arm in dp. Defaults to 4.dp.
 */
@Composable
fun ScannerOverlay(
    modifier: Modifier = Modifier,
    boxFraction: Float = 0.72f,
    bracketColor: Color = WarmGold,
    bracketLength: Dp = 36.dp,
    bracketWidth: Dp = 4.dp,
) {
    // ── Pulsing alpha animation for the corner brackets ───────────────────────
    val infiniteTransition = rememberInfiniteTransition(label = "scanner_pulse")
    val bracketAlpha by infiniteTransition.animateFloat(
        initialValue = 0.55f,
        targetValue  = 1.00f,
        animationSpec = infiniteRepeatable(
            animation  = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "bracket_alpha",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val boxSide = size.minDimension * boxFraction
        val boxLeft = (size.width  - boxSide) / 2f
        val boxTop  = (size.height - boxSide) / 2f
        val boxRect = androidx.compose.ui.geometry.Rect(
            left   = boxLeft,
            top    = boxTop,
            right  = boxLeft + boxSide,
            bottom = boxTop  + boxSide,
        )

        // ── Scrim — four dark panels around the target box ────────────────────
        val scrimColor = Color(0xCC000000) // 80% black
        drawRect(color = scrimColor, topLeft = Offset(0f, 0f), size = Size(size.width, boxRect.top))                                    // top
        drawRect(color = scrimColor, topLeft = Offset(0f, boxRect.bottom), size = Size(size.width, size.height - boxRect.bottom))       // bottom
        drawRect(color = scrimColor, topLeft = Offset(0f, boxRect.top), size = Size(boxRect.left, boxSide))                            // left
        drawRect(color = scrimColor, topLeft = Offset(boxRect.right, boxRect.top), size = Size(size.width - boxRect.right, boxSide))   // right

        // ── Target box thin border ────────────────────────────────────────────
        drawRoundRect(
            color       = bracketColor.copy(alpha = bracketAlpha * 0.35f),
            topLeft     = Offset(boxRect.left, boxRect.top),
            size        = Size(boxSide, boxSide),
            cornerRadius = CornerRadius(12.dp.toPx()),
            style       = Stroke(width = 1.dp.toPx()),
        )

        // ── Corner brackets ───────────────────────────────────────────────────
        val bLen  = bracketLength.toPx()
        val bWidth = bracketWidth.toPx()
        val color = bracketColor.copy(alpha = bracketAlpha)
        val corners = listOf(
            // Top-left
            Pair(Offset(boxRect.left, boxRect.top + bLen), Offset(boxRect.left, boxRect.top)) to Offset(boxRect.left + bLen, boxRect.top),
            // Top-right
            Pair(Offset(boxRect.right - bLen, boxRect.top), Offset(boxRect.right, boxRect.top)) to Offset(boxRect.right, boxRect.top + bLen),
            // Bottom-left
            Pair(Offset(boxRect.left, boxRect.bottom - bLen), Offset(boxRect.left, boxRect.bottom)) to Offset(boxRect.left + bLen, boxRect.bottom),
            // Bottom-right
            Pair(Offset(boxRect.right - bLen, boxRect.bottom), Offset(boxRect.right, boxRect.bottom)) to Offset(boxRect.right, boxRect.bottom - bLen),
        )

        for ((arm1, arm2End) in corners) {
            val (arm1Start, cornerPoint) = arm1
            // Vertical arm
            drawLine(color = color, start = arm1Start, end = cornerPoint, strokeWidth = bWidth, cap = StrokeCap.Round)
            // Horizontal arm
            drawLine(color = color, start = cornerPoint, end = arm2End, strokeWidth = bWidth, cap = StrokeCap.Round)
        }
    }
}
