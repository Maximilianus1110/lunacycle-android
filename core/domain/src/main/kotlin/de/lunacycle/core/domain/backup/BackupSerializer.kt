package de.lunacycle.core.domain.backup

import de.lunacycle.core.domain.engine.DateValidator
import de.lunacycle.core.domain.model.CycleDefaults
import java.time.DateTimeException
import java.time.LocalDate
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull

sealed interface BackupValidationError {
    data object EmptyInput : BackupValidationError
    data class MalformedJson(val detail: String) : BackupValidationError
    data class UnsupportedSchemaVersion(
        val foundVersion: Int,
        val supportedVersion: Int = BackupSerializer.CURRENT_SCHEMA_VERSION,
    ) : BackupValidationError

    data class FutureDate(val date: LocalDate) : BackupValidationError
    data class InvalidDateRange(val startDate: LocalDate, val endDate: LocalDate) : BackupValidationError
    data class InvalidBbt(val date: LocalDate, val value: Double) : BackupValidationError
    data class NoteTooLong(val date: LocalDate, val length: Int) : BackupValidationError
    data class InvalidBounds(val field: String, val detail: String) : BackupValidationError
}

sealed interface BackupParseResult {
    data class Success(val payload: BackupPayload) : BackupParseResult
    data class Failure(val error: BackupValidationError) : BackupParseResult
}

