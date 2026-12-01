package de.lunacycle.core.data.repository

import androidx.room.withTransaction
import de.lunacycle.core.data.db.CycleDatabase
import de.lunacycle.core.data.db.DailyLogDao
import de.lunacycle.core.data.db.PeriodDao
import de.lunacycle.core.data.db.toDomain
import de.lunacycle.core.data.db.toEntity
import de.lunacycle.core.data.security.BackupCrypto
import de.lunacycle.core.data.security.BackupDecryptionResult
import de.lunacycle.core.data.security.PinSecurityManager
import de.lunacycle.core.domain.backup.BackupParseResult
import de.lunacycle.core.domain.backup.BackupPayload
import de.lunacycle.core.domain.backup.BackupSerializer
import de.lunacycle.core.domain.backup.BackupValidationError
import de.lunacycle.core.domain.engine.CycleCalculator
import de.lunacycle.core.domain.engine.PredictionEngine
import de.lunacycle.core.domain.repository.ClockProvider
import de.lunacycle.core.domain.repository.ReminderScheduler
import de.lunacycle.core.domain.repository.SettingsRepository
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

enum class ImportMode {
    REPLACE,
    MERGE,
}

data class BackupPreview(
    val schemaVersion: Int,
    val exportedAt: Instant,
    val episodesCount: Int,
    val dailyLogsCount: Int,
    val isEncrypted: Boolean,
    val payload: BackupPayload,
)

sealed interface BackupError {
    data object EmptyInput : BackupError
    data class MalformedJson(val detail: String) : BackupError
    data class UnsupportedSchemaVersion(val foundVersion: Int, val supportedVersion: Int) : BackupError
    data class ValidationFailed(val error: BackupValidationError) : BackupError
    data object PassphraseRequired : BackupError
    data object WrongPassphrase : BackupError
    data class IoError(val detail: String) : BackupError
}

sealed interface BackupExportResult {
    data class Success(val episodesCount: Int, val dailyLogsCount: Int, val encrypted: Boolean) : BackupExportResult
    data class Failure(val error: BackupError) : BackupExportResult
}

sealed interface BackupPreviewResult {
    data class Success(val preview: BackupPreview) : BackupPreviewResult
    data class Failure(val error: BackupError) : BackupPreviewResult
}

sealed interface BackupImportResult {
    data class Success(val mode: ImportMode, val episodesCount: Int, val dailyLogsCount: Int) : BackupImportResult
    data class Failure(val error: BackupError) : BackupImportResult
}

sealed interface CsvExportResult {
    data class Success(val rowsExported: Int, val isEmptyData: Boolean) : CsvExportResult
    data class Failure(val detail: String) : CsvExportResult
}

