package de.lunacycle.core.data.worker

import android.content.Context
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import de.lunacycle.core.data.TestClockProvider
import de.lunacycle.core.domain.engine.PredictionEngine
import de.lunacycle.core.domain.model.PeriodEpisode
import de.lunacycle.core.domain.model.ReminderSettings
import de.lunacycle.core.domain.model.UserSettings
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlarmManager

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReminderSchedulerImplTest {
    private lateinit var context: Context
    private lateinit var workManager: WorkManager
    private lateinit var clock: TestClockProvider
    private lateinit var scheduler: ReminderSchedulerImpl
    private val predictionEngine = PredictionEngine()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val config = Configuration.Builder()
            .setMinimumLoggingLevel(Log.DEBUG)
            .setExecutor(SynchronousExecutor())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        workManager = WorkManager.getInstance(context)
        clock = TestClockProvider(
            initialDate = LocalDate.of(2026, 5, 15),
            initialTime = LocalTime.of(8, 0),
            zoneId = ZoneId.of("Europe/Berlin"),
        )
        scheduler = ReminderSchedulerImpl(
            context = context,
            clockProvider = clock,
            zoneIdProvider = { clock.zoneId },
        )
    }

    @After
    fun tearDown() {
        ShadowAlarmManager.setCanScheduleExactAlarms(true)
        workManager.cancelAllWork().result.get()
    }

    @Test
    fun schedulesUpcomingPeriodAndSuppressesWhenMenstruatingOrPastWindow_F41_E17() = runTest {
        // Cycle start May 1..5 -> next period May 29
        val episodes = listOf(
            PeriodEpisode(id = 1L, startDate = LocalDate.of(2026, 5, 1), endDate = LocalDate.of(2026, 5, 5)),
        )
        val settings = UserSettings(
            onboardingCompleted = true,
            reminderSettings = ReminderSettings(
                periodReminderEnabled = true,
                periodReminderDaysBefore = 2,
                periodReminderHour = 9,
                periodReminderMinute = 0,
            ),
        )
        val prediction = predictionEngine.predict(episodes, emptyList(), settings, clock.today())

        scheduler.reconcileReminders(settings, prediction)
        assertTrue(isEnqueued(ReminderSchedulerImpl.UNIQUE_WORK_PERIOD_UPCOMING))

        // Past-window non-retroactive guard (T2-REM-04): daysBefore = 7 on May 27 when next period is May 29
        clock.setDateTime(LocalDate.of(2026, 5, 27), LocalTime.of(9, 30))
        val pastWindowSettings = settings.copy(
            reminderSettings = settings.reminderSettings.copy(periodReminderDaysBefore = 7),
        )
        scheduler.reconcileReminders(pastWindowSettings, prediction)
        assertFalse(isEnqueued(ReminderSchedulerImpl.UNIQUE_WORK_PERIOD_UPCOMING))

        // daysBefore = 0 on May 29 at 08:00 (before 09:00) -> enqueues
        clock.setDateTime(LocalDate.of(2026, 5, 29), LocalTime.of(8, 0))
        val zeroDaysSettings = settings.copy(
            reminderSettings = settings.reminderSettings.copy(periodReminderDaysBefore = 0),
        )
        val predMay29 = predictionEngine.predict(episodes, emptyList(), zeroDaysSettings, clock.today())
        scheduler.reconcileReminders(zeroDaysSettings, predMay29)
        assertTrue(isEnqueued(ReminderSchedulerImpl.UNIQUE_WORK_PERIOD_UPCOMING))

        // Logging period early suppresses upcoming & overdue reminders (E17)
        val earlyStart = episodes + PeriodEpisode(id = 2L, startDate = LocalDate.of(2026, 5, 29), endDate = null)
        val activePrediction = predictionEngine.predict(earlyStart, emptyList(), settings, clock.today())
        val withOverdue = settings.copy(
            reminderSettings = settings.reminderSettings.copy(overdueReminderEnabled = true),
        )
        scheduler.reconcileReminders(withOverdue, activePrediction)
        assertFalse(isEnqueued(ReminderSchedulerImpl.UNIQUE_WORK_PERIOD_UPCOMING))
        assertFalse(isEnqueued(ReminderSchedulerImpl.UNIQUE_WORK_PERIOD_OVERDUE))
    }

    @Test
    fun fertileAndOvulationRemindersRespectShowFertilityFieldsToggle_F42() = runTest {
        val episodes = listOf(
            PeriodEpisode(id = 1L, startDate = LocalDate.of(2026, 5, 1), endDate = LocalDate.of(2026, 5, 5)),
        )
        // May 15 is day 15; set today to May 6 so fertile window (May 10) & ovulation (May 15) are in future
        clock.setDateTime(LocalDate.of(2026, 5, 6), LocalTime.of(8, 0))
        val settings = UserSettings(
            onboardingCompleted = true,
            showFertilityFields = true,
            reminderSettings = ReminderSettings(
                fertileWindowReminderEnabled = true,
                ovulationReminderEnabled = true,
            ),
        )
        val prediction = predictionEngine.predict(episodes, emptyList(), settings, clock.today())
        scheduler.reconcileReminders(settings, prediction)

        assertTrue(isEnqueued(ReminderSchedulerImpl.UNIQUE_WORK_FERTILE_WINDOW))
        assertTrue(isEnqueued(ReminderSchedulerImpl.UNIQUE_WORK_OVULATION))

        // Turning off showFertilityFields cancels both
        scheduler.reconcileReminders(settings.copy(showFertilityFields = false), prediction)
        assertFalse(isEnqueued(ReminderSchedulerImpl.UNIQUE_WORK_FERTILE_WINDOW))
        assertFalse(isEnqueued(ReminderSchedulerImpl.UNIQUE_WORK_OVULATION))
    }

    @Test
    fun dailyReminderSchedulesAndUpdatesTimeCleanlyWithZeroExactAlarmRequirement_F43_E16() = runTest {
        ShadowAlarmManager.setCanScheduleExactAlarms(false)
        assertFalse(ReminderSchedulerImpl.canScheduleExactAlarms(context))

        val settings20 = UserSettings(
            onboardingCompleted = true,
            reminderSettings = ReminderSettings(
                dailyReminderEnabled = true,
                dailyReminderHour = 20,
                dailyReminderMinute = 0,
            ),
        )
        scheduler.reconcileReminders(settings20, null)
        val info20 = workManager.getWorkInfosForUniqueWork(ReminderSchedulerImpl.UNIQUE_WORK_DAILY).get()
            .first { it.state == WorkInfo.State.ENQUEUED }
        assertTrue(info20.tags.contains("daily_time_20:00"))

        val settings07 = settings20.copy(
            reminderSettings = settings20.reminderSettings.copy(dailyReminderHour = 7, dailyReminderMinute = 0),
        )
        scheduler.reconcileReminders(settings07, null)
        val enqueued07 = workManager.getWorkInfosForUniqueWork(ReminderSchedulerImpl.UNIQUE_WORK_DAILY).get()
            .filter { it.state == WorkInfo.State.ENQUEUED }
        assertEquals(1, enqueued07.size)
        assertTrue(enqueued07.first().tags.contains("daily_time_07:00"))
        assertFalse(enqueued07.first().tags.contains("daily_time_20:00"))

        scheduler.cancelAllReminders()
        assertFalse(isEnqueued(ReminderSchedulerImpl.UNIQUE_WORK_DAILY))
    }

    private fun isEnqueued(uniqueWorkName: String): Boolean =
        workManager.getWorkInfosForUniqueWork(uniqueWorkName).get()
            .any { it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING }
}
