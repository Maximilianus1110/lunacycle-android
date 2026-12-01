package de.lunacycle.app.e2e.tier1

import de.lunacycle.app.e2e.harness.FakeClockProvider
import de.lunacycle.core.domain.backup.BackupParseResult
import de.lunacycle.core.domain.backup.BackupPayload
import de.lunacycle.core.domain.backup.BackupSerializer
import de.lunacycle.core.domain.engine.CycleCalculator
import de.lunacycle.core.domain.engine.PredictionEngine
import de.lunacycle.core.domain.model.AppLanguage
import de.lunacycle.core.domain.model.ConfidenceLevel
import de.lunacycle.core.domain.model.CyclePhase
import de.lunacycle.core.domain.model.RegularityStatus
import de.lunacycle.core.domain.model.Symptom
import de.lunacycle.core.domain.model.TrackingGoal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tier 1 M2 opaque-box E2E tests covering canonical JSON backup fixture loading,
 * BackupSerializer round-tripping, rolling predictions, outlier exclusion,
 * NFP/TTC ovulation confirmation with disturbed BBT filtering, and symptom/mood analytics.
 *
 * Covers F24-F27, F32-F35, F39, F49, F50, E10, E11.
 */
class Tier1DomainPredictionAndBackupE2eTest {

    private val referenceToday = LocalDate.of(2026, 5, 15)
    private val clock = FakeClockProvider(initialDate = referenceToday)
    private val calculator = CycleCalculator()
    private val predictionEngine = PredictionEngine(calculator)

    @Test
    fun allNineCanonicalE2eFixturesExistAndLoadFromClasspath() {
        val expectedFixtures = listOf(
            "valid_regular_cycles_v1.json",
            "valid_irregular_outlier_v1.json",
            "valid_nfp_ttc_cycle_v1.json",
            "merge_patch_cycles_v1.json",
            "corrupted_backup.json",
            "non_json_payload.txt",
            "legacy_unsupported_schema.json",
            "wrong_types_backup.json",
            "expected_doctor_export_de.csv",
        )

        expectedFixtures.forEach { fileName ->
            val bytes = readFixtureBytes(fileName)
            assertTrue("Expected non-empty fixture $fileName", bytes.isNotEmpty())
        }

        val csvBytes = readFixtureBytes("expected_doctor_export_de.csv")
        assertTrue(csvBytes.size >= 3)
        assertEquals(0xEF.toByte(), csvBytes[0])
        assertEquals(0xBB.toByte(), csvBytes[1])
        assertEquals(0xBF.toByte(), csvBytes[2])
    }

    @Test
    fun allFourPositiveJsonFixturesDeserializeValidateAndRoundTripCleanly() {
        val positiveFixtures = listOf(
            "valid_regular_cycles_v1.json",
            "valid_irregular_outlier_v1.json",
            "valid_nfp_ttc_cycle_v1.json",
            "merge_patch_cycles_v1.json",
        )

        positiveFixtures.forEach { fileName ->
            val raw = readFixtureText(fileName)
            val parsed = BackupSerializer.deserializeAndValidate(raw, clock.today())
            assertTrue(
                "Expected $fileName to deserialize cleanly, got $parsed",
                parsed is BackupParseResult.Success,
            )
            val payload = (parsed as BackupParseResult.Success).payload
            assertEquals(BackupSerializer.CURRENT_SCHEMA_VERSION, payload.schemaVersion)

            val reSerialized = BackupSerializer.serialize(payload)
            val reParsed = BackupSerializer.deserializeAndValidate(reSerialized, clock.today())
            assertTrue(
                "Expected re-serialized $fileName to deserialize cleanly, got $reParsed",
                reParsed is BackupParseResult.Success,
            )
            assertEquals(payload, (reParsed as BackupParseResult.Success).payload)
        }
    }

