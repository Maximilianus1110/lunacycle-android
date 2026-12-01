package de.lunacycle.app.ui.screens.calendar

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import de.lunacycle.app.R
import de.lunacycle.app.ui.components.CalendarCellState
import de.lunacycle.app.ui.components.CalendarDayRenderModel
import de.lunacycle.app.ui.components.CalendarLegendCard
import de.lunacycle.app.ui.components.DayDetailSheet
import de.lunacycle.app.ui.components.MonthCalendarGrid
import de.lunacycle.app.ui.components.MonthYearPickerDialog
import de.lunacycle.app.ui.state.LunaCycleUiState
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.app.ui.util.formatYearMonth
import de.lunacycle.core.domain.engine.CycleCalculator
import de.lunacycle.core.domain.engine.PredictionEngine
import de.lunacycle.core.domain.model.CyclePrediction
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.PeriodEpisode
import de.lunacycle.core.domain.model.WeekStartDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch

private const val MONTH_CENTER_INDEX = 1200

@Composable
fun CalendarScreen(
    state: LunaCycleUiState,
    cycleCalculator: CycleCalculator,
    predictionEngine: PredictionEngine,
    onTogglePeriodDay: (LocalDate) -> Unit,
    onSavePeriodBatch: (Set<LocalDate>, LocalDate, LocalDate) -> Unit,
    onOpenDailyLog: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = state.today
    val baseMonth = remember(today) { YearMonth.from(today) }
    val pagerState = rememberPagerState(initialPage = MONTH_CENTER_INDEX, pageCount = { MONTH_CENTER_INDEX * 2 + 1 })
    val scope = rememberCoroutineScope()

    val currentYearMonth = remember(pagerState.currentPage, baseMonth) {
        baseMonth.plusMonths((pagerState.currentPage - MONTH_CENTER_INDEX).toLong())
    }

    var showLegend by remember { mutableStateOf(false) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var selectedDetailDate by remember { mutableStateOf<LocalDate?>(null) }

    // Multi-day edit mode state (F19)
    var editMode by remember { mutableStateOf(false) }
    var editSelectedDates by remember { mutableStateOf<Set<LocalDate>>(emptySet()) }

    val loggedPeriodDates = remember(state.episodes, today) {
        state.episodes.flatMap { ep ->
            val effectiveEnd = ep.endDate ?: today
            buildList {
                var d = ep.startDate
                while (!d.isAfter(effectiveEnd) && !d.isAfter(today)) {
                    add(d)
                    d = d.plusDays(1)
                }
            }
        }.toSet()
    }
    val logsByDate = remember(state.dailyLogs) {
        state.dailyLogs.associateBy { it.date }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(TestTags.CALENDAR_SCREEN),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Month navigation header (F12, F16)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = {
                    scope.launch {
                        pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0))
                    }
                },
                modifier = Modifier.testTag(TestTags.CALENDAR_PREV_MONTH_BTN),
            ) {
                Icon(Icons.Default.ChevronLeft, contentDescription = stringResource(R.string.calendar_prev_month))
            }

            TextButton(
                onClick = { showMonthPicker = true },
                modifier = Modifier.testTag(TestTags.CALENDAR_MONTH_HEADER),
            ) {
                Text(
                    text = formatYearMonth(currentYearMonth),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            IconButton(
                onClick = {
                    scope.launch {
                        pagerState.animateScrollToPage((pagerState.currentPage + 1).coerceAtMost(MONTH_CENTER_INDEX * 2))
                    }
                },
                modifier = Modifier.testTag(TestTags.CALENDAR_NEXT_MONTH_BTN),
            ) {
                Icon(Icons.Default.ChevronRight, contentDescription = stringResource(R.string.calendar_next_month))
            }
        }

        // Action bar: Today jump, Legend toggle, Edit Periods
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = {
                    scope.launch {
                        pagerState.animateScrollToPage(MONTH_CENTER_INDEX)
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(TestTags.CALENDAR_TODAY_BTN),
            ) {
                Icon(Icons.Default.DateRange, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.calendar_today_btn))
            }

            OutlinedButton(
                onClick = { showLegend = !showLegend },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(TestTags.CALENDAR_LEGEND_TOGGLE),
            ) {
                Icon(Icons.Default.Info, contentDescription = null)
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.calendar_legend_toggle))
            }

            if (!editMode) {
                OutlinedButton(
                    onClick = {
                        editSelectedDates = loggedPeriodDates
                        editMode = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag(TestTags.CALENDAR_EDIT_PERIODS_BTN),
                ) {
                    Icon(Icons.Default.EditCalendar, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.calendar_edit_periods), maxLines = 1)
                }
            }
        }

        // Swipeable Monthly Grid
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
        ) { page ->
            val ym = baseMonth.plusMonths((page - MONTH_CENTER_INDEX).toLong())
            val days = remember(
                ym,
                state.settings.weekStartDay,
                loggedPeriodDates,
                logsByDate,
                state.prediction,
                today,
                editSelectedDates,
            ) {
                buildMonthCells(
                    yearMonth = ym,
                    weekStartDay = state.settings.weekStartDay,
                    today = today,
                    loggedPeriodDates = loggedPeriodDates,
                    logsByDate = logsByDate,
                    prediction = state.prediction,
                    cycleCalculator = cycleCalculator,
                    editSelectedDates = editSelectedDates,
                )
            }

            MonthCalendarGrid(
                yearMonth = ym,
                weekStartDay = state.settings.weekStartDay,
                showCycleDayOverlay = state.settings.showCycleDayInCalendar,
                editMode = editMode,
                dayModels = days,
                onDayClick = { clickedDate ->
                    if (editMode) {
                        if (!clickedDate.isAfter(today)) {
                            editSelectedDates = if (clickedDate in editSelectedDates) {
                                editSelectedDates - clickedDate
                            } else {
                                editSelectedDates + clickedDate
                            }
                        }
                    } else {
                        selectedDetailDate = clickedDate
                    }
                },
            )
        }

        if (editMode) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.calendar_edit_mode_hint),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { editMode = false },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag(TestTags.CALENDAR_EDIT_CANCEL_BTN),
                        ) {
                            Text(stringResource(R.string.action_cancel))
                        }
                        Button(
                            onClick = {
                                val visibleMonthStart = currentYearMonth.atDay(1)
                                val visibleMonthEnd = currentYearMonth.atEndOfMonth()
                                val boundedEnd = if (visibleMonthEnd.isAfter(today)) today else visibleMonthEnd
                                if (!visibleMonthStart.isAfter(boundedEnd)) {
                                    onSavePeriodBatch(
                                        editSelectedDates.filter { !it.isAfter(today) }.toSet(),
                                        visibleMonthStart,
                                        boundedEnd,
                                    )
                                }
                                editMode = false
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag(TestTags.CALENDAR_EDIT_SAVE_BTN),
                        ) {
                            Text(stringResource(R.string.action_save))
                        }
                    }
                }
            }
        }

        if (showLegend) {
            CalendarLegendCard()
        }
    }

    if (showMonthPicker) {
        MonthYearPickerDialog(
            initialMonth = currentYearMonth,
            onDismiss = { showMonthPicker = false },
            onSelect = { target ->
                val offset = ChronoUnit.MONTHS.between(baseMonth, target).toInt()
                val targetPage = (MONTH_CENTER_INDEX + offset).coerceIn(0, MONTH_CENTER_INDEX * 2)
                scope.launch {
                    pagerState.scrollToPage(targetPage)
                }
                showMonthPicker = false
            },
        )
    }

    selectedDetailDate?.let { date ->
        val isFuture = date.isAfter(today)
        val isPeriod = date in loggedPeriodDates
        val cycleDay = resolveCycleDay(date, state.prediction)
        val phase = predictionEngine.phaseForDate(date, state.prediction, state.settings)
        DayDetailSheet(
            date = date,
            isFuture = isFuture,
            isPeriodDay = isPeriod,
            cycleDay = cycleDay,
            phase = phase,
            log = logsByDate[date],
            temperatureUnit = state.settings.temperatureUnit,
            onDismiss = { selectedDetailDate = null },
            onTogglePeriod = { onTogglePeriodDay(date) },
            onEditLog = {
                selectedDetailDate = null
                onOpenDailyLog(date)
            },
        )
    }
}

