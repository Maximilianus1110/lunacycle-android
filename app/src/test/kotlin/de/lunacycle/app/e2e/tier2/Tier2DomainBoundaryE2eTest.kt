package de.lunacycle.app.e2e.tier2

import de.lunacycle.app.e2e.harness.FakeClockProvider
import de.lunacycle.core.domain.backup.BackupParseResult
import de.lunacycle.core.domain.backup.BackupPayload
import de.lunacycle.core.domain.backup.BackupSerializer
import de.lunacycle.core.domain.backup.BackupValidationError
import de.lunacycle.core.domain.engine.BbtParseResult
import de.lunacycle.core.domain.engine.BbtValidationError
import de.lunacycle.core.domain.engine.CycleCalculator
import de.lunacycle.core.domain.engine.DateValidator
import de.lunacycle.core.domain.engine.PredictionEngine
import de.lunacycle.core.domain.engine.ValidationError
import de.lunacycle.core.domain.engine.ValidationResult
import de.lunacycle.core.domain.model.ConfidenceLevel
import de.lunacycle.core.domain.model.CycleDefaults
import de.lunacycle.core.domain.model.CyclePhase
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.FlowIntensity
import de.lunacycle.core.domain.model.PeriodEpisode
import de.lunacycle.core.domain.model.RegularityStatus
import de.lunacycle.core.domain.model.ReminderSettings
import de.lunacycle.core.domain.model.TemperatureUnit
import de.lunacycle.core.domain.model.UserSettings
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tier 2 M2 opaque-box boundary E2E tests covering negative backup fixtures & validation errors (E20),
 * DST & timezone transitions (E01-E02), spotting vs flow (E04), separation gap normalization (E05),
 * backdated episode sorting (E06), future date rejection (E07), long bleeding cap (E08),
 * cold start (E09), all-outlier cohort (E11), short-cycle ovulation clamp (E12), and BBT bounds/°F (E13-E14).
 */
class Tier2DomainBoundaryE2eTest {

    private val referenceToday = LocalDate.of(2026, 5, 15)
    private val calculator = CycleCalculator()
    private val predictionEngine = PredictionEngine(calculator)

    // --- E20: Negative backup fixtures & BackupSerializer validation boundaries ---

    @Test
    fun negativeBackupFixturesAreRejectedAtomicallyWithExpectedValidationErrors() {
        val corrupted = BackupSerializer.deserializeAndValidate(
            readFixtureText("corrupted_backup.json"),
            referenceToday,
        )
        assertTrue(
            "Expected MalformedJson for corrupted_backup.json, got $corrupted",
            corrupted is BackupParseResult.Failure && corrupted.error is BackupValidationError.MalformedJson,
        )

        val nonJson = BackupSerializer.deserializeAndValidate(
            readFixtureText("non_json_payload.txt"),
            referenceToday,
        )
        assertTrue(
            "Expected MalformedJson for non_json_payload.txt, got $nonJson",
            nonJson is BackupParseResult.Failure && nonJson.error is BackupValidationError.MalformedJson,
        )

        val legacy = BackupSerializer.deserializeAndValidate(
            readFixtureText("legacy_unsupported_schema.json"),
            referenceToday,
        )
        assertEquals(
            BackupParseResult.Failure(
                BackupValidationError.UnsupportedSchemaVersion(foundVersion = 99, supportedVersion = 1),
            ),
            legacy,
        )

        val wrongTypes = BackupSerializer.deserializeAndValidate(
            readFixtureText("wrong_types_backup.json"),
            referenceToday,
        )
        assertEquals(
            BackupParseResult.Failure(
                BackupValidationError.InvalidDateRange(
                    startDate = LocalDate.of(2026, 5, 10),
                    endDate = LocalDate.of(2026, 5, 5),
                ),
            ),
            wrongTypes,
        )
    }

