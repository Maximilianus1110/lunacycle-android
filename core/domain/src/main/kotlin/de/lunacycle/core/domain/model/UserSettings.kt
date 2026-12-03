package de.lunacycle.core.domain.model

import kotlinx.serialization.Serializable

@Serializable
data class ReminderSettings(
    val periodReminderEnabled: Boolean = false,
    val periodReminderDaysBefore: Int = CycleDefaults.DEFAULT_PERIOD_REMINDER_DAYS_BEFORE,
    val periodReminderHour: Int = 9,
    val periodReminderMinute: Int = 0,
    val overdueReminderEnabled: Boolean = false,
    val fertileWindowReminderEnabled: Boolean = false,
    val ovulationReminderEnabled: Boolean = false,
    val fertilityReminderHour: Int = 9,
    val fertilityReminderMinute: Int = 0,
    val dailyReminderEnabled: Boolean = false,
    val dailyReminderHour: Int = 20,
    val dailyReminderMinute: Int = 0,
    val dailyReminderLabel: String = "",
    val discreetNotifications: Boolean = false,
)

@Serializable
data class SecuritySettings(
    val pinEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val lockTimeout: LockTimeout = LockTimeout.IMMEDIATE,
    val flagSecureEnabled: Boolean = false,
    val discreetHomeEnabled: Boolean = false,
)

@Serializable
data class UserSettings(
    val onboardingCompleted: Boolean = false,
    val disclaimerAccepted: Boolean = false,
    val trackingGoal: TrackingGoal = TrackingGoal.GENERAL_CYCLE,
    val defaultCycleLengthDays: Int = CycleDefaults.DEFAULT_CYCLE_LENGTH_DAYS,
    val defaultPeriodLengthDays: Int = CycleDefaults.DEFAULT_PERIOD_LENGTH_DAYS,
    val defaultLutealPhaseDays: Int = CycleDefaults.DEFAULT_LUTEAL_PHASE_DAYS,
    val showFertilityFields: Boolean = false,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = false,
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val weekStartDay: WeekStartDay = WeekStartDay.MONDAY,
    val showCycleDayInCalendar: Boolean = false,
    val dismissedInsightIds: Set<String> = emptySet(),
    val reminderSettings: ReminderSettings = ReminderSettings(),
    val securitySettings: SecuritySettings = SecuritySettings(),
)
