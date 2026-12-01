package de.lunacycle.core.data.worker

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import de.lunacycle.core.data.TestClockProvider
import de.lunacycle.core.data.datastore.SettingsRepositoryImpl
import de.lunacycle.core.data.db.CycleDatabase
import de.lunacycle.core.data.repository.CycleRepositoryImpl
import de.lunacycle.core.domain.engine.CycleCalculator
import de.lunacycle.core.domain.engine.PredictionEngine
import de.lunacycle.core.domain.model.PeriodEpisode
import de.lunacycle.core.domain.model.ReminderSettings
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReminderBootReceiverTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var database: CycleDatabase
    private lateinit var settingsRepository: SettingsRepositoryImpl
    private lateinit var cycleRepository: CycleRepositoryImpl
    private lateinit var scheduler: ReminderSchedulerImpl
    private lateinit var clock: TestClockProvider
    private lateinit var workManager: WorkManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        val config = Configuration.Builder()
            .setMinimumLoggingLevel(Log.DEBUG)
            .setExecutor(SynchronousExecutor())
            .build()
        WorkManagerTestInitHelper.initializeTestWorkManager(context, config)
        workManager = WorkManager.getInstance(context)

        database = CycleDatabase.createInMemory(context, allowMainThreadQueries = true)
        val dsFile = tempFolder.newFile("boot_settings_${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { dsFile },
        )
        settingsRepository = SettingsRepositoryImpl(dataStore)
        clock = TestClockProvider(LocalDate.of(2026, 5, 15), LocalTime.of(8, 0))
        val calc = CycleCalculator()
        val engine = PredictionEngine(calc)
        cycleRepository = CycleRepositoryImpl(
            database = database,
            periodDao = database.periodDao(),
            dailyLogDao = database.dailyLogDao(),
            cycleCalculator = calc,
            clockProvider = clock,
        )
        scheduler = ReminderSchedulerImpl(context, clock, { clock.zoneId })

        ReminderBootReceiver.dependenciesOverride = {
            ReminderBootDependencies(
                settingsRepository = settingsRepository,
                cycleRepository = cycleRepository,
                reminderScheduler = scheduler,
                clockProvider = clock,
                predictionEngine = engine,
            )
        }
        ReminderBootReceiver.dispatcherOverride = Dispatchers.Unconfined
    }

    @After
    fun tearDown() {
        ReminderBootReceiver.dependenciesOverride = null
        ReminderBootReceiver.dispatcherOverride = null
        workManager.cancelAllWork().result.get()
        scope.cancel()
        database.close()
    }

    @Test
    fun unOnboardedDeviceSkipsSchedulingOnBootTimeAndExactAlarmBroadcasts_T2_REM_05() = runTest {
        val receiver = ReminderBootReceiver()
        for (action in ReminderBootReceiver.SUPPORTED_ACTIONS) {
            receiver.reconcileOnBoot(context, Intent(action))
            val enqueued = workManager.getWorkInfosByTag(ReminderSchedulerImpl.TAG_ALL_REMINDERS).get()
                .filter { it.state == WorkInfo.State.ENQUEUED }
            assertEquals(0, enqueued.size)
        }
    }

    @Test
    fun onboardedDeviceReconcilesRemindersOnAllSupportedActions_F45() = runTest {
        cycleRepository.upsertPeriodEpisode(
            PeriodEpisode(startDate = LocalDate.of(2026, 5, 1), endDate = LocalDate.of(2026, 5, 5)),
        )
        settingsRepository.updateSettings {
            it.copy(
                onboardingCompleted = true,
                reminderSettings = ReminderSettings(
                    periodReminderEnabled = true,
                    dailyReminderEnabled = true,
                ),
            )
        }

        val receiver = ReminderBootReceiver()
        for (action in ReminderBootReceiver.SUPPORTED_ACTIONS) {
            workManager.cancelAllWork().result.get()
            receiver.reconcileOnBoot(context, Intent(action))
            val enqueued = workManager.getWorkInfosByTag(ReminderSchedulerImpl.TAG_ALL_REMINDERS).get()
                .filter { it.state == WorkInfo.State.ENQUEUED }
            assertEquals("Expected 2 reminders enqueued for $action", 2, enqueued.size)
        }

        // Unknown action is a safe no-op
        workManager.cancelAllWork().result.get()
        receiver.reconcileOnBoot(context, Intent("com.example.UNKNOWN_ACTION"))
        assertEquals(
            0,
            workManager.getWorkInfosByTag(ReminderSchedulerImpl.TAG_ALL_REMINDERS).get()
                .count { it.state == WorkInfo.State.ENQUEUED },
        )
    }

    @Test
    fun manifestDeclaresBootReceiverExportedFalseAndRequiredPermissions() {
        val pkgInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.PackageInfoFlags.of(
                (PackageManager.GET_RECEIVERS or PackageManager.GET_PERMISSIONS).toLong(),
            ),
        )
        val perms = pkgInfo.requestedPermissions?.toSet().orEmpty()
        assertTrue(perms.contains(android.Manifest.permission.POST_NOTIFICATIONS))
        assertTrue(perms.contains(android.Manifest.permission.RECEIVE_BOOT_COMPLETED))

        val receiverInfo = pkgInfo.receivers?.firstOrNull {
            it.name == ReminderBootReceiver::class.java.name
        }
        assertTrue(receiverInfo != null)
        assertFalse(receiverInfo!!.exported)
    }
}