    @Test
    fun backupSerializerRejectsBlankFutureDateInvalidBbtNoteTooLongAndOutOfBoundsSettings() {
        val blankResult = BackupSerializer.deserializeAndValidate("   \n\t ", referenceToday)
        assertEquals(BackupParseResult.Failure(BackupValidationError.EmptyInput), blankResult)

        val exportedAt = Instant.parse("2026-05-15T09:00:00Z")

        val futureEpisodePayload = BackupPayload(
            exportedAt = exportedAt,
            episodes = listOf(PeriodEpisode(id = 1, startDate = referenceToday.plusDays(1))),
        )
        val futureEpisodeResult = BackupSerializer.deserializeAndValidate(
            BackupSerializer.serialize(futureEpisodePayload),
            referenceToday,
        )
        assertEquals(
            BackupParseResult.Failure(BackupValidationError.FutureDate(referenceToday.plusDays(1))),
            futureEpisodeResult,
        )

        val futureLogPayload = BackupPayload(
            exportedAt = exportedAt,
            dailyLogs = listOf(DailyLog(date = referenceToday.plusDays(2), note = "future")),
        )
        val futureLogResult = BackupSerializer.deserializeAndValidate(
            BackupSerializer.serialize(futureLogPayload),
            referenceToday,
        )
        assertEquals(
            BackupParseResult.Failure(BackupValidationError.FutureDate(referenceToday.plusDays(2))),
            futureLogResult,
        )

        val invalidBbtPayload = BackupPayload(
            exportedAt = exportedAt,
            dailyLogs = listOf(DailyLog(date = referenceToday, bbtCelsius = 42.50)),
        )
        val invalidBbtResult = BackupSerializer.deserializeAndValidate(
            BackupSerializer.serialize(invalidBbtPayload),
            referenceToday,
        )
        assertEquals(
            BackupParseResult.Failure(BackupValidationError.InvalidBbt(referenceToday, 42.50)),
            invalidBbtResult,
        )

        val longNotePayload = BackupPayload(
            exportedAt = exportedAt,
            dailyLogs = listOf(DailyLog(date = referenceToday, note = "x".repeat(2001))),
        )
        val longNoteResult = BackupSerializer.deserializeAndValidate(
            BackupSerializer.serialize(longNotePayload),
            referenceToday,
        )
        assertEquals(
            BackupParseResult.Failure(BackupValidationError.NoteTooLong(referenceToday, 2001)),
            longNoteResult,
        )

        val invalidCycleSettingPayload = BackupPayload(
            exportedAt = exportedAt,
            settings = UserSettings(defaultCycleLengthDays = 10),
        )
        val invalidCycleResult = BackupSerializer.deserializeAndValidate(
            BackupSerializer.serialize(invalidCycleSettingPayload),
            referenceToday,
        )
        assertTrue(
            invalidCycleResult is BackupParseResult.Failure &&
                invalidCycleResult.error is BackupValidationError.InvalidBounds &&
                (invalidCycleResult.error as BackupValidationError.InvalidBounds).field == "defaultCycleLengthDays",
        )

        val invalidReminderHourPayload = BackupPayload(
            exportedAt = exportedAt,
            settings = UserSettings(reminderSettings = ReminderSettings(dailyReminderHour = 25)),
        )
        val invalidHourResult = BackupSerializer.deserializeAndValidate(
            BackupSerializer.serialize(invalidReminderHourPayload),
            referenceToday,
        )
        assertTrue(
            invalidHourResult is BackupParseResult.Failure &&
                invalidHourResult.error is BackupValidationError.InvalidBounds &&
                (invalidHourResult.error as BackupValidationError.InvalidBounds).field == "dailyReminderHour",
        )
    }

    // --- E01 & E02: DST & Timezone travel cycle-day consistency ---

    @Test
    fun dstSpringForwardAndFallBackTransitionsProduceZeroOffByOneCycleDayDrift() {
        val clock = FakeClockProvider(
            initialDate = LocalDate.of(2026, 3, 28),
            initialZoneId = ZoneId.of("Europe/Berlin"),
            initialTime = LocalTime.of(10, 0),
        )
        val springEpisodes = listOf(
            PeriodEpisode(
                id = 1,
                startDate = LocalDate.of(2026, 3, 20),
                endDate = LocalDate.of(2026, 3, 24),
            ),
        )

        // 2026-03-28 -> Cycle Day 9; 2026-03-29 (23h DST day) -> Day 10; 2026-03-30 -> Day 11
        val dayBeforeDst = predictionEngine.predict(springEpisodes, today = clock.today())
        assertEquals(9, dayBeforeDst.currentCycleDay)

        clock.advanceDays(1)
        assertEquals(LocalDate.of(2026, 3, 29), clock.today())
        val onSpringDst = predictionEngine.predict(springEpisodes, today = clock.today())
        assertEquals(10, onSpringDst.currentCycleDay)

        clock.advanceDays(1)
        assertEquals(LocalDate.of(2026, 3, 30), clock.today())
        val afterSpringDst = predictionEngine.predict(springEpisodes, today = clock.today())
        assertEquals(11, afterSpringDst.currentCycleDay)

        // Fall-back DST: 2026-10-25 is a 25h day in Europe/Berlin
        clock.setToday(LocalDate.of(2026, 10, 24), LocalTime.of(10, 0))
        val autumnEpisodes = listOf(
            PeriodEpisode(
                id = 2,
                startDate = LocalDate.of(2026, 10, 15),
                endDate = LocalDate.of(2026, 10, 19),
            ),
        )
        assertEquals(10, predictionEngine.predict(autumnEpisodes, today = clock.today()).currentCycleDay)
        clock.advanceDays(1)
        assertEquals(LocalDate.of(2026, 10, 25), clock.today())
        assertEquals(11, predictionEngine.predict(autumnEpisodes, today = clock.today()).currentCycleDay)
        clock.advanceDays(1)
        assertEquals(LocalDate.of(2026, 10, 26), clock.today())
        assertEquals(12, predictionEngine.predict(autumnEpisodes, today = clock.today()).currentCycleDay)
    }

