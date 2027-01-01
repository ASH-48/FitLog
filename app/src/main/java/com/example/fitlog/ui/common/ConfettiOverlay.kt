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

/**
 * Параметры запуска конфетти. Идентификатор [id] уникален для каждого события,
 * поэтому повторное срабатывание (например, после сброса счётчика) заново
 * запускает анимацию.
 */
data class ConfettiTrigger(
    val id: Long,
    val durationMillis: Long,
    val particleCount: Int,
    val sparkBursts: Int = 0
) {
    init {
        require(durationMillis > 0) { "durationMillis must be positive" }
        require(particleCount > 0) { "particleCount must be positive" }
        require(sparkBursts >= 0) { "sparkBursts must not be negative" }
    }
}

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
 * покачиваются и вращаются; при [ConfettiTrigger.sparkBursts] > 0 дополнительно
 * даёт залпы искр.
 */
@Composable
fun ConfettiOverlay(
    trigger: ConfettiTrigger?,
    modifier: Modifier = Modifier,
    onFinished: () -> Unit = {}
) {
    val active = trigger ?: return
    val particles = remember(active.id) { createParticles(active) }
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

private fun createParticles(trigger: ConfettiTrigger): List<ConfettiParticle> {
    val random = Random(trigger.id * 7_919L + trigger.particleCount * 104_729L + 17L)
    val particles = ArrayList<ConfettiParticle>()

    repeat(trigger.particleCount) {
        val delay = random.nextInt(0, (trigger.durationMillis * 0.45f).toInt().coerceAtLeast(1))
        val remaining = (trigger.durationMillis - delay).coerceAtLeast(600L).toInt()
        val life = remaining.coerceAtMost(2_400)
        val isCircle = random.nextFloat() < 0.28f
        particles += ConfettiParticle(
            originX = random.nextFloat(),
            originY = -0.10f - random.nextFloat() * 0.22f,
            velocityX = (random.nextFloat() - 0.5f) * 0.14f,
            velocityY = 0.62f + random.nextFloat() * 0.52f,
            gravity = 0.04f + random.nextFloat() * 0.12f,
            drag = 0f,
            swayAmplitude = 0.014f + random.nextFloat() * 0.036f,
            swayFrequency = 1.6f + random.nextFloat() * 2.6f,
            phase = random.nextFloat() * TWO_PI,
            delayMillis = delay,
            lifeMillis = life,
            sizeDp = 7f + random.nextFloat() * 7f,
            aspect = 0.35f + random.nextFloat() * 0.45f,
            spinDegreesPerSecond = (random.nextFloat() - 0.5f) * 760f,
            color = confettiColors[random.nextInt(confettiColors.size)],
            shape = if (isCircle) ConfettiShape.CIRCLE else ConfettiShape.RECT,
            fadeStart = 0.72f + random.nextFloat() * 0.16f,
            isSpark = false
        )
    }

    val burstCount = trigger.sparkBursts
    if (burstCount > 0) {
        repeat(burstCount) { burst ->
            val originX = 0.20f + (burst % 3) * 0.25f + random.nextFloat() * 0.10f
            val originY = 0.24f + random.nextFloat() * 0.14f
            val delay = 300 + burst * 320
            val sparkCount = 50
            repeat(sparkCount) { index ->
                val angle = (index.toFloat() / sparkCount) * TWO_PI + random.nextFloat() * 0.16f
                val speed = 0.36f + random.nextFloat() * 0.52f
                val life = 1000 + random.nextInt(0, 500)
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
                    sizeDp = 4f + random.nextFloat() * 4f,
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
