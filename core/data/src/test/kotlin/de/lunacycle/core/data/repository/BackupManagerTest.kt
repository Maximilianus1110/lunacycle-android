package de.lunacycle.core.data.repository

import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import de.lunacycle.core.data.TestClockProvider
import de.lunacycle.core.data.datastore.SettingsRepositoryImpl
import de.lunacycle.core.data.db.CycleDatabase
import de.lunacycle.core.data.db.toDomain
import de.lunacycle.core.data.db.toEntity
import de.lunacycle.core.data.security.PinSecurityManager
import de.lunacycle.core.data.security.PinSetResult
import de.lunacycle.core.domain.engine.CycleCalculator
import de.lunacycle.core.domain.engine.PredictionEngine
import de.lunacycle.core.domain.model.AppLanguage
import de.lunacycle.core.domain.model.CyclePrediction
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.FlowIntensity
import de.lunacycle.core.domain.model.LockTimeout
import de.lunacycle.core.domain.model.Mood
import de.lunacycle.core.domain.model.PeriodEpisode
import de.lunacycle.core.domain.model.ReminderSettings
import de.lunacycle.core.domain.model.SecuritySettings
import de.lunacycle.core.domain.model.Symptom
import de.lunacycle.core.domain.model.TrackingGoal
import de.lunacycle.core.domain.model.UserSettings
import de.lunacycle.core.domain.repository.ReminderScheduler
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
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
class BackupManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var database: CycleDatabase
    private lateinit var settingsRepository: SettingsRepositoryImpl
    private lateinit var pinSecurityManager: PinSecurityManager
    private lateinit var clock: TestClockProvider
    private lateinit var recordingScheduler: RecordingReminderScheduler
    private lateinit var backupManager: BackupManager
    private val dataStoreScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = CycleDatabase.createInMemory(context, allowMainThreadQueries = true)
        val dsFile = tempFolder.newFile("backup_settings_${UUID.randomUUID()}.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            scope = dataStoreScope,
            produceFile = { dsFile },
        )
        settingsRepository = SettingsRepositoryImpl(dataStore)
        clock = TestClockProvider(initialDate = LocalDate.of(2026, 5, 15))
        val prefs = context.getSharedPreferences("backup_pin_${UUID.randomUUID()}", Context.MODE_PRIVATE)
        pinSecurityManager = PinSecurityManager(prefs, clock)
        recordingScheduler = RecordingReminderScheduler()

        val calc = CycleCalculator()
        val engine = PredictionEngine(calc)
        backupManager = BackupManager(
            database = database,
            periodDao = database.periodDao(),
            dailyLogDao = database.dailyLogDao(),
            settingsRepository = settingsRepository,
            pinSecurityManager = pinSecurityManager,
            reminderScheduler = recordingScheduler,
            cycleCalculator = calc,
            predictionEngine = engine,
            clockProvider = clock,
            ioDispatcher = Dispatchers.Unconfined,
        )
    }

    @After
    fun tearDown() {
        dataStoreScope.cancel()
        database.close()
    }

    @Test
    fun plaintextAndEncryptedExportPreviewAndReplaceImportPreserveFullFidelity() = runTest {
        val ep1 = PeriodEpisode(startDate = LocalDate.of(2026, 4, 1), endDate = LocalDate.of(2026, 4, 5))
        val ep2 = PeriodEpisode(startDate = LocalDate.of(2026, 5, 1), endDate = LocalDate.of(2026, 5, 5))
        database.periodDao().insertAll(listOf(ep1.toEntity(), ep2.toEntity()))

        val log1 = DailyLog(
            date = LocalDate.of(2026, 5, 1),
            flow = FlowIntensity.MEDIUM,
            symptoms = setOf(Symptom.CRAMPS, Symptom.FATIGUE),
            moods = setOf(Mood.IRRITABLE),
            bbtCelsius = 36.45,
            note = "Backup note äöü",
        )
        database.dailyLogDao().upsert(log1.toEntity())

        assertEquals(PinSetResult.Success, pinSecurityManager.setPin("2580"))
        val expectedSettings = UserSettings(
            onboardingCompleted = true,
            disclaimerAccepted = true,
            trackingGoal = TrackingGoal.FERTILITY_AWARENESS,
            defaultCycleLengthDays = 29,
            appLanguage = AppLanguage.GERMAN,
            showFertilityFields = true,
            reminderSettings = ReminderSettings(periodReminderEnabled = true),
            securitySettings = SecuritySettings(pinEnabled = true, biometricEnabled = true),
        )
        settingsRepository.updateSettings { expectedSettings }

        val encryptedOut = ByteArrayOutputStream()
        val exportResult = backupManager.exportJson(encryptedOut, passphrase = "Geheim123!")
        assertEquals(BackupExportResult.Success(2, 1, encrypted = true), exportResult)
        val encryptedBytes = encryptedOut.toByteArray()
        assertFalse(String(encryptedBytes, Charsets.UTF_8).contains("Backup note"))

        // Wipe everything including PIN -> verify REPLACE sanitizes pinEnabled to false when no PIN is configured
        backupManager.resetAllData()
        assertEquals(0, database.periodDao().getAll().size)
        assertEquals(0, database.dailyLogDao().getAll().size)
        assertFalse(pinSecurityManager.hasPinConfigured())

        val previewRes = backupManager.previewBackup(ByteArrayInputStream(encryptedBytes), passphrase = "Geheim123!")
        assertTrue(previewRes is BackupPreviewResult.Success)
        val preview = (previewRes as BackupPreviewResult.Success).preview
        assertEquals(2, preview.episodesCount)
        assertEquals(1, preview.dailyLogsCount)
        assertTrue(preview.isEncrypted)

        val importRes = backupManager.importJson(
            inputStream = ByteArrayInputStream(encryptedBytes),
            mode = ImportMode.REPLACE,
            passphrase = "Geheim123!",
        )
        assertEquals(BackupImportResult.Success(ImportMode.REPLACE, 2, 1), importRes)

        val restoredEpisodes = database.periodDao().getAll().map { it.toDomain() }
        assertEquals(listOf(ep1.startDate, ep2.startDate), restoredEpisodes.map { it.startDate })
        assertEquals(log1, database.dailyLogDao().getByDate(log1.date)?.toDomain())

        val restoredSettings = settingsRepository.observeSettings().first()
        assertEquals(TrackingGoal.FERTILITY_AWARENESS, restoredSettings.trackingGoal)
        assertEquals(29, restoredSettings.defaultCycleLengthDays)
        assertFalse(restoredSettings.securitySettings.pinEnabled)
        assertFalse(restoredSettings.securitySettings.biometricEnabled)
        assertTrue(recordingScheduler.reconcileCalls >= 1)
    }

    @Test
    fun mergeModePreservesExistingAprilDataAndAddsMayWithoutPkCollisionOrOverwrite() = runTest {
        val aprilEp = PeriodEpisode(startDate = LocalDate.of(2026, 4, 1), endDate = LocalDate.of(2026, 4, 5))
        val aprilLog = DailyLog(
            date = LocalDate.of(2026, 4, 1),
            flow = FlowIntensity.HEAVY,
            note = "Existing April note",
        )
        database.periodDao().insert(aprilEp.toEntity())
        database.dailyLogDao().upsert(aprilLog.toEntity())
        settingsRepository.updateSettings {
            it.copy(onboardingCompleted = true, trackingGoal = TrackingGoal.TRYING_TO_CONCEIVE)
        }

        val patchFixture = resolveE2eFixture("merge_patch_cycles_v1.json")
        val importRes = backupManager.importJson(
            inputStream = ByteArrayInputStream(patchFixture.readBytes()),
            mode = ImportMode.MERGE,
        )
        assertTrue(importRes is BackupImportResult.Success)

        // April daily log MUST remain untouched even if patch contains same date
        val aprilStored = database.dailyLogDao().getByDate(LocalDate.of(2026, 4, 1))?.toDomain()
        assertEquals("Existing April note", aprilStored?.note)

        // All episodes sorted chronologically and settings preserved
        val episodes = database.periodDao().getAll().map { it.toDomain() }
        assertTrue(episodes.size >= 2)
        assertEquals(episodes.sortedBy { it.startDate }, episodes)
        assertEquals(TrackingGoal.TRYING_TO_CONCEIVE, settingsRepository.observeSettings().first().trackingGoal)
    }

    @Test
    fun invalidOrWrongPassphraseBackupsAreRejectedAtomicallyWithoutModifyingDbOrSettings_E20() = runTest {
        val seedEp = PeriodEpisode(startDate = LocalDate.of(2026, 5, 1), endDate = LocalDate.of(2026, 5, 5))
        val seedLog = DailyLog(date = LocalDate.of(2026, 5, 1), flow = FlowIntensity.MEDIUM, note = "Untouched")
        database.periodDao().insert(seedEp.toEntity())
        database.dailyLogDao().upsert(seedLog.toEntity())
        settingsRepository.updateSettings {
            it.copy(
                onboardingCompleted = true,
                securitySettings = SecuritySettings(lockTimeout = LockTimeout.FIVE_MINUTES),
            )
        }

        val invalidPayloads = listOf(
            "" to null,
            resolveE2eFixture("corrupted_backup.json").readText() to null,
            resolveE2eFixture("non_json_payload.txt").readText() to null,
            resolveE2eFixture("legacy_unsupported_schema.json").readText() to null,
            resolveE2eFixture("wrong_types_backup.json").readText() to null,
        )

        for ((raw, pass) in invalidPayloads) {
            val result = backupManager.importJson(
                inputStream = ByteArrayInputStream(raw.toByteArray(Charsets.UTF_8)),
                mode = ImportMode.REPLACE,
                passphrase = pass,
            )
            assertTrue("Expected failure for payload: ${raw.take(30)}", result is BackupImportResult.Failure)
        }

        // Wrong passphrase & missing passphrase on encrypted backup
        val encOut = ByteArrayOutputStream()
        backupManager.exportJson(encOut, passphrase = "RightPassword!")
        val encBytes = encOut.toByteArray()

        assertEquals(
            BackupImportResult.Failure(BackupError.PassphraseRequired),
            backupManager.importJson(ByteArrayInputStream(encBytes), ImportMode.REPLACE, passphrase = null),
        )
        assertEquals(
            BackupImportResult.Failure(BackupError.WrongPassphrase),
            backupManager.importJson(ByteArrayInputStream(encBytes), ImportMode.REPLACE, passphrase = "Wrong!"),
        )

        // Verify original DB and settings are 100% untouched
        val episodes = database.periodDao().getAll().map { it.toDomain() }
        assertEquals(1, episodes.size)
        assertEquals(LocalDate.of(2026, 5, 1), episodes.first().startDate)
        assertEquals("Untouched", database.dailyLogDao().getByDate(LocalDate.of(2026, 5, 1))?.note)
        assertEquals(LockTimeout.FIVE_MINUTES, settingsRepository.observeSettings().first().securitySettings.lockTimeout)
    }

    @Test
    fun ioExceptionsOnStreamsReturnIoErrorAndResetWipesEverything() = runTest {
        val failingOut = object : OutputStream() {
            override fun write(b: Int) {
                throw IOException("Disk full")
            }
        }
        val exportFail = backupManager.exportJson(failingOut)
        assertTrue(exportFail is BackupExportResult.Failure && exportFail.error is BackupError.IoError)

        val failingIn = object : InputStream() {
            override fun read(): Int {
                throw IOException("Stream disconnected")
            }
        }
        val importFail = backupManager.importJson(failingIn, ImportMode.REPLACE)
        assertTrue(importFail is BackupImportResult.Failure && importFail.error is BackupError.IoError)

        // resetAllData
        database.periodDao().insert(PeriodEpisode(startDate = LocalDate.of(2026, 5, 1)).toEntity())
        pinSecurityManager.setPin("1234")
        settingsRepository.updateSettings { it.copy(onboardingCompleted = true) }

        backupManager.resetAllData()
        assertTrue(database.periodDao().getAll().isEmpty())
        assertTrue(database.dailyLogDao().getAll().isEmpty())
        assertFalse(pinSecurityManager.hasPinConfigured())
        assertEquals(UserSettings(), settingsRepository.observeSettings().first())
        assertEquals(1, recordingScheduler.cancelAllCalls)
    }

    private fun resolveE2eFixture(name: String): File {
        var dir: File? = File(".").canonicalFile
        while (dir != null) {
            val candidate = File(dir, "app/src/test/resources/e2e/$name")
            if (candidate.isFile) return candidate
            dir = dir.parentFile
        }
        error("Could not locate E2E fixture: $name")
    }

    private class RecordingReminderScheduler : ReminderScheduler {
        var reconcileCalls = 0
        var cancelAllCalls = 0

        override suspend fun reconcileReminders(settings: UserSettings, prediction: CyclePrediction?) {
            reconcileCalls++
        }

        override suspend fun cancelAllReminders() {
            cancelAllCalls++
        }
    }
}