    @Test
    fun timezoneTravelFromBerlinToNewYorkDerivesCycleDayFromLocalDateWithoutShiftingStoredEpisodes() {
        val clock = FakeClockProvider(
            instant = Instant.parse("2026-05-15T02:00:00Z"),
            zoneId = ZoneId.of("Europe/Berlin"),
        )
        val episodes = listOf(
            PeriodEpisode(
                id = 1,
                startDate = LocalDate.of(2026, 5, 1),
                endDate = LocalDate.of(2026, 5, 5),
            ),
        )

        // In Europe/Berlin (UTC+2), 02:00Z is 04:00 on 2026-05-15 -> Cycle Day 15
        assertEquals(LocalDate.of(2026, 5, 15), clock.today())
        val berlinPred = predictionEngine.predict(episodes, today = clock.today())
        assertEquals(15, berlinPred.currentCycleDay)
        assertEquals(LocalDate.of(2026, 5, 1), berlinPred.currentCycle?.startDate)

        // Travel to America/New_York (UTC-4): same instant is 22:00 on 2026-05-14 -> Cycle Day 14
        clock.setZoneId(ZoneId.of("America/New_York"))
        assertEquals(LocalDate.of(2026, 5, 14), clock.today())
        val nyPred = predictionEngine.predict(episodes, today = clock.today())
        assertEquals(14, nyPred.currentCycleDay)
        // Stored LocalDate episode boundary stays pinned to 2026-05-01..2026-05-05
        assertEquals(LocalDate.of(2026, 5, 1), nyPred.currentCycle?.startDate)
        assertEquals(LocalDate.of(2026, 5, 5), nyPred.currentCycle?.periodEndDate)
    }

    // --- E04, E05, E06, E07, E08 ---

    @Test
    fun spottingDoesNotStartPeriodEpisodeWhereasMenstrualFlowDoes() {
        assertFalse(calculator.isMenstrualFlow(FlowIntensity.SPOTTING))
        assertTrue(calculator.isMenstrualFlow(FlowIntensity.LIGHT))
        assertTrue(calculator.isMenstrualFlow(FlowIntensity.MEDIUM))
        assertTrue(calculator.isMenstrualFlow(FlowIntensity.HEAVY))

        val afterSpotting = calculator.applyDailyLogFlow(
            existingEpisodes = emptyList(),
            date = LocalDate.of(2026, 5, 10),
            flow = FlowIntensity.SPOTTING,
            today = referenceToday,
        )
        assertTrue("Spotting must not create a PeriodEpisode", afterSpotting.isEmpty())

        val afterMedium = calculator.applyDailyLogFlow(
            existingEpisodes = afterSpotting,
            date = LocalDate.of(2026, 5, 11),
            flow = FlowIntensity.MEDIUM,
            today = referenceToday,
        )
        assertEquals(1, afterMedium.size)
        assertEquals(LocalDate.of(2026, 5, 11), afterMedium.first().startDate)
    }

