package com.example.fitlog.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.sin
import kotlin.random.Random

private data class Snowflake(
    val x: Float,
    val y: Float,
    val radiusDp: Float,
    val alpha: Float,
    val speed: Float,
    val phase: Float,
    val sway: Float
)

/**
 * Лёгкий снегопад: 35–45 снежинок, плавное покачивание по синусоиде.
 * Canvas не имеет pointerInput, поэтому не перехватывает касания.
 */
@Composable
fun SnowfallOverlay(modifier: Modifier = Modifier, flakeCount: Int = 40) {
    val flakes = remember(flakeCount) {
        val random = Random(seed = 42)
        List(flakeCount) {
            Snowflake(
                x = random.nextFloat(),
                y = random.nextFloat(),
                radiusDp = 2f + random.nextFloat() * 3f,
                alpha = 0.3f + random.nextFloat() * 0.5f,
                speed = 0.02f + random.nextFloat() * 0.05f,
                phase = random.nextFloat() * 6.28f,
                sway = 0.01f + random.nextFloat() * 0.02f
            )
        }
    }

    var time by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) time += (now - last) / 1_000_000_000f
                last = now
            }
        }
    }

    Canvas(modifier) {
        flakes.forEach { flake ->
            val y = ((flake.y + time * flake.speed) % 1f) * size.height
            val rawX = flake.x + sin(time * 0.6f + flake.phase) * flake.sway
            val x = ((rawX % 1f + 1f) % 1f) * size.width
            drawCircle(
                color = Color.White.copy(alpha = flake.alpha),
                radius = flake.radiusDp.dp.toPx(),
                center = Offset(x, y)
            )
        }
    }
}

/** Снежная шапка на верхнюю границу карточки (кривые Безье). */
@Composable
fun SnowCap(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(14.dp)) {
        val w = size.width
        val h = size.height

        fun capPath(): Path = Path().apply {
            moveTo(0f, 0f)
            lineTo(w, 0f)
            lineTo(w, h * 0.50f)
            cubicTo(w * 0.78f, h * 1.05f, w * 0.62f, h * 0.30f, w * 0.50f, h * 0.72f)
            cubicTo(w * 0.34f, h * 1.10f, w * 0.18f, h * 0.28f, 0f, h * 0.60f)
            close()
        }

        translate(top = 1.5.dp.toPx()) {
            drawPath(capPath(), color = Color(0x332A6B8A))
        }
        drawPath(
            path = capPath(),
            brush = Brush.verticalGradient(
                colors = listOf(Color.White, Color(0xFFE3F2FD)),
                startY = 0f,
                endY = h
            )
        )
    }
}

/** Оборачивает карточку и рисует снежную шапку поверх её верхнего края. */
@Composable
fun SnowCapped(
    enabled: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier) {
        content()
        if (enabled) {
            SnowCap(modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth())
        }
    }
}

/** Тонкая снежная кромка вдоль верхнего края нижней навигации. */
@Composable
fun SnowEdge(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(6.dp)) {
        val w = size.width
        val h = size.height
        val step = w / 8f

        val path = Path().apply {
            moveTo(0f, h)
            lineTo(0f, h * 0.55f)
            var x = 0f
            while (x < w - 0.5f) {
                cubicTo(
                    x + step * 0.25f, h * 0.10f,
                    x + step * 0.50f, h * 0.95f,
                    (x + step).coerceAtMost(w), h * 0.45f
                )
                x += step
            }
            lineTo(w, h)
            close()
        }

        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                colors = listOf(Color.White, Color(0xFFE3F2FD))
            )
        )
    }
}
