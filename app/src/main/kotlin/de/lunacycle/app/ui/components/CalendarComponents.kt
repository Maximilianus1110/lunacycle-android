package de.lunacycle.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.lunacycle.app.R
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.app.ui.theme.LocalLunaCycleColors
import de.lunacycle.app.ui.util.formatBbt
import de.lunacycle.app.ui.util.formatLocalDate
import de.lunacycle.app.ui.util.labelRes
import de.lunacycle.core.domain.model.CyclePhase
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.TemperatureUnit
import de.lunacycle.core.domain.model.WeekStartDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle

enum class CalendarCellState {
    PERIOD_LOGGED,
    PERIOD_PREDICTED,
    FERTILE,
    OVULATION,
    OVERDUE,
    NONE,
}

data class CalendarDayRenderModel(
    val date: LocalDate,
    val isCurrentMonth: Boolean,
    val isToday: Boolean,
    val isFuture: Boolean,
    val state: CalendarCellState,
    val cycleDay: Int?,
    val log: DailyLog?,
    val isSelectedInEditMode: Boolean = false,
)

@Composable
fun MonthCalendarGrid(
    yearMonth: YearMonth,
    weekStartDay: WeekStartDay,
    showCycleDayOverlay: Boolean,
    editMode: Boolean,
    dayModels: List<CalendarDayRenderModel>,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = LocalLocale.current.platformLocale
    val orderedDays = remember(weekStartDay) {
        if (weekStartDay == WeekStartDay.MONDAY) {
            listOf(
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY,
                DayOfWeek.SATURDAY,
                DayOfWeek.SUNDAY,
            )
        } else {
            listOf(
                DayOfWeek.SUNDAY,
                DayOfWeek.MONDAY,
                DayOfWeek.TUESDAY,
                DayOfWeek.WEDNESDAY,
                DayOfWeek.THURSDAY,
                DayOfWeek.FRIDAY,
                DayOfWeek.SATURDAY,
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(TestTags.CALENDAR_GRID),
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            orderedDays.forEach { dow ->
                Text(
                    text = dow.getDisplayName(TextStyle.SHORT, locale).take(2),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 4.dp),
                )
            }
        }

        val weeks = dayModels.chunked(7)
        weeks.forEach { week ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                week.forEach { cell ->
                    CalendarDayCell(
                        model = cell,
                        showCycleDayOverlay = showCycleDayOverlay,
                        editMode = editMode,
                        onClick = { onDayClick(cell.date) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
        }
    }
}

@Composable
private fun CalendarDayCell(
    model: CalendarDayRenderModel,
    showCycleDayOverlay: Boolean,
    editMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalLunaCycleColors.current
    val effectivePeriod = if (editMode) model.isSelectedInEditMode else model.state == CalendarCellState.PERIOD_LOGGED

    val bgColor = when {
        effectivePeriod -> palette.period
        model.state == CalendarCellState.PERIOD_PREDICTED -> palette.predictedPeriod.copy(alpha = 0.45f)
        model.state == CalendarCellState.OVULATION -> palette.ovulation.copy(alpha = 0.16f)
        model.state == CalendarCellState.FERTILE -> palette.fertile.copy(alpha = 0.18f)
        model.state == CalendarCellState.OVERDUE -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
        else -> Color.Transparent
    }

    val textColor = when {
        effectivePeriod -> palette.onPeriod
        !model.isCurrentMonth -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
        else -> MaterialTheme.colorScheme.onSurface
    }

    val markerTokens = buildList {
        val log = model.log
        if (log != null) {
            if (log.flow != null) add("FLOW")
            if (log.symptoms.isNotEmpty() || (log.painLevel ?: 0) > 0) add("SYMPTOM")
            if (log.moods.isNotEmpty() || log.energyLevel != null) add("MOOD")
            if (log.bbtCelsius != null) add("BBT")
            if (log.lhTest != null || log.pregnancyTest != null || log.cervicalMucus != null) add("FERTILITY")
            if (log.note.isNotBlank()) add("NOTE")
        }
    }

    val stateLabel = when {
        effectivePeriod -> stringResource(R.string.calendar_cell_state_period)
        model.state == CalendarCellState.PERIOD_PREDICTED -> stringResource(R.string.calendar_cell_state_predicted)
        model.state == CalendarCellState.OVULATION -> stringResource(R.string.calendar_cell_state_ovulation)
        model.state == CalendarCellState.FERTILE -> stringResource(R.string.calendar_cell_state_fertile)
        model.state == CalendarCellState.OVERDUE -> stringResource(R.string.calendar_cell_state_overdue)
        else -> stringResource(R.string.calendar_cell_state_none)
    }

    val semanticStateToken = if (effectivePeriod) "PERIOD_LOGGED" else model.state.name
    val ztPart = model.cycleDay?.let { "ZT $it" } ?: ""
    val markersPart = if (markerTokens.isEmpty()) "" else "Markers: ${markerTokens.joinToString(",")}"
    val a11yDescription = listOf(
        model.date.toString(),
        ztPart,
        semanticStateToken,
        stateLabel,
        markersPart,
    ).filter { it.isNotBlank() }.joinToString(" | ")

    val shape = RoundedCornerShape(10.dp)
    val predictedBorderColor = palette.period.copy(alpha = 0.8f)
    val ovulationBorderColor = palette.ovulation
    val todayBorderColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .heightIn(min = 50.dp)
            .clip(shape)
            .background(bgColor)
            .drawBehind {
                if (!effectivePeriod && model.state == CalendarCellState.PERIOD_PREDICTED) {
                    drawRoundRect(
                        color = predictedBorderColor,
                        cornerRadius = CornerRadius(10.dp.toPx()),
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f),
                        ),
                    )
                }
            }
            .then(
                when {
                    model.isToday -> Modifier.border(2.dp, todayBorderColor, shape)
                    !effectivePeriod && model.state == CalendarCellState.OVULATION ->
                        Modifier.border(1.5.dp, ovulationBorderColor, shape)
                    editMode && model.isCurrentMonth && !model.isFuture ->
                        Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                    else -> Modifier
                },
            )
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp, horizontal = 2.dp)
            .testTag(TestTags.CALENDAR_DAY_PREFIX + model.date.toString())
            .semantics { contentDescription = a11yDescription },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = model.date.dayOfMonth.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (model.isToday || effectivePeriod) FontWeight.Bold else FontWeight.Medium,
                color = textColor,
            )

            if (showCycleDayOverlay && model.cycleDay != null && model.isCurrentMonth) {
                Text(
                    text = "ZT ${model.cycleDay}",
                    fontSize = 9.sp,
                    lineHeight = 10.sp,
                    color = if (effectivePeriod) palette.onPeriod.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            if (markerTokens.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val visibleCount = if (markerTokens.size > 4) 3 else markerTokens.size
                    markerTokens.take(visibleCount).forEach { token ->
                        val dotColor = when {
                            effectivePeriod -> palette.onPeriod
                            token == "FLOW" -> palette.period
                            token == "SYMPTOM" -> MaterialTheme.colorScheme.tertiary
                            token == "MOOD" -> MaterialTheme.colorScheme.primary
                            token == "BBT" || token == "FERTILITY" -> palette.ovulation
                            else -> MaterialTheme.colorScheme.secondary
                        }
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                    }
                    if (markerTokens.size > 4) {
                        Text(
                            text = "+",
                            fontSize = 8.sp,
                            lineHeight = 8.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (effectivePeriod) palette.onPeriod else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarLegendCard(
    modifier: Modifier = Modifier,
) {
    val palette = LocalLunaCycleColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag(TestTags.CALENDAR_LEGEND_CARD),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LegendChip(color = palette.period, label = stringResource(R.string.calendar_legend_period), filled = true)
                LegendChip(color = palette.predictedPeriod, label = stringResource(R.string.calendar_legend_predicted), filled = false)
                LegendChip(color = palette.fertile, label = stringResource(R.string.calendar_legend_fertile), filled = true)
                LegendChip(color = palette.ovulation, label = stringResource(R.string.calendar_legend_ovulation), filled = false)
                LegendChip(color = MaterialTheme.colorScheme.primary, label = stringResource(R.string.calendar_legend_today), filled = false)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.calendar_legend_markers),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LegendChip(color: Color, label: String, filled: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .then(
                    if (filled) {
                        Modifier.background(color)
                    } else {
                        Modifier.border(2.dp, color, CircleShape)
                    },
                ),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MonthYearPickerDialog(
    initialMonth: YearMonth,
    onDismiss: () -> Unit,
    onSelect: (YearMonth) -> Unit,
) {
    var selectedYear by remember { mutableIntStateOf(initialMonth.year) }
    var selectedMonth by remember { mutableIntStateOf(initialMonth.monthValue) }
    val locale = LocalLocale.current.platformLocale

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(TestTags.CALENDAR_MONTH_PICKER_DIALOG),
        title = { Text(stringResource(R.string.calendar_picker_title)) },
        text = {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { selectedYear -= 1 }) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = null)
                    }
                    Text(
                        text = selectedYear.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    IconButton(onClick = { selectedYear += 1 }) {
                        Icon(Icons.Default.ChevronRight, contentDescription = null)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    (1..12).forEach { m ->
                        val label = YearMonth.of(selectedYear, m)
                            .month
                            .getDisplayName(TextStyle.SHORT, locale)
                        FilterChip(
                            selected = selectedMonth == m,
                            onClick = { selectedMonth = m },
                            label = { Text(label) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSelect(YearMonth.of(selectedYear, selectedMonth)) }) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayDetailSheet(
    date: LocalDate,
    isFuture: Boolean,
    isPeriodDay: Boolean,
    cycleDay: Int?,
    phase: CyclePhase?,
    log: DailyLog?,
    temperatureUnit: TemperatureUnit,
    onDismiss: () -> Unit,
    onTogglePeriod: () -> Unit,
    onEditLog: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 24.dp)
                .testTag(TestTags.DAY_DETAIL_SHEET),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = formatLocalDate(date),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = androidx.compose.material.icons.Icons.Default.Close,
                        contentDescription = stringResource(R.string.action_close),
                    )
                }
            }

            if (cycleDay != null || phase != null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (cycleDay != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Text(
                                text = stringResource(R.string.cycle_day_full, cycleDay),
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                    if (phase != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.small,
                        ) {
                            Text(
                                text = stringResource(phase.labelRes()),
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            if (isFuture) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TestTags.DAY_DETAIL_FUTURE_NOTICE),
                ) {
                    Text(
                        text = stringResource(R.string.day_detail_future_notice),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            } else {
                if (log == null || !log.hasAnyContent) {
                    Text(
                        text = stringResource(R.string.day_detail_no_log),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    DayLogSummaryCard(log = log, temperatureUnit = temperatureUnit)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onTogglePeriod,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag(TestTags.DAY_DETAIL_TOGGLE_PERIOD_BTN),
                    ) {
                        Icon(Icons.Default.WaterDrop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isPeriodDay) {
                                stringResource(R.string.day_detail_unmark_period)
                            } else {
                                stringResource(R.string.day_detail_mark_period)
                            },
                        )
                    }

                    Button(
                        onClick = onEditLog,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag(TestTags.DAY_DETAIL_EDIT_LOG_BTN),
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.day_detail_edit_log))
                    }
                }
            }
        }
    }
}

@Composable
fun DayLogSummaryCard(
    log: DailyLog,
    temperatureUnit: TemperatureUnit,
    modifier: Modifier = Modifier,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            log.flow?.let { flow ->
                Text(
                    text = "${stringResource(R.string.daily_log_flow_section)}: ${stringResource(flow.labelRes())}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
            if (log.symptoms.isNotEmpty()) {
                val labels = log.symptoms.map { stringResource(it.labelRes()) }.joinToString(", ")
                Text(
                    text = "${stringResource(R.string.daily_log_symptoms_section)}: $labels",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (log.moods.isNotEmpty()) {
                val labels = log.moods.map { stringResource(it.labelRes()) }.joinToString(", ")
                Text(
                    text = "${stringResource(R.string.daily_log_moods_section)}: $labels",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            log.bbtCelsius?.let { bbt ->
                Text(
                    text = "BBT: ${formatBbt(bbt, temperatureUnit)}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            log.cervicalMucus?.let { mucus ->
                Text(
                    text = "${stringResource(R.string.daily_log_mucus_label)}: ${stringResource(mucus.labelRes())}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            log.lhTest?.let { lh ->
                Text(
                    text = "${stringResource(R.string.daily_log_lh_label)}: ${stringResource(lh.labelRes())}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            if (log.note.isNotBlank()) {
                Text(
                    text = log.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
