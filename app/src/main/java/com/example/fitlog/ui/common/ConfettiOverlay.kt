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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

enum class ConfettiKind(val durationMillis: Long) {
    SMALL(1_500L),
    BIG(2_800L)
}

data class ConfettiTrigger(
    val id: Long,
    val kind: ConfettiKind
)

private val confettiColors = listOf(
    Color(0xFFBB86FC),
    Color(0xFFEFB8C8),
    Color(0xFF80DEEA),
    Color(0xFFFFD54F),
    Color(0xFF69F0AE),
    Color(0xFFFF8A65),
    Color(0xFF64B5F6),
    Color(0xFFFFFFFF)
)

private enum class ConfettiShape { RECT, CIRCLE }

private data class ConfettiParticle(
    val originX: Float,
    val originY: Float,
    /** Скорость по X в долях ширины в секунду. */
    val velocityX: Float,
    /** Скорость по Y в долях высоты в секунду. */
    val velocityY: Float,
    val gravity: Float,
    val drag: Float,
    val swayAmplitude: Float,
    val swayFrequency: Float,
    val phase: Float,
    val delayMillis: Int,
    val lifeMillis: Int,
    val sizeDp: Float,
    val aspect: Float,
    val spinDegreesPerSecond: Float,
    val color: Color,
    val shape: ConfettiShape,
    val fadeStart: Float,
    val isSpark: Boolean
)

/**
 * Лёгкое конфетти на Canvas: не перехватывает касания, частицы падают,
 * покачиваются и вращаются; большой салют дополнительно даёт залпы искр.
 */
@Composable
fun ConfettiOverlay(
    trigger: ConfettiTrigger?,
    modifier: Modifier = Modifier,
    onFinished: () -> Unit = {}
) {
    val active = trigger ?: return
    val particles = remember(active.id) { createParticles(active.id, active.kind) }
    var elapsedMillis by remember(active.id) { mutableLongStateOf(0L) }

    LaunchedEffect(active.id) {
        val startNanos = withFrameNanos { it }
        while (true) {
            val nowNanos = withFrameNanos { it }
            val elapsed = ((nowNanos - startNanos) / 1_000_000L).coerceAtLeast(0L)
            elapsedMillis = elapsed
            if (elapsed >= active.kind.durationMillis) break
        }
        onFinished()
    }

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas
        val nowMs = elapsedMillis.toFloat()

        particles.forEach { particle ->
            val localMs = nowMs - particle.delayMillis
            if (localMs < 0f || localMs > particle.lifeMillis) return@forEach

            val seconds = localMs / 1000f
            val progress = (localMs / particle.lifeMillis).coerceIn(0f, 1f)
            val fade = if (progress <= particle.fadeStart) {
                1f
            } else {
                ((1f - progress) / (1f - particle.fadeStart)).coerceIn(0f, 1f)
            }
            val dragFactor = if (particle.drag > 0f) {
                (1f - exp(-particle.drag * seconds)) / particle.drag
            } else {
                1f
            }
            val xFraction = particle.originX +
                particle.velocityX * seconds * dragFactor +
                sin(particle.phase + seconds * particle.swayFrequency) * particle.swayAmplitude
            val yFraction = particle.originY +
                particle.velocityY * seconds * dragFactor +
                particle.gravity * seconds * seconds * 0.5f
            if (yFraction > 1.12f || yFraction < -0.3f) return@forEach

            val x = xFraction * width
            val y = yFraction * height
            val baseColor = particle.color.copy(alpha = particle.color.alpha * fade)
            val baseSize = with(this) { particle.sizeDp.dp.toPx() }

            when (particle.shape) {
                ConfettiShape.CIRCLE -> {
                    if (particle.isSpark) {
                        drawCircle(
                            color = baseColor.copy(alpha = baseColor.alpha * 0.25f),
                            radius = baseSize * 1.8f * (1f - progress * 0.5f),
                            center = Offset(x, y)
                        )
                        drawCircle(
                            color = baseColor,
                            radius = (baseSize * 0.5f * (1f - progress * 0.55f)).coerceAtLeast(0.5f),
                            center = Offset(x, y)
                        )
                    } else {
                        drawCircle(color = baseColor, radius = baseSize * 0.5f, center = Offset(x, y))
                    }
                }

                ConfettiShape.RECT -> {
                    val rotation = particle.phase * 57.2958f +
                        particle.spinDegreesPerSecond * seconds
                    val flutter = kotlin.math.abs(
                        cos(particle.phase + seconds * particle.swayFrequency * 0.8f)
                    )
                    val rectWidth = baseSize * particle.aspect * (0.25f + 0.75f * flutter)
                    val rectHeight = baseSize
                    rotate(degrees = rotation, pivot = Offset(x, y)) {
                        drawRect(
                            color = baseColor,
                            topLeft = Offset(x - rectWidth / 2f, y - rectHeight / 2f),
                            size = Size(rectWidth, rectHeight)
                        )
                    }
                }
            }
        }
    }
}

