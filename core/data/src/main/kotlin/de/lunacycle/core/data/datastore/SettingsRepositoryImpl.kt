package de.lunacycle.core.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import de.lunacycle.core.domain.engine.DateValidator
import de.lunacycle.core.domain.model.AppLanguage
import de.lunacycle.core.domain.model.CycleDefaults
import de.lunacycle.core.domain.model.LockTimeout
import de.lunacycle.core.domain.model.ReminderSettings
import de.lunacycle.core.domain.model.SecuritySettings
import de.lunacycle.core.domain.model.TemperatureUnit
import de.lunacycle.core.domain.model.ThemeMode
import de.lunacycle.core.domain.model.TrackingGoal
import de.lunacycle.core.domain.model.UserSettings
import de.lunacycle.core.domain.model.WeekStartDay
import de.lunacycle.core.domain.repository.SettingsRepository
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private const val SETTINGS_DATASTORE_NAME = "lunacycle_settings"

val Context.lunaCycleSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = SETTINGS_DATASTORE_NAME,
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

fun createSettingsDataStore(context: Context): DataStore<Preferences> =
    context.applicationContext.lunaCycleSettingsDataStore

class SettingsRepositoryImpl(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override fun observeSettings(): Flow<UserSettings> =
        dataStore.data
            .catch { error ->
                if (error is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw error
                }
            }
            .map { prefs -> prefs.toUserSettings() }

    override suspend fun updateSettings(transform: (UserSettings) -> UserSettings) {
        dataStore.edit { prefs ->
            val current = prefs.toUserSettings()
            val updated = sanitize(transform(current))
            writeToPreferences(prefs, updated)
        }
    }

    override suspend fun resetSettings() {
        dataStore.edit { prefs ->
            prefs.clear()
        }
    }

    private fun Preferences.toUserSettings(): UserSettings {
        val defaults = UserSettings()
        val remDefaults = defaults.reminderSettings
        val secDefaults = defaults.securitySettings

        return sanitize(
            UserSettings(
                onboardingCompleted = this[Keys.ONBOARDING_COMPLETED] ?: defaults.onboardingCompleted,
                disclaimerAccepted = this[Keys.DISCLAIMER_ACCEPTED] ?: defaults.disclaimerAccepted,
                trackingGoal = enumOrDefault(Keys.TRACKING_GOAL, defaults.trackingGoal),
                defaultCycleLengthDays = this[Keys.DEFAULT_CYCLE_LENGTH_DAYS] ?: defaults.defaultCycleLengthDays,
                defaultPeriodLengthDays = this[Keys.DEFAULT_PERIOD_LENGTH_DAYS] ?: defaults.defaultPeriodLengthDays,
                defaultLutealPhaseDays = this[Keys.DEFAULT_LUTEAL_PHASE_DAYS] ?: defaults.defaultLutealPhaseDays,
                showFertilityFields = this[Keys.SHOW_FERTILITY_FIELDS] ?: defaults.showFertilityFields,
                appLanguage = enumOrDefault(Keys.APP_LANGUAGE, defaults.appLanguage),
                themeMode = enumOrDefault(Keys.THEME_MODE, defaults.themeMode),
                dynamicColorEnabled = this[Keys.DYNAMIC_COLOR_ENABLED] ?: defaults.dynamicColorEnabled,
                temperatureUnit = enumOrDefault(Keys.TEMPERATURE_UNIT, defaults.temperatureUnit),
                weekStartDay = enumOrDefault(Keys.WEEK_START_DAY, defaults.weekStartDay),
                showCycleDayInCalendar = this[Keys.SHOW_CYCLE_DAY_IN_CALENDAR] ?: defaults.showCycleDayInCalendar,
                dismissedInsightIds = (this[Keys.DISMISSED_INSIGHT_IDS] ?: defaults.dismissedInsightIds).toSet(),
                reminderSettings = ReminderSettings(
                    periodReminderEnabled = this[Keys.REMINDER_PERIOD_ENABLED] ?: remDefaults.periodReminderEnabled,
                    periodReminderDaysBefore = this[Keys.REMINDER_PERIOD_DAYS_BEFORE]
                        ?: remDefaults.periodReminderDaysBefore,
                    periodReminderHour = this[Keys.REMINDER_PERIOD_HOUR] ?: remDefaults.periodReminderHour,
                    periodReminderMinute = this[Keys.REMINDER_PERIOD_MINUTE] ?: remDefaults.periodReminderMinute,
                    overdueReminderEnabled = this[Keys.REMINDER_OVERDUE_ENABLED] ?: remDefaults.overdueReminderEnabled,
                    fertileWindowReminderEnabled = this[Keys.REMINDER_FERTILE_ENABLED]
                        ?: remDefaults.fertileWindowReminderEnabled,
                    ovulationReminderEnabled = this[Keys.REMINDER_OVULATION_ENABLED]
                        ?: remDefaults.ovulationReminderEnabled,
                    fertilityReminderHour = this[Keys.REMINDER_FERTILITY_HOUR] ?: remDefaults.fertilityReminderHour,
                    fertilityReminderMinute = this[Keys.REMINDER_FERTILITY_MINUTE]
                        ?: remDefaults.fertilityReminderMinute,
                    dailyReminderEnabled = this[Keys.REMINDER_DAILY_ENABLED] ?: remDefaults.dailyReminderEnabled,
                    dailyReminderHour = this[Keys.REMINDER_DAILY_HOUR] ?: remDefaults.dailyReminderHour,
                    dailyReminderMinute = this[Keys.REMINDER_DAILY_MINUTE] ?: remDefaults.dailyReminderMinute,
                    dailyReminderLabel = this[Keys.REMINDER_DAILY_LABEL] ?: remDefaults.dailyReminderLabel,
                    discreetNotifications = this[Keys.REMINDER_DISCREET_NOTIFICATIONS]
                        ?: remDefaults.discreetNotifications,
                ),
                securitySettings = SecuritySettings(
                    pinEnabled = this[Keys.SECURITY_PIN_ENABLED] ?: secDefaults.pinEnabled,
                    biometricEnabled = this[Keys.SECURITY_BIOMETRIC_ENABLED] ?: secDefaults.biometricEnabled,
                    lockTimeout = enumOrDefault(Keys.SECURITY_LOCK_TIMEOUT, secDefaults.lockTimeout),
                    flagSecureEnabled = this[Keys.SECURITY_FLAG_SECURE_ENABLED] ?: secDefaults.flagSecureEnabled,
                    discreetHomeEnabled = this[Keys.SECURITY_DISCREET_HOME_ENABLED] ?: secDefaults.discreetHomeEnabled,
                ),
            ),
        )
    }

    private fun sanitize(settings: UserSettings): UserSettings = settings.copy(
        defaultCycleLengthDays = DateValidator.clampCycleLength(settings.defaultCycleLengthDays),
        defaultPeriodLengthDays = DateValidator.clampPeriodLength(settings.defaultPeriodLengthDays),
        defaultLutealPhaseDays = DateValidator.clampLutealPhase(settings.defaultLutealPhaseDays),
        dismissedInsightIds = settings.dismissedInsightIds.toSet(),
        reminderSettings = settings.reminderSettings.copy(
            periodReminderDaysBefore = DateValidator.clampReminderDaysBefore(
                settings.reminderSettings.periodReminderDaysBefore,
            ),
            periodReminderHour = settings.reminderSettings.periodReminderHour.coerceIn(0, 23),
            periodReminderMinute = settings.reminderSettings.periodReminderMinute.coerceIn(0, 59),
            fertilityReminderHour = settings.reminderSettings.fertilityReminderHour.coerceIn(0, 23),
            fertilityReminderMinute = settings.reminderSettings.fertilityReminderMinute.coerceIn(0, 59),
            dailyReminderHour = settings.reminderSettings.dailyReminderHour.coerceIn(0, 23),
            dailyReminderMinute = settings.reminderSettings.dailyReminderMinute.coerceIn(0, 59),
            dailyReminderLabel = settings.reminderSettings.dailyReminderLabel.take(CycleDefaults.MAX_NOTE_LENGTH),
        ),
    )

    private fun writeToPreferences(prefs: MutablePreferences, settings: UserSettings) {
        prefs[Keys.ONBOARDING_COMPLETED] = settings.onboardingCompleted
        prefs[Keys.DISCLAIMER_ACCEPTED] = settings.disclaimerAccepted
        prefs[Keys.TRACKING_GOAL] = settings.trackingGoal.name
        prefs[Keys.DEFAULT_CYCLE_LENGTH_DAYS] = settings.defaultCycleLengthDays
        prefs[Keys.DEFAULT_PERIOD_LENGTH_DAYS] = settings.defaultPeriodLengthDays
        prefs[Keys.DEFAULT_LUTEAL_PHASE_DAYS] = settings.defaultLutealPhaseDays
        prefs[Keys.SHOW_FERTILITY_FIELDS] = settings.showFertilityFields
        prefs[Keys.APP_LANGUAGE] = settings.appLanguage.name
        prefs[Keys.THEME_MODE] = settings.themeMode.name
        prefs[Keys.DYNAMIC_COLOR_ENABLED] = settings.dynamicColorEnabled
        prefs[Keys.TEMPERATURE_UNIT] = settings.temperatureUnit.name
        prefs[Keys.WEEK_START_DAY] = settings.weekStartDay.name
        prefs[Keys.SHOW_CYCLE_DAY_IN_CALENDAR] = settings.showCycleDayInCalendar
        prefs[Keys.DISMISSED_INSIGHT_IDS] = settings.dismissedInsightIds.toSet()

        val rem = settings.reminderSettings
        prefs[Keys.REMINDER_PERIOD_ENABLED] = rem.periodReminderEnabled
        prefs[Keys.REMINDER_PERIOD_DAYS_BEFORE] = rem.periodReminderDaysBefore
        prefs[Keys.REMINDER_PERIOD_HOUR] = rem.periodReminderHour
        prefs[Keys.REMINDER_PERIOD_MINUTE] = rem.periodReminderMinute
        prefs[Keys.REMINDER_OVERDUE_ENABLED] = rem.overdueReminderEnabled
        prefs[Keys.REMINDER_FERTILE_ENABLED] = rem.fertileWindowReminderEnabled
        prefs[Keys.REMINDER_OVULATION_ENABLED] = rem.ovulationReminderEnabled
        prefs[Keys.REMINDER_FERTILITY_HOUR] = rem.fertilityReminderHour
        prefs[Keys.REMINDER_FERTILITY_MINUTE] = rem.fertilityReminderMinute
        prefs[Keys.REMINDER_DAILY_ENABLED] = rem.dailyReminderEnabled
        prefs[Keys.REMINDER_DAILY_HOUR] = rem.dailyReminderHour
        prefs[Keys.REMINDER_DAILY_MINUTE] = rem.dailyReminderMinute
        prefs[Keys.REMINDER_DAILY_LABEL] = rem.dailyReminderLabel
        prefs[Keys.REMINDER_DISCREET_NOTIFICATIONS] = rem.discreetNotifications

        val sec = settings.securitySettings
        prefs[Keys.SECURITY_PIN_ENABLED] = sec.pinEnabled
        prefs[Keys.SECURITY_BIOMETRIC_ENABLED] = sec.biometricEnabled
        prefs[Keys.SECURITY_LOCK_TIMEOUT] = sec.lockTimeout.name
        prefs[Keys.SECURITY_FLAG_SECURE_ENABLED] = sec.flagSecureEnabled
        prefs[Keys.SECURITY_DISCREET_HOME_ENABLED] = sec.discreetHomeEnabled
    }

    private inline fun <reified T : Enum<T>> Preferences.enumOrDefault(
        key: Preferences.Key<String>,
        default: T,
    ): T {
        val raw = this[key] ?: return default
        return enumValues<T>().firstOrNull { it.name == raw } ?: default
    }

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val DISCLAIMER_ACCEPTED = booleanPreferencesKey("disclaimer_accepted")
        val TRACKING_GOAL = stringPreferencesKey("tracking_goal")
        val DEFAULT_CYCLE_LENGTH_DAYS = intPreferencesKey("default_cycle_length_days")
        val DEFAULT_PERIOD_LENGTH_DAYS = intPreferencesKey("default_period_length_days")
        val DEFAULT_LUTEAL_PHASE_DAYS = intPreferencesKey("default_luteal_phase_days")
        val SHOW_FERTILITY_FIELDS = booleanPreferencesKey("show_fertility_fields")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR_ENABLED = booleanPreferencesKey("dynamic_color_enabled")
        val TEMPERATURE_UNIT = stringPreferencesKey("temperature_unit")
        val WEEK_START_DAY = stringPreferencesKey("week_start_day")
        val SHOW_CYCLE_DAY_IN_CALENDAR = booleanPreferencesKey("show_cycle_day_in_calendar")
        val DISMISSED_INSIGHT_IDS = stringSetPreferencesKey("dismissed_insight_ids")

        val REMINDER_PERIOD_ENABLED = booleanPreferencesKey("reminder_period_enabled")
        val REMINDER_PERIOD_DAYS_BEFORE = intPreferencesKey("reminder_period_days_before")
        val REMINDER_PERIOD_HOUR = intPreferencesKey("reminder_period_hour")
        val REMINDER_PERIOD_MINUTE = intPreferencesKey("reminder_period_minute")
        val REMINDER_OVERDUE_ENABLED = booleanPreferencesKey("reminder_overdue_enabled")
        val REMINDER_FERTILE_ENABLED = booleanPreferencesKey("reminder_fertile_enabled")
        val REMINDER_OVULATION_ENABLED = booleanPreferencesKey("reminder_ovulation_enabled")
        val REMINDER_FERTILITY_HOUR = intPreferencesKey("reminder_fertility_hour")
        val REMINDER_FERTILITY_MINUTE = intPreferencesKey("reminder_fertility_minute")
        val REMINDER_DAILY_ENABLED = booleanPreferencesKey("reminder_daily_enabled")
        val REMINDER_DAILY_HOUR = intPreferencesKey("reminder_daily_hour")
        val REMINDER_DAILY_MINUTE = intPreferencesKey("reminder_daily_minute")
        val REMINDER_DAILY_LABEL = stringPreferencesKey("reminder_daily_label")
        val REMINDER_DISCREET_NOTIFICATIONS = booleanPreferencesKey("reminder_discreet_notifications")

        val SECURITY_PIN_ENABLED = booleanPreferencesKey("security_pin_enabled")
        val SECURITY_BIOMETRIC_ENABLED = booleanPreferencesKey("security_biometric_enabled")
        val SECURITY_LOCK_TIMEOUT = stringPreferencesKey("security_lock_timeout")
        val SECURITY_FLAG_SECURE_ENABLED = booleanPreferencesKey("security_flag_secure_enabled")
        val SECURITY_DISCREET_HOME_ENABLED = booleanPreferencesKey("security_discreet_home_enabled")
    }
}
