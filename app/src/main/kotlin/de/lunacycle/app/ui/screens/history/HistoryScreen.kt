package de.lunacycle.app.ui.screens.history

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.lunacycle.app.R
import de.lunacycle.app.ui.components.BotanicalScreenBackdrop
import de.lunacycle.app.ui.components.DayLogSummaryCard
import de.lunacycle.app.ui.components.JournalPaperCard
import de.lunacycle.app.ui.state.LunaCycleUiState
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.app.ui.theme.LocalLunaCycleColors
import de.lunacycle.app.ui.util.formatLocalDate
import de.lunacycle.app.ui.util.labelRes
import de.lunacycle.core.domain.engine.ValidationResult
import de.lunacycle.core.domain.model.PeriodEpisode
import de.lunacycle.core.domain.model.Symptom
import java.time.LocalDate
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    state: LunaCycleUiState,
    onBack: () -> Unit,
    onSaveEpisode: suspend (PeriodEpisode) -> ValidationResult,
    onDeleteEpisode: (Long) -> Unit,
    onOpenDailyLog: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var selectedSymptomFilter by remember { mutableStateOf<Symptom?>(null) }

    var editingEpisode by remember { mutableStateOf<PeriodEpisode?>(null) }
    var showEpisodeDialog by remember { mutableStateOf(false) }
    var pendingDeleteEpisode by remember { mutableStateOf<PeriodEpisode?>(null) }

    val filteredLogs = remember(state.dailyLogs, searchQuery, selectedSymptomFilter, resources) {
        val q = searchQuery.trim().lowercase()
        state.dailyLogs
            .filter { log ->
                val matchesSymptom = selectedSymptomFilter == null || selectedSymptomFilter in log.symptoms
                val matchesQuery = q.isEmpty() ||
                    log.note.lowercase().contains(q) ||
                    log.symptoms.any { resources.getString(it.labelRes()).lowercase().contains(q) } ||
                    log.moods.any { resources.getString(it.labelRes()).lowercase().contains(q) } ||
                    (log.flow != null && resources.getString(log.flow!!.labelRes()).lowercase().contains(q))
                matchesSymptom && matchesQuery
            }
            .sortedByDescending { it.date }
    }

    BotanicalScreenBackdrop {
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.history_title),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            editingEpisode = null
                            showEpisodeDialog = true
                        },
                        modifier = Modifier.testTag(TestTags.HISTORY_EPISODE_ADD_BTN),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.history_add_episode))
                    }
                },
            )
        },
        containerColor = Color.Transparent,
        modifier = modifier
            .fillMaxSize()
            .testTag(TestTags.HISTORY_SCREEN),
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Search & Symptom Filter (F29)
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.history_search_hint)) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestTags.HISTORY_SEARCH_INPUT),
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    Symptom.CRAMPS,
                    Symptom.HEADACHE,
                    Symptom.FATIGUE,
                    Symptom.BLOATING,
                    Symptom.BACK_PAIN,
                ).forEach { symptom ->
                    FilterChip(
                        selected = selectedSymptomFilter == symptom,
                        onClick = {
                            selectedSymptomFilter = if (selectedSymptomFilter == symptom) null else symptom
                        },
                        label = { Text(stringResource(symptom.labelRes())) },
                        modifier = Modifier.testTag(TestTags.HISTORY_FILTER_CHIP_PREFIX + symptom.name),
                    )
                }
            }

            if (searchQuery.isNotBlank() || selectedSymptomFilter != null) {
                if (filteredLogs.isEmpty()) {
                    Text(
                        text = stringResource(R.string.history_search_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(vertical = 8.dp)
                            .testTag(TestTags.HISTORY_SEARCH_EMPTY),
                    )
                } else {
                    filteredLogs.forEach { log ->
                        JournalPaperCard(
                            cornerRadius = 20.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenDailyLog(log.date) },
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = formatLocalDate(log.date),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                DayLogSummaryCard(log = log, temperatureUnit = state.settings.temperatureUnit)
                            }
                        }
                    }
                }
            }

            // Cycle Timeline (F36, F33)
            Text(
                text = stringResource(R.string.history_cycles_section),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestTags.HISTORY_CYCLE_LIST),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.prediction.analyzedCycles.asReversed().forEach { cycle ->
                    JournalPaperCard(
                        cornerRadius = 22.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(TestTags.HISTORY_CYCLE_ITEM_PREFIX + cycle.cycleIndex),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = formatLocalDate(cycle.startDate),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                if (cycle.isOutlier) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.testTag(TestTags.HISTORY_OUTLIER_BADGE_PREFIX + cycle.cycleIndex),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.history_outlier_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                            }

                            Text(
                                text = if (cycle.cycleLengthDays != null) {
                                    stringResource(R.string.history_cycle_days, cycle.cycleLengthDays!!, cycle.periodLengthDays)
                                } else {
                                    stringResource(R.string.history_cycle_ongoing_days, cycle.periodLengthDays)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                            )

                            val barDenominator = (cycle.cycleLengthDays ?: state.prediction.predictedCycleLength)
                                .coerceAtLeast(15)
                                .toFloat()
                            LinearProgressIndicator(
                                progress = { (cycle.periodLengthDays / barDenominator).coerceIn(0.05f, 1f) },
                                color = LocalLunaCycleColors.current.period,
                                trackColor = LocalLunaCycleColors.current.periodSoft,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50)),
                            )
                        }
                    }
                }
            }

            // Period Episodes CRUD (F20)
            Text(
                text = stringResource(R.string.history_episodes_section),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
            )

            state.episodes.sortedByDescending { it.startDate }.forEach { episode ->
                JournalPaperCard(cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            val endLabel = episode.endDate?.let { formatLocalDate(it) }
                                ?: stringResource(R.string.history_ongoing)
                            Text(
                                text = "${formatLocalDate(episode.startDate)} – $endLabel",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        IconButton(
                            onClick = {
                                editingEpisode = episode
                                showEpisodeDialog = true
                            },
                            modifier = Modifier.testTag(TestTags.HISTORY_EPISODE_EDIT_BTN_PREFIX + episode.id),
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = stringResource(R.string.action_edit))
                        }
                        IconButton(
                            onClick = { pendingDeleteEpisode = episode },
                            modifier = Modifier.testTag(TestTags.HISTORY_EPISODE_DELETE_BTN_PREFIX + episode.id),
                        ) {
                            Icon(
                                Icons.Default.Delete,
                                contentDescription = stringResource(R.string.action_delete),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
    }

    if (showEpisodeDialog) {
        PeriodEpisodeDialog(
            initialEpisode = editingEpisode,
            today = state.today,
            onDismiss = { showEpisodeDialog = false },
            onConfirm = { ep ->
                scope.launch {
                    val result = onSaveEpisode(ep)
                    if (result is ValidationResult.Valid) {
                        showEpisodeDialog = false
                    }
                }
            },
        )
    }

    pendingDeleteEpisode?.let { ep ->
        AlertDialog(
            onDismissRequest = { pendingDeleteEpisode = null },
            title = { Text(stringResource(R.string.history_delete_episode_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEpisode(ep.id)
                        pendingDeleteEpisode = null
                    },
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteEpisode = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}

@Composable
private fun PeriodEpisodeDialog(
    initialEpisode: PeriodEpisode?,
    today: LocalDate,
    onDismiss: () -> Unit,
    onConfirm: (PeriodEpisode) -> Unit,
) {
    var startText by remember(initialEpisode) {
        mutableStateOf((initialEpisode?.startDate ?: today).toString())
    }
    var endText by remember(initialEpisode) {
        mutableStateOf(initialEpisode?.endDate?.toString() ?: "")
    }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initialEpisode == null) {
                    stringResource(R.string.history_add_episode)
                } else {
                    stringResource(R.string.history_edit_episode)
                },
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = startText,
                    onValueChange = { startText = it.trim() },
                    label = { Text(stringResource(R.string.history_start_date)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = endText,
                    onValueChange = { endText = it.trim() },
                    label = { Text(stringResource(R.string.history_end_date)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val start = runCatching { LocalDate.parse(startText) }.getOrNull()
                    val end = if (endText.isBlank()) null else runCatching { LocalDate.parse(endText) }.getOrNull()
                    when {
                        start == null || (endText.isNotBlank() && end == null) -> {
                            errorText = "YYYY-MM-DD"
                        }
                        start.isAfter(today) || (end != null && (end.isAfter(today) || end.isBefore(start))) -> {
                            errorText = "Invalid date range"
                        }
                        else -> {
                            onConfirm(
                                PeriodEpisode(
                                    id = initialEpisode?.id ?: 0L,
                                    startDate = start,
                                    endDate = end,
                                ),
                            )
                        }
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