    @Test
    fun episodesWithinTenDaySeparationGapGroupIntoSameCycle() {
        val groupedEpisodes = listOf(
            PeriodEpisode(id = 1, startDate = LocalDate.of(2026, 5, 1), endDate = LocalDate.of(2026, 5, 3)),
            PeriodEpisode(id = 2, startDate = LocalDate.of(2026, 5, 6), endDate = LocalDate.of(2026, 5, 8)),
        )
        val groupedCycles = calculator.buildCycles(groupedEpisodes, referenceToday)
        assertEquals(
            "Gap of 5 days (< ${CycleDefaults.MIN_CYCLE_SEPARATION_DAYS}d) must group into 1 cycle",
            1,
            groupedCycles.size,
        )
        assertEquals(LocalDate.of(2026, 5, 1), groupedCycles.first().startDate)
        assertEquals(LocalDate.of(2026, 5, 8), groupedCycles.first().periodEndDate)

        val separateEpisodes = listOf(
            PeriodEpisode(id = 3, startDate = LocalDate.of(2026, 4, 1), endDate = LocalDate.of(2026, 4, 5)),
            PeriodEpisode(id = 4, startDate = LocalDate.of(2026, 4, 12), endDate = LocalDate.of(2026, 4, 15)),
        )
        val separateCycles = calculator.buildCycles(separateEpisodes, referenceToday)
        assertEquals(2, separateCycles.size)
    }

    @Test
    fun backdatedEpisodeTriggersChronologicalResortAndRecalculatesCycleLengths() {
        val unsortedWithBackdated = listOf(
            PeriodEpisode(id = 10, startDate = LocalDate.of(2026, 5, 1), endDate = LocalDate.of(2026, 5, 5)),
            PeriodEpisode(id = 11, startDate = LocalDate.of(2026, 3, 6), endDate = LocalDate.of(2026, 3, 10)),
            PeriodEpisode(id = 12, startDate = LocalDate.of(2026, 4, 3), endDate = LocalDate.of(2026, 4, 7)),
        )
        val cycles = calculator.buildCycles(unsortedWithBackdated, referenceToday)

        assertEquals(3, cycles.size)
        assertEquals(
            listOf(
                LocalDate.of(2026, 3, 6),
                LocalDate.of(2026, 4, 3),
                LocalDate.of(2026, 5, 1),
            ),
            cycles.map { it.startDate },
        )
        assertEquals(listOf(1, 2, 3), cycles.map { it.cycleIndex })
        assertEquals(28, cycles[0].cycleLengthDays)
        assertEquals(28, cycles[1].cycleLengthDays)
        assertEquals(null, cycles[2].cycleLengthDays)
    }

    @Test
    fun futureDatesAreRejectedByDateValidatorAndIgnoredByBatchReconciler() {
        val tomorrow = referenceToday.plusDays(1)
        assertTrue(DateValidator.isFutureDate(tomorrow, referenceToday))
        assertEquals(
            ValidationResult.Invalid(ValidationError.FUTURE_DATE),
            DateValidator.validateNotFuture(tomorrow, referenceToday),
        )
        assertEquals(
            ValidationResult.Invalid(ValidationError.FUTURE_START_DATE),
            DateValidator.validatePeriodRange(tomorrow, tomorrow.plusDays(2), referenceToday),
        )
        assertEquals(
            ValidationResult.Invalid(ValidationError.FUTURE_DATE),
            DateValidator.validateDailyLog(DailyLog(date = tomorrow, note = "future"), referenceToday),
        )

        val reconciled = calculator.reconcilePeriodDatesBatch(
            existingEpisodes = emptyList(),
            selectedPeriodDates = setOf(
                LocalDate.of(2026, 5, 14),
                LocalDate.of(2026, 5, 15),
                LocalDate.of(2026, 5, 16),
            ),
            rangeStart = LocalDate.of(2026, 5, 1),
            rangeEnd = LocalDate.of(2026, 5, 31),
            today = referenceToday,
        )
        assertEquals(1, reconciled.size)
        assertEquals(LocalDate.of(2026, 5, 14), reconciled.first().startDate)
        assertEquals(LocalDate.of(2026, 5, 15), reconciled.first().endDate)
    }

    @Test
    fun ongoingBleedingExceedingEightDaysTriggersWarningAndCapsActiveMenstruationDisplay() {
        val ongoingEpisodes = listOf(
            PeriodEpisode(id = 1, startDate = LocalDate.of(2026, 5, 1), endDate = null),
        )

        // Day 10 (May 10): > 8d -> warning active, still within 10-day display cap
        val day10Pred = predictionEngine.predict(
            episodes = ongoingEpisodes,
            today = LocalDate.of(2026, 5, 10),
        )
        assertTrue(day10Pred.longBleedingWarning)
        assertEquals(10, day10Pred.ongoingBleedingDays)
        assertEquals(CyclePhase.MENSTRUATION, day10Pred.currentPhase)

        // Day 12 (May 12): > 10d -> warning active, active menstruation display capped at 10 days
        val day12Pred = predictionEngine.predict(
            episodes = ongoingEpisodes,
            today = LocalDate.of(2026, 5, 12),
        )
        assertTrue(day12Pred.longBleedingWarning)
        assertEquals(12, day12Pred.ongoingBleedingDays)
        assertTrue(
            "Menstruation phase display must be capped after ${CycleDefaults.MAX_ACTIVE_MENSTRUATION_DISPLAY_DAYS}d",
            day12Pred.currentPhase != CyclePhase.MENSTRUATION,
        )
    }

