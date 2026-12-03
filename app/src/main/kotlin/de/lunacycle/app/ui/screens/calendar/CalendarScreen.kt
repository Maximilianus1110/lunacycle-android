package de.lunacycle.app.ui.screens.calendar

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.lunacycle.app.R
import de.lunacycle.app.ui.components.BotanicalScreenBackdrop
import de.lunacycle.app.ui.components.CalendarLegendCard
import de.lunacycle.app.ui.components.DayDetailContent
import de.lunacycle.app.ui.components.JournalPaperCard
import de.lunacycle.app.ui.components.MonthCalendarGrid
import de.lunacycle.app.ui.components.MonthYearPickerDialog
import de.lunacycle.app.ui.components.buildMonthCells
import de.lunacycle.app.ui.components.computeLoggedPeriodDates
import de.lunacycle.app.ui.components.resolveCycleDay
import de.lunacycle.app.ui.state.LunaCycleUiState
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.app.ui.util.formatYearMonth
import de.lunacycle.core.domain.engine.CycleCalculator
import de.lunacycle.core.domain.engine.PredictionEngine
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.launch

private const val MONTH_CENTER_INDEX = 1200
private const val DAY_CENTER_INDEX = 36500

@Composable
fun CalendarScreen(
    state: LunaCycleUiState,
    @Suppress("unused") cycleCalculator: CycleCalculator,
    predictionEngine: PredictionEngine,
    onTogglePeriodDay: (LocalDate) -> Unit,
    onSavePeriodBatch: (Set<LocalDate>, LocalDate, LocalDate) -> Unit,
    onOpenDailyLog: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = state.today
    val baseMonth = remember(today) { YearMonth.from(today) }
    val monthPagerState = rememberPagerState(
        initialPage = MONTH_CENTER_INDEX,
        pageCount = { MONTH_CENTER_INDEX * 2 + 1 },
    )
    val dayPagerState = rememberPagerState(
        initialPage = DAY_CENTER_INDEX,
        pageCount = { DAY_CENTER_INDEX * 2 + 1 },
    )
    val scope = rememberCoroutineScope()

    val currentYearMonth = remember(monthPagerState.currentPage, baseMonth) {
        baseMonth.plusMonths((monthPagerState.currentPage - MONTH_CENTER_INDEX).toLong())
    }
    val selectedDate = remember(dayPagerState.currentPage, today) {
        today.plusDays((dayPagerState.currentPage - DAY_CENTER_INDEX).toLong())
    }

    // Keep the month calendar in sync whenever the user swipes across a month boundary in the day panel.
    LaunchedEffect(selectedDate) {
        val targetMonth = YearMonth.from(selectedDate)
        val targetMonthPage = (MONTH_CENTER_INDEX + ChronoUnit.MONTHS.between(baseMonth, targetMonth).toInt())
            .coerceIn(0, MONTH_CENTER_INDEX * 2)
        if (monthPagerState.currentPage != targetMonthPage) {
            monthPagerState.animateScrollToPage(targetMonthPage)
        }
    }

    var showLegend by remember { mutableStateOf(false) }
    var showMonthPicker by remember { mutableStateOf(false) }

    var editMode by remember { mutableStateOf(false) }
    var editSelectedDates by remember { mutableStateOf<Set<LocalDate>>(emptySet()) }

    val loggedPeriodDates = remember(state.episodes, today) {
        computeLoggedPeriodDates(state.episodes, today)
    }
    val logsByDate = remember(state.dailyLogs) {
        state.dailyLogs.associateBy { it.date }
    }

    BotanicalScreenBackdrop(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag(TestTags.CALENDAR_SCREEN),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                            monthPagerState.animateScrollToPage((monthPagerState.currentPage - 1).coerceAtLeast(0))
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
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }

                IconButton(
                    onClick = {
                        scope.launch {
                            monthPagerState.animateScrollToPage(
                                (monthPagerState.currentPage + 1).coerceAtMost(MONTH_CENTER_INDEX * 2),
                            )
                        }
                    },
                    modifier = Modifier.testTag(TestTags.CALENDAR_NEXT_MONTH_BTN),
                ) {
                    Icon(Icons.Default.ChevronRight, contentDescription = stringResource(R.string.calendar_next_month))
                }
            }

            // Action bar above calendar: Today jump & Edit Periods
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            monthPagerState.animateScrollToPage(MONTH_CENTER_INDEX)
                            dayPagerState.animateScrollToPage(DAY_CENTER_INDEX)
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

            // Warm Journal Paper Card housing the fixed-height swipeable Monthly Grid
            JournalPaperCard(modifier = Modifier.fillMaxWidth()) {
                HorizontalPager(
                    state = monthPagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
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
                            editSelectedDates = editSelectedDates,
                        )
                    }

                    MonthCalendarGrid(
                        yearMonth = ym,
                        weekStartDay = state.settings.weekStartDay,
                        showCycleDayOverlay = state.settings.showCycleDayInCalendar,
                        editMode = editMode,
                        dayModels = days,
                        selectedDate = selectedDate,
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
                                val targetDayPage = (
                                    DAY_CENTER_INDEX + ChronoUnit.DAYS.between(today, clickedDate).toInt()
                                ).coerceIn(0, DAY_CENTER_INDEX * 2)
                                scope.launch {
                                    dayPagerState.scrollToPage(targetDayPage)
                                }
                            }
                        },
                    )
                }
            }

            // Legend button directly below the calendar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = { showLegend = !showLegend },
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag(TestTags.CALENDAR_LEGEND_TOGGLE),
                ) {
                    Icon(Icons.Default.Info, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.calendar_legend_toggle))
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = if (showLegend) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = null,
                    )
                }
            }

            AnimatedVisibility(visible = showLegend) {
                CalendarLegendCard()
            }

            if (editMode) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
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
            } else {
                // Seamless swipeable Day Detail panel below the calendar (swiping changes day)
                JournalPaperCard(
                    cornerRadius = 26.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TestTags.DAY_DETAIL_SHEET),
                ) {
                    HorizontalPager(
                        state = dayPagerState,
                        beyondViewportPageCount = 0,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(TestTags.CALENDAR_DAY_PAGER),
                    ) { dayPage ->
                        val pageDate = today.plusDays((dayPage - DAY_CENTER_INDEX).toLong())
                        val isFuture = pageDate.isAfter(today)
                        val isPeriod = pageDate in loggedPeriodDates
                        val cycleDay = resolveCycleDay(pageDate, state.prediction)
                        val phase = predictionEngine.phaseForDate(pageDate, state.prediction, state.settings)
                        DayDetailContent(
                            date = pageDate,
                            isFuture = isFuture,
                            isPeriodDay = isPeriod,
                            cycleDay = cycleDay,
                            phase = phase,
                            log = logsByDate[pageDate],
                            temperatureUnit = state.settings.temperatureUnit,
                            onTogglePeriod = { onTogglePeriodDay(pageDate) },
                            onEditLog = { onOpenDailyLog(pageDate) },
                            onPreviousDay = {
                                scope.launch {
                                    dayPagerState.animateScrollToPage((dayPagerState.currentPage - 1).coerceAtLeast(0))
                                }
                            },
                            onNextDay = {
                                scope.launch {
                                    dayPagerState.animateScrollToPage(
                                        (dayPagerState.currentPage + 1).coerceAtMost(DAY_CENTER_INDEX * 2),
                                    )
                                }
                            },
                            showSwipeHint = true,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                }
            }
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
                    monthPagerState.scrollToPage(targetPage)
                }
                showMonthPicker = false
            },
        )
    }
}
