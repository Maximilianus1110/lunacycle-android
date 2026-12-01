package de.lunacycle.core.data.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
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
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryImplTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val scopes = mutableListOf<CoroutineScope>()

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
        scopes.clear()
    }

    private fun createDataStore(file: File): Pair<androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>, CoroutineScope> {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scopes += it }
        val ds = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { file },
        )
        return ds to scope
    }

    @Test
    fun emitsClinicalDefaultsOnFreshDataStore() = runTest {
        val file = tempFolder.newFile("settings_${UUID.randomUUID()}.preferences_pb")
        val (ds, _) = createDataStore(file)
        val repo = SettingsRepositoryImpl(ds)

        val settings = repo.observeSettings().first()
        assertEquals(UserSettings(), settings)
        assertEquals(false, settings.onboardingCompleted)
        assertEquals(28, settings.defaultCycleLengthDays)
        assertEquals(5, settings.defaultPeriodLengthDays)
        assertEquals(14, settings.defaultLutealPhaseDays)
        assertEquals(WeekStartDay.MONDAY, settings.weekStartDay)
        assertEquals(TemperatureUnit.CELSIUS, settings.temperatureUnit)
        assertEquals(AppLanguage.SYSTEM, settings.appLanguage)
    }

    @Test
    fun updateSettingsPersistsAll33FieldsAcrossReinstantiationAndClampsOutOfBounds() = runTest {
        val file = tempFolder.newFile("settings_${UUID.randomUUID()}.preferences_pb")
        val (ds1, scope1) = createDataStore(file)
        val repo1 = SettingsRepositoryImpl(ds1)

        val expected = UserSettings(
            onboardingCompleted = true,
            disclaimerAccepted = true,
            trackingGoal = TrackingGoal.TRYING_TO_CONCEIVE,
            defaultCycleLengthDays = 30,
            defaultPeriodLengthDays = 4,
            defaultLutealPhaseDays = 13,
            showFertilityFields = true,
            appLanguage = AppLanguage.GERMAN,
            themeMode = ThemeMode.DARK,
            dynamicColorEnabled = false,
            temperatureUnit = TemperatureUnit.FAHRENHEIT,
            weekStartDay = WeekStartDay.SUNDAY,
            showCycleDayInCalendar = true,
            dismissedInsightIds = setOf("milestone_3_cycles", "variability_hint"),
            reminderSettings = ReminderSettings(
                periodReminderEnabled = true,
                periodReminderDaysBefore = 3,
                periodReminderHour = 8,
                periodReminderMinute = 30,
                overdueReminderEnabled = true,
                fertileWindowReminderEnabled = true,
                ovulationReminderEnabled = true,
                fertilityReminderHour = 10,
                fertilityReminderMinute = 15,
                dailyReminderEnabled = true,
                dailyReminderHour = 21,
                dailyReminderMinute = 45,
                dailyReminderLabel = "Pille & Temperatur",
                discreetNotifications = true,
            ),
            securitySettings = SecuritySettings(
                pinEnabled = true,
                biometricEnabled = true,
                lockTimeout = LockTimeout.FIVE_MINUTES,
                flagSecureEnabled = true,
                discreetHomeEnabled = true,
            ),
        )

        repo1.updateSettings { expected }
        scope1.cancel()
        scope1.coroutineContext[kotlinx.coroutines.Job]?.join()

        // Reinstantiate on same backing file
        val (ds2, _) = createDataStore(file)
        val repo2 = SettingsRepositoryImpl(ds2)
        assertEquals(expected, repo2.observeSettings().first())

        // Out-of-bounds clamping
        repo2.updateSettings { current ->
            current.copy(
                defaultCycleLengthDays = 999,
                defaultPeriodLengthDays = -5,
                defaultLutealPhaseDays = 2,
                reminderSettings = current.reminderSettings.copy(
                    periodReminderDaysBefore = 99,
                    periodReminderHour = 30,
                    dailyReminderMinute = -10,
                ),
            )
        }
        val clamped = repo2.observeSettings().first()
        assertEquals(CycleDefaults.MAX_CYCLE_LENGTH_DAYS, clamped.defaultCycleLengthDays)
        assertEquals(CycleDefaults.MIN_PERIOD_LENGTH_DAYS, clamped.defaultPeriodLengthDays)
        assertEquals(CycleDefaults.MIN_LUTEAL_PHASE_DAYS, clamped.defaultLutealPhaseDays)
        assertEquals(CycleDefaults.MAX_PERIOD_REMINDER_DAYS_BEFORE, clamped.reminderSettings.periodReminderDaysBefore)
        assertEquals(23, clamped.reminderSettings.periodReminderHour)
        assertEquals(0, clamped.reminderSettings.dailyReminderMinute)
    }

    @Test
    fun resetSettingsAndUnknownEnumValuesDegradeGracefullyToDefaults() = runTest {
        val file = tempFolder.newFile("settings_${UUID.randomUUID()}.preferences_pb")
        val (dataStore, _) = createDataStore(file)
        val repo = SettingsRepositoryImpl(dataStore)

        repo.updateSettings {
            it.copy(
                onboardingCompleted = true,
                trackingGoal = TrackingGoal.FERTILITY_AWARENESS,
                appLanguage = AppLanguage.ENGLISH,
            )
        }

        // Inject unknown enum string
        dataStore.edit { prefs ->
            prefs[stringPreferencesKey("tracking_goal")] = "LEGACY_REMOVED_ENUM"
            prefs[stringPreferencesKey("app_language")] = "FRENCH_UNSUPPORTED"
        }

        val recovered = repo.observeSettings().first()
        assertEquals(true, recovered.onboardingCompleted)
        assertEquals(TrackingGoal.GENERAL_CYCLE, recovered.trackingGoal)
        assertEquals(AppLanguage.SYSTEM, recovered.appLanguage)

        repo.resetSettings()
        assertEquals(UserSettings(), repo.observeSettings().first())
    }
}
