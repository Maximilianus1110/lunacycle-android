package de.lunacycle.app.ui.screens.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.lunacycle.app.R
import de.lunacycle.app.ui.components.CycleRingIndicator
import de.lunacycle.app.ui.components.DayLogSummaryCard
import de.lunacycle.app.ui.state.LunaCycleUiState
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.app.ui.theme.LocalLunaCycleColors
import de.lunacycle.app.ui.util.formatShortDate
import de.lunacycle.app.ui.util.label
import de.lunacycle.app.ui.util.labelRes
import de.lunacycle.core.domain.model.CyclePhase
import de.lunacycle.core.domain.model.RegularityStatus

@Composable
fun TodayScreen(
    state: LunaCycleUiState,
    discreetTemporarilyRevealed: Boolean,
    onToggleDiscreetReveal: () -> Unit,
    onToggleDiscreetSetting: () -> Unit,
    onQuickPeriodToggle: () -> Unit,
    onOpenTodayLog: () -> Unit,
    onDismissInsight: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val palette = LocalLunaCycleColors.current
    val prediction = state.prediction
    val todayLog = state.dailyLogs.firstOrNull { it.date == state.today }
    val discreetActive = state.settings.securitySettings.discreetHomeEnabled && !discreetTemporarilyRevealed
    val isCurrentlyBleeding = prediction.currentPhase == CyclePhase.MENSTRUATION &&
        prediction.currentCycle?.let { c ->
            val end = c.periodEndDate ?: state.today
            !state.today.isBefore(c.startDate) && !state.today.isAfter(end)
        } == true

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag(TestTags.TODAY_SCREEN),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header with Discreet toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (discreetActive) {
                    stringResource(R.string.today_discreet_title)
                } else {
                    stringResource(R.string.app_name)
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            IconButton(
                onClick = onToggleDiscreetSetting,
                modifier = Modifier.testTag(TestTags.TODAY_DISCREET_TOGGLE),
            ) {
                Icon(
                    imageVector = if (state.settings.securitySettings.discreetHomeEnabled) {
                        Icons.Default.VisibilityOff
                    } else {
                        Icons.Default.Visibility
                    },
                    contentDescription = stringResource(R.string.today_discreet_toggle_desc),
                )
            }
        }

        if (discreetActive) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleDiscreetReveal)
                    .testTag(TestTags.TODAY_DISCREET_MASK),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CycleRingIndicator(prediction = prediction, discreetMode = true)
                    Text(
                        text = stringResource(R.string.today_discreet_mask),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        } else {
            // Hero Cycle Ring & Forecast Card (F06, F07)
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CycleRingIndicator(prediction = prediction, discreetMode = false)

                    if (!prediction.hasPeriodData) {
                        Text(
                            text = stringResource(R.string.today_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = stringResource(R.string.today_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Button(
                            onClick = onQuickPeriodToggle,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag(TestTags.TODAY_EMPTY_STATE_CTA),
                        ) {
                            Text(stringResource(R.string.today_empty_cta))
                        }
                    } else {
                        val daysUntil = prediction.daysUntilNextPeriod
                        val countdownText = when {
                            prediction.isOverdue && prediction.daysOverdue == 1 ->
                                stringResource(R.string.today_countdown_overdue_one)
                            prediction.isOverdue ->
                                stringResource(R.string.today_countdown_overdue_many, prediction.daysOverdue)
                            daysUntil == 0 ->
                                stringResource(R.string.today_countdown_today)
                            daysUntil == 1 ->
                                stringResource(R.string.today_countdown_one)
                            daysUntil != null ->
                                stringResource(R.string.today_countdown_days, daysUntil)
                            else -> ""
                        }
                        if (countdownText.isNotEmpty()) {
                            Text(
                                text = countdownText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (prediction.isOverdue) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                modifier = Modifier.testTag(TestTags.TODAY_COUNTDOWN_TEXT),
                            )
                        }

                        if (prediction.fertileWindowStart != null && prediction.fertileWindowEnd != null) {
                            Text(
                                text = stringResource(
                                    R.string.today_fertile_window,
                                    formatShortDate(prediction.fertileWindowStart!!),
                                    formatShortDate(prediction.fertileWindowEnd!!),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.fertile,
                                modifier = Modifier.testTag(TestTags.TODAY_FERTILE_WINDOW_TEXT),
                            )
                        }

                        if (prediction.ovulationDate != null) {
                            val ovStr = formatShortDate(prediction.ovulationDate!!)
                            Text(
                                text = if (prediction.ovulationConfirmed) {
                                    stringResource(R.string.today_ovulation_confirmed, ovStr)
                                } else {
                                    stringResource(R.string.today_ovulation_est, ovStr)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.ovulation,
                            )
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.testTag(TestTags.TODAY_CONFIDENCE_BADGE),
                        ) {
                            Text(
                                text = prediction.confidenceLevel.label(context, prediction.uncertaintyDays),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // Quick Period Start/End CTA (F08)
            Button(
                onClick = onQuickPeriodToggle,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isCurrentlyBleeding) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        palette.period
                    },
                    contentColor = if (isCurrentlyBleeding) {
                        MaterialTheme.colorScheme.onSecondary
                    } else {
                        palette.onPeriod
                    },
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(TestTags.TODAY_QUICK_PERIOD_BTN),
            ) {
                Icon(Icons.Default.WaterDrop, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isCurrentlyBleeding) {
                        stringResource(R.string.today_quick_period_end)
                    } else {
                        stringResource(R.string.today_quick_period_start)
                    },
                )
            }

            // Contextual Insight Banner (F10)
            val insightData = when {
                prediction.longBleedingWarning &&
                    "long_bleeding" !in state.settings.dismissedInsightIds -> {
                    Triple(
                        "long_bleeding",
                        stringResource(R.string.today_insight_long_bleeding_title, prediction.ongoingBleedingDays),
                        stringResource(R.string.today_insight_long_bleeding_body),
                    )
                }
                prediction.statistics.completedCycleCount >= 3 &&
                    "milestone_3cycles" !in state.settings.dismissedInsightIds -> {
                    Triple(
                        "milestone_3cycles",
                        stringResource(R.string.today_insight_3cycles_title),
                        stringResource(
                            R.string.today_insight_3cycles_body,
                            stringResource(prediction.regularityStatus.labelRes()),
                        ),
                    )
                }
                (prediction.regularityStatus == RegularityStatus.SLIGHTLY_VARIABLE ||
                    prediction.regularityStatus == RegularityStatus.IRREGULAR) &&
                    "variability" !in state.settings.dismissedInsightIds -> {
                    Triple(
                        "variability",
                        stringResource(R.string.today_insight_variability_title),
                        stringResource(R.string.today_insight_variability_body, prediction.uncertaintyDays),
                    )
                }
                else -> null
            }

            if (insightData != null) {
                val (insightId, title, body) = insightData
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TestTags.TODAY_INSIGHT_BANNER),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = body,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        IconButton(
                            onClick = { onDismissInsight(insightId) },
                            modifier = Modifier.testTag(TestTags.TODAY_INSIGHT_DISMISS_BTN),
                        ) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = stringResource(R.string.action_dismiss),
                            )
                        }
                    }
                }
            }
        }

        // Today's Log Card & Quick-Log CTA (F09)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestTags.TODAY_LOG_CARD),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.today_log_card_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (todayLog == null || !todayLog.hasAnyContent) {
                    Text(
                        text = stringResource(R.string.today_log_card_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (!discreetActive) {
                    DayLogSummaryCard(
                        log = todayLog,
                        temperatureUnit = state.settings.temperatureUnit,
                    )
                } else {
                    Text(
                        text = "• • •",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                OutlinedButton(
                    onClick = onOpenTodayLog,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(TestTags.TODAY_QUICK_LOG_BTN),
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (todayLog != null && todayLog.hasAnyContent) {
                            stringResource(R.string.today_edit_log_cta)
                        } else {
                            stringResource(R.string.today_quick_log_cta)
                        },
                    )
                }
            }
        }
    }
}