    // --- E09, E11, E12 ---

    @Test
    fun coldStartWithZeroCompletedCyclesUsesBaselineConfidenceAndProfileDefaults() {
        val settings = UserSettings(
            defaultCycleLengthDays = 30,
            defaultPeriodLengthDays = 4,
            defaultLutealPhaseDays = 13,
        )

        val emptyPred = predictionEngine.predict(
            episodes = emptyList(),
            settings = settings,
            today = referenceToday,
        )
        assertFalse(emptyPred.hasPeriodData)
        assertEquals(ConfidenceLevel.BASELINE, emptyPred.confidenceLevel)
        assertEquals(RegularityStatus.INSUFFICIENT_DATA, emptyPred.regularityStatus)
        assertEquals(30, emptyPred.predictedCycleLength)
        assertEquals(4, emptyPred.predictedPeriodLength)

        val oneActivePred = predictionEngine.predict(
            episodes = listOf(
                PeriodEpisode(id = 1, startDate = LocalDate.of(2026, 5, 5), endDate = LocalDate.of(2026, 5, 8)),
            ),
            settings = settings,
            today = referenceToday,
        )
        assertTrue(oneActivePred.hasPeriodData)
        assertEquals(ConfidenceLevel.BASELINE, oneActivePred.confidenceLevel)
        assertEquals(RegularityStatus.INSUFFICIENT_DATA, oneActivePred.regularityStatus)
        assertEquals(LocalDate.of(2026, 6, 4), oneActivePred.nextPeriodStart)
    }

    @Test
    fun allOutlierCohortProducesValidNonNanPrediction() {
        // Completed cycle lengths: 50d, 52d, 51d (all > 45d outlier threshold)
        val episodes = listOf(
            PeriodEpisode(id = 1, startDate = LocalDate.of(2025, 11, 1), endDate = LocalDate.of(2025, 11, 5)),
            PeriodEpisode(id = 2, startDate = LocalDate.of(2025, 12, 21), endDate = LocalDate.of(2025, 12, 25)),
            PeriodEpisode(id = 3, startDate = LocalDate.of(2026, 2, 11), endDate = LocalDate.of(2026, 2, 15)),
            PeriodEpisode(id = 4, startDate = LocalDate.of(2026, 4, 3), endDate = LocalDate.of(2026, 4, 7)),
        )

        val pred = predictionEngine.predict(episodes = episodes, today = referenceToday)
        val completed = pred.analyzedCycles.filter { it.isCompleted }
        assertEquals(listOf(50, 52, 51), completed.map { it.cycleLengthDays })
        assertTrue(completed.all { it.isOutlier })
        assertTrue(pred.predictedCycleLength in CycleDefaults.MIN_CYCLE_LENGTH_DAYS..CycleDefaults.MAX_CYCLE_LENGTH_DAYS)
        assertNotNull(pred.nextPeriodStart)
        pred.statistics.standardDeviationDays?.let { sd ->
            assertFalse("SD must not be NaN", sd.isNaN())
            assertTrue("SD must be finite", sd.isFinite())
        }
        pred.statistics.averageCycleLength?.let { avg ->
            assertFalse("Average must not be NaN", avg.isNaN())
        }
    }

    @Test
    fun short16DayCycleWith14DayLutealClampsOvulationAfterPeriodEnd() {
        // 16d completed cycles with 5d period and 14d luteal -> unclamped ovulation would be start + 2 (inside period)
        val episodes = listOf(
            PeriodEpisode(id = 1, startDate = LocalDate.of(2026, 3, 29), endDate = LocalDate.of(2026, 4, 2)),
            PeriodEpisode(id = 2, startDate = LocalDate.of(2026, 4, 14), endDate = LocalDate.of(2026, 4, 18)),
            PeriodEpisode(id = 3, startDate = LocalDate.of(2026, 4, 30), endDate = LocalDate.of(2026, 5, 4)),
        )
        val settings = UserSettings(defaultLutealPhaseDays = 14)

        val pred = predictionEngine.predict(
            episodes = episodes,
            settings = settings,
            today = referenceToday,
        )

        assertEquals(16, pred.predictedCycleLength)
        val currentStart = LocalDate.of(2026, 4, 30)
        val minExpectedOvulation = currentStart.plusDays(5) // cycleStart + periodLength
        assertNotNull(pred.ovulationDate)
        assertFalse(
            "Ovulation (${pred.ovulationDate}) must clamp >= cycleStart + periodLength ($minExpectedOvulation)",
            pred.ovulationDate!!.isBefore(minExpectedOvulation),
        )
        assertTrue(pred.ovulationDate!!.isBefore(pred.nextPeriodStart!!))
    }

