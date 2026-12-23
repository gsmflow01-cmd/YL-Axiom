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
 * on a desk task. A light runs along the existing border line itself (inside the edge, no outer
 * halo) with a faint accent base ring and a slow pulse. Idle keeps the plain static border.
 * With reduce motion on, a steady accent ring replaces the running light.
 */
@Composable
fun ComposerGlowBorder(modifier: Modifier = Modifier, reduceMotion: Boolean = false) {
    val accent = MikaTheme.colors.accent
    val head = lerp(accent, Color.White, 0.55f)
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
            animationSpec = infiniteRepeatable(tween(2000, easing = LinearEasing), RepeatMode.Restart),
            label = "composer-glow-orbit",
        ).value
        pulse = transition.animateFloat(
            initialValue = 0.85f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "composer-glow-pulse",
        ).value
    }
    Box(
        modifier.drawBehind {
            // Keep every stroke inside the composer edge so nothing orbits outside the box.
            val lineInset = 1.dp.toPx()
            val lineRadius = (MikaRadius.Sheet.toPx() - lineInset).coerceAtLeast(0f)
            val lineTopLeft = Offset(lineInset, lineInset)
            val lineSize = Size(size.width - lineInset * 2f, size.height - lineInset * 2f)
            val lineCorners = CornerRadius(lineRadius)
            if (reduceMotion) {
                drawRoundRect(accent, lineTopLeft, lineSize, lineCorners, style = Stroke(1.4.dp.toPx()))
                return@drawBehind
            }
            // Base accent border: the old border line becomes alive even between light passes.
            drawRoundRect(accent.copy(alpha = 0.38f * pulse), lineTopLeft, lineSize, lineCorners, style = Stroke(1.4.dp.toPx()))
            val center = Offset(size.width / 2f, size.height / 2f)
            val sweep = Brush.sweepGradient(
                0f to tail,
                0.42f to tail,
                0.58f to accent.copy(alpha = 0.35f),
                0.69f to accent.copy(alpha = 0.85f),
                0.77f to head,
                0.84f to accent,
                0.92f to accent.copy(alpha = 0.25f),
                1f to tail,
                center = center,
            )
            rotate(degrees = orbitDegrees, pivot = center) {
                // Soft inner sheen hugging the border line.
                val glowInset = 2.dp.toPx()
                drawRoundRect(
                    sweep,
                    Offset(glowInset, glowInset),
                    Size(size.width - glowInset * 2f, size.height - glowInset * 2f),
                    CornerRadius((MikaRadius.Sheet.toPx() - glowInset).coerceAtLeast(0f)),
                    style = Stroke(2.6.dp.toPx(), cap = StrokeCap.Round),
                    alpha = 0.16f * pulse,
                )
                // Running light on the border line itself.
                drawRoundRect(sweep, lineTopLeft, lineSize, lineCorners, style = Stroke(1.7.dp.toPx(), cap = StrokeCap.Round), alpha = pulse)
            }
        },
    )
}
