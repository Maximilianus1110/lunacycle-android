package de.lunacycle.app.ui.screens.insights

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
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.lunacycle.app.R
import de.lunacycle.app.ui.components.BbtTemperatureChart
import de.lunacycle.app.ui.components.CycleLengthTrendChart
import de.lunacycle.app.ui.state.LunaCycleUiState
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.app.ui.util.formatShortDate
import de.lunacycle.app.ui.util.labelRes
import java.util.Locale

@Composable
fun InsightsScreen(
    state: LunaCycleUiState,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val prediction = state.prediction
    val stats = prediction.statistics

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp)
            .testTag(TestTags.INSIGHTS_SCREEN),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.insights_title),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
        )

        // Summary metrics row (F35)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                modifier = Modifier.weight(1f),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = stringResource(R.string.insights_avg_cycle_label),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    val avgCycleStr = stats.averageCycleLength?.let {
                        String.format(Locale.US, "%.1f", it)
                    } ?: "—"
                    Text(
                        text = stringResource(R.string.insights_days_value, avgCycleStr),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag(TestTags.INSIGHTS_AVG_CYCLE),
                    )
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)),
                modifier = Modifier.weight(1f),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = stringResource(R.string.insights_avg_period_label),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    val avgPeriodStr = stats.averagePeriodLength?.let {
                        String.format(Locale.US, "%.1f", it)
                    } ?: "—"
                    Text(
                        text = stringResource(R.string.insights_days_value, avgPeriodStr),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag(TestTags.INSIGHTS_AVG_PERIOD),
                    )
                }
            }
        }

        // Regularity & uncertainty badges (F35)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                color = MaterialTheme.colorScheme.tertiaryContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.testTag(TestTags.INSIGHTS_REGULARITY_BADGE),
            ) {
                Text(
                    text = stringResource(prediction.regularityStatus.labelRes()),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.testTag(TestTags.INSIGHTS_UNCERTAINTY_BAND),
            ) {
                Text(
                    text = stringResource(R.string.insights_uncertainty_label, prediction.uncertaintyDays),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }

        // Cycle & Period Length Trend Chart (F37)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = stringResource(R.string.insights_trend_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                CycleLengthTrendChart(cycles = prediction.analyzedCycles)
            }
        }

        // BBT Temperature Curve (F38)
        if (state.settings.showFertilityFields || state.dailyLogs.any { it.bbtCelsius != null }) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.insights_bbt_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    BbtTemperatureChart(
                        logs = state.dailyLogs,
                        coverlineCelsius = prediction.bbtCoverlineCelsius,
                        ovulationDate = prediction.ovulationDate,
                        unit = state.settings.temperatureUnit,
                    )
                }
            }
        }

        // Symptom & Mood Frequency Analytics (F39)
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestTags.INSIGHTS_SYMPTOM_STATS),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = stringResource(R.string.insights_symptoms_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (stats.symptomFrequencies.isEmpty() && stats.moodFrequencies.isEmpty()) {
                    Text(
                        text = stringResource(R.string.insights_symptoms_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    stats.symptomFrequencies.take(5).forEach { freq ->
                        val topPhase = freq.byPhase.maxByOrNull { it.value }?.key
                        val phaseSuffix = topPhase?.let { " (${stringResource(it.labelRes())})" } ?: ""
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${stringResource(freq.symptom.labelRes())}$phaseSuffix",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                                Text(
                                    text = "${freq.count}× (${freq.percentage.toInt()}%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { (freq.percentage / 100.0).toFloat().coerceIn(0.05f, 1f) },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    stats.moodFrequencies.take(4).forEach { freq ->
                        val topPhase = freq.byPhase.maxByOrNull { it.value }?.key
                        val phaseSuffix = topPhase?.let { " (${stringResource(it.labelRes())})" } ?: ""
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${stringResource(freq.mood.labelRes())}$phaseSuffix",
                                style = MaterialTheme.typography.bodySmall,
                            )
                            Text(
                                text = "${freq.count}×",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }
            }
        }

        // History Preview + Open Full History & Search CTA
        Button(
            onClick = onOpenHistory,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(TestTags.INSIGHTS_OPEN_HISTORY_BTN),
        ) {
            Icon(Icons.Default.History, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.insights_open_history))
        }

        if (prediction.analyzedCycles.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestTags.INSIGHTS_HISTORY_LIST),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                prediction.analyzedCycles.asReversed().take(3).forEach { cycle ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = formatShortDate(cycle.startDate),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = if (cycle.cycleLengthDays != null) {
                                    stringResource(R.string.history_cycle_days, cycle.cycleLengthDays!!, cycle.periodLengthDays)
                                } else {
                                    stringResource(R.string.history_cycle_ongoing_days, cycle.periodLengthDays)
                                },
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))
    }
}