private fun buildMonthCells(
    yearMonth: YearMonth,
    weekStartDay: WeekStartDay,
    today: LocalDate,
    loggedPeriodDates: Set<LocalDate>,
    logsByDate: Map<LocalDate, DailyLog>,
    prediction: CyclePrediction,
    cycleCalculator: CycleCalculator,
    editSelectedDates: Set<LocalDate>,
): List<CalendarDayRenderModel> {
    val firstOfMonth = yearMonth.atDay(1)
    val startDow = if (weekStartDay == WeekStartDay.MONDAY) DayOfWeek.MONDAY else DayOfWeek.SUNDAY
    val leadingDays = ((firstOfMonth.dayOfWeek.value - startDow.value) + 7) % 7
    val gridStart = firstOfMonth.minusDays(leadingDays.toLong())

    val daysInMonth = yearMonth.lengthOfMonth()
    val totalNeeded = leadingDays + daysInMonth
    val totalCells = if (totalNeeded > 35) 42 else 35

    return (0 until totalCells).map { offset ->
        val date = gridStart.plusDays(offset.toLong())
        val state = resolveCellState(date, today, loggedPeriodDates, prediction)
        val cycleDay = resolveCycleDay(date, prediction)
        CalendarDayRenderModel(
            date = date,
            isCurrentMonth = YearMonth.from(date) == yearMonth,
            isToday = date == today,
            isFuture = date.isAfter(today),
            state = state,
            cycleDay = cycleDay,
            log = logsByDate[date],
            isSelectedInEditMode = date in editSelectedDates,
        )
    }
}

