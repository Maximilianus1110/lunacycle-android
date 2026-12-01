package de.lunacycle.app.di

import android.content.Context
import de.lunacycle.core.data.datastore.SettingsRepositoryImpl
import de.lunacycle.core.data.datastore.createSettingsDataStore
import de.lunacycle.core.data.db.CycleDatabase
import de.lunacycle.core.data.repository.BackupManager
import de.lunacycle.core.data.repository.CycleRepositoryImpl
import de.lunacycle.core.data.security.PinSecurityManager
import de.lunacycle.core.data.worker.ReminderSchedulerImpl
import de.lunacycle.core.domain.engine.CycleCalculator
import de.lunacycle.core.domain.engine.PredictionEngine
import de.lunacycle.core.domain.repository.ClockProvider
import de.lunacycle.core.domain.repository.CycleRepository
import de.lunacycle.core.domain.repository.ReminderScheduler
import de.lunacycle.core.domain.repository.SettingsRepository
import de.lunacycle.core.domain.repository.SystemClockProvider

/**
 * Manual DI contract for LunaCycle (:app).
 * Exposes domain engines, repositories, security, backup, and scheduling primitives
 * so production and Robolectric E2E tests share an identical contract boundary.
 */
interface AppDependencies {
    val clockProvider: ClockProvider
    val cycleCalculator: CycleCalculator
    val predictionEngine: PredictionEngine
    val cycleRepository: CycleRepository
    val settingsRepository: SettingsRepository
    val reminderScheduler: ReminderScheduler
    val backupManager: BackupManager
    val pinSecurityManager: PinSecurityManager
}

class DefaultAppContainer(
    private val appContext: Context,
) : AppDependencies {
    override val clockProvider: ClockProvider by lazy { SystemClockProvider() }

    override val cycleCalculator: CycleCalculator by lazy { CycleCalculator() }

    override val predictionEngine: PredictionEngine by lazy { PredictionEngine(cycleCalculator) }

    private val database: CycleDatabase by lazy { CycleDatabase.getInstance(appContext) }

    override val cycleRepository: CycleRepository by lazy {
        CycleRepositoryImpl(
            database = database,
            periodDao = database.periodDao(),
            dailyLogDao = database.dailyLogDao(),
            cycleCalculator = cycleCalculator,
            clockProvider = clockProvider,
        )
    }

    override val settingsRepository: SettingsRepository by lazy {
        SettingsRepositoryImpl(createSettingsDataStore(appContext))
    }

    override val reminderScheduler: ReminderScheduler by lazy {
        ReminderSchedulerImpl(
            context = appContext,
            clockProvider = clockProvider,
        )
    }

    override val pinSecurityManager: PinSecurityManager by lazy {
        PinSecurityManager(
            preferences = appContext.getSharedPreferences(
                PinSecurityManager.DEFAULT_PREFS_NAME,
                Context.MODE_PRIVATE,
            ),
            clockProvider = clockProvider,
        )
    }

    override val backupManager: BackupManager by lazy {
        BackupManager(
            database = database,
            periodDao = database.periodDao(),
            dailyLogDao = database.dailyLogDao(),
            settingsRepository = settingsRepository,
            pinSecurityManager = pinSecurityManager,
            reminderScheduler = reminderScheduler,
            cycleCalculator = cycleCalculator,
            predictionEngine = predictionEngine,
            clockProvider = clockProvider,
        )
    }
}
