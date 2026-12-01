package de.lunacycle.app

import android.app.Application
import androidx.annotation.VisibleForTesting
import de.lunacycle.app.di.AppDependencies
import de.lunacycle.app.di.DefaultAppContainer
import de.lunacycle.core.data.worker.ReminderBootDependencies
import de.lunacycle.core.data.worker.ReminderDependenciesProvider

class LunaCycleApp : Application(), ReminderDependenciesProvider {
    companion object {
        /**
         * Test-only DI hook used by unit and Robolectric E2E tests
         * to inject a deterministic TestAppContainer per test case.
         */
        @VisibleForTesting
        var appDependenciesOverride: AppDependencies? = null
    }

    private val defaultDependencies: AppDependencies by lazy {
        DefaultAppContainer(applicationContext)
    }

    val dependencies: AppDependencies
        get() = appDependenciesOverride ?: defaultDependencies

    override fun provideReminderBootDependencies(): ReminderBootDependencies {
        val deps = dependencies
        return ReminderBootDependencies(
            settingsRepository = deps.settingsRepository,
            cycleRepository = deps.cycleRepository,
            reminderScheduler = deps.reminderScheduler,
            clockProvider = deps.clockProvider,
            predictionEngine = deps.predictionEngine,
        )
    }
}
