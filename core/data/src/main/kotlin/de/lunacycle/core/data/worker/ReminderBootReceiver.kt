package de.lunacycle.core.data.worker

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.annotation.VisibleForTesting
import de.lunacycle.core.data.datastore.SettingsRepositoryImpl
import de.lunacycle.core.data.datastore.createSettingsDataStore
import de.lunacycle.core.data.db.CycleDatabase
import de.lunacycle.core.data.repository.CycleRepositoryImpl
import de.lunacycle.core.domain.engine.CycleCalculator
import de.lunacycle.core.domain.engine.PredictionEngine
import de.lunacycle.core.domain.repository.ClockProvider
import de.lunacycle.core.domain.repository.CycleRepository
import de.lunacycle.core.domain.repository.ReminderScheduler
import de.lunacycle.core.domain.repository.SettingsRepository
import de.lunacycle.core.domain.repository.SystemClockProvider
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class ReminderBootDependencies(
    val settingsRepository: SettingsRepository,
    val cycleRepository: CycleRepository,
    val reminderScheduler: ReminderScheduler,
    val clockProvider: ClockProvider,
    val predictionEngine: PredictionEngine,
)

interface ReminderDependenciesProvider {
    fun provideReminderBootDependencies(): ReminderBootDependencies
}

class ReminderBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val pendingResult = goAsync()
        val dispatcher = dispatcherOverride ?: Dispatchers.IO
        CoroutineScope(SupervisorJob() + dispatcher).launch {
            try {
                reconcileOnBoot(context.applicationContext, intent)
            } finally {
                pendingResult.finish()
            }
        }
    }

    @VisibleForTesting
    internal suspend fun reconcileOnBoot(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val appContext = context.applicationContext
        val deps = resolveDependencies(appContext)
        val settings = deps.settingsRepository.observeSettings().first()
        if (!settings.onboardingCompleted) {
            deps.reminderScheduler.cancelAllReminders()
            return
        }

        val episodes = deps.cycleRepository.observeEpisodes().first()
        val dailyLogs = deps.cycleRepository.observeDailyLogs().first()
        val prediction = deps.predictionEngine.predict(
            episodes = episodes,
            dailyLogs = dailyLogs,
            settings = settings,
            today = deps.clockProvider.today(),
        )
        deps.reminderScheduler.reconcileReminders(settings, prediction)
    }

    private fun resolveDependencies(appContext: Context): ReminderBootDependencies {
        dependenciesOverride?.let { return it(appContext) }
        if (appContext is ReminderDependenciesProvider) {
            return appContext.provideReminderBootDependencies()
        }
        val db = CycleDatabase.getInstance(appContext)
        val dataStore = createSettingsDataStore(appContext)
        val clock = SystemClockProvider()
        val cycleCalculator = CycleCalculator()
        val predictionEngine = PredictionEngine(cycleCalculator)
        return ReminderBootDependencies(
            settingsRepository = SettingsRepositoryImpl(dataStore),
            cycleRepository = CycleRepositoryImpl(
                database = db,
                periodDao = db.periodDao(),
                dailyLogDao = db.dailyLogDao(),
                cycleCalculator = cycleCalculator,
                clockProvider = clock,
            ),
            reminderScheduler = ReminderSchedulerImpl(appContext, clock),
            clockProvider = clock,
            predictionEngine = predictionEngine,
        )
    }

    companion object {
        const val ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"

        val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
        )

        @VisibleForTesting
        @Volatile
        var dependenciesOverride: ((Context) -> ReminderBootDependencies)? = null

        @VisibleForTesting
        @Volatile
        var dispatcherOverride: CoroutineDispatcher? = null
    }
}