private fun resolveCellState(
    date: LocalDate,
    today: LocalDate,
    loggedPeriodDates: Set<LocalDate>,
    prediction: CyclePrediction,
): CalendarCellState {
    // Logged periods always take precedence (T1-CAL-02)
    if (date in loggedPeriodDates) {
        return CalendarCellState.PERIOD_LOGGED
    }
    if (!prediction.hasPeriodData) {
        return CalendarCellState.NONE
    }

    // Current cycle ovulation & fertile window
    if (prediction.ovulationDate == date) {
        return CalendarCellState.OVULATION
    }
    if (prediction.fertileWindowStart != null &&
        prediction.fertileWindowEnd != null &&
        !date.isBefore(prediction.fertileWindowStart) &&
        !date.isAfter(prediction.fertileWindowEnd)
    ) {
        return CalendarCellState.FERTILE
    }

    // Historical cycles ovulation & fertile windows
    prediction.analyzedCycles.forEach { cycle ->
        if (cycle.ovulationDate == date) return CalendarCellState.OVULATION
        if (cycle.fertileWindow != null && date in cycle.fertileWindow!!) return CalendarCellState.FERTILE
    }

    // Overdue window between expected start and today
    if (prediction.isOverdue &&
        prediction.nextPeriodStart != null &&
        !date.isBefore(prediction.nextPeriodStart) &&
        !date.isAfter(today)
    ) {
        return CalendarCellState.OVERDUE
    }

    // Projected cycles (predicted periods, ovulation, fertile)
    prediction.projectedCycles.forEach { proj ->
        if (!date.isBefore(proj.periodStartDate) && !date.isAfter(proj.periodEndDate)) {
            return CalendarCellState.PERIOD_PREDICTED
        }
        if (proj.ovulationDate == date) {
            return CalendarCellState.OVULATION
        }
        if (date in proj.fertileWindow) {
            return CalendarCellState.FERTILE
        }
    }

    return CalendarCellState.NONE
}

private fun resolveCycleDay(date: LocalDate, prediction: CyclePrediction): Int? {
    if (!prediction.hasPeriodData) return null
    val matchingHistorical = prediction.analyzedCycles.lastOrNull { cycle ->
        !date.isBefore(cycle.startDate) && (cycle.endDate == null || !date.isAfter(cycle.endDate))
    }
    if (matchingHistorical != null) {
        val effNext = prediction.effectiveNextPeriodStart
        if (matchingHistorical == prediction.currentCycle && effNext != null && !date.isBefore(effNext)) {
            // Fall through to projected cycles
        } else {
            return ChronoUnit.DAYS.between(matchingHistorical.startDate, date).toInt() + 1
        }
    }
    val matchingProjected = prediction.projectedCycles.firstOrNull { proj ->
        !date.isBefore(proj.startDate) && !date.isAfter(proj.endDate)
    }
    if (matchingProjected != null) {
        return ChronoUnit.DAYS.between(matchingProjected.startDate, date).toInt() + 1
    }
    return null
}
