package de.lunacycle.core.domain.backup

import de.lunacycle.core.domain.model.AppLanguage
import de.lunacycle.core.domain.model.CervicalMucus
import de.lunacycle.core.domain.model.CycleDefaults
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.FlowIntensity
import de.lunacycle.core.domain.model.IntimacyType
import de.lunacycle.core.domain.model.LhTestResult
import de.lunacycle.core.domain.model.MedicationTag
import de.lunacycle.core.domain.model.Mood
import de.lunacycle.core.domain.model.PeriodEpisode
import de.lunacycle.core.domain.model.PregnancyTestResult
import de.lunacycle.core.domain.model.Symptom
import de.lunacycle.core.domain.model.TemperatureUnit
import de.lunacycle.core.domain.model.TrackingGoal
import de.lunacycle.core.domain.model.UserSettings
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupSerializerTest {
    private val today = LocalDate.of(2026, 5, 15)
    private val exportedAt = Instant.parse("2026-05-15T10:15:30Z")

    @Test
    fun roundTripSerializationPreservesAllFieldsAndUnicode_F49_F50() {
        val payload = BackupPayload(
            schemaVersion = BackupSerializer.CURRENT_SCHEMA_VERSION,
            exportedAt = exportedAt,
            settings = UserSettings(
                onboardingCompleted = true,
                disclaimerAccepted = true,
                trackingGoal = TrackingGoal.TRYING_TO_CONCEIVE,
                defaultCycleLengthDays = 29,
                defaultPeriodLengthDays = 4,
                defaultLutealPhaseDays = 13,
                showFertilityFields = true,
                appLanguage = AppLanguage.GERMAN,
                temperatureUnit = TemperatureUnit.FAHRENHEIT,
            ),
            episodes = listOf(
                PeriodEpisode(id = 1L, startDate = LocalDate.of(2026, 4, 15), endDate = LocalDate.of(2026, 4, 18)),
                PeriodEpisode(id = 2L, startDate = LocalDate.of(2026, 5, 14), endDate = null),
            ),
            dailyLogs = listOf(
                DailyLog(
                    date = LocalDate.of(2026, 4, 29),
                    flow = FlowIntensity.SPOTTING,
                    symptoms = setOf(Symptom.CRAMPS, Symptom.FATIGUE),
                    painLevel = 2,
                    moods = setOf(Mood.MOTIVATED),
                    energyLevel = 4,
                    cervicalMucus = CervicalMucus.EGG_WHITE,
                    bbtCelsius = 36.45,
                    bbtTime = LocalTime.of(6, 45),
                    bbtDisturbed = false,
                    lhTest = LhTestResult.PEAK,
                    pregnancyTest = PregnancyTestResult.NEGATIVE,
                    intimacy = IntimacyType.UNPROTECTED,
                    pillTaken = false,
                    medications = setOf(MedicationTag.MAGNESIUM_IRON),
                    note = "Zervixschleim spinnbar 🌸 – Ärztin gefragt",
                ),
            ),
        )

        val encoded = BackupSerializer.serialize(payload)
        val parsed = BackupSerializer.deserializeAndValidate(encoded, today)

        assertTrue(parsed is BackupParseResult.Success)
        assertEquals(payload, (parsed as BackupParseResult.Success).payload)
    }

    @Test
    fun rejectsEmptyMalformedAndUnsupportedSchemaPayloads_E20() {
        assertEquals(
            BackupParseResult.Failure(BackupValidationError.EmptyInput),
            BackupSerializer.deserializeAndValidate("   \n\t ", today),
        )

        val truncated = BackupSerializer.deserializeAndValidate("""{"schemaVersion":1,"episodes":[""", today)
        assertTrue(truncated is BackupParseResult.Failure && truncated.error is BackupValidationError.MalformedJson)

        val html = BackupSerializer.deserializeAndValidate("<html><body>Not JSON</body></html>", today)
        assertTrue(html is BackupParseResult.Failure && html.error is BackupValidationError.MalformedJson)

        val missingVersion = BackupSerializer.deserializeAndValidate("""{"exportedAt":"2026-05-15T10:00:00Z"}""", today)
        assertTrue(missingVersion is BackupParseResult.Failure && missingVersion.error is BackupValidationError.MalformedJson)

        val stringVersion = BackupSerializer.deserializeAndValidate("""{"schemaVersion":"1","exportedAt":"2026-05-15T10:00:00Z"}""", today)
        assertTrue(stringVersion is BackupParseResult.Failure && stringVersion.error is BackupValidationError.MalformedJson)

        // Schema v99 with unknown future fields must cleanly report UnsupportedSchemaVersion BEFORE decoding fails
        val futureSchemaJson = """
            {
              "schemaVersion": 99,
              "exportedAt": "2026-05-15T10:00:00Z",
              "futureExperimentalObject": { "foo": [1, 2, 3] }
            }
        """.trimIndent()
        assertEquals(
            BackupParseResult.Failure(BackupValidationError.UnsupportedSchemaVersion(99, 1)),
            BackupSerializer.deserializeAndValidate(futureSchemaJson, today),
        )
    }

    @Test
    fun rejectsSemanticErrorsInBackupPayload_E20() {
        val futureDateJson = BackupSerializer.serialize(
            BackupPayload(
                exportedAt = exportedAt,
                episodes = listOf(PeriodEpisode(id = 1L, startDate = LocalDate.of(2099, 1, 1), endDate = LocalDate.of(2099, 1, 4))),
            ),
        )
        assertEquals(
            BackupParseResult.Failure(BackupValidationError.FutureDate(LocalDate.of(2099, 1, 1))),
            BackupSerializer.deserializeAndValidate(futureDateJson, today),
        )

        val invertedRangeJson = BackupSerializer.serialize(
            BackupPayload(
                exportedAt = exportedAt,
                episodes = listOf(PeriodEpisode(id = 1L, startDate = LocalDate.of(2026, 5, 5), endDate = LocalDate.of(2026, 5, 2))),
            ),
        )
        assertEquals(
            BackupParseResult.Failure(
                BackupValidationError.InvalidDateRange(LocalDate.of(2026, 5, 5), LocalDate.of(2026, 5, 2)),
            ),
            BackupSerializer.deserializeAndValidate(invertedRangeJson, today),
        )

        val badBbtJson = BackupSerializer.serialize(
            BackupPayload(
                exportedAt = exportedAt,
                dailyLogs = listOf(DailyLog(date = LocalDate.of(2026, 5, 10), bbtCelsius = 99.9)),
            ),
        )
        assertEquals(
            BackupParseResult.Failure(BackupValidationError.InvalidBbt(LocalDate.of(2026, 5, 10), 99.9)),
            BackupSerializer.deserializeAndValidate(badBbtJson, today),
        )

        val longNoteJson = BackupSerializer.serialize(
            BackupPayload(
                exportedAt = exportedAt,
                dailyLogs = listOf(
                    DailyLog(
                        date = LocalDate.of(2026, 5, 10),
                        note = "x".repeat(CycleDefaults.MAX_NOTE_LENGTH + 1),
                    ),
                ),
            ),
        )
        assertEquals(
            BackupParseResult.Failure(
                BackupValidationError.NoteTooLong(LocalDate.of(2026, 5, 10), CycleDefaults.MAX_NOTE_LENGTH + 1),
            ),
            BackupSerializer.deserializeAndValidate(longNoteJson, today),
        )

        val badSettingsJson = BackupSerializer.serialize(
            BackupPayload(
                exportedAt = exportedAt,
                settings = UserSettings(defaultCycleLengthDays = 90),
            ),
        )
        val badSettingsResult = BackupSerializer.deserializeAndValidate(badSettingsJson, today)
        assertTrue(badSettingsResult is BackupParseResult.Failure && badSettingsResult.error is BackupValidationError.InvalidBounds)
    }

    @Test
    fun rejectsInvalidIsoDateTimeAndInstantWithoutThrowing_E20() {
        val badInputs = listOf(
            """{"schemaVersion":1,"exportedAt":"2026-01-01T00:00:00Z","episodes":[{"startDate":"2026-02-30"}]}""",
            """{"schemaVersion":1,"exportedAt":"2026-01-01T00:00:00Z","dailyLogs":[{"date":"not-a-date"}]}""",
            """{"schemaVersion":1,"exportedAt":"2026-01-01T00:00:00Z","dailyLogs":[{"date":"2026-01-01","bbtTime":"25:99"}]}""",
            """{"schemaVersion":1,"exportedAt":"not-an-instant"}""",
        )

        for (raw in badInputs) {
            val result = BackupSerializer.deserializeAndValidate(raw, today)
            assertTrue(
                "Expected MalformedJson for input: $raw, got $result",
                result is BackupParseResult.Failure && result.error is BackupValidationError.MalformedJson,
            )
        }
    }

    @Test
    fun validatesReminderHoursAndMinutesBounds_E20() {
        val invalidReminderJsonPayloads = listOf(
            """{"schemaVersion":1,"exportedAt":"2026-01-01T00:00:00Z","settings":{"reminderSettings":{"periodReminderHour":25}}}""",
            """{"schemaVersion":1,"exportedAt":"2026-01-01T00:00:00Z","settings":{"reminderSettings":{"periodReminderHour":-1}}}""",
            """{"schemaVersion":1,"exportedAt":"2026-01-01T00:00:00Z","settings":{"reminderSettings":{"periodReminderMinute":60}}}""",
            """{"schemaVersion":1,"exportedAt":"2026-01-01T00:00:00Z","settings":{"reminderSettings":{"fertilityReminderHour":24}}}""",
            """{"schemaVersion":1,"exportedAt":"2026-01-01T00:00:00Z","settings":{"reminderSettings":{"fertilityReminderMinute":-1}}}""",
            """{"schemaVersion":1,"exportedAt":"2026-01-01T00:00:00Z","settings":{"reminderSettings":{"dailyReminderHour":99}}}""",
            """{"schemaVersion":1,"exportedAt":"2026-01-01T00:00:00Z","settings":{"reminderSettings":{"dailyReminderMinute":60}}}""",
        )

        for (raw in invalidReminderJsonPayloads) {
            val result = BackupSerializer.deserializeAndValidate(raw, today)
            assertTrue(
                "Expected InvalidBounds for input: $raw, got $result",
                result is BackupParseResult.Failure && result.error is BackupValidationError.InvalidBounds,
            )
        }

        val validBoundaryJson = """
            {
              "schemaVersion": 1,
              "exportedAt": "2026-01-01T00:00:00Z",
              "settings": {
                "reminderSettings": {
                  "periodReminderHour": 0,
                  "periodReminderMinute": 0,
                  "fertilityReminderHour": 23,
                  "fertilityReminderMinute": 59,
                  "dailyReminderHour": 12,
                  "dailyReminderMinute": 30
                }
              }
            }
        """.trimIndent()
        val validResult = BackupSerializer.deserializeAndValidate(validBoundaryJson, today)
        assertTrue(validResult is BackupParseResult.Success)
    }
}
