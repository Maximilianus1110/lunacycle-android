package de.lunacycle.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import de.lunacycle.app.R
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.app.ui.theme.LocalLunaCycleColors
import de.lunacycle.app.ui.util.formatBbt
import de.lunacycle.app.ui.util.formatShortDate
import de.lunacycle.core.domain.engine.DateValidator
import de.lunacycle.core.domain.model.CycleRecord
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.TemperatureUnit
import java.time.LocalDate

@Composable
fun CycleLengthTrendChart(
    cycles: List<CycleRecord>,
    modifier: Modifier = Modifier,
) {
    val palette = LocalLunaCycleColors.current
    val completed = cycles.filter { it.cycleLengthDays != null }.takeLast(12)
    val referenceColor = palette.fertile.copy(alpha = 0.14f)
    val cycleLineColor = MaterialTheme.colorScheme.primary
    val periodBarColor = palette.period
    val outlierColor = MaterialTheme.colorScheme.error
    val axisColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)

    if (completed.isEmpty()) {
        Text(
            text = stringResource(R.string.insights_trend_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 12.dp),
        )
        return
    }

    val minVal = minOf(15, completed.minOf { it.cycleLengthDays!! } - 2)
    val maxVal = maxOf(40, completed.maxOf { it.cycleLengthDays!! } + 3)
    val span = (maxVal - minVal).coerceAtLeast(10).toFloat()

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .testTag(TestTags.INSIGHTS_TREND_CHART)
                .semantics {
                    contentDescription = "Cycle length trend chart (${completed.size} cycles)"
                },
        ) {
            val leftPad = 16.dp.toPx()
            val rightPad = 16.dp.toPx()
            val topPad = 12.dp.toPx()
            val bottomPad = 16.dp.toPx()
            val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
            val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

            fun yFor(days: Int): Float =
                topPad + chartH * (1f - ((days - minVal).toFloat() / span))

            // 21-35d physiological reference band
            val y35 = yFor(35)
            val y21 = yFor(21)
            drawRect(
                color = referenceColor,
                topLeft = Offset(leftPad, y35),
                size = Size(chartW, (y21 - y35).coerceAtLeast(1f)),
            )

            // Baseline axis
            drawLine(
                color = axisColor,
                start = Offset(leftPad, topPad + chartH),
                end = Offset(leftPad + chartW, topPad + chartH),
                strokeWidth = 1.dp.toPx(),
            )

            val step = if (completed.size == 1) 0f else chartW / (completed.size - 1).toFloat()
            val linePath = Path()
            val points = completed.mapIndexed { index, record ->
                val x = if (completed.size == 1) leftPad + chartW / 2f else leftPad + step * index
                val y = yFor(record.cycleLengthDays!!)
                if (index == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
                Triple(x, y, record)
            }

            // Period length bars along bottom
            val barWidth = (if (completed.size <= 3) 20.dp.toPx() else (chartW / completed.size) * 0.4f)
                .coerceAtMost(24.dp.toPx())
            points.forEach { (x, _, record) ->
                val periodTop = yFor(minVal + record.periodLengthDays.coerceAtMost(14))
                val barBottom = topPad + chartH
                drawRect(
                    color = periodBarColor.copy(alpha = 0.65f),
                    topLeft = Offset(x - barWidth / 2f, periodTop),
                    size = Size(barWidth, (barBottom - periodTop).coerceAtLeast(4f)),
                )
            }

            // Cycle length connecting line
            if (points.size > 1) {
                drawPath(
                    path = linePath,
                    color = cycleLineColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Cycle length points
            points.forEach { (x, y, record) ->
                val color = if (record.isOutlier) outlierColor else cycleLineColor
                drawCircle(color = color, radius = 5.dp.toPx(), center = Offset(x, y))
                drawCircle(color = Color.White, radius = 2.dp.toPx(), center = Offset(x, y))
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            completed.takeLast(4).forEach { record ->
                Text(
                    text = "${formatShortDate(record.startDate)}: ${record.cycleLengthDays}d",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (record.isOutlier) outlierColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun BbtTemperatureChart(
    logs: List<DailyLog>,
    coverlineCelsius: Double?,
    ovulationDate: LocalDate?,
    unit: TemperatureUnit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalLunaCycleColors.current
    val bbtLogs = logs.filter { it.bbtCelsius != null }.sortedBy { it.date }.takeLast(35)
    val lineColor = MaterialTheme.colorScheme.primary
    val disturbedColor = MaterialTheme.colorScheme.outline
    val ovulationColor = palette.ovulation
    val coverlineColor = palette.period

    if (bbtLogs.isEmpty()) {
        Text(
            text = stringResource(R.string.insights_bbt_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier.padding(vertical = 12.dp),
        )
        return
    }

    val minC = (bbtLogs.minOf { it.bbtCelsius!! } - 0.25).coerceAtLeast(34.0)
    val maxC = (bbtLogs.maxOf { it.bbtCelsius!! } + 0.25).coerceAtMost(42.0)
    val span = (maxC - minC).coerceAtLeast(0.6)

    Column(modifier = modifier.fillMaxWidth()) {
        if (coverlineCelsius != null) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.padding(bottom = 6.dp),
            ) {
                Text(
                    text = stringResource(
                        R.string.insights_bbt_coverline_label,
                        formatBbt(coverlineCelsius, unit),
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag(TestTags.INSIGHTS_BBT_COVERLINE),
                )
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(170.dp)
                .testTag(TestTags.INSIGHTS_BBT_CHART)
                .semantics {
                    contentDescription = "BBT temperature curve (${bbtLogs.size} points)"
                },
        ) {
            val leftPad = 14.dp.toPx()
            val rightPad = 14.dp.toPx()
            val topPad = 12.dp.toPx()
            val bottomPad = 12.dp.toPx()
            val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
            val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

            fun yForCelsius(c: Double): Float =
                topPad + chartH * (1f - ((c - minC) / span).toFloat()).coerceIn(0f, 1f)

            val step = if (bbtLogs.size == 1) 0f else chartW / (bbtLogs.size - 1).toFloat()

            // Coverline dashed line
            if (coverlineCelsius != null) {
                val cy = yForCelsius(coverlineCelsius)
                drawLine(
                    color = coverlineColor,
                    start = Offset(leftPad, cy),
                    end = Offset(leftPad + chartW, cy),
                    strokeWidth = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f),
                )
            }

            // Ovulation vertical marker if within range
            if (ovulationDate != null) {
                val ovIndex = bbtLogs.indexOfFirst { it.date == ovulationDate }
                if (ovIndex >= 0) {
                    val ox = if (bbtLogs.size == 1) leftPad + chartW / 2f else leftPad + step * ovIndex
                    drawLine(
                        color = ovulationColor.copy(alpha = 0.6f),
                        start = Offset(ox, topPad),
                        end = Offset(ox, topPad + chartH),
                        strokeWidth = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                    )
                }
            }

            // Connect undisturbed points
            val undisturbedPath = Path()
            var hasPathPoint = false
            bbtLogs.forEachIndexed { index, log ->
                val x = if (bbtLogs.size == 1) leftPad + chartW / 2f else leftPad + step * index
                val y = yForCelsius(log.bbtCelsius!!)
                if (!log.bbtDisturbed) {
                    if (!hasPathPoint) {
                        undisturbedPath.moveTo(x, y)
                        hasPathPoint = true
                    } else {
                        undisturbedPath.lineTo(x, y)
                    }
                }
            }
            if (hasPathPoint) {
                drawPath(
                    path = undisturbedPath,
                    color = lineColor,
                    style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Draw points
            bbtLogs.forEachIndexed { index, log ->
                val x = if (bbtLogs.size == 1) leftPad + chartW / 2f else leftPad + step * index
                val y = yForCelsius(log.bbtCelsius!!)
                if (log.bbtDisturbed) {
                    drawCircle(
                        color = disturbedColor,
                        radius = 4.5.dp.toPx(),
                        center = Offset(x, y),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                } else {
                    drawCircle(color = lineColor, radius = 4.5.dp.toPx(), center = Offset(x, y))
                }
            }
        }

        val minDisplay = formatBbt(bbtLogs.minOf { it.bbtCelsius!! }, unit)
        val maxDisplay = formatBbt(bbtLogs.maxOf { it.bbtCelsius!! }, unit)
        val latest = bbtLogs.last()
        val latestVal = when (unit) {
            TemperatureUnit.CELSIUS -> DateValidator.roundToTwoDecimals(latest.bbtCelsius!!)
            TemperatureUnit.FAHRENHEIT -> DateValidator.celsiusToFahrenheit(latest.bbtCelsius!!)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "$minDisplay – $maxDisplay",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${formatShortDate(latest.date)}: $latestVal ${if (unit == TemperatureUnit.CELSIUS) "°C" else "°F"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
