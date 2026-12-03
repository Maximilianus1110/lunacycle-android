package de.lunacycle.app.e2e.tier1

import android.view.WindowManager
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import de.lunacycle.app.LunaCycleApp
import de.lunacycle.app.MainActivity
import de.lunacycle.app.e2e.harness.FakeClockProvider
import de.lunacycle.app.e2e.harness.TestAppContainer
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.core.domain.model.CervicalMucus
import de.lunacycle.core.domain.model.CycleDefaults
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.FlowIntensity
import de.lunacycle.core.domain.model.LhTestResult
import de.lunacycle.core.domain.model.Mood
import de.lunacycle.core.domain.model.PeriodEpisode
import de.lunacycle.core.domain.model.Symptom
import de.lunacycle.core.domain.model.TemperatureUnit
import de.lunacycle.core.domain.model.TrackingGoal
import de.lunacycle.core.domain.model.UserSettings
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Opaque-box UI E2E tests covering M4 & M5 user flows (`F01`–`F57`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "de-rDE")
class Tier1AppUiE2eTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private var container: TestAppContainer? = null

    private fun setupContainer(
        initialDate: LocalDate = LocalDate.of(2026, 5, 15),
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
        AppCompatDelegate.setApplicationLocales(androidx.core.os.LocaleListCompat.getEmptyLocaleList())
        container?.close()
        container = null
    }

    @Test
    fun onboardingFlowBlocksUntilDisclaimerAcceptedValidatesProfileAndCompletes() {
        val c = setupContainer(LocalDate.of(2026, 5, 15))

        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag(TestTags.ONBOARDING_SCREEN).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.ONBOARDING_SCREEN).assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.ONBOARDING_WELCOME_NEXT_BTN).performClick()

            // Disclaimer blocks progression until checked (F02)
            composeRule.onNodeWithTag(TestTags.ONBOARDING_DISCLAIMER_NEXT_BTN).assertIsNotEnabled()
            composeRule.onNodeWithTag(TestTags.ONBOARDING_DISCLAIMER_CHECK).performClick()
            composeRule.onNodeWithTag(TestTags.ONBOARDING_DISCLAIMER_NEXT_BTN).assertIsEnabled().performClick()

            // Select TTC Goal (F03)
            composeRule.onNodeWithTag(TestTags.ONBOARDING_GOAL_PREFIX + TrackingGoal.TRYING_TO_CONCEIVE.name)
                .performClick()
            composeRule.onNodeWithTag(TestTags.ONBOARDING_NEXT_BTN).performClick()

            // Profile step validation + "Weiß nicht / Standard" preset (F04)
            composeRule.onNodeWithTag(TestTags.ONBOARDING_CYCLE_LENGTH_INPUT).performTextClearance()
            composeRule.onNodeWithTag(TestTags.ONBOARDING_CYCLE_LENGTH_INPUT).performTextInput("99")
            composeRule.onNodeWithTag(TestTags.ONBOARDING_NEXT_BTN).performClick()
            composeRule.onNodeWithTag(TestTags.ONBOARDING_PROFILE_ERROR).performScrollTo().assertIsDisplayed()

            composeRule.onNodeWithTag(TestTags.ONBOARDING_UNSURE_PRESET_BTN).performScrollTo().performClick()
            composeRule.onNodeWithTag(TestTags.ONBOARDING_NEXT_BTN).performClick()

            // Language & finish (F05)
            composeRule.onNodeWithTag(TestTags.ONBOARDING_FINISH_BTN).performClick()
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag(TestTags.TODAY_SCREEN).fetchSemanticsNodes().isNotEmpty()
            }

            composeRule.onNodeWithTag(TestTags.TODAY_SCREEN).assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.TODAY_EMPTY_STATE_CTA).performScrollTo().assertIsDisplayed()

            val savedSettings = runBlocking { c.settingsRepository.observeSettings().first() }
            assertTrue(savedSettings.onboardingCompleted)
            assertTrue(savedSettings.disclaimerAccepted)
            assertEquals(TrackingGoal.TRYING_TO_CONCEIVE, savedSettings.trackingGoal)
            assertTrue(savedSettings.showFertilityFields)
            assertEquals(CycleDefaults.DEFAULT_CYCLE_LENGTH_DAYS, savedSettings.defaultCycleLengthDays)
        }
    }

    @Test
    fun todayDashboardShowsCycleDayCountdownDiscreetModeAndQuickPeriodToggleWithUndo() {
        val c = setupContainer(LocalDate.of(2026, 5, 11)) {
            settingsRepository.updateSettings {
                UserSettings(onboardingCompleted = true, disclaimerAccepted = true)
            }
            listOf(
                PeriodEpisode(startDate = LocalDate.of(2026, 2, 16), endDate = LocalDate.of(2026, 2, 20)),
                PeriodEpisode(startDate = LocalDate.of(2026, 3, 16), endDate = LocalDate.of(2026, 3, 20)),
                PeriodEpisode(startDate = LocalDate.of(2026, 4, 13), endDate = LocalDate.of(2026, 4, 17)),
                PeriodEpisode(startDate = LocalDate.of(2026, 5, 11), endDate = LocalDate.of(2026, 5, 11)),
            ).forEach { cycleRepository.upsertPeriodEpisode(it) }
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag(TestTags.TODAY_SCREEN).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.TODAY_SCREEN).assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.TODAY_CYCLE_DAY).assertTextContains("ZT 1")
            composeRule.onNodeWithTag(TestTags.TODAY_INSIGHT_BANNER).performScrollTo().assertIsDisplayed()

            // Dismiss milestone banner persistently (F10)
            composeRule.onNodeWithTag(TestTags.TODAY_INSIGHT_DISMISS_BTN).performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithTag(TestTags.TODAY_INSIGHT_BANNER).fetchSemanticsNodes().isEmpty()
            }

            // Toggle Discreet Home Mode (F11)
            composeRule.onNodeWithTag(TestTags.TODAY_DISCREET_TOGGLE).performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithTag(TestTags.TODAY_DISCREET_MASK).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.TODAY_DISCREET_MASK).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.TODAY_DISCREET_TOGGLE).performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithTag(TestTags.TODAY_QUICK_PERIOD_BTN).fetchSemanticsNodes().isNotEmpty()
            }

            // Quick period toggle off & Undo (F08)
            composeRule.onNodeWithTag(TestTags.TODAY_QUICK_PERIOD_BTN).performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithText("Rückgängig").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithText("Rückgängig").performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                runBlocking { c.cycleRepository.observeEpisodes().first() }.size == 4
            }
        }
    }

    @Test
    fun calendarNavigationMarkersOverlayLegendDayDetailFutureGuardAndBulkEditWork() {
        val c = setupContainer(LocalDate.of(2026, 5, 15)) {
            settingsRepository.updateSettings {
                UserSettings(
                    onboardingCompleted = true,
                    disclaimerAccepted = true,
                    showCycleDayInCalendar = true,
                )
            }
            cycleRepository.upsertPeriodEpisode(
                PeriodEpisode(startDate = LocalDate.of(2026, 5, 1), endDate = LocalDate.of(2026, 5, 5)),
            )
            cycleRepository.saveDailyLog(
                DailyLog(
                    date = LocalDate.of(2026, 5, 12),
                    symptoms = setOf(Symptom.CRAMPS),
                    moods = setOf(Mood.IRRITABLE),
                    note = "Arzttermin vormerken",
                ),
            )
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag(TestTags.TODAY_SCREEN).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.NAV_CALENDAR).performClick()
            composeRule.onNodeWithTag(TestTags.CALENDAR_SCREEN).assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.CALENDAR_GRID).assertIsDisplayed()

            // Logged period semantic state & ZT 1 overlay
            composeRule.onNodeWithTag(TestTags.CALENDAR_DAY_PREFIX + "2026-05-01")
                .assert(hasContentDescriptionSubstring("PERIOD_LOGGED"))
                .assert(hasContentDescriptionSubstring("ZT 1"))

            // Seamless inline Day Detail panel is displayed by default for today (May 15)
            composeRule.onNodeWithTag(TestTags.DAY_DETAIL_SHEET).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.DAY_DETAIL_DATE_HEADER).assertTextContains("15", substring = true)

            // Legend button sits below the calendar grid (F17)
            val gridNode = composeRule.onNodeWithTag(TestTags.CALENDAR_GRID).fetchSemanticsNode()
            val legendBtnNode = composeRule.onNodeWithTag(TestTags.CALENDAR_LEGEND_TOGGLE).fetchSemanticsNode()
            assertTrue(
                "Expected Legend button below calendar grid",
                legendBtnNode.positionInRoot.y >= gridNode.positionInRoot.y + gridNode.size.height - 1f,
            )

            // Calendar keeps constant layout height across 5-week (May 2026) and 6-week (August 2026) months
            val mayHeight = gridNode.size.height
            assertTrue("Expected positive calendar grid height", mayHeight > 0)
            composeRule.onNodeWithTag(TestTags.CALENDAR_NEXT_MONTH_BTN).performScrollTo().performClick() // Jun
            composeRule.onNodeWithTag(TestTags.CALENDAR_NEXT_MONTH_BTN).performClick() // Jul
            composeRule.onNodeWithTag(TestTags.CALENDAR_NEXT_MONTH_BTN).performClick() // Aug (6 weeks)
            composeRule.waitForIdle()
            val augHeight = composeRule.onNodeWithTag(TestTags.CALENDAR_GRID).fetchSemanticsNode().size.height
            assertEquals("Calendar height must remain constant between 5-week and 6-week months", mayHeight, augHeight)
            composeRule.onNodeWithTag(TestTags.CALENDAR_TODAY_BTN).performScrollTo().performClick()
            composeRule.waitForIdle()

            // Legend toggle (F17)
            composeRule.onNodeWithTag(TestTags.CALENDAR_LEGEND_TOGGLE).performScrollTo().performClick()
            composeRule.onNodeWithTag(TestTags.CALENDAR_LEGEND_CARD).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.CALENDAR_LEGEND_TOGGLE).performScrollTo().performClick()

            // Swiping/stepping to previous day updates the inline day detail panel seamlessly
            composeRule.onNodeWithTag(TestTags.DAY_DETAIL_PREV_DAY_BTN).performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithText("14", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.DAY_DETAIL_DATE_HEADER).assertTextContains("14", substring = true)

            // Future date updates inline panel with future notice & without edit log button (E07)
            composeRule.onNodeWithTag(TestTags.CALENDAR_TODAY_BTN).performScrollTo()
            composeRule.onNodeWithTag(TestTags.CALENDAR_DAY_PREFIX + "2026-05-20").performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithTag(TestTags.DAY_DETAIL_FUTURE_NOTICE).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.DAY_DETAIL_SHEET).performScrollTo()
            composeRule.onNodeWithTag(TestTags.DAY_DETAIL_FUTURE_NOTICE).assertIsDisplayed()
            composeRule.onAllNodesWithTag(TestTags.DAY_DETAIL_EDIT_LOG_BTN).fetchSemanticsNodes().let {
                assertTrue(it.isEmpty())
            }

            // Logged day inline detail opens DailyLogSheet (F18)
            composeRule.onNodeWithTag(TestTags.CALENDAR_TODAY_BTN).performScrollTo()
            composeRule.onNodeWithTag(TestTags.CALENDAR_DAY_PREFIX + "2026-05-12").performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithTag(TestTags.DAY_DETAIL_EDIT_LOG_BTN).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.DAY_DETAIL_SHEET).performScrollTo()
            composeRule.onNodeWithTag(TestTags.DAY_DETAIL_EDIT_LOG_BTN).performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithTag(TestTags.DAILY_LOG_SHEET).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithContentDescription("Schließen").performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithTag(TestTags.DAILY_LOG_SHEET).fetchSemanticsNodes().isEmpty()
            }

            // Multi-day edit mode (F19): select May 13-14 & save
            composeRule.onNodeWithTag(TestTags.CALENDAR_EDIT_PERIODS_BTN).performScrollTo().performClick()
            composeRule.onNodeWithTag(TestTags.CALENDAR_DAY_PREFIX + "2026-05-13").performClick()
            composeRule.onNodeWithTag(TestTags.CALENDAR_DAY_PREFIX + "2026-05-14").performClick()
            composeRule.onNodeWithTag(TestTags.CALENDAR_EDIT_SAVE_BTN).performScrollTo().performClick()

            composeRule.waitUntil(timeoutMillis = 3_000) {
                runBlocking { c.cycleRepository.observeEpisodes().first() }
                    .any { it.startDate == LocalDate.of(2026, 5, 13) && it.endDate == LocalDate.of(2026, 5, 14) }
            }
        }
    }

    @Test
    fun homeScreenEmbedsInteractiveMonthlyCalendarWithNavigationDayDetailAndFullCalendarJump() {
        val c = setupContainer(LocalDate.of(2026, 5, 15)) {
            settingsRepository.updateSettings {
                UserSettings(onboardingCompleted = true, disclaimerAccepted = true)
            }
            cycleRepository.upsertPeriodEpisode(
                PeriodEpisode(startDate = LocalDate.of(2026, 5, 1), endDate = LocalDate.of(2026, 5, 5)),
            )
        }

        // Botanical palette must not be overridden by Material You by default
        assertFalse(UserSettings().dynamicColorEnabled)
        assertFalse(runBlocking { c.settingsRepository.observeSettings().first() }.dynamicColorEnabled)

        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag(TestTags.TODAY_SCREEN).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.TODAY_CALENDAR_CARD).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.TODAY_CALENDAR_MONTH_LABEL).assertTextContains("Mai", substring = true)

            // Logged period day is marked inside the Home calendar
            composeRule.onNodeWithTag(TestTags.TODAY_CALENDAR_DAY_PREFIX + "2026-05-01")
                .assert(hasContentDescriptionSubstring("PERIOD_LOGGED"))

            // Month navigation
            composeRule.onNodeWithTag(TestTags.TODAY_CALENDAR_NEXT_BTN).performClick()
            composeRule.onNodeWithTag(TestTags.TODAY_CALENDAR_MONTH_LABEL).assertTextContains("Juni", substring = true)
            composeRule.onNodeWithTag(TestTags.TODAY_CALENDAR_PREV_BTN).performClick()
            composeRule.onNodeWithTag(TestTags.TODAY_CALENDAR_MONTH_LABEL).assertTextContains("Mai", substring = true)

            // Tapping a day opens the day detail sheet
            composeRule.onNodeWithTag(TestTags.TODAY_CALENDAR_DAY_PREFIX + "2026-05-11").performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithTag(TestTags.DAY_DETAIL_SHEET).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithContentDescription("Schließen").performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithTag(TestTags.DAY_DETAIL_SHEET).fetchSemanticsNodes().isEmpty()
            }

            // Jump to the dedicated calendar tab
            composeRule.onNodeWithTag(TestTags.TODAY_CALENDAR_OPEN_FULL_BTN).performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithTag(TestTags.CALENDAR_SCREEN).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.CALENDAR_SCREEN).assertIsDisplayed()
        }
    }

    @Test
    fun dailyLogSupportsSpottingWithoutPeriodNfpFieldsCopyYesterdayAndDelete() {
        val c = setupContainer(LocalDate.of(2026, 5, 15)) {
            settingsRepository.updateSettings {
                UserSettings(
                    onboardingCompleted = true,
                    disclaimerAccepted = true,
                    showFertilityFields = true,
                )
            }
            cycleRepository.saveDailyLog(
                DailyLog(
                    date = LocalDate.of(2026, 5, 14),
                    flow = FlowIntensity.MEDIUM,
                    symptoms = setOf(Symptom.CRAMPS, Symptom.FATIGUE),
                    moods = setOf(Mood.SENSITIVE),
                    pillTaken = true,
                ),
            )
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag(TestTags.TODAY_SCREEN).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.TODAY_QUICK_LOG_BTN).performScrollTo().performClick()
            composeRule.onNodeWithTag(TestTags.DAILY_LOG_SHEET).assertIsDisplayed()

            // Multi-option sections (Symptoms, Moods, Intimacy) start collapsed by default
            assertTrue(
                "Symptoms section should start collapsed",
                composeRule.onAllNodesWithTag(TestTags.DAILY_LOG_SYMPTOM_PREFIX + Symptom.CRAMPS.name)
                    .fetchSemanticsNodes().isEmpty(),
            )
            assertTrue(
                "Moods section should start collapsed",
                composeRule.onAllNodesWithTag(TestTags.DAILY_LOG_MOOD_PREFIX + Mood.HAPPY.name)
                    .fetchSemanticsNodes().isEmpty(),
            )
            assertTrue(
                "Intimacy section should start collapsed",
                composeRule.onAllNodesWithTag(TestTags.DAILY_LOG_PILL_CHECK)
                    .fetchSemanticsNodes().isEmpty(),
            )

            // Expand Symptoms and Moods sections on tap
            composeRule.onNodeWithTag(TestTags.DAILY_LOG_SYMPTOMS_TOGGLE).performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithTag(TestTags.DAILY_LOG_SYMPTOM_PREFIX + Symptom.CRAMPS.name)
                    .fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.DAILY_LOG_MOODS_TOGGLE).performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                composeRule.onAllNodesWithTag(TestTags.DAILY_LOG_MOOD_PREFIX + Mood.HAPPY.name)
                    .fetchSemanticsNodes().isNotEmpty()
            }

            // Simple 1-5 flow scale exposes all 5 levels (SPOTTING=1 .. VERY_HEAVY=5)
            composeRule.onNodeWithTag(TestTags.DAILY_LOG_FLOW_PREFIX + FlowIntensity.VERY_HEAVY.name)
                .performScrollTo()
                .assertTextContains("5")

            // Copy yesterday (F30): copies symptoms/moods/pill without copying MEDIUM flow
            composeRule.onNodeWithTag(TestTags.DAILY_LOG_COPY_YESTERDAY_BTN).performScrollTo().performClick()

            // Select Spotting (level 1, F21) -> must NOT create a PeriodEpisode for May 15
            composeRule.onNodeWithTag(TestTags.DAILY_LOG_FLOW_PREFIX + FlowIntensity.SPOTTING.name)
                .performScrollTo()
                .assertTextContains("1")
                .performClick()

            // BBT validation error -> valid entry (F25, E14)
            composeRule.onNodeWithTag(TestTags.DAILY_LOG_BBT_INPUT).performScrollTo().performTextInput("99.9")
            composeRule.onNodeWithTag(TestTags.DAILY_LOG_BBT_ERROR).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.DAILY_LOG_BBT_INPUT).performScrollTo().performTextClearance()
            composeRule.onNodeWithTag(TestTags.DAILY_LOG_BBT_INPUT).performTextInput("36.65")

            composeRule.onNodeWithTag(TestTags.DAILY_LOG_MUCUS_PREFIX + CervicalMucus.EGG_WHITE.name)
                .performScrollTo()
                .performClick()
            composeRule.onNodeWithTag(TestTags.DAILY_LOG_LH_PREFIX + LhTestResult.PEAK.name)
                .performScrollTo()
                .performClick()

            composeRule.onNodeWithTag(TestTags.DAILY_LOG_NOTE_INPUT).performScrollTo().performTextInput("Arzt Checkup")
            composeRule.onNodeWithTag(TestTags.DAILY_LOG_SAVE_BTN).performScrollTo().performClick()
            composeRule.waitForIdle()

            val savedLog = runBlocking { c.cycleRepository.observeDailyLog(LocalDate.of(2026, 5, 15)).first() }
            assertNotNull(savedLog)
            assertEquals(FlowIntensity.SPOTTING, savedLog!!.flow)
            assertEquals(36.65, savedLog.bbtCelsius!!, 0.001)
            assertEquals(CervicalMucus.EGG_WHITE, savedLog.cervicalMucus)
            assertEquals(LhTestResult.PEAK, savedLog.lhTest)
            assertTrue(savedLog.pillTaken)
            assertTrue(Symptom.CRAMPS in savedLog.symptoms)

            val episodes = runBlocking { c.cycleRepository.observeEpisodes().first() }
            assertFalse("Spotting must not create a PeriodEpisode for May 15", episodes.any { it.startDate == LocalDate.of(2026, 5, 15) })

            // Reopen & delete today's log (F31)
            composeRule.onNodeWithTag(TestTags.TODAY_QUICK_LOG_BTN).performScrollTo().performClick()
            composeRule.onNodeWithTag(TestTags.DAILY_LOG_DELETE_BTN).performScrollTo().performClick()
            composeRule.onNodeWithTag(TestTags.DAILY_LOG_DELETE_CONFIRM_BTN).performClick()
            composeRule.waitForIdle()

            val deletedLog = runBlocking { c.cycleRepository.observeDailyLog(LocalDate.of(2026, 5, 15)).first() }
            assertNull(deletedLog)
        }
    }

    @Test
    fun insightsHistorySearchSettingsLockFlagSecureKnowledgeAndResetWork() {
        val c = setupContainer(LocalDate.of(2026, 5, 15)) {
            settingsRepository.updateSettings {
                UserSettings(
                    onboardingCompleted = true,
                    disclaimerAccepted = true,
                    showFertilityFields = true,
                )
            }
            listOf(
                PeriodEpisode(startDate = LocalDate.of(2026, 2, 1), endDate = LocalDate.of(2026, 2, 5)),
                PeriodEpisode(startDate = LocalDate.of(2026, 3, 1), endDate = LocalDate.of(2026, 3, 5)),
                PeriodEpisode(startDate = LocalDate.of(2026, 5, 15), endDate = LocalDate.of(2026, 5, 15)), // 75d outlier
            ).forEach { cycleRepository.upsertPeriodEpisode(it) }
            cycleRepository.saveDailyLog(
                DailyLog(
                    date = LocalDate.of(2026, 5, 14),
                    symptoms = setOf(Symptom.HEADACHE),
                    bbtCelsius = 36.45,
                    note = "Arztbesuch",
                ),
            )
        }

        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag(TestTags.TODAY_SCREEN).fetchSemanticsNodes().isNotEmpty()
            }
            // Insights (F37, F38, F39)
            composeRule.onNodeWithTag(TestTags.NAV_INSIGHTS).performClick()
            composeRule.onNodeWithTag(TestTags.INSIGHTS_SCREEN).assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.INSIGHTS_TREND_CHART).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.INSIGHTS_BBT_CHART).performScrollTo().assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.INSIGHTS_SYMPTOM_STATS).performScrollTo().assertIsDisplayed()

            // History + Outlier + Search (F29, F33, F36)
            composeRule.onNodeWithTag(TestTags.INSIGHTS_OPEN_HISTORY_BTN).performScrollTo().performClick()
            composeRule.onNodeWithTag(TestTags.HISTORY_SCREEN).assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.HISTORY_OUTLIER_BADGE_PREFIX + "2").performScrollTo().assertIsDisplayed()

            composeRule.onNodeWithTag(TestTags.HISTORY_SEARCH_INPUT).performTextInput("UnbekanntXYZ")
            composeRule.onNodeWithTag(TestTags.HISTORY_SEARCH_EMPTY).assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.HISTORY_SEARCH_INPUT).performTextClearance()

            // Back to Settings
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag(TestTags.NAV_SETTINGS).performClick()
            composeRule.onNodeWithTag(TestTags.SETTINGS_SCREEN).assertIsDisplayed()

            // FLAG_SECURE toggle (F48)
            composeRule.onNodeWithTag(TestTags.SETTINGS_FLAG_SECURE_SWITCH).performScrollTo().performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                var hasFlag = false
                scenario.onActivity { activity ->
                    hasFlag = (activity.window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
                }
                hasFlag
            }

            // Live DE -> EN switch (F53)
            composeRule.onNodeWithTag(TestTags.SETTINGS_LANGUAGE_OPTION_PREFIX + "ENGLISH")
                .performScrollTo()
                .performClick()
            composeRule.waitUntil(timeoutMillis = 3_000) {
                AppCompatDelegate.getApplicationLocales().toLanguageTags() == "en"
            }

            // Knowledge Guide (F57)
            composeRule.onNodeWithTag(TestTags.SETTINGS_KNOWLEDGE_BTN).performScrollTo().performClick()
            composeRule.onNodeWithTag(TestTags.KNOWLEDGE_SCREEN).assertIsDisplayed()
            composeRule.onNodeWithTag(TestTags.KNOWLEDGE_CARD_PREFIX + "phases").assertIsDisplayed()
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            composeRule.waitForIdle()

            // Double-confirmation Reset (F52)
            composeRule.onNodeWithTag(TestTags.SETTINGS_RESET_DATA_BTN).performScrollTo().performClick()
            composeRule.onNodeWithTag(TestTags.SETTINGS_RESET_CONFIRM_1_BTN).performClick()
            composeRule.onNodeWithTag(TestTags.SETTINGS_RESET_CONFIRM_2_BTN).performClick()

            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithTag(TestTags.ONBOARDING_SCREEN).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(TestTags.ONBOARDING_SCREEN).assertIsDisplayed()
            val wipedEpisodes = runBlocking { c.cycleRepository.observeEpisodes().first() }
            assertTrue(wipedEpisodes.isEmpty())
        }
    }

    private fun hasContentDescriptionSubstring(substring: String): SemanticsMatcher =
        SemanticsMatcher("ContentDescription contains '$substring'") { node ->
            val list = node.config.getOrElse(SemanticsProperties.ContentDescription) { emptyList() }
            list.any { it.contains(substring) }
        }
}
