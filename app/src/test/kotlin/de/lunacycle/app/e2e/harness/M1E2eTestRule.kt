package de.lunacycle.app.e2e.harness

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import de.lunacycle.app.LunaCycleApp
import de.lunacycle.app.di.AppDependencies
import de.lunacycle.core.domain.repository.ClockProvider
import java.time.LocalDate
import java.time.ZoneId
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.RuntimeEnvironment

/**
 * M1-scoped JUnit [TestWatcher] rule that installs [LunaCycleApp.appDependenciesOverride]
 * backed by [FakeClockProvider] before MainActivity launches, and resets global test state in finally.
 */
class M1E2eTestRule(
    initialDate: LocalDate = LocalDate.of(2026, 5, 15),
    zoneId: ZoneId = FakeClockProvider.DEFAULT_ZONE_ID,
) : TestWatcher() {

    val clockProvider: FakeClockProvider = FakeClockProvider(
        initialDate = initialDate,
        initialZoneId = zoneId,
    )

    val dependencies: AppDependencies = object : AppDependencies {
        override val clockProvider: ClockProvider = this@M1E2eTestRule.clockProvider
    }

    override fun apply(base: Statement, description: Description): Statement {
        return object : Statement() {
            override fun evaluate() {
                LunaCycleApp.appDependenciesOverride = dependencies
                try {
                    base.evaluate()
                } finally {
                    var cleanupFailure: Throwable? = null
                    try {
                        LunaCycleApp.appDependenciesOverride = null
                    } catch (t: Throwable) {
                        cleanupFailure = t
                    }
                    try {
                        AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
                    } catch (t: Throwable) {
                        if (cleanupFailure == null) cleanupFailure = t else cleanupFailure.addSuppressed(t)
                    }
                    try {
                        RuntimeEnvironment.setFontScale(1.0f)
                    } catch (t: Throwable) {
                        if (cleanupFailure == null) cleanupFailure = t else cleanupFailure.addSuppressed(t)
                    }
                    if (cleanupFailure != null) {
                        throw cleanupFailure
                    }
                }
            }
        }
    }
}
