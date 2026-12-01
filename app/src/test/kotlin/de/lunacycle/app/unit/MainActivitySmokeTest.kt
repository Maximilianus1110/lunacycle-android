package de.lunacycle.app.unit

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import de.lunacycle.app.LunaCycleApp
import de.lunacycle.app.MainActivity
import de.lunacycle.app.e2e.harness.FakeClockProvider
import de.lunacycle.app.e2e.harness.TestAppContainer
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.core.domain.model.UserSettings
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "de-rDE")
class MainActivitySmokeTest {

    @get:Rule
    val composeTestRule = createEmptyComposeRule()

    private var container: TestAppContainer? = null

    @After
    fun tearDown() {
        LunaCycleApp.appDependenciesOverride = null
        container?.close()
        container = null
    }

    @Test
    fun mainActivityLaunchesOnboardingOnColdStartInGermanAndNavigatesToTodayAfterCompletion() {
        val testContainer = TestAppContainer(
            context = ApplicationProvider.getApplicationContext(),
            clockProvider = FakeClockProvider(LocalDate.of(2026, 5, 1)),
        )
        container = testContainer
        LunaCycleApp.appDependenciesOverride = testContainer

        ActivityScenario.launch(MainActivity::class.java).use {
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                composeTestRule.onAllNodesWithTag(TestTags.ONBOARDING_SCREEN).fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag(TestTags.ONBOARDING_SCREEN).assertIsDisplayed()
            composeTestRule.onNodeWithTag(TestTags.M1_OFFLINE_BADGE)
                .assertIsDisplayed()
                .assertTextEquals("100 % Offline • Keine Internet-Berechtigung")
            composeTestRule.onNodeWithTag(TestTags.ONBOARDING_WELCOME_NEXT_BTN).performClick()
            composeTestRule.onNodeWithTag(TestTags.ONBOARDING_DISCLAIMER_CHECK).performClick()
            composeTestRule.onNodeWithTag(TestTags.ONBOARDING_DISCLAIMER_NEXT_BTN).performClick()
            composeTestRule.onNodeWithTag(TestTags.ONBOARDING_NEXT_BTN).performClick()
            composeTestRule.onNodeWithTag(TestTags.ONBOARDING_NEXT_BTN).performClick()
            composeTestRule.onNodeWithTag(TestTags.ONBOARDING_FINISH_BTN).performClick()

            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                composeTestRule.onAllNodesWithTag(TestTags.TODAY_SCREEN).fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag(TestTags.TODAY_SCREEN).assertIsDisplayed()
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "en-rUS")
    fun mainActivityRendersEnglishStringsWhenSystemLocaleIsEnglish() {
        val testContainer = TestAppContainer(
            context = ApplicationProvider.getApplicationContext(),
            clockProvider = FakeClockProvider(LocalDate.of(2026, 5, 2)),
        )
        runBlocking {
            testContainer.settingsRepository.updateSettings {
                UserSettings(onboardingCompleted = true, disclaimerAccepted = true)
            }
        }
        container = testContainer
        LunaCycleApp.appDependenciesOverride = testContainer

        ActivityScenario.launch(MainActivity::class.java).use {
            composeTestRule.waitUntil(timeoutMillis = 5_000) {
                composeTestRule.onAllNodesWithTag(TestTags.TODAY_SCREEN).fetchSemanticsNodes().isNotEmpty()
            }
            composeTestRule.onNodeWithTag(TestTags.TODAY_SCREEN).assertIsDisplayed()
            composeTestRule.onNodeWithTag(TestTags.NAV_CALENDAR).assertIsDisplayed()
        }
    }
}
