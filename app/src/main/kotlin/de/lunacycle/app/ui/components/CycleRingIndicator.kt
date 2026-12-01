package de.lunacycle.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.lunacycle.app.R
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.app.ui.theme.LocalLunaCycleColors
import de.lunacycle.app.ui.util.labelRes
import de.lunacycle.core.domain.model.CyclePhase
import de.lunacycle.core.domain.model.CyclePrediction
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun CycleRingIndicator(
    prediction: CyclePrediction,
    discreetMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LocalLunaCycleColors.current
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val primaryColor = MaterialTheme.colorScheme.primary

    val totalDays = prediction.predictedCycleLength.coerceAtLeast(15)
    val currentDay = prediction.currentCycleDay
    val progress = if (prediction.hasPeriodData && currentDay != null) {
        (currentDay.toFloat() / totalDays.toFloat()).coerceIn(0.02f, 1f)
    } else {
        0f
    }

    val arcColor = when {
        discreetMode -> primaryColor
        !prediction.hasPeriodData -> primaryColor
        prediction.currentPhase == CyclePhase.MENSTRUATION -> palette.period
        prediction.currentPhase == CyclePhase.OVULATION -> palette.ovulation
        prediction.currentPhase == CyclePhase.FOLLICULAR -> palette.fertile
        prediction.currentPhase == CyclePhase.LUTEAL -> MaterialTheme.colorScheme.tertiary
        else -> primaryColor
    }

    val phaseLabel = if (!discreetMode && prediction.currentPhase != null) {
        stringResource(prediction.currentPhase!!.labelRes())
    } else if (discreetMode) {
        stringResource(R.string.today_discreet_title)
    } else {
        stringResource(R.string.today_empty_title)
    }

    val cycleDayText = if (!discreetMode && prediction.hasPeriodData && currentDay != null) {
        stringResource(R.string.cycle_day_short, currentDay)
    } else if (discreetMode) {
        "• • •"
    } else {
        "—"
    }

    val ringDescription = "$cycleDayText, $phaseLabel"

    Box(
        modifier = modifier
            .size(210.dp)
            .semantics { contentDescription = ringDescription },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(196.dp)) {
            val strokeWidth = 18.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            val topLeft = Offset(inset, inset)

            // Background track
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
            )

            if (progress > 0f && !discreetMode) {
                val sweep = 360f * progress
                drawArc(
                    color = arcColor,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )

                val angleRad = Math.toRadians((-90f + sweep).toDouble())
                val radius = arcSize.width / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                val dotCenter = Offset(
                    x = center.x + (radius * cos(angleRad)).toFloat(),
                    y = center.y + (radius * sin(angleRad)).toFloat(),
                )
                drawCircle(
                    color = androidx.compose.ui.graphics.Color.White,
                    radius = strokeWidth * 0.28f,
                    center = dotCenter,
                )
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        ) {
            Text(
                text = cycleDayText,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.testTag(TestTags.TODAY_CYCLE_DAY),
            )
            Surface(
                color = arcColor.copy(alpha = 0.14f),
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .padding(top = 6.dp)
                    .testTag(TestTags.TODAY_PHASE_BADGE),
            ) {
                Text(
                    text = phaseLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                        .testTag(TestTags.TODAY_PHASE_LABEL),
                )
            }
        }
    }
}
