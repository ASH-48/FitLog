package com.example.fitlog.ui.common

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

/**
 * Событие многозалпового салюта. [id] уникален для каждого запуска, поэтому
 * повторное закрытие плана (после сброса счётчика) снова запускает салют.
 */
data class FireworksTrigger(
    val id: Long,
    val durationMillis: Long
) {
    init {
        require(durationMillis > 0) { "durationMillis must be positive" }
    }
}

/** Палитра вспышек: золотой, сиреневый, бирюзовый, коралловый, изумрудный. */
private val fireworkPalettes = listOf(
    listOf(Color(0xFFFFD54F), Color(0xFFFFB300), Color(0xFFFFE082)),
    listOf(Color(0xFFBB86FC), Color(0xFFD0BCFF), Color(0xFF9D6BFF)),
    listOf(Color(0xFF40C4FF), Color(0xFF80DEEA), Color(0xFF26C6DA)),
    listOf(Color(0xFFFF8A65), Color(0xFFFFAB91), Color(0xFFFF6E40)),
    listOf(Color(0xFF69F0AE), Color(0xFFB9F6CA), Color(0xFF2E7D32))
)

private const val TWO_PI = (2.0 * PI).toFloat()

/** Запускаемая ракета: летит снизу вверх и разрывается вспышкой. */
private data class Rocket(
    val originX: Float,
    val launchDelayMillis: Int,
    val apexY: Float,
    val ascendMillis: Int,
    val palette: List<Color>,
    val sparkCount: Int,
    val sparkSpeed: Float,
    val sparkLifeMillis: Int,
    val radiusFraction: Float
)

/**
 * Настоящий многозалповый салют на Canvas: 4–5 последовательных залпов
 * из нижней части экрана вверх с раскрытием в радиальные вспышки искр,
 * плавным затуханием и гравитацией. Не перехватывает касания.
 */
@Composable
fun FireworksOverlay(
    trigger: FireworksTrigger?,
    modifier: Modifier = Modifier,
    onFinished: () -> Unit = {}
) {
    val active = trigger ?: return
    val rockets = remember(active.id) { createRockets(active) }
    var elapsedMillis by remember(active.id) { mutableLongStateOf(0L) }

    LaunchedEffect(active.id) {
        val startNanos = withFrameNanos { it }
        while (true) {
            val nowNanos = withFrameNanos { it }
            val elapsed = ((nowNanos - startNanos) / 1_000_000L).coerceAtLeast(0L)
            elapsedMillis = elapsed
            if (elapsed >= active.durationMillis) break
        }
        onFinished()
    }

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas
        val nowMs = elapsedMillis.toFloat()

        rockets.forEach { rocket ->
            val localMs = nowMs - rocket.launchDelayMillis
            if (localMs < 0f) return@forEach
            val ascend = rocket.ascendMillis.toFloat()
            if (localMs <= ascend) {
                drawAscendingRocket(rocket, localMs, ascend, width, height)
            } else {
                drawBurst(rocket, localMs - ascend, width, height)
            }
        }
    }
}

private fun DrawScope.drawAscendingRocket(
    rocket: Rocket,
    localMs: Float,
    ascendMillis: Float,
    width: Float,
    height: Float
) {
    // Ракета летит по вертикали с лёгким покачиванием по X и затуханием тяги.
    val t = (localMs / ascendMillis).coerceIn(0f, 1f)
    val eased = 1f - (1f - t) * (1f - t)
    val startX = rocket.originX * width
    val endX = (rocket.originX + 0.02f * sin(t * 9f)) * width
    val startY = height * 1.05f
    val endY = rocket.apexY * height
    val x = startX + (endX - startX) * t
    val y = startY + (endY - startY) * eased
    val trailStart = min(localMs, 120f) / 120f
    val trailLen = trailStart * 26f.dp.toPx()
    val color = rocket.palette[0]
    // Хвост ракеты: короткая яркая линия с ореолом.
    drawCircle(
        color = color.copy(alpha = 0.35f),
        radius = 3.5f.dp.toPx(),
        center = Offset(x, y)
    )
    drawCircle(
        color = color,
        radius = 1.6f.dp.toPx(),
        center = Offset(x, y)
    )
    if (trailLen > 0f) {
        drawLine(
            color = color.copy(alpha = 0.55f),
            start = Offset(x, y + trailLen),
            end = Offset(x, y + trailLen * 0.15f),
            strokeWidth = 1.2f.dp.toPx()
        )
    }
}

