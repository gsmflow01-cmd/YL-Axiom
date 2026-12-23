package com.wangzan101.mika.fork.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.wangzan101.mika.ui.theme.MikaRadius
import com.wangzan101.mika.ui.theme.MikaTheme

/**
 * FORK(ui): live border for the chat composer while Mika is replying, running a task or waiting
 * on a desk task. A bright comet orbits the rounded edge with a soft halo and a slow pulse.
 * Idle uses the plain static border. With reduce motion on, a steady accent ring replaces the orbit.
 */
@Composable
fun ComposerGlowBorder(modifier: Modifier = Modifier, reduceMotion: Boolean = false) {
    val c = MikaTheme.colors
    val accent = c.accent
    val head = lerp(accent, Color.White, 0.45f)
    val tail = accent.copy(alpha = 0f)
    val orbitDegrees: Float
    val pulse: Float
    if (reduceMotion) {
        orbitDegrees = 0f
        pulse = 1f
    } else {
        val transition = rememberInfiniteTransition(label = "composer-glow")
        orbitDegrees = transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
            label = "composer-glow-orbit",
        ).value
        pulse = transition.animateFloat(
            initialValue = 0.82f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "composer-glow-pulse",
        ).value
    }
    Box(
        modifier.drawBehind {
            val inset = 1.dp.toPx()
            val radius = (MikaRadius.Sheet.toPx() - inset).coerceAtLeast(0f)
            val topLeft = Offset(inset, inset)
            val drawSize = Size(size.width - inset * 2f, size.height - inset * 2f)
            val corners = CornerRadius(radius)
            if (reduceMotion) {
                drawRoundRect(accent.copy(alpha = 0.18f), topLeft, drawSize, corners, style = Stroke(5.dp.toPx()))
                drawRoundRect(accent, topLeft, drawSize, corners, style = Stroke(1.8.dp.toPx()))
                return@drawBehind
            }
            // Faint base ring so the edge still reads as alive between comet passes.
            drawRoundRect(accent.copy(alpha = 0.16f), topLeft, drawSize, corners, style = Stroke(1.2.dp.toPx()))
            val center = Offset(size.width / 2f, size.height / 2f)
            val sweep = Brush.sweepGradient(
                0f to tail,
                0.45f to tail,
                0.60f to accent.copy(alpha = 0.30f),
                0.70f to accent.copy(alpha = 0.80f),
                0.78f to head,
                0.85f to accent,
                0.93f to accent.copy(alpha = 0.20f),
                1f to tail,
                center = center,
            )
            rotate(degrees = orbitDegrees, pivot = center) {
                drawRoundRect(sweep, topLeft, drawSize, corners, style = Stroke(10.dp.toPx(), cap = StrokeCap.Round), alpha = 0.10f * pulse)
                drawRoundRect(sweep, topLeft, drawSize, corners, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round), alpha = 0.24f * pulse)
                drawRoundRect(sweep, topLeft, drawSize, corners, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round), alpha = 0.95f * pulse)
            }
        },
    )
}