    @Test
    fun regularCyclesFixtureProducesHighConfidence28DayPredictionAndPhaseStats() {
        val payload = parsePositiveFixture("valid_regular_cycles_v1.json")
        assertTrue(payload.settings.onboardingCompleted)
        assertTrue(payload.settings.disclaimerAccepted)
        assertEquals(TrackingGoal.GENERAL_CYCLE, payload.settings.trackingGoal)
        assertEquals(AppLanguage.GERMAN, payload.settings.appLanguage)

        val prediction = predictionEngine.predict(
            episodes = payload.episodes,
            dailyLogs = payload.dailyLogs,
            settings = payload.settings,
            today = clock.today(),
        )

        assertTrue(prediction.hasPeriodData)
        assertEquals(28, prediction.predictedCycleLength)
        assertEquals(5, prediction.predictedPeriodLength)
        assertEquals(RegularityStatus.REGULAR, prediction.regularityStatus)
        assertEquals(ConfidenceLevel.HIGH, prediction.confidenceLevel)
        assertEquals(5, prediction.analyzedCycles.size)
        assertEquals(4, prediction.analyzedCycles.count { it.isCompleted })
        assertTrue(prediction.analyzedCycles.none { it.isOutlier })
        assertFalse(prediction.isOverdue)
        assertEquals(0, prediction.daysOverdue)
        assertEquals(LocalDate.of(2026, 5, 29), prediction.nextPeriodStart)
        assertEquals(14, prediction.daysUntilNextPeriod)
        assertEquals(15, prediction.currentCycleDay)
        assertEquals(LocalDate.of(2026, 5, 15), prediction.ovulationDate)
        assertEquals(LocalDate.of(2026, 5, 10), prediction.fertileWindowStart)
        assertEquals(LocalDate.of(2026, 5, 16), prediction.fertileWindowEnd)
        assertEquals(CyclePhase.OVULATION, prediction.currentPhase)

        val stats = prediction.statistics
        assertEquals(4, stats.completedCycleCount)
        assertEquals(28.0, stats.averageCycleLength!!, 0.01)
        assertEquals(5.0, stats.averagePeriodLength!!, 0.01)
        assertEquals(0.0, stats.standardDeviationDays!!, 0.01)
        assertEquals(payload.dailyLogs.size, stats.totalDailyLogsCount)

        // F39: Symptom & mood overall and per-phase frequencies
        assertTrue(stats.symptomFrequencies.isNotEmpty())
        val crampsFreq = stats.symptomFrequencies.first { it.symptom == Symptom.CRAMPS }
        assertEquals(6, crampsFreq.count)
        assertEquals(6, stats.symptomByPhase[CyclePhase.MENSTRUATION]?.get(Symptom.CRAMPS))
        assertTrue(stats.moodFrequencies.isNotEmpty())
        assertTrue(stats.moodByPhase[CyclePhase.MENSTRUATION]?.isNotEmpty() == true)
        assertTrue(stats.moodByPhase[CyclePhase.LUTEAL]?.isNotEmpty() == true)
    }

    @Test
    fun irregularOutlierFixtureFlags75DayOutlierExcludesFromRollingAverageAndReportsOverdue() {
        val payload = parsePositiveFixture("valid_irregular_outlier_v1.json")

        val prediction = predictionEngine.predict(
            episodes = payload.episodes,
            dailyLogs = payload.dailyLogs,
            settings = payload.settings,
            today = clock.today(),
        )

        assertTrue(prediction.hasPeriodData)
        assertEquals(5, prediction.analyzedCycles.size)

        val completedCycles = prediction.analyzedCycles.filter { it.isCompleted }
        assertEquals(listOf(29, 28, 75, 30), completedCycles.map { it.cycleLengthDays })

        val outlierCycle = completedCycles.first { it.cycleLengthDays == 75 }
        assertTrue("Expected 75d cycle to be flagged as outlier", outlierCycle.isOutlier)
        assertEquals(
            0,
            completedCycles.filter { it.cycleLengthDays != 75 }.count { it.isOutlier },
        )

        assertTrue(
            "Expected predictedCycleLength in 28..30 after excluding 75d outlier, got ${prediction.predictedCycleLength}",
            prediction.predictedCycleLength in 28..30,
        )
        assertEquals(RegularityStatus.IRREGULAR, prediction.regularityStatus)
        assertTrue(prediction.isOverdue)
        assertTrue(prediction.daysOverdue > 0)
        assertEquals(0, prediction.daysUntilNextPeriod)
        assertEquals(clock.today().plusDays(1), prediction.effectiveNextPeriodStart)
        assertTrue(prediction.projectedCycles.isNotEmpty())
        assertEquals(clock.today().plusDays(1), prediction.projectedCycles.first().startDate)
    }