private fun DrawScope.drawBurst(
    rocket: Rocket,
    burstMs: Float,
    width: Float,
    height: Float
) {
    val life = rocket.sparkLifeMillis.toFloat()
    if (burstMs >= life) return
    val progress = (burstMs / life).coerceIn(0f, 1f)
    val fade = if (progress < 0.55f) {
        1f
    } else {
        ((1f - progress) / 0.45f).coerceIn(0f, 1f)
    }
    // Центр вспышки слегка опускается под гравитацией.
    val centerX = (rocket.originX + 0.02f) * width
    val centerY = rocket.apexY * height + 0.03f * height * progress * progress
    val seconds = burstMs / 1000f
    val drag = 2.2f
    val dragFactor = (1f - exp(-drag * seconds)) / drag
    val expand = rocket.sparkSpeed * seconds * dragFactor

    // Изначальная яркая сердцевина вспышки.
    if (progress < 0.18f) {
        val coreAlpha = (1f - progress / 0.18f) * 0.9f
        drawCircle(
            color = Color.White.copy(alpha = coreAlpha * fade),
            radius = (14f - progress * 40f).dp.toPx().coerceAtLeast(0f),
            center = Offset(centerX, centerY)
        )
    }

    val sparkPixels = rocket.radiusFraction * width
    repeat(rocket.sparkCount) { index ->
        val angle = (index.toFloat() / rocket.sparkCount) * TWO_PI
        // Небольшая асимметрия лучей, чтобы вспышка выглядела живой.
        val jitter = 0.86f + 0.28f * abs(sin(index * 2.399f))
        val distance = expand * jitter
        val gravityDrop = 0.22f * seconds * seconds
        val x = centerX + cos(angle) * distance * width
        val y = centerY + sin(angle) * distance * width + gravityDrop * height
        if (y > height * 1.15f || x < -width * 0.1f || x > width * 1.1f) return@repeat
        val color = rocket.palette[index % rocket.palette.size]
        val twinkle = 0.75f + 0.25f * sin(burstMs * 0.05f + index)
        val alpha = (fade * twinkle).coerceIn(0f, 1f)
        val size = (sparkPixels * (1f - progress * 0.6f)).coerceAtLeast(0.5f)
        drawCircle(
            color = color.copy(alpha = alpha * 0.30f),
            radius = size * 1.9f,
            center = Offset(x, y)
        )
        drawCircle(
            color = color.copy(alpha = alpha),
            radius = size * 0.6f,
            center = Offset(x, y)
        )
    }
}

private fun createRockets(trigger: FireworksTrigger): List<Rocket> {
    val random = Random(trigger.id * 10_453L + 101L)
    val count = 4 + random.nextInt(0, 2) // 4–5 залпов
    val slot = (trigger.durationMillis * 0.82f) / count
    return List(count) { index ->
        val palette = fireworkPalettes[(index + random.nextInt(0, fireworkPalettes.size)) % fireworkPalettes.size]
        Rocket(
            originX = 0.16f + random.nextFloat() * 0.68f,
            launchDelayMillis = (index * slot).toInt() + random.nextInt(0, 90),
            apexY = 0.16f + random.nextFloat() * 0.30f,
            ascendMillis = (650 + random.nextInt(0, 250)),
            palette = palette,
            sparkCount = 42 + random.nextInt(0, 22),
            sparkSpeed = 0.55f + random.nextFloat() * 0.30f,
            sparkLifeMillis = 1500 + random.nextInt(0, 400),
            radiusFraction = 0.008f + random.nextFloat() * 0.004f
        )
    }
}
