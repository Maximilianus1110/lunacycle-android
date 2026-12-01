package de.lunacycle.app.e2e.harness

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import de.lunacycle.app.di.AppDependencies
import de.lunacycle.core.data.db.CycleDatabase
import de.lunacycle.core.data.datastore.SettingsRepositoryImpl
import de.lunacycle.core.data.repository.BackupManager
import de.lunacycle.core.data.repository.CycleRepositoryImpl
import de.lunacycle.core.data.security.PinSecurityManager
import de.lunacycle.core.data.worker.NotificationHelper
import de.lunacycle.core.data.worker.ReminderSchedulerImpl
import de.lunacycle.core.domain.engine.CycleCalculator
import de.lunacycle.core.domain.engine.PredictionEngine
import de.lunacycle.core.domain.repository.CycleRepository
import de.lunacycle.core.domain.repository.ReminderScheduler
import de.lunacycle.core.domain.repository.SettingsRepository
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * Deterministic in-memory [AppDependencies] container for unit and Robolectric E2E tests.
 */
class TestAppContainer(
    private val context: Context,
    override val clockProvider: FakeClockProvider = FakeClockProvider(),
    private val tempDir: File = context.cacheDir,
) : AppDependencies {

    private val dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val prefsName = "test_pin_prefs_${UUID.randomUUID()}"
    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    val database: CycleDatabase = CycleDatabase.createInMemory(
        context = context,
        allowMainThreadQueries = true,
    )

    val dataStore: DataStore<Preferences> = PreferenceDataStoreFactory.create(
        scope = dataStoreScope,
        produceFile = { File(tempDir, "test_settings_${UUID.randomUUID()}.preferences_pb") },
    )

    init {
        val config = Configuration.Builder()
            .setMinimumLoggingLevel(Log.DEBUG)
            .setExecutor(SynchronousExecutor())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
    }

    override val cycleCalculator: CycleCalculator = CycleCalculator()
    override val predictionEngine: PredictionEngine = PredictionEngine(cycleCalculator)

    override val cycleRepository: CycleRepository = CycleRepositoryImpl(
        database = database,
        periodDao = database.periodDao(),
        dailyLogDao = database.dailyLogDao(),
        cycleCalculator = cycleCalculator,
        clockProvider = clockProvider,
    )

    override val settingsRepository: SettingsRepository = SettingsRepositoryImpl(dataStore)

    override val reminderScheduler: ReminderScheduler = ReminderSchedulerImpl(
        context = context,
        clockProvider = clockProvider,
        zoneIdProvider = { clockProvider.zoneId },
        workManagerProvider = { WorkManager.getInstance(context) },
        notificationHelper = NotificationHelper(context),
    )

    override val pinSecurityManager: PinSecurityManager = PinSecurityManager(
        preferences = sharedPreferences,
        clockProvider = clockProvider,
    )

    override val backupManager: BackupManager = BackupManager(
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

    fun close() {
        runCatching { WorkManager.getInstance(context).cancelAllWork().result.get() }
        runCatching { sharedPreferences.edit().clear().commit() }
        runCatching { dataStoreScope.cancel() }
        runCatching { database.close() }
    }
}
