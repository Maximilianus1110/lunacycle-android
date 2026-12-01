package de.lunacycle.app.di

import android.content.Context
import de.lunacycle.core.domain.repository.ClockProvider
import de.lunacycle.core.domain.repository.SystemClockProvider

/**
 * Manual DI contract for LunaCycle (:app).
 * M1 exposes core platform/domain primitives (ClockProvider).
 * M2-M4 extend this interface with CycleCalculator, PredictionEngine,
 * CycleRepository, SettingsRepository, ReminderScheduler, BackupManager, and PinSecurityManager.
 */
interface AppDependencies {
    val clockProvider: ClockProvider
}

class DefaultAppContainer(
    @Suppress("unused") private val appContext: Context,
) : AppDependencies {
    override val clockProvider: ClockProvider by lazy { SystemClockProvider() }
}