object BackupSerializer {
    const val CURRENT_SCHEMA_VERSION = 1

    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
        isLenient = false
        prettyPrint = true
    }

    fun serialize(payload: BackupPayload): String =
        json.encodeToString(BackupPayload.serializer(), payload)

    fun deserializeAndValidate(rawJson: String, today: LocalDate): BackupParseResult {
        if (rawJson.isBlank()) {
            return BackupParseResult.Failure(BackupValidationError.EmptyInput)
        }

        val rootElement = try {
            json.parseToJsonElement(rawJson)
        } catch (e: Exception) {
            return BackupParseResult.Failure(
                BackupValidationError.MalformedJson(e.message ?: "Invalid JSON syntax"),
            )
        }

        val rootObject = rootElement as? JsonObject
            ?: return BackupParseResult.Failure(
                BackupValidationError.MalformedJson("Backup root must be a JSON object"),
            )

        val versionPrimitive = rootObject["schemaVersion"] as? JsonPrimitive
        val schemaVersion = if (versionPrimitive != null && !versionPrimitive.isString) {
            versionPrimitive.intOrNull
        } else {
            null
        }
            ?: return BackupParseResult.Failure(
                BackupValidationError.MalformedJson("Missing or invalid integer schemaVersion"),
            )

        if (schemaVersion != CURRENT_SCHEMA_VERSION) {
            return BackupParseResult.Failure(
                BackupValidationError.UnsupportedSchemaVersion(
                    foundVersion = schemaVersion,
                    supportedVersion = CURRENT_SCHEMA_VERSION,
                ),
            )
        }

        val payload = try {
            json.decodeFromJsonElement<BackupPayload>(rootObject)
        } catch (e: SerializationException) {
            return BackupParseResult.Failure(
                BackupValidationError.MalformedJson(e.message ?: "Failed to decode backup payload"),
            )
        } catch (e: IllegalArgumentException) {
            return BackupParseResult.Failure(
                BackupValidationError.MalformedJson(e.message ?: "Invalid field format in backup"),
            )
        } catch (e: DateTimeException) {
            return BackupParseResult.Failure(
                BackupValidationError.MalformedJson(e.message ?: "Invalid date/time format in backup"),
            )
        }

        val validationError = validate(payload, today)
        return if (validationError != null) {
            BackupParseResult.Failure(validationError)
        } else {
            BackupParseResult.Success(payload)
        }
    }

    fun validate(payload: BackupPayload, today: LocalDate): BackupValidationError? {
        if (payload.schemaVersion != CURRENT_SCHEMA_VERSION) {
            return BackupValidationError.UnsupportedSchemaVersion(
                foundVersion = payload.schemaVersion,
                supportedVersion = CURRENT_SCHEMA_VERSION,
            )
        }

        for (episode in payload.episodes) {
            if (episode.startDate.isAfter(today)) {
                return BackupValidationError.FutureDate(episode.startDate)
            }
            val endDate = episode.endDate
            if (endDate != null) {
                if (endDate.isAfter(today)) {
                    return BackupValidationError.FutureDate(endDate)
                }
                if (endDate.isBefore(episode.startDate)) {
                    return BackupValidationError.InvalidDateRange(episode.startDate, endDate)
                }
            }
        }

        for (log in payload.dailyLogs) {
            if (log.date.isAfter(today)) {
                return BackupValidationError.FutureDate(log.date)
            }
            if (log.bbtCelsius != null && !DateValidator.isValidCanonicalBbtCelsius(log.bbtCelsius)) {
                return BackupValidationError.InvalidBbt(log.date, log.bbtCelsius)
            }
            if (log.note.length > CycleDefaults.MAX_NOTE_LENGTH) {
                return BackupValidationError.NoteTooLong(log.date, log.note.length)
            }
            if (log.painLevel != null &&
                log.painLevel !in CycleDefaults.MIN_PAIN_LEVEL..CycleDefaults.MAX_PAIN_LEVEL
            ) {
                return BackupValidationError.InvalidBounds(
                    field = "painLevel",
                    detail = "painLevel=${log.painLevel} on ${log.date}",
                )
            }
            if (log.energyLevel != null &&
                log.energyLevel !in CycleDefaults.MIN_ENERGY_LEVEL..CycleDefaults.MAX_ENERGY_LEVEL
            ) {
                return BackupValidationError.InvalidBounds(
                    field = "energyLevel",
                    detail = "energyLevel=${log.energyLevel} on ${log.date}",
                )
            }
        }

        val settings = payload.settings
        if (settings.defaultCycleLengthDays !in CycleDefaults.MIN_CYCLE_LENGTH_DAYS..CycleDefaults.MAX_CYCLE_LENGTH_DAYS) {
            return BackupValidationError.InvalidBounds(
                field = "defaultCycleLengthDays",
                detail = "${settings.defaultCycleLengthDays}",
            )
        }
        if (settings.defaultPeriodLengthDays !in CycleDefaults.MIN_PERIOD_LENGTH_DAYS..CycleDefaults.MAX_PERIOD_LENGTH_DAYS) {
            return BackupValidationError.InvalidBounds(
                field = "defaultPeriodLengthDays",
                detail = "${settings.defaultPeriodLengthDays}",
            )
        }
        if (settings.defaultLutealPhaseDays !in CycleDefaults.MIN_LUTEAL_PHASE_DAYS..CycleDefaults.MAX_LUTEAL_PHASE_DAYS) {
            return BackupValidationError.InvalidBounds(
                field = "defaultLutealPhaseDays",
                detail = "${settings.defaultLutealPhaseDays}",
            )
        }
        val reminder = settings.reminderSettings
        if (reminder.periodReminderDaysBefore !in
            CycleDefaults.MIN_PERIOD_REMINDER_DAYS_BEFORE..CycleDefaults.MAX_PERIOD_REMINDER_DAYS_BEFORE
        ) {
            return BackupValidationError.InvalidBounds(
                field = "periodReminderDaysBefore",
                detail = "${reminder.periodReminderDaysBefore}",
            )
        }
        if (reminder.periodReminderHour !in 0..23) {
            return BackupValidationError.InvalidBounds(
                field = "periodReminderHour",
                detail = "${reminder.periodReminderHour}",
            )
        }
        if (reminder.periodReminderMinute !in 0..59) {
            return BackupValidationError.InvalidBounds(
                field = "periodReminderMinute",
                detail = "${reminder.periodReminderMinute}",
            )
        }
        if (reminder.fertilityReminderHour !in 0..23) {
            return BackupValidationError.InvalidBounds(
                field = "fertilityReminderHour",
                detail = "${reminder.fertilityReminderHour}",
            )
        }
        if (reminder.fertilityReminderMinute !in 0..59) {
            return BackupValidationError.InvalidBounds(
                field = "fertilityReminderMinute",
                detail = "${reminder.fertilityReminderMinute}",
            )
        }
        if (reminder.dailyReminderHour !in 0..23) {
            return BackupValidationError.InvalidBounds(
                field = "dailyReminderHour",
                detail = "${reminder.dailyReminderHour}",
            )
        }
        if (reminder.dailyReminderMinute !in 0..59) {
            return BackupValidationError.InvalidBounds(
                field = "dailyReminderMinute",
                detail = "${reminder.dailyReminderMinute}",
            )
        }

        return null
    }
}
