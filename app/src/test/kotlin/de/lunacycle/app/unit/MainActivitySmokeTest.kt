package de.lunacycle.app.unit

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ActivityScenario
import de.lunacycle.app.LunaCycleApp
import de.lunacycle.app.MainActivity
import de.lunacycle.app.di.AppDependencies
import de.lunacycle.app.ui.test.TestTags
import de.lunacycle.core.domain.repository.ClockProvider
import java.time.Instant
import java.time.LocalDate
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

    @After
    fun tearDown() {
        LunaCycleApp.appDependenciesOverride = null
    }

    @Test
    fun mainActivityLaunchesWithSplashThemeInGermanAndUsesOverrideClock() {
        LunaCycleApp.appDependenciesOverride = object : AppDependencies {
            override val clockProvider: ClockProvider = object : ClockProvider {
                override fun today(): LocalDate = LocalDate.of(2026, 5, 1)
                override fun nowInstant(): Instant = Instant.parse("2026-05-01T10:00:00Z")
            }
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            composeTestRule.onNodeWithTag(TestTags.M1_SCAFFOLD_ROOT).assertIsDisplayed()
            composeTestRule.onNodeWithTag(TestTags.M1_APP_TITLE)
                .assertIsDisplayed()
                .assertTextEquals("LunaCycle")
            composeTestRule.onNodeWithTag(TestTags.M1_OFFLINE_BADGE)
                .assertIsDisplayed()
                .assertTextEquals("100 % Offline • Keine Internet-Berechtigung")
            composeTestRule.onNodeWithTag(TestTags.M1_TODAY_DATE_LABEL)
                .assertIsDisplayed()
                .assertTextContains("Heute: 2026-05-01")
        }
    }

    @Test
    @Config(sdk = [35], qualifiers = "en-rUS")
    fun mainActivityRendersEnglishStringsWhenSystemLocaleIsEnglish() {
        LunaCycleApp.appDependenciesOverride = object : AppDependencies {
            override val clockProvider: ClockProvider = object : ClockProvider {
                override fun today(): LocalDate = LocalDate.of(2026, 5, 2)
                override fun nowInstant(): Instant = Instant.parse("2026-05-02T10:00:00Z")
            }
        }

        ActivityScenario.launch(MainActivity::class.java).use {
            composeTestRule.onNodeWithTag(TestTags.M1_SCAFFOLD_ROOT).assertIsDisplayed()
            composeTestRule.onNodeWithTag(TestTags.M1_APP_TITLE)
                .assertIsDisplayed()
                .assertTextEquals("LunaCycle")
            composeTestRule.onNodeWithTag(TestTags.M1_OFFLINE_BADGE)
                .assertIsDisplayed()
                .assertTextEquals("100% Offline • No Internet Permission")
            composeTestRule.onNodeWithTag(TestTags.M1_TODAY_DATE_LABEL)
                .assertIsDisplayed()
                .assertTextContains("Today: 2026-05-02")
        }
    }
}
