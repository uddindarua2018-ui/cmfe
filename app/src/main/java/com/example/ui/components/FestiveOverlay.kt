package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.theme.ChristmasCranberry
import com.example.theme.ChristmasFrostTint
import com.example.theme.ChristmasGold
import com.example.theme.ChristmasPineMid
import com.example.theme.ChristmasWarmGold
import com.example.theme.MarineTealLight
import com.example.theme.SlateSurface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class SnowFlakeSeed(
    val xFraction: Float,
    val yOffset: Float,
    val radiusDp: Float,
    val speedFactor: Float,
    val driftAmplitudeDp: Float,
    val phaseOffset: Float,
    val alpha: Float
)

@Composable
fun SnowfallCanvas(
    modifier: Modifier = Modifier,
    lightOnDark: Boolean = false,
    flakeCount: Int = 24
) {
    val seeds = remember(flakeCount) {
        val rng = Random(20261225)
        List(flakeCount) {
            SnowFlakeSeed(
                xFraction = rng.nextFloat(),
                yOffset = rng.nextFloat(),
                radiusDp = 1.6f + rng.nextFloat() * 2.4f,
                speedFactor = 0.7f + rng.nextFloat() * 0.7f,
                driftAmplitudeDp = 6f + rng.nextFloat() * 10f,
                phaseOffset = rng.nextFloat() * (2f * PI.toFloat()),
                alpha = if (lightOnDark) {
                    0.22f + rng.nextFloat() * 0.42f
                } else {
                    0.35f + rng.nextFloat() * 0.40f
                }
            )
        }
    }

    val transition = rememberInfiniteTransition(label = "christmas_snowfall")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "snowfall_progress"
    )

    val flakeColor = if (lightOnDark) SlateSurface else Color(0xFF94A3B8)
    val accentColor = if (lightOnDark) ChristmasWarmGold else MarineTealLight

    Canvas(modifier = modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        seeds.forEachIndexed { idx, flake ->
            val yFraction = (flake.yOffset + progress * flake.speedFactor) % 1f
            val baseX = flake.xFraction * size.width
            val driftPx = sin(progress * 2f * PI.toFloat() + flake.phaseOffset) *
                flake.driftAmplitudeDp.dp.toPx()
            val x = (baseX + driftPx).coerceIn(0f, size.width)
            val y = yFraction * size.height
            val color = if (idx % 6 == 0) accentColor else flakeColor
            drawCircle(
                color = color.copy(alpha = flake.alpha),
                radius = flake.radiusDp.dp.toPx(),
                center = Offset(x, y)
            )
        }
    }
}

@Composable
fun FestiveStringLightsBar(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "fairy_lights")
    val twinkle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "twinkle_phase"
    )

    val bulbColors = remember {
        listOf(
            ChristmasCranberry,
            ChristmasGold,
            Color(0xFF10B981),
            ChristmasWarmGold,
            Color(0xFF0EA5E9)
        )
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
    ) {
        if (size.width <= 0f) return@Canvas
        val wireColor = Color(0xFF64748B).copy(alpha = 0.35f)
        val segments = 12
        val segWidth = size.width / segments.toFloat()

        val wirePath = Path().apply {
            moveTo(0f, 2.dp.toPx())
            for (i in 0 until segments) {
                val x1 = i * segWidth
                val x2 = (i + 1) * segWidth
                val midX = (x1 + x2) / 2f
                quadraticTo(midX, 8.dp.toPx(), x2, 2.dp.toPx())
            }
        }
        drawPath(
            path = wirePath,
            color = wireColor,
            style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round)
        )

        for (i in 0 until segments) {
            val midX = (i + 0.5f) * segWidth
            val bulbY = 6.5.dp.toPx()
            val color = bulbColors[i % bulbColors.size]
            val phase = if (i % 2 == 0) twinkle else 1f - twinkle
            val alpha = 0.55f + 0.45f * phase

            drawCircle(
                color = color.copy(alpha = 0.18f * alpha),
                radius = 5.dp.toPx(),
                center = Offset(midX, bulbY)
            )
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = 2.4.dp.toPx(),
                center = Offset(midX, bulbY)
            )
        }
    }
}

@Composable
fun FestiveHollyCornerAccent(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(44.dp)) {
        val w = size.width
        val h = size.height
        // Left evergreen leaf
        val leaf1 = Path().apply {
            moveTo(w * 0.65f, h * 0.25f)
            quadraticTo(w * 0.28f, h * 0.12f, w * 0.18f, h * 0.46f)
            quadraticTo(w * 0.45f, h * 0.54f, w * 0.65f, h * 0.25f)
        }
        drawPath(leaf1, color = ChristmasPineMid.copy(alpha = 0.85f))

        // Right evergreen leaf
        val leaf2 = Path().apply {
            moveTo(w * 0.68f, h * 0.28f)
            quadraticTo(w * 0.92f, h * 0.44f, w * 0.80f, h * 0.78f)
            quadraticTo(w * 0.55f, h * 0.60f, w * 0.68f, h * 0.28f)
        }
        drawPath(leaf2, color = Color(0xFF166534).copy(alpha = 0.9f))

        // Three cranberry berries
        val berryRadius = 3.2.dp.toPx()
        drawCircle(ChristmasCranberry, radius = berryRadius, center = Offset(w * 0.62f, h * 0.30f))
        drawCircle(ChristmasCranberry, radius = berryRadius, center = Offset(w * 0.72f, h * 0.36f))
        drawCircle(Color(0xFFEF4444), radius = berryRadius * 0.85f, center = Offset(w * 0.62f, h * 0.40f))

        // Subtle gold sparkle dot
        val angle = 0f
        val starCenter = Offset(w * 0.36f, h * 0.72f)
        drawCircle(
            color = ChristmasWarmGold.copy(alpha = 0.85f),
            radius = 2.dp.toPx(),
            center = Offset(
                starCenter.x + cos(angle) * 1.dp.toPx(),
                starCenter.y + sin(angle) * 1.dp.toPx()
            )
        )
    }
}

@Composable
fun FestiveHolidayBadge(
    label: String = "Merry Christmas",
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = SlateSurface.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, ChristmasWarmGold.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.AcUnit,
                contentDescription = null,
                tint = ChristmasWarmGold,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = ChristmasFrostTint
            )
        }
    }
}
