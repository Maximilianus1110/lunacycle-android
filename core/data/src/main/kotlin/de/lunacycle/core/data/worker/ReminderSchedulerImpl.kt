package de.lunacycle.core.data.worker

import android.app.AlarmManager
import android.content.Context
import android.os.Build
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.await
import de.lunacycle.core.domain.engine.DateValidator
import de.lunacycle.core.domain.model.CyclePrediction
import de.lunacycle.core.domain.model.UserSettings
import de.lunacycle.core.domain.repository.ClockProvider
import de.lunacycle.core.domain.repository.ReminderScheduler
import de.lunacycle.core.domain.repository.SystemClockProvider
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale
import java.util.concurrent.TimeUnit

class ReminderSchedulerImpl(
    private val context: Context,
    private val clockProvider: ClockProvider = SystemClockProvider(),
    private val zoneIdProvider: () -> ZoneId = { ZoneId.systemDefault() },
    private val workManagerProvider: () -> WorkManager = { WorkManager.getInstance(context) },
    private val notificationHelper: NotificationHelper = NotificationHelper(context),
) : ReminderScheduler {

    override suspend fun reconcileReminders(
        settings: UserSettings,
        prediction: CyclePrediction?,
    ) {
        notificationHelper.createNotificationChannels(settings.appLanguage)

        if (!settings.onboardingCompleted) {
            cancelAllReminders()
            return
        }

        val workManager = workManagerProvider()
        val zoneId = zoneIdProvider()
        val today = clockProvider.today()
        val now = clockProvider.nowInstant().atZone(zoneId)
        val reminder = settings.reminderSettings
        val languageTag = settings.appLanguage.languageTag

        val currentCycle = prediction?.currentCycle
        val isCurrentlyMenstruating = currentCycle != null && (
            currentCycle.isOngoing ||
                (currentCycle.periodEndDate != null && !today.isAfter(currentCycle.periodEndDate))
            )

        // 1. Upcoming Period Reminder (F41, E17, T2-REM-04)
        val upcomingTarget = if (
            reminder.periodReminderEnabled &&
            prediction != null &&
            prediction.hasPeriodData &&
            !isCurrentlyMenstruating &&
            prediction.nextPeriodStart != null
        ) {
            val daysBefore = DateValidator.clampReminderDaysBefore(reminder.periodReminderDaysBefore)
            val targetDate = prediction.nextPeriodStart!!.minusDays(daysBefore.toLong())
            val targetTime = LocalTime.of(
                reminder.periodReminderHour.coerceIn(0, 23),
                reminder.periodReminderMinute.coerceIn(0, 59),
            )
            ZonedDateTime.of(targetDate, targetTime, zoneId).takeIf { it.isAfter(now) }
        } else {
            null
        }

        if (upcomingTarget != null) {
            val daysBefore = DateValidator.clampReminderDaysBefore(reminder.periodReminderDaysBefore)
            enqueueOneTime(
                workManager = workManager,
                uniqueWorkName = UNIQUE_WORK_PERIOD_UPCOMING,
                type = ReminderType.PERIOD_UPCOMING,
                typeTag = TAG_PERIOD_UPCOMING,
                delayMillis = Duration.between(now, upcomingTarget).toMillis().coerceAtLeast(0L),
                discreet = reminder.discreetNotifications,
                daysBefore = daysBefore,
                languageTag = languageTag,
            )
        } else {
            workManager.cancelUniqueWork(UNIQUE_WORK_PERIOD_UPCOMING).await()
        }

        // 2. Overdue Period Reminder (F41, E17)
        val overdueTarget = if (
            reminder.overdueReminderEnabled &&
            prediction != null &&
            prediction.hasPeriodData &&
            !isCurrentlyMenstruating &&
            prediction.nextPeriodStart != null
        ) {
            val targetTime = LocalTime.of(
                reminder.periodReminderHour.coerceIn(0, 23),
                reminder.periodReminderMinute.coerceIn(0, 59),
            )
            val candidateDate = if (prediction.isOverdue) {
                val todayCandidate = ZonedDateTime.of(today, targetTime, zoneId)
                if (todayCandidate.isAfter(now)) today else today.plusDays(1)
            } else {
                prediction.nextPeriodStart!!.plusDays(1)
            }
            ZonedDateTime.of(candidateDate, targetTime, zoneId).takeIf { it.isAfter(now) }
        } else {
            null
        }

        if (overdueTarget != null) {
            enqueueOneTime(
                workManager = workManager,
                uniqueWorkName = UNIQUE_WORK_PERIOD_OVERDUE,
                type = ReminderType.PERIOD_OVERDUE,
                typeTag = TAG_PERIOD_OVERDUE,
                delayMillis = Duration.between(now, overdueTarget).toMillis().coerceAtLeast(0L),
                discreet = reminder.discreetNotifications,
                languageTag = languageTag,
            )
        } else {
            workManager.cancelUniqueWork(UNIQUE_WORK_PERIOD_OVERDUE).await()
        }

        // 3. Fertile Window & Ovulation Reminders (F42, T1-REM-03)
        val fertilityEnabled = settings.showFertilityFields && prediction != null && prediction.hasPeriodData
        val fertilityTime = LocalTime.of(
            reminder.fertilityReminderHour.coerceIn(0, 23),
            reminder.fertilityReminderMinute.coerceIn(0, 59),
        )

        val fertileTarget = if (fertilityEnabled && reminder.fertileWindowReminderEnabled) {
            val candidates = buildList {
                prediction.fertileWindowStart?.let(::add)
                prediction.projectedCycles.forEach { add(it.fertileWindowStart) }
            }
            earliestFutureZonedDateTime(candidates, fertilityTime, zoneId, now)
        } else {
            null
        }

        if (fertileTarget != null) {
            enqueueOneTime(
                workManager = workManager,
                uniqueWorkName = UNIQUE_WORK_FERTILE_WINDOW,
                type = ReminderType.FERTILE_WINDOW,
                typeTag = TAG_FERTILE_WINDOW,
                delayMillis = Duration.between(now, fertileTarget).toMillis().coerceAtLeast(0L),
                discreet = reminder.discreetNotifications,
                languageTag = languageTag,
            )
        } else {
            workManager.cancelUniqueWork(UNIQUE_WORK_FERTILE_WINDOW).await()
        }

        val ovulationTarget = if (fertilityEnabled && reminder.ovulationReminderEnabled) {
            val candidates = buildList {
                prediction.ovulationDate?.let(::add)
                prediction.projectedCycles.forEach { add(it.ovulationDate) }
            }
            earliestFutureZonedDateTime(candidates, fertilityTime, zoneId, now)
        } else {
            null
        }

        if (ovulationTarget != null) {
            enqueueOneTime(
                workManager = workManager,
                uniqueWorkName = UNIQUE_WORK_OVULATION,
                type = ReminderType.OVULATION,
                typeTag = TAG_OVULATION,
                delayMillis = Duration.between(now, ovulationTarget).toMillis().coerceAtLeast(0L),
                discreet = reminder.discreetNotifications,
                languageTag = languageTag,
            )
        } else {
            workManager.cancelUniqueWork(UNIQUE_WORK_OVULATION).await()
        }

        // 4. Daily Recurring Log / Pill / BBT Reminder (F43, T1-REM-04)
        if (reminder.dailyReminderEnabled) {
            val dailyTime = LocalTime.of(
                reminder.dailyReminderHour.coerceIn(0, 23),
                reminder.dailyReminderMinute.coerceIn(0, 59),
            )
            val todayCandidate = ZonedDateTime.of(today, dailyTime, zoneId)
            val nextTrigger = if (todayCandidate.isAfter(now)) {
                todayCandidate
            } else {
                ZonedDateTime.of(today.plusDays(1), dailyTime, zoneId)
            }
            val initialDelayMillis = Duration.between(now, nextTrigger).toMillis().coerceAtLeast(0L)
            val timeTag = String.format(Locale.US, "daily_time_%02d:%02d", dailyTime.hour, dailyTime.minute)

            val request = PeriodicWorkRequestBuilder<CycleReminderWorker>(24L, TimeUnit.HOURS)
                .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
                .addTag(TAG_ALL_REMINDERS)
                .addTag(TAG_DAILY)
                .addTag(timeTag)
                .setInputData(
                    CycleReminderWorker.buildInputData(
                        type = ReminderType.DAILY_LOG,
                        discreet = reminder.discreetNotifications,
                        customLabel = reminder.dailyReminderLabel,
                        languageTag = languageTag,
                    ),
                )
                .build()

            workManager.enqueueUniquePeriodicWork(
                UNIQUE_WORK_DAILY,
                ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
                request,
            ).await()
        } else {
            workManager.cancelUniqueWork(UNIQUE_WORK_DAILY).await()
        }
    }

    override suspend fun cancelAllReminders() {
        val workManager = workManagerProvider()
        for (workName in ALL_UNIQUE_WORK_NAMES) {
            workManager.cancelUniqueWork(workName).await()
        }
    }

    private suspend fun enqueueOneTime(
        workManager: WorkManager,
        uniqueWorkName: String,
        type: ReminderType,
        typeTag: String,
        delayMillis: Long,
        discreet: Boolean,
        daysBefore: Int = 0,
        languageTag: String?,
    ) {
        val request = OneTimeWorkRequestBuilder<CycleReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .addTag(TAG_ALL_REMINDERS)
            .addTag(typeTag)
            .setInputData(
                CycleReminderWorker.buildInputData(
                    type = type,
                    discreet = discreet,
                    daysBefore = daysBefore,
                    languageTag = languageTag,
                ),
            )
            .build()

        workManager.enqueueUniqueWork(
            uniqueWorkName,
            ExistingWorkPolicy.REPLACE,
            request,
        ).await()
    }

    private fun earliestFutureZonedDateTime(
        dates: List<LocalDate>,
        time: LocalTime,
        zoneId: ZoneId,
        now: ZonedDateTime,
    ): ZonedDateTime? =
        dates.asSequence()
            .distinct()
            .sorted()
            .map { date -> ZonedDateTime.of(date, time, zoneId) }
            .firstOrNull { candidate -> candidate.isAfter(now) }

    companion object {
        const val UNIQUE_WORK_PERIOD_UPCOMING = "lunacycle_reminder_period_upcoming"
        const val UNIQUE_WORK_PERIOD_OVERDUE = "lunacycle_reminder_period_overdue"
        const val UNIQUE_WORK_FERTILE_WINDOW = "lunacycle_reminder_fertile_window"
        const val UNIQUE_WORK_OVULATION = "lunacycle_reminder_ovulation"
        const val UNIQUE_WORK_DAILY = "lunacycle_reminder_daily"

        const val TAG_ALL_REMINDERS = "lunacycle_reminders"
        const val TAG_PERIOD_UPCOMING = "lunacycle_tag_period_upcoming"
        const val TAG_PERIOD_OVERDUE = "lunacycle_tag_period_overdue"
        const val TAG_FERTILE_WINDOW = "lunacycle_tag_fertile_window"
        const val TAG_OVULATION = "lunacycle_tag_ovulation"
        const val TAG_DAILY = "lunacycle_tag_daily"

        val ALL_UNIQUE_WORK_NAMES = listOf(
            UNIQUE_WORK_PERIOD_UPCOMING,
            UNIQUE_WORK_PERIOD_OVERDUE,
            UNIQUE_WORK_FERTILE_WINDOW,
            UNIQUE_WORK_OVULATION,
            UNIQUE_WORK_DAILY,
        )

        fun canScheduleExactAlarms(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
            val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return false
            return alarmManager.canScheduleExactAlarms()
        }
    }
}
