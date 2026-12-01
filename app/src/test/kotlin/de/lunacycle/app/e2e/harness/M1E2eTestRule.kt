package de.lunacycle.app.e2e.harness

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.NotificationManagerCompat
import androidx.core.os.LocaleListCompat
import androidx.test.core.app.ApplicationProvider
import de.lunacycle.app.LunaCycleApp
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import org.junit.runners.model.Statement
import org.robolectric.RuntimeEnvironment

/**
 * JUnit [TestWatcher] rule that installs [LunaCycleApp.appDependenciesOverride]
 * backed by [TestAppContainer] + [FakeClockProvider] before MainActivity launches,
 * and cleans up global test state in finally.
 */
class M1E2eTestRule(
    initialDate: LocalDate = LocalDate.of(2026, 5, 15),
    zoneId: ZoneId = FakeClockProvider.DEFAULT_ZONE_ID,
) : TestWatcher() {

    val clockProvider: FakeClockProvider = FakeClockProvider(
        initialDate = initialDate,
        initialZoneId = zoneId,
    )

    lateinit var dependencies: TestAppContainer
        private set

    private var tempDir: File? = null

    override fun apply(base: Statement, description: Description): Statement {
        return object : Statement() {
            override fun evaluate() {
                val context = ApplicationProvider.getApplicationContext<android.content.Context>()
                val runTempDir = File(context.cacheDir, "e2e_${UUID.randomUUID()}").apply { mkdirs() }
                tempDir = runTempDir
                val container = TestAppContainer(
                    context = context,
                    clockProvider = clockProvider,
                    tempDir = runTempDir,
                )
                dependencies = container
                LunaCycleApp.appDependenciesOverride = container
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
                        container.close()
                    } catch (t: Throwable) {
                        if (cleanupFailure == null) cleanupFailure = t else cleanupFailure.addSuppressed(t)
                    }
                    try {
                        runTempDir.deleteRecursively()
                    } catch (t: Throwable) {
                        if (cleanupFailure == null) cleanupFailure = t else cleanupFailure.addSuppressed(t)
                    }
                    try {
                        NotificationManagerCompat.from(context).cancelAll()
                    } catch (t: Throwable) {
                        if (cleanupFailure == null) cleanupFailure = t else cleanupFailure.addSuppressed(t)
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