class BackupManager(
    private val database: CycleDatabase,
    private val periodDao: PeriodDao,
    private val dailyLogDao: DailyLogDao,
    private val settingsRepository: SettingsRepository,
    private val pinSecurityManager: PinSecurityManager,
    private val reminderScheduler: ReminderScheduler,
    private val cycleCalculator: CycleCalculator,
    private val predictionEngine: PredictionEngine,
    private val clockProvider: ClockProvider,
    private val csvExporter: CsvExporter = CsvExporter(predictionEngine),
    private val backupCrypto: BackupCrypto = BackupCrypto(),
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {
    suspend fun exportJson(
        outputStream: OutputStream,
        passphrase: String? = null,
    ): BackupExportResult = withContext(ioDispatcher) {
        val episodes = periodDao.getAll().map { it.toDomain() }
        val dailyLogs = dailyLogDao.getAll().map { it.toDomain() }
        val settings = settingsRepository.observeSettings().first()

        val payload = BackupPayload(
            schemaVersion = BackupSerializer.CURRENT_SCHEMA_VERSION,
            exportedAt = clockProvider.nowInstant(),
            settings = settings,
            episodes = episodes,
            dailyLogs = dailyLogs,
        )
        val rawJson = BackupSerializer.serialize(payload)
        val effectivePassphrase = passphrase?.takeIf { it.isNotEmpty() }
        val isEncrypted = effectivePassphrase != null
        val contentToWrite = if (effectivePassphrase != null) {
            backupCrypto.encrypt(rawJson, effectivePassphrase)
        } else {
            rawJson
        }

        try {
            outputStream.write(contentToWrite.toByteArray(Charsets.UTF_8))
            outputStream.flush()
            BackupExportResult.Success(
                episodesCount = episodes.size,
                dailyLogsCount = dailyLogs.size,
                encrypted = isEncrypted,
            )
        } catch (e: IOException) {
            BackupExportResult.Failure(
                BackupError.IoError(e.message ?: "Failed to write JSON backup"),
            )
        }
    }

    suspend fun previewBackup(
        inputStream: InputStream,
        passphrase: String? = null,
    ): BackupPreviewResult = withContext(ioDispatcher) {
        when (val validated = readAndValidateBackup(inputStream, passphrase)) {
            is ReadValidationOutcome.Failure -> BackupPreviewResult.Failure(validated.error)
            is ReadValidationOutcome.Success -> {
                val payload = validated.payload
                BackupPreviewResult.Success(
                    BackupPreview(
                        schemaVersion = payload.schemaVersion,
                        exportedAt = payload.exportedAt,
                        episodesCount = payload.episodes.size,
                        dailyLogsCount = payload.dailyLogs.size,
                        isEncrypted = validated.isEncrypted,
                        payload = payload,
                    ),
                )
            }
        }
    }

    suspend fun importJson(
        inputStream: InputStream,
        mode: ImportMode,
        passphrase: String? = null,
    ): BackupImportResult = withContext(ioDispatcher) {
        val validated = when (val outcome = readAndValidateBackup(inputStream, passphrase)) {
            is ReadValidationOutcome.Failure -> return@withContext BackupImportResult.Failure(outcome.error)
            is ReadValidationOutcome.Success -> outcome
        }

        val payload = validated.payload
        val today = clockProvider.today()

        when (mode) {
            ImportMode.REPLACE -> {
                val normalizedEpisodes = cycleCalculator.normalizeEpisodes(
                    episodes = payload.episodes.map { it.copy(id = 0L) },
                    today = today,
                )
                val nonEmptyLogs = payload.dailyLogs.filter { it.hasAnyContent }

                database.withTransaction {
                    periodDao.replaceAll(normalizedEpisodes.map { it.toEntity() })
                    dailyLogDao.deleteAll()
                    if (nonEmptyLogs.isNotEmpty()) {
                        dailyLogDao.upsertAll(nonEmptyLogs.map { it.toEntity() })
                    }
                }

                val hasPin = pinSecurityManager.hasPinConfigured()
                val sanitizedSettings = payload.settings.copy(
                    securitySettings = payload.settings.securitySettings.copy(
                        pinEnabled = hasPin,
                        biometricEnabled = payload.settings.securitySettings.biometricEnabled && hasPin,
                    ),
                )
                settingsRepository.updateSettings { sanitizedSettings }
            }

            ImportMode.MERGE -> {
                val importedEpisodes = payload.episodes.map { it.copy(id = 0L) }
                database.withTransaction {
                    val existingEpisodes = periodDao.getAll().map { it.toDomain() }
                    val mergedEpisodes = cycleCalculator.normalizeEpisodes(
                        episodes = existingEpisodes + importedEpisodes,
                        today = today,
                    )
                    periodDao.replaceAll(mergedEpisodes.map { it.toEntity() })

                    val existingDates = dailyLogDao.getAll()
                        .asSequence()
                        .map { it.toDomain() }
                        .filter { it.hasAnyContent }
                        .map { it.date }
                        .toSet()

                    val logsToAdd = payload.dailyLogs.filter { it.hasAnyContent && it.date !in existingDates }
                    if (logsToAdd.isNotEmpty()) {
                        dailyLogDao.upsertAll(logsToAdd.map { it.toEntity() })
                    }
                }
            }
        }

        val finalEpisodes = periodDao.getAll().map { it.toDomain() }
        val finalLogs = dailyLogDao.getAll().map { it.toDomain() }
        val finalSettings = settingsRepository.observeSettings().first()
        val prediction = predictionEngine.predict(
            episodes = finalEpisodes,
            dailyLogs = finalLogs,
            settings = finalSettings,
            today = today,
        )
        reminderScheduler.reconcileReminders(finalSettings, prediction)

        BackupImportResult.Success(
            mode = mode,
            episodesCount = finalEpisodes.size,
            dailyLogsCount = finalLogs.size,
        )
    }

    suspend fun exportCsv(outputStream: OutputStream): CsvExportResult = withContext(ioDispatcher) {
        val episodes = periodDao.getAll().map { it.toDomain() }
        val dailyLogs = dailyLogDao.getAll().map { it.toDomain() }
        val settings = settingsRepository.observeSettings().first()
        csvExporter.export(
            episodes = episodes,
            dailyLogs = dailyLogs,
            settings = settings,
            today = clockProvider.today(),
            outputStream = outputStream,
        )
    }

    suspend fun resetAllData() {
        reminderScheduler.cancelAllReminders()
        database.withTransaction {
            periodDao.deleteAll()
            dailyLogDao.deleteAll()
        }
        settingsRepository.resetSettings()
        pinSecurityManager.clearPin()
    }

    private fun readAndValidateBackup(
        inputStream: InputStream,
        passphrase: String?,
    ): ReadValidationOutcome {
        val rawText = try {
            inputStream.readBytes().toString(Charsets.UTF_8)
        } catch (e: IOException) {
            return ReadValidationOutcome.Failure(
                BackupError.IoError(e.message ?: "Failed to read backup input"),
            )
        }

        if (rawText.isBlank()) {
            return ReadValidationOutcome.Failure(BackupError.EmptyInput)
        }

        val isEncrypted = backupCrypto.isEncryptedEnvelope(rawText)
        val plaintextJson = if (isEncrypted) {
            when (val decrypted = backupCrypto.decrypt(rawText, passphrase)) {
                is BackupDecryptionResult.Success -> decrypted.plaintextJson
                BackupDecryptionResult.MissingPassphrase -> {
                    return ReadValidationOutcome.Failure(BackupError.PassphraseRequired)
                }
                BackupDecryptionResult.WrongPassphraseOrCorrupted -> {
                    return ReadValidationOutcome.Failure(BackupError.WrongPassphrase)
                }
                is BackupDecryptionResult.UnsupportedFormat -> {
                    return ReadValidationOutcome.Failure(BackupError.MalformedJson(decrypted.detail))
                }
            }
        } else {
            rawText
        }

        return when (val parseResult = BackupSerializer.deserializeAndValidate(plaintextJson, clockProvider.today())) {
            is BackupParseResult.Success -> ReadValidationOutcome.Success(
                payload = parseResult.payload,
                isEncrypted = isEncrypted,
            )
            is BackupParseResult.Failure -> {
                val error = when (val err = parseResult.error) {
                    BackupValidationError.EmptyInput -> BackupError.EmptyInput
                    is BackupValidationError.MalformedJson -> BackupError.MalformedJson(err.detail)
                    is BackupValidationError.UnsupportedSchemaVersion -> BackupError.UnsupportedSchemaVersion(
                        foundVersion = err.foundVersion,
                        supportedVersion = err.supportedVersion,
                    )
                    else -> BackupError.ValidationFailed(err)
                }
                ReadValidationOutcome.Failure(error)
            }
        }
    }

    private sealed interface ReadValidationOutcome {
        data class Success(val payload: BackupPayload, val isEncrypted: Boolean) : ReadValidationOutcome
        data class Failure(val error: BackupError) : ReadValidationOutcome
    }
}