private fun createParticles(triggerId: Long, kind: ConfettiKind): List<ConfettiParticle> {
    val random = Random(triggerId * 7_919L + kind.ordinal * 104_729L + 17L)
    val particles = ArrayList<ConfettiParticle>()

    val confettiCount = if (kind == ConfettiKind.SMALL) 42 else 66
    repeat(confettiCount) {
        val delay = random.nextInt(0, if (kind == ConfettiKind.SMALL) 320 else 1_250)
        val remaining = (kind.durationMillis - delay).coerceAtLeast(600L).toInt()
        val life = remaining.coerceAtMost(2_000)
        val isCircle = random.nextFloat() < 0.28f
        particles += ConfettiParticle(
            originX = random.nextFloat(),
            originY = -0.10f - random.nextFloat() * 0.22f,
            velocityX = (random.nextFloat() - 0.5f) * 0.12f,
            velocityY = 0.58f + random.nextFloat() * 0.48f,
            gravity = 0.04f + random.nextFloat() * 0.12f,
            drag = 0f,
            swayAmplitude = 0.012f + random.nextFloat() * 0.032f,
            swayFrequency = 1.6f + random.nextFloat() * 2.6f,
            phase = random.nextFloat() * TWO_PI,
            delayMillis = delay,
            lifeMillis = life,
            sizeDp = 5f + random.nextFloat() * 6f,
            aspect = 0.35f + random.nextFloat() * 0.45f,
            spinDegreesPerSecond = (random.nextFloat() - 0.5f) * 760f,
            color = confettiColors[random.nextInt(confettiColors.size)],
            shape = if (isCircle) ConfettiShape.CIRCLE else ConfettiShape.RECT,
            fadeStart = 0.72f + random.nextFloat() * 0.16f,
            isSpark = false
        )
    }

    if (kind == ConfettiKind.BIG) {
        val bursts = listOf(
            Triple(0.28f, 0.30f, 260),
            Triple(0.72f, 0.24f, 520),
            Triple(0.50f, 0.38f, 840)
        )
        bursts.forEach { (originX, originY, delay) ->
            val sparkCount = 42
            repeat(sparkCount) { index ->
                val angle = (index.toFloat() / sparkCount) * TWO_PI + random.nextFloat() * 0.16f
                val speed = 0.34f + random.nextFloat() * 0.48f
                val life = 900 + random.nextInt(0, 450)
                particles += ConfettiParticle(
                    originX = originX,
                    originY = originY,
                    velocityX = cos(angle) * speed,
                    velocityY = sin(angle) * speed * 0.92f,
                    gravity = 0.16f + random.nextFloat() * 0.10f,
                    drag = 1.9f + random.nextFloat() * 0.9f,
                    swayAmplitude = 0f,
                    swayFrequency = 0f,
                    phase = random.nextFloat() * TWO_PI,
                    delayMillis = delay + random.nextInt(0, 90),
                    lifeMillis = life,
                    sizeDp = 3.5f + random.nextFloat() * 3.5f,
                    aspect = 1f,
                    spinDegreesPerSecond = 0f,
                    color = confettiColors[random.nextInt(confettiColors.size)],
                    shape = ConfettiShape.CIRCLE,
                    fadeStart = 0.45f + random.nextFloat() * 0.15f,
                    isSpark = true
                )
            }
        }
    }
    return particles
}

private const val TWO_PI = (2.0 * PI).toFloat()
