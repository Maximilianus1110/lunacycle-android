package de.lunacycle.app.ui.screens.today

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import de.lunacycle.app.R
import de.lunacycle.app.ui.components.BotanicalScreenBackdrop
import de.lunacycle.app.ui.components.BotanicalSectionDivider
import de.lunacycle.app.ui.components.CycleRingIndicator
import de.lunacycle.app.ui.components.DayDetailSheet
import de.lunacycle.app.ui.components.DayLogSummaryCard
import de.lunacycle.app.ui.components.JournalPaperCard
import de.lunacycle.app.ui.components.MonthCalendarGrid
import de.lunacycle.app.ui.components.buildMonthCells
import de.lunacycle.app.ui.components.computeLoggedPeriodDates
import de.lunacycle.app.ui.components.resolveCycleDay
import de.lunacycle.app.ui.state.LunaCycleUiState
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.app.ui.theme.LocalLunaCycleColors
import de.lunacycle.app.ui.util.formatLocalDate
import de.lunacycle.app.ui.util.formatShortDate
import de.lunacycle.app.ui.util.formatYearMonth
import de.lunacycle.app.ui.util.label
import de.lunacycle.app.ui.util.labelRes
import de.lunacycle.core.domain.engine.PredictionEngine
import de.lunacycle.core.domain.model.CyclePhase
import de.lunacycle.core.domain.model.RegularityStatus
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayScreen(
    state: LunaCycleUiState,
    predictionEngine: PredictionEngine,
    discreetTemporarilyRevealed: Boolean,
    onToggleDiscreetReveal: () -> Unit,
    onToggleDiscreetSetting: () -> Unit,
    onQuickPeriodToggle: () -> Unit,
    onTogglePeriodDay: (LocalDate) -> Unit,
    onOpenTodayLog: () -> Unit,
    onOpenDailyLogForDate: (LocalDate) -> Unit,
    onOpenFullCalendar: () -> Unit,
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

    // Interactive Home Monthly Calendar state
    var homeMonthOffset by remember(state.today) { mutableIntStateOf(0) }
    val homeYearMonth = remember(state.today, homeMonthOffset) {
        YearMonth.from(state.today).plusMonths(homeMonthOffset.toLong())
    }
    var selectedDetailDate by remember { mutableStateOf<LocalDate?>(null) }

    val loggedPeriodDates = remember(state.episodes, state.today) {
        computeLoggedPeriodDates(state.episodes, state.today)
    }
    val logsByDate = remember(state.dailyLogs) {
        state.dailyLogs.associateBy { it.date }
    }
    val homeMonthCells = remember(
        homeYearMonth,
        state.settings.weekStartDay,
        loggedPeriodDates,
        logsByDate,
        state.prediction,
        state.today,
    ) {
        buildMonthCells(
            yearMonth = homeYearMonth,
            weekStartDay = state.settings.weekStartDay,
            today = state.today,
            loggedPeriodDates = loggedPeriodDates,
            logsByDate = logsByDate,
            prediction = state.prediction,
        )
    }

    BotanicalScreenBackdrop(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .testTag(TestTags.TODAY_SCREEN),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Editorial Journal Header with date & discreet eye icon
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = if (discreetActive) {
                            stringResource(R.string.today_discreet_title)
                        } else {
                            stringResource(R.string.app_name)
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = "${formatLocalDate(state.today)} • ${stringResource(R.string.today_journal_subtitle)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = palette.paperCard,
                    border = BorderStroke(1.dp, palette.paperBorder),
                ) {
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
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (discreetActive) {
                JournalPaperCard(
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                // 1. Illustrated Botanical Mood Card Centerpiece (F06, F07, F08)
                JournalPaperCard(
                    cornerRadius = 28.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        CycleRingIndicator(prediction = prediction, discreetMode = false)

                        BotanicalSectionDivider()

                        if (!prediction.hasPeriodData) {
                            Text(
                                text = stringResource(R.string.today_empty_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = onQuickPeriodToggle,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 50.dp)
                                    .testTag(TestTags.TODAY_EMPTY_STATE_CTA),
                            ) {
                                Icon(Icons.Default.WaterDrop, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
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
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (prediction.isOverdue) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.testTag(TestTags.TODAY_COUNTDOWN_TEXT),
                                )
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (prediction.fertileWindowStart != null && prediction.fertileWindowEnd != null) {
                                    Surface(
                                        color = palette.fertileSoft,
                                        shape = RoundedCornerShape(50),
                                        border = BorderStroke(1.dp, palette.fertile.copy(alpha = 0.28f)),
                                    ) {
                                        Text(
                                            text = stringResource(
                                                R.string.today_fertile_window,
                                                formatShortDate(prediction.fertileWindowStart!!),
                                                formatShortDate(prediction.fertileWindowEnd!!),
                                            ),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.ovulation,
                                            modifier = Modifier
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                                .testTag(TestTags.TODAY_FERTILE_WINDOW_TEXT),
                                        )
                                    }
                                }

                                if (prediction.ovulationDate != null) {
                                    val ovStr = formatShortDate(prediction.ovulationDate!!)
                                    Surface(
                                        color = palette.ovulationSoft,
                                        shape = RoundedCornerShape(50),
                                    ) {
                                        Text(
                                            text = if (prediction.ovulationConfirmed) {
                                                stringResource(R.string.today_ovulation_confirmed, ovStr)
                                            } else {
                                                stringResource(R.string.today_ovulation_est, ovStr)
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = palette.ovulation,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        )
                                    }
                                }

                                Surface(
                                    color = palette.lutealSoft,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag(TestTags.TODAY_CONFIDENCE_BADGE),
                                ) {
                                    Text(
                                        text = prediction.confidenceLevel.label(context, prediction.uncertaintyDays),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }

                        // Soft Pebble Period Action Button (F08)
                        Button(
                            onClick = onQuickPeriodToggle,
                            shape = RoundedCornerShape(18.dp),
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
                                .heightIn(min = 50.dp)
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
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                // 2. Interactive Monthly Calendar Journal Card directly on Home Screen!
                JournalPaperCard(
                    cornerRadius = 26.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TestTags.TODAY_CALENDAR_CARD),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.today_calendar_card_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            TextButton(
                                onClick = onOpenFullCalendar,
                                modifier = Modifier.testTag(TestTags.TODAY_CALENDAR_OPEN_FULL_BTN),
                            ) {
                                Text(
                                    text = stringResource(R.string.today_calendar_open_full),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = { homeMonthOffset -= 1 },
                                modifier = Modifier.testTag(TestTags.TODAY_CALENDAR_PREV_BTN),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ChevronLeft,
                                    contentDescription = stringResource(R.string.calendar_prev_month),
                                )
                            }
                            Text(
                                text = formatYearMonth(homeYearMonth),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .clickable { homeMonthOffset = 0 }
                                    .testTag(TestTags.TODAY_CALENDAR_MONTH_LABEL),
                            )
                            IconButton(
                                onClick = { homeMonthOffset += 1 },
                                modifier = Modifier.testTag(TestTags.TODAY_CALENDAR_NEXT_BTN),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = stringResource(R.string.calendar_next_month),
                                )
                            }
                        }

                        MonthCalendarGrid(
                            yearMonth = homeYearMonth,
                            weekStartDay = state.settings.weekStartDay,
                            showCycleDayOverlay = state.settings.showCycleDayInCalendar,
                            editMode = false,
                            dayModels = homeMonthCells,
                            onDayClick = { clickedDate -> selectedDetailDate = clickedDate },
                            cellTestTagPrefix = TestTags.TODAY_CALENDAR_DAY_PREFIX,
                            gridTestTag = null,
                        )
                    }
                }

                // 3. Contextual Insight Banner (F10)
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
                    JournalPaperCard(
                        containerColor = palette.lutealSoft,
                        borderColor = palette.botanicalGold.copy(alpha = 0.4f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(TestTags.TODAY_INSIGHT_BANNER),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 2.dp, end = 12.dp)
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = false) {},
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Spa,
                                    contentDescription = null,
                                    tint = palette.lutealWarm,
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = body,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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

            // 4. Today's Journal Entry Card & Quick-Log CTA (F09)
            JournalPaperCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestTags.TODAY_LOG_CARD),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = stringResource(R.string.today_log_card_title),
                        style = MaterialTheme.typography.titleLarge,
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
                        shape = RoundedCornerShape(18.dp),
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

            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    selectedDetailDate?.let { date ->
        val isFuture = date.isAfter(state.today)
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
                onOpenDailyLogForDate(date)
            },
        )
    }
}
