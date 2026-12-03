package de.lunacycle.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.lunacycle.app.R
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.app.ui.theme.LocalLunaCycleColors
import de.lunacycle.app.ui.theme.PoeticQuoteStyle
import de.lunacycle.app.ui.util.labelRes
import de.lunacycle.core.domain.model.CyclePhase
import de.lunacycle.core.domain.model.CyclePrediction

/**
 * Illustrated Botanical Mood Hero centerpiece for the Home ("Heute") screen.
 * Combines bespoke botanical/lunar illustration per cycle phase, large editorial Serif cycle day,
 * phase pill badge, delicate cycle progress ribbon, and a poetic daily companion message.
 */
@Composable
fun CycleRingIndicator(
    prediction: CyclePrediction,
    discreetMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val palette = LocalLunaCycleColors.current
    val totalDays = prediction.predictedCycleLength.coerceAtLeast(15)
    val currentDay = prediction.currentCycleDay
    val progress = if (prediction.hasPeriodData && currentDay != null && !discreetMode) {
        (currentDay.toFloat() / totalDays.toFloat()).coerceIn(0.04f, 1f)
    } else {
        0f
    }

    val accentColor = when {
        discreetMode -> palette.botanicalGold
        !prediction.hasPeriodData -> palette.period
        prediction.currentPhase == CyclePhase.MENSTRUATION -> palette.period
        prediction.currentPhase == CyclePhase.OVULATION -> palette.ovulation
        prediction.currentPhase == CyclePhase.FOLLICULAR -> palette.fertile
        prediction.currentPhase == CyclePhase.LUTEAL -> palette.lutealWarm
        else -> MaterialTheme.colorScheme.primary
    }

    val badgeContainer = when {
        discreetMode -> palette.lutealSoft
        prediction.currentPhase == CyclePhase.MENSTRUATION -> palette.periodSoft
        prediction.currentPhase == CyclePhase.OVULATION -> palette.ovulationSoft
        prediction.currentPhase == CyclePhase.FOLLICULAR -> palette.fertileSoft
        prediction.currentPhase == CyclePhase.LUTEAL -> palette.lutealSoft
        else -> palette.periodSoft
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

    val poemText = if (discreetMode) {
        null
    } else {
        when (prediction.currentPhase) {
            CyclePhase.MENSTRUATION -> stringResource(R.string.today_phase_poem_menstruation)
            CyclePhase.FOLLICULAR -> stringResource(R.string.today_phase_poem_follicular)
            CyclePhase.OVULATION -> stringResource(R.string.today_phase_poem_ovulation)
            CyclePhase.LUTEAL -> stringResource(R.string.today_phase_poem_luteal)
            null -> stringResource(R.string.today_phase_poem_empty)
        }
    }

    val heroDescription = "$cycleDayText, $phaseLabel"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = heroDescription },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    color = badgeContainer,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
                    modifier = Modifier.testTag(TestTags.TODAY_PHASE_BADGE),
                ) {
                    Text(
                        text = phaseLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                            .testTag(TestTags.TODAY_PHASE_LABEL),
                    )
                }

                Text(
                    text = cycleDayText,
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag(TestTags.TODAY_CYCLE_DAY),
                )
            }

            Box(
                modifier = Modifier.size(126.dp),
                contentAlignment = Alignment.Center,
            ) {
                BotanicalPhaseIllustration(
                    phase = prediction.currentPhase,
                    discreetMode = discreetMode,
                    modifier = Modifier.size(126.dp),
                )
            }
        }

        if (progress > 0f && !discreetMode) {
            LinearProgressIndicator(
                progress = { progress },
                color = accentColor,
                trackColor = palette.paperBorder.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
            )
        }

        if (poemText != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = poemText,
                style = PoeticQuoteStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Start,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
