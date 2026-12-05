package com.thearkspa.owner

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ArkBackdropIvory = Color(0xFFF7F2E7)
private val ArkBackdropSage = Color(0xFFE9EEE8)
private val ArkBackdropGold = Color(0xFFC99A3A)
private val ArkBackdropGreen = Color(0xFF073F2D)

/** Lightweight animated brand wallpaper inspired by the Web Admin's moving 3D rings. */
@Composable
fun rememberArkPremiumBackdrop(): Modifier {
    val transition = rememberInfiniteTransition(label = "ark-premium-wallpaper")
    val phase = transition.animateFloat(
        initialValue = -0.12f,
        targetValue = 0.12f,
        animationSpec = infiniteRepeatable(tween(12000), RepeatMode.Reverse),
        label = "ark-wallpaper-wave"
    ).value
    return Modifier.drawBehind {
        drawRect(
            Brush.linearGradient(
                listOf(ArkBackdropIvory, Color(0xFFE1E7DF), Color(0xFFF6F1E7)),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
        )
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0x24E7C66B), Color.Transparent),
                center = Offset(size.width * (0.12f + phase), size.height * 0.10f),
                radius = size.minDimension * 0.78f
            ),
            radius = size.minDimension * 0.78f,
            center = Offset(size.width * (0.12f + phase), size.height * 0.10f)
        )
        drawCircle(
            Brush.radialGradient(
                listOf(Color(0x1C073F2D), Color.Transparent),
                center = Offset(size.width * (0.92f - phase), size.height * 0.86f),
                radius = size.minDimension * 0.72f
            ),
            radius = size.minDimension * 0.72f,
            center = Offset(size.width * (0.92f - phase), size.height * 0.86f)
        )
        val center = Offset(size.width * (0.82f - phase), size.height * 0.20f)
        val base = size.minDimension * 0.34f
        listOf(0.72f, 0.94f, 1.17f, 1.40f).forEachIndexed { index, scale ->
            drawCircle(
                color = if (index % 2 == 0) ArkBackdropGold.copy(alpha = 0.13f)
                    else ArkBackdropGreen.copy(alpha = 0.075f),
                radius = base * scale,
                center = center,
                style = Stroke(width = (if (index % 2 == 0) 1.2f else 0.8f).dp.toPx())
            )
        }
    }
}
