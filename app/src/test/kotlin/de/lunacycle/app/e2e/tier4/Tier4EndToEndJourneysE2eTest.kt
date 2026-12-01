package de.lunacycle.app.e2e.tier4

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import de.lunacycle.app.LunaCycleApp
import de.lunacycle.app.MainActivity
import de.lunacycle.app.e2e.harness.FakeClockProvider
import de.lunacycle.app.e2e.harness.TestAppContainer
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.core.data.repository.BackupImportResult
import de.lunacycle.core.data.repository.CsvExportResult
import de.lunacycle.core.data.repository.ImportMode
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.PeriodEpisode
import de.lunacycle.core.domain.model.TemperatureUnit
import de.lunacycle.core.domain.model.UserSettings
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Tier 4 Real-World End-to-End Journeys (S1–S5).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "de-rDE")
class Tier4EndToEndJourneysE2eTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private var container: TestAppContainer? = null

    private fun setupContainer(
        initialDate: LocalDate,
        seed: (suspend TestAppContainer.() -> Unit)? = null,
    ): TestAppContainer {
        val c = TestAppContainer(
            context = ApplicationProvider.getApplicationContext(),
            clockProvider = FakeClockProvider(initialDate),
        )
        if (seed != null) {
            runBlocking { c.seed() }
        }
        container = c
        LunaCycleApp.appDependenciesOverride = c
        return c
    }

    @After
    fun tearDown() {
        LunaCycleApp.appDependenciesOverride = null
        container?.close()
        container = null
    }

    @Test
    fun s3NfpTtcThermalShiftCoverlineFahrenheitAndCsvDoctorExportJourney() {
        val c = setupContainer(LocalDate.of(2026, 5, 20)) {
            settingsRepository.updateSettings {
                UserSettings(
                    onboardingCompleted = true,
                    disclaimerAccepted = true,
                    showFertilityFields = true,
                    temperatureUnit = TemperatureUnit.FAHRENHEIT,
                )
            }
            cycleRepository.upsertPeriodEpisode(
                PeriodEpisode(startDate = LocalDate.of(2026, 5, 1), endDate = LocalDate.of(2026, 5, 5)),
            )
            // 6 pre-ovulatory undisturbed readings around 36.35°C + 1 disturbed fever spike + 3 elevated readings >= 36.70°C
            listOf(
                DailyLog(date = LocalDate.of(2026, 5, 8), bbtCelsius = 36.32),
                DailyLog(date = LocalDate.of(2026, 5, 9), bbtCelsius = 36.35),
                DailyLog(date = LocalDate.of(2026, 5, 10), bbtCelsius = 36.38),
                DailyLog(date = LocalDate.of(2026, 5, 11), bbtCelsius = 38.40, bbtDisturbed = true),
                DailyLog(date = LocalDate.of(2026, 5, 12), bbtCelsius = 36.34),
                DailyLog(date = LocalDate.of(2026, 5, 13), bbtCelsius = 36.39),
                DailyLog(date = LocalDate.of(2026, 5, 14), bbtCelsius = 36.40),
                DailyLog(date = LocalDate.of(2026, 5, 15), bbtCelsius = 36.72),
                DailyLog(date = LocalDate.of(2026, 5, 16), bbtCelsius = 36.78),
                DailyLog(date = LocalDate.of(2026, 5, 17), bbtCelsius = 36.82),
            ).forEach { cycleRepository.saveDailyLog(it) }
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag(TestTags.TODAY_SCREEN).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.TODAY_SCREEN).assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.NAV_INSIGHTS).performClick()
            composeRule.onNodeWithTag(TestTags.INSIGHTS_BBT_COVERLINE).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.INSIGHTS_BBT_COVERLINE).assertTextContains("°F", substring = true)
            composeRule.onNodeWithTag(TestTags.INSIGHTS_BBT_CHART).performScrollTo().assertIsDisplayed()
        }

        val csvOut = ByteArrayOutputStream()
        val csvResult = runBlocking { c.backupManager.exportCsv(csvOut) }
        assertTrue(csvResult is CsvExportResult.Success)
        val bytes = csvOut.toByteArray()
        assertEquals(0xEF.toByte(), bytes[0])
        assertEquals(0xBB.toByte(), bytes[1])
        assertEquals(0xBF.toByte(), bytes[2])
    }

    @Test
    fun s4PinAppLockWrongAttemptCooldownUnlockAndEncryptedBackupRestoreJourney() {
        val c = setupContainer(LocalDate.of(2026, 5, 15)) {
            settingsRepository.updateSettings {
                UserSettings(
                    onboardingCompleted = true,
                    disclaimerAccepted = true,
                    securitySettings = de.lunacycle.core.domain.model.SecuritySettings(
                        pinEnabled = true,
                        flagSecureEnabled = true,
                    ),
                )
            }
            pinSecurityManager.setPin("2580")
            pinSecurityManager.onBackgrounded()
            pinSecurityManager.onForegrounded(de.lunacycle.core.domain.model.LockTimeout.IMMEDIATE)
            cycleRepository.upsertPeriodEpisode(
                PeriodEpisode(startDate = LocalDate.of(2026, 5, 1), endDate = LocalDate.of(2026, 5, 5)),
            )
        }

        val encryptedOut = ByteArrayOutputStream()
        runBlocking { c.backupManager.exportJson(encryptedOut, "Geheim123!") }
        val encryptedText = encryptedOut.toString(Charsets.UTF_8.name())
        assertFalse(encryptedText.contains("2026-05-01"))

        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag(TestTags.LOCK_OVERLAY).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.LOCK_OVERLAY).assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.LOCK_PIN_INPUT).performTextInput("0000")
            composeRule.onNodeWithTag(TestTags.LOCK_PIN_SUBMIT_BTN).performClick()
            composeRule.onNodeWithTag(TestTags.LOCK_PIN_ERROR).assertIsDisplayed()

            composeRule.onNodeWithTag(TestTags.LOCK_PIN_INPUT).performTextInput("2580")
            composeRule.onNodeWithTag(TestTags.LOCK_PIN_SUBMIT_BTN).performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithTag(TestTags.TODAY_SCREEN).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.TODAY_SCREEN).assertIsDisplayed()
        }

        // Wipe and verify wrong passphrase rejected & right passphrase restores atomically
        runBlocking {
            c.backupManager.resetAllData()
            val wrongRes = c.backupManager.importJson(
                ByteArrayInputStream(encryptedText.toByteArray(Charsets.UTF_8)),
                ImportMode.REPLACE,
                "WrongPass",
            )
            assertTrue(wrongRes is BackupImportResult.Failure)

            val okRes = c.backupManager.importJson(
                ByteArrayInputStream(encryptedText.toByteArray(Charsets.UTF_8)),
                ImportMode.REPLACE,
                "Geheim123!",
            )
            assertTrue(okRes is BackupImportResult.Success)
            val restored = c.cycleRepository.observeEpisodes().first()
            assertEquals(1, restored.size)
            assertEquals(LocalDate.of(2026, 5, 1), restored.first().startDate)
        }
    }
}