    @Test
    fun nfpTtcFixtureConfirmsOvulationWithCoverlineUnaffectedByDisturbedFeverSpike() {
        val payload = parsePositiveFixture("valid_nfp_ttc_cycle_v1.json")
        assertEquals(TrackingGoal.TRYING_TO_CONCEIVE, payload.settings.trackingGoal)
        assertTrue(payload.settings.showFertilityFields)

        val prediction = predictionEngine.predict(
            episodes = payload.episodes,
            dailyLogs = payload.dailyLogs,
            settings = payload.settings,
            today = clock.today(),
        )

        assertTrue("Expected 3-over-6 thermal shift + LH Peak to confirm ovulation", prediction.ovulationConfirmed)
        assertNotNull("Expected BBT coverline to be computed", prediction.bbtCoverlineCelsius)
        assertTrue(
            "Disturbed 38.40 fever spike must not inflate coverline (was ${prediction.bbtCoverlineCelsius})",
            prediction.bbtCoverlineCelsius!! <= 36.45,
        )
        assertEquals(36.40, prediction.bbtCoverlineCelsius!!, 0.01)

        val ovulationDate = prediction.ovulationDate
        assertNotNull(ovulationDate)
        assertNotNull(prediction.fertileWindowStart)
        assertNotNull(prediction.fertileWindowEnd)
        assertFalse(ovulationDate!!.isBefore(prediction.fertileWindowStart!!))
        assertFalse(ovulationDate.isAfter(prediction.fertileWindowEnd!!))
        assertEquals(LocalDate.of(2026, 5, 12), ovulationDate)

        // Contrast check: if the 38.40 spike were not marked disturbed, coverline would break thermal confirmation
        val undisturbedFeverLogs = payload.dailyLogs.map { log ->
            if (log.date == LocalDate.of(2026, 5, 10)) log.copy(bbtDisturbed = false) else log
        }
        val corruptedPrediction = predictionEngine.predict(
            episodes = payload.episodes,
            dailyLogs = undisturbedFeverLogs,
            settings = payload.settings,
            today = clock.today(),
        )
        assertFalse(
            "Undisturbed 38.40 spike should prevent false BBT thermal shift confirmation",
            corruptedPrediction.bbtCoverlineCelsius != null && corruptedPrediction.bbtCoverlineCelsius!! <= 36.45,
        )
    }

    @Test
    fun mergePatchFixtureProvidesHistoricalCycleAndOverlappingLogForMergeTesting() {
        val regularPayload = parsePositiveFixture("valid_regular_cycles_v1.json")
        val patchPayload = parsePositiveFixture("merge_patch_cycles_v1.json")

        assertEquals(1, patchPayload.episodes.size)
        assertEquals(LocalDate.of(2025, 11, 1), patchPayload.episodes.first().startDate)
        assertEquals(LocalDate.of(2025, 11, 5), patchPayload.episodes.first().endDate)

        val regularLogDates = regularPayload.dailyLogs.map { it.date }.toSet()
        val patchLogDates = patchPayload.dailyLogs.map { it.date }.toSet()
        assertTrue(
            "Expected overlapping DailyLog date 2026-05-01 in merge_patch_cycles_v1.json",
            LocalDate.of(2026, 5, 1) in regularLogDates && LocalDate.of(2026, 5, 1) in patchLogDates,
        )
        assertTrue(
            "Expected additional DailyLog date 2026-05-02 in merge_patch_cycles_v1.json",
            LocalDate.of(2026, 5, 2) in patchLogDates,
        )

        val mergedEpisodes = regularPayload.episodes + patchPayload.episodes
        val mergedCycles = calculator.buildCycles(mergedEpisodes, clock.today())
        assertEquals(6, mergedCycles.size)
        assertEquals(LocalDate.of(2025, 11, 1), mergedCycles.first().startDate)
        assertEquals(LocalDate.of(2026, 5, 1), mergedCycles.last().startDate)
    }

    private fun parsePositiveFixture(fileName: String): BackupPayload {
        val raw = readFixtureText(fileName)
        val result = BackupSerializer.deserializeAndValidate(raw, clock.today())
        assertTrue("Expected Success for $fileName, got $result", result is BackupParseResult.Success)
        return (result as BackupParseResult.Success).payload
    }

    private fun readFixtureBytes(fileName: String): ByteArray {
        val loader = checkNotNull(javaClass.classLoader) { "Expected non-null ClassLoader" }
        val path = "e2e/$fileName"
        val stream = loader.getResourceAsStream(path)
        assertNotNull("Missing E2E fixture on classpath: $path", stream)
        return stream!!.use { it.readBytes() }
    }

    private fun readFixtureText(fileName: String): String =
        readFixtureBytes(fileName).decodeToString()
}