    // --- E13 & E14: BBT parsing & Celsius/Fahrenheit conversions ---

    @Test
    fun bbtParsingAndCelsiusFahrenheitBoundsEnforceExactValidationAndConversion() {
        assertEquals(BbtParseResult.Empty, DateValidator.parseAndValidateBbt("   ", TemperatureUnit.CELSIUS))

        assertEquals(
            BbtParseResult.Valid(celsius = 36.45, displayValue = 36.45),
            DateValidator.parseAndValidateBbt("36.45", TemperatureUnit.CELSIUS),
        )
        assertEquals(
            BbtParseResult.Valid(celsius = 36.45, displayValue = 36.45),
            DateValidator.parseAndValidateBbt("36,45", TemperatureUnit.CELSIUS),
        )
        assertEquals(
            BbtParseResult.Valid(celsius = 34.00, displayValue = 34.00),
            DateValidator.parseAndValidateBbt("34.00", TemperatureUnit.CELSIUS),
        )
        assertEquals(
            BbtParseResult.Valid(celsius = 42.00, displayValue = 42.00),
            DateValidator.parseAndValidateBbt("42.00", TemperatureUnit.CELSIUS),
        )

        assertEquals(
            BbtParseResult.Invalid(BbtValidationError.MALFORMED_FORMAT),
            DateValidator.parseAndValidateBbt("36..5", TemperatureUnit.CELSIUS),
        )
        assertEquals(
            BbtParseResult.Invalid(BbtValidationError.TOO_MANY_DECIMALS),
            DateValidator.parseAndValidateBbt("36.456", TemperatureUnit.CELSIUS),
        )
        assertEquals(
            BbtParseResult.Invalid(BbtValidationError.OUT_OF_RANGE_CELSIUS),
            DateValidator.parseAndValidateBbt("33.99", TemperatureUnit.CELSIUS),
        )
        assertEquals(
            BbtParseResult.Invalid(BbtValidationError.OUT_OF_RANGE_CELSIUS),
            DateValidator.parseAndValidateBbt("42.01", TemperatureUnit.CELSIUS),
        )

        // Fahrenheit conversion & bounds [93.0..107.6]
        assertEquals(97.61, DateValidator.celsiusToFahrenheit(36.45), 0.001)
        assertEquals(36.45, DateValidator.fahrenheitToCelsius(97.61), 0.001)

        val validLowF = DateValidator.parseAndValidateBbt("93.0", TemperatureUnit.FAHRENHEIT)
        assertTrue(validLowF is BbtParseResult.Valid)
        assertTrue(DateValidator.isValidCanonicalBbtCelsius((validLowF as BbtParseResult.Valid).celsius))

        val validHighF = DateValidator.parseAndValidateBbt("107.6", TemperatureUnit.FAHRENHEIT)
        assertTrue(validHighF is BbtParseResult.Valid)
        assertTrue(DateValidator.isValidCanonicalBbtCelsius((validHighF as BbtParseResult.Valid).celsius))

        assertEquals(
            BbtParseResult.Invalid(BbtValidationError.OUT_OF_RANGE_FAHRENHEIT),
            DateValidator.parseAndValidateBbt("92.9", TemperatureUnit.FAHRENHEIT),
        )
        assertEquals(
            BbtParseResult.Invalid(BbtValidationError.OUT_OF_RANGE_FAHRENHEIT),
            DateValidator.parseAndValidateBbt("107.7", TemperatureUnit.FAHRENHEIT),
        )
    }

    private fun readFixtureText(fileName: String): String {
        val loader = checkNotNull(javaClass.classLoader) { "Expected non-null ClassLoader" }
        val path = "e2e/$fileName"
        val stream = loader.getResourceAsStream(path)
        assertNotNull("Missing E2E fixture on classpath: $path", stream)
        return stream!!.use { it.readBytes() }.decodeToString()
    }
}
