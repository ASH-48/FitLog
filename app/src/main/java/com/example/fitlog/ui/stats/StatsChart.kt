package com.example.fitlog.ui.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

/**
 * Столбчатый график на чистом Canvas.
 *
 * Архитектура: `Row` из прижатой к левому краю колонки оси Y (ширина ровно
 * под текущие цифры, выравнивание по левому краю, 6dp до графика) и
 * прокручиваемой области в `BoxWithConstraints(weight(1f).clipToBounds())`.
 *
 * - Ширина контента: `max(maxWidth, points * 20dp)`. Пока столбцов мало, шаг
 *   растягивается на всю доступную ширину; когда столбцов много, включается
 *   `horizontalScroll` с автопрокруткой в правый край к свежим датам.
 * - Подписи оси Y (max/mid/0) стоят строго на высоте сеточных линий, «0» — на
 *   базовой линии; высота столбцов привязана к делениям без лишних отступов.
 * - Под областью дат — интерактивный ползунок прокрутки (только когда столбцы
 *   не помещаются в ширину): дорожка с ползунком, перетаскивание пальцем и тап
 *   для быстрой перемотки.
 * - Столбец выбирается одиночным тапом и ведением пальца по графику.
 */
@Composable
internal fun StatsBarChart(
    days: List<DayValue>,
    axisValueLabel: (Long) -> String,
    dateLabel: (Long) -> String,
    onBarTap: (DayValue) -> Unit,
    selectedDayEpochDay: Long?,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    val barColor = MaterialTheme.colorScheme.primary
    val selectedBarColor = MaterialTheme.colorScheme.tertiary
    val axisLabelColor = MaterialTheme.colorScheme.outline
    val dateLabelColor = MaterialTheme.colorScheme.outline
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val thumbColor = MaterialTheme.colorScheme.primary
    val textMeasurer = rememberTextMeasurer()
    val axisStyle = MaterialTheme.typography.labelSmall
    val density = LocalDensity.current

    val maxValue = (days.maxOfOrNull { it.value } ?: 0L).coerceAtLeast(1L)
    val midValue = maxValue / 2

    // Ширина колонки оси Y — ровно под самую широкую текущую подпись.
    val axisMeasureStyle = TextStyle(
        fontSize = axisStyle.fontSize,
        fontWeight = axisStyle.fontWeight,
        color = axisLabelColor
    )
    val axisTexts = buildList {
        add(axisValueLabel(maxValue))
        if (midValue > 0L && midValue < maxValue) add(axisValueLabel(midValue))
        add(axisValueLabel(0L))
    }
    val axisWidthDp = with(density) {
        axisTexts
            .maxOf { textMeasurer.measure(text = it, style = axisMeasureStyle).size.width }
            .toDp()
    }

    Row(modifier = modifier.fillMaxWidth()) {
        // ------------------------------------------------ ось Y (фиксированная)
        Canvas(
            modifier = Modifier
                .width(axisWidthDp)
                .height(ChartTotal)
        ) {
            val baseline = (AxisTopPad + BarsArea).toPx()
            val topLine = AxisTopPad.toPx()
            val midLine = topLine + BarsArea.toPx() / 2f

            fun drawAxisLabel(text: String, y: Float) {
                val measured = textMeasurer.measure(
                    text = text,
                    style = axisMeasureStyle
                )
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(x = 0f, y = y - measured.size.height / 2f)
                )
            }

            drawAxisLabel(axisValueLabel(maxValue), topLine)
            if (midValue > 0L && midValue < maxValue) {
                drawAxisLabel(axisValueLabel(midValue), midLine)
            }
            drawAxisLabel(axisValueLabel(0L), baseline)
        }

        Spacer(Modifier.width(AxisGap))

        // ------------------------------------------- прокручиваемая область
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .clipToBounds()
        ) {
            val viewportWidthDp = maxWidth
            val contentWidth = maxOf(viewportWidthDp, MinBarStep * days.size)
            val scrollable = contentWidth > viewportWidthDp
            val scrollState = rememberScrollState()

            // При открытии и смене периода — к самым свежим датам (правый край).
            LaunchedEffect(days, contentWidth) {
                if (scrollable) {
                    withFrameNanos { }
                    scrollState.scrollTo(scrollState.maxValue)
                }
            }

            val stepPx = with(density) { contentWidth.toPx() } / days.size.coerceAtLeast(1)

            fun selectAtViewportX(viewportX: Float) {
                if (days.isEmpty()) return
                val contentX = viewportX + scrollState.value
                val index = (contentX / stepPx).toInt().coerceIn(0, days.lastIndex)
                onBarTap(days[index])
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(ChartTotal)
                        // Внешний детектор: выигрывает жест у scrollable и сам
                        // управляет прокруткой, совмещая её с выбором столбца.
                        .pointerInput(days, stepPx, scrollable) {
                            detectTapGestures { offset -> selectAtViewportX(offset.x) }
                        }
                        .pointerInput(days, stepPx, scrollable) {
                            detectHorizontalDragGestures { change, dragAmount ->
                                if (scrollable) {
                                    scrollState.dispatchRawDelta(-dragAmount)
                                }
                                selectAtViewportX(change.position.x)
                                change.consume()
                            }
                        }
                        .then(
                            if (scrollable) Modifier.horizontalScroll(scrollState) else Modifier
                        )
                ) {
                    Canvas(
                        modifier = Modifier
                            .width(contentWidth)
                            .height(ChartTotal)
                    ) {
                        if (days.isEmpty()) return@Canvas
                        val width = size.width
                        val baseline = (AxisTopPad + BarsArea).toPx()
                        val topLine = AxisTopPad.toPx()
                        val areaHeight = baseline - topLine
                        val barStep = width / days.size
                        val barWidth = min(BarWidth.toPx(), barStep * 0.66f)

                        // Горизонтальная сетка: базовая линия, 1/3, 2/3, максимум.
                        for (i in 0..3) {
                            val y = baseline - areaHeight * i / 3f
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, y),
                                end = Offset(width, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        // Столбцы: высота строго по делениям сетки.
                        days.forEachIndexed { index, day ->
                            if (day.value <= 0L) return@forEachIndexed
                            val barHeight = areaHeight * day.value / maxValue
                            val centerX = barStep * index + barStep / 2f
                            val selected = selectedDayEpochDay == day.dayEpochDay
                            drawRoundRect(
                                color = if (selected) selectedBarColor else barColor,
                                topLeft = Offset(
                                    centerX - barWidth / 2f,
                                    baseline - barHeight
                                ),
                                size = Size(barWidth, barHeight),
                                cornerRadius = CornerRadius(2.dp.toPx())
                            )
                        }

                        // Подписи дат: каждый столбец для коротких периодов,
                        // каждые 3–5 столбцов для длинных.
                        val labelEvery = if (days.size <= 7) {
                            1
                        } else {
                            ((days.size + 9) / 10).coerceIn(3, 5)
                        }
                        val labelIndices = buildList {
                            for (i in 0 until days.size step labelEvery) add(i)
                            val last = days.lastIndex
                            if (last % labelEvery != 0 && last - this.last() >= 2) add(last)
                        }
                        labelIndices.sorted().forEach { index ->
                            val day = days[index]
                            val measured = textMeasurer.measure(
                                text = dateLabel(day.dayEpochDay),
                                style = TextStyle(
                                    fontSize = axisStyle.fontSize,
                                    fontWeight = axisStyle.fontWeight,
                                    color = dateLabelColor
                                )
                            )
                            val centerX = barStep * index + barStep / 2f
                            drawText(
                                textLayoutResult = measured,
                                topLeft = Offset(
                                    x = (centerX - measured.size.width / 2f)
                                        .coerceIn(0f, width - measured.size.width),
                                    y = baseline + 2.dp.toPx()
                                )
                            )
                        }
                    }
                }

                // --------------------------------------- ползунок прокрутки
                // Только когда контент реально шире области: у неаттаченного
                // ScrollState maxValue = Int.MAX_VALUE, а canScrollForward = true,
                // поэтому опираемся на фактическую ширину контента.
                if (scrollable) {
                    val viewportPx = with(density) { viewportWidthDp.toPx() }
                    val contentPx = with(density) { contentWidth.toPx() }
                    // Ползунок пропорционален видимой области, но не уже 32dp.
                    val thumbPx = max(
                        with(density) { ThumbMinWidth.toPx() },
                        viewportPx * viewportPx / contentPx
                    )
                    val trackScrollPx = (viewportPx - thumbPx).coerceAtLeast(1f)
                    val scrollFraction = scrollState.value.toFloat() / scrollState.maxValue
                    val thumbOffsetPx = scrollFraction * trackScrollPx

                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(trackColor)
                            .pointerInput(trackScrollPx, thumbPx, scrollState.maxValue) {
                                detectTapGestures { offset ->
                                    val target = (
                                        (offset.x - thumbPx / 2f) / trackScrollPx
                                        ).coerceIn(0f, 1f) * scrollState.maxValue
                                    scrollState.dispatchRawDelta(target - scrollState.value)
                                }
                            }
                            .pointerInput(trackScrollPx, thumbPx, scrollState.maxValue) {
                                detectHorizontalDragGestures { change, dragAmount ->
                                    scrollState.dispatchRawDelta(
                                        dragAmount / trackScrollPx * scrollState.maxValue
                                    )
                                    change.consume()
                                }
                            }
                    ) {
                        Box(
                            modifier = Modifier
                                .offset(x = with(density) { thumbOffsetPx.toDp() })
                                .width(with(density) { thumbPx.toDp() })
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(3.dp))
                                .background(thumbColor)
                        )
                    }
                }
            }
        }
    }
}

/** Отступ между цифрами оси Y и областью столбцов. */
private val AxisGap = 6.dp

/** Отступ от верха канвы до линии максимума (чтобы подпись max не резалась). */
private val AxisTopPad = 10.dp

/** Высота области столбцов: от линии максимума до базовой линии. */
private val BarsArea = 150.dp

/** Полоса под базовой линией под подписи дат. */
private val XLabelHeight = 18.dp

/** Полная высота канвы графика. */
private val ChartTotal = AxisTopPad + BarsArea + XLabelHeight

/** Минимальный шаг одного дня; при переполнении включается прокрутка. */
private val MinBarStep = 20.dp

/** Максимальная ширина столбца. */
private val BarWidth = 12.dp

/** Минимальная ширина ползунка скроллбара. */
private val ThumbMinWidth = 32.dp
