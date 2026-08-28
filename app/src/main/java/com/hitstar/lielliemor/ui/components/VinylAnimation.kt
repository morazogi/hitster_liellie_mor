package com.hitstar.lielliemor.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hitstar.lielliemor.ui.theme.CardBorder
import com.hitstar.lielliemor.ui.theme.CardSurface
import com.hitstar.lielliemor.ui.theme.GoldLight
import com.hitstar.lielliemor.ui.theme.WarmGold

/**
 * Animated vinyl disc that rotates continuously while [isPlaying] is `true`
 * and freezes instantly when `false`.
 *
 * The disc is drawn entirely on a [Canvas] with no image assets:
 * - Outer ring: dark gradient simulating a vinyl's label edge.
 * - Middle ring: concentric groove lines in progressively lighter grey.
 * - Center label: warm gold circle with a small spindle hole.
 * - Reflection arc: a thin white arc at ~45° to add depth.
 *
 * @param isPlaying Controls rotation. `true` → spinning at 33 RPM equivalent,
 *                  `false` → stopped at current angle.
 * @param size      Diameter of the entire disc. Defaults to 220.dp.
 * @param modifier  Standard Compose modifier.
 */
@Composable
fun VinylAnimation(
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 220.dp,
) {
    // ── Rotation animation ────────────────────────────────────────────────────
    val infiniteTransition = rememberInfiniteTransition(label = "vinyl_rotation")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue  = 360f,
        animationSpec = infiniteRepeatable(
            animation  = tween(durationMillis = 1_800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "vinyl_degrees",
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size),
    ) {
        Canvas(
            modifier = Modifier
                .size(size)
                // Apply rotation only while playing; freeze at current angle when paused.
                .rotate(if (isPlaying) rotation else 0f),
        ) {
            drawVinylDisc()
        }
    }
}

/** Draws all concentric rings and the center label on the Canvas. */
private fun DrawScope.drawVinylDisc() {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val radius = size.minDimension / 2f

    // ── Outer vinyl body (dark, near-black with indigo tint) ─────────────────
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF1A1A2E), Color(0xFF0C0C18)),
            center = Offset(cx, cy),
            radius = radius,
        ),
        radius = radius,
        center = Offset(cx, cy),
    )

    // ── Groove rings ─────────────────────────────────────────────────────────
    val grooveColours = listOf(
        Color(0xFF2A2A40),
        Color(0xFF252538),
        Color(0xFF222233),
        Color(0xFF1E1E2E),
    )
    val startRatio  = 0.35f
    val endRatio    = 0.92f
    val ringCount   = 14
    for (i in 0 until ringCount) {
        val t = i.toFloat() / (ringCount - 1)
        val r = radius * (startRatio + t * (endRatio - startRatio))
        val colour = grooveColours[i % grooveColours.size]
        drawCircle(
            color  = colour,
            radius = r,
            center = Offset(cx, cy),
            style  = Stroke(width = 1.2.dp.toPx()),
        )
    }

    // ── Center label (warm gold) ──────────────────────────────────────────────
    val labelRadius = radius * 0.28f
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(GoldLight, WarmGold, Color(0xFFAA7A10)),
            center = Offset(cx, cy),
            radius = labelRadius,
        ),
        radius = labelRadius,
        center = Offset(cx, cy),
    )

    // ── Label ring border ─────────────────────────────────────────────────────
    drawCircle(
        color  = Color(0x40000000),
        radius = labelRadius,
        center = Offset(cx, cy),
        style  = Stroke(width = 1.5.dp.toPx()),
    )

    // ── Spindle hole ─────────────────────────────────────────────────────────
    drawCircle(
        color  = Color(0xFF0C0C1A),
        radius = radius * 0.04f,
        center = Offset(cx, cy),
    )

    // ── Highlight reflection arc ──────────────────────────────────────────────
    drawArc(
        color      = Color(0x25FFFFFF),
        startAngle = 200f,
        sweepAngle = 70f,
        useCenter  = false,
        topLeft    = Offset(cx - radius * 0.75f, cy - radius * 0.75f),
        size       = androidx.compose.ui.geometry.Size(radius * 1.5f, radius * 1.5f),
        style      = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round),
    )
}
