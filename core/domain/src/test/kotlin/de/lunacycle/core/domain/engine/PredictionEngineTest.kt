package de.lunacycle.core.domain.engine

import de.lunacycle.core.domain.model.ConfidenceLevel
import de.lunacycle.core.domain.model.CyclePhase
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.LhTestResult
import de.lunacycle.core.domain.model.Mood
import de.lunacycle.core.domain.model.PeriodEpisode
import de.lunacycle.core.domain.model.RegularityStatus
import de.lunacycle.core.domain.model.Symptom
import de.lunacycle.core.domain.model.UserSettings
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PredictionEngineTest {
    private val engine = PredictionEngine()

    private fun buildEpisodesFromCycleLengths(
        firstStart: LocalDate,
        lengths: List<Int>,
        periodLength: Int = 5,
        currentOngoing: Boolean = false,
    ): List<PeriodEpisode> {
        val episodes = mutableListOf<PeriodEpisode>()
        var cursor = firstStart
        lengths.forEachIndexed { idx, len ->
            episodes.add(
                PeriodEpisode(
                    id = (idx + 1).toLong(),
                    startDate = cursor,
                    endDate = cursor.plusDays((periodLength - 1).toLong()),
                ),
            )
            cursor = cursor.plusDays(len.toLong())
        }
        episodes.add(
            PeriodEpisode(
                id = (lengths.size + 1).toLong(),
                startDate = cursor,
                endDate = if (currentOngoing) null else cursor.plusDays((periodLength - 1).toLong()),
            ),
        )
        return episodes
    }

    @Test
    fun coldStartUsesProfileDefaultsAndBaselineConfidence_E09() {
        val today = LocalDate.of(2026, 5, 15)
        val settings = UserSettings(
            defaultCycleLengthDays = 30,
            defaultPeriodLengthDays = 4,
            defaultLutealPhaseDays = 13,
        )

        val emptyPrediction = engine.predict(
            episodes = emptyList(),
            dailyLogs = emptyList(),
            settings = settings,
            today = today,
        )

        assertFalse(emptyPrediction.hasPeriodData)
        assertEquals(30, emptyPrediction.predictedCycleLength)
        assertEquals(4, emptyPrediction.predictedPeriodLength)
        assertEquals(ConfidenceLevel.BASELINE, emptyPrediction.confidenceLevel)
        assertEquals(RegularityStatus.INSUFFICIENT_DATA, emptyPrediction.regularityStatus)
        assertNull(emptyPrediction.nextPeriodStart)
        assertTrue(emptyPrediction.projectedCycles.isEmpty())

        // With 1 episode (0 completed cycles) -> still BASELINE using profile defaults
        val oneEpisodePrediction = engine.predict(
            episodes = listOf(PeriodEpisode(id = 1L, startDate = LocalDate.of(2026, 5, 5), endDate = LocalDate.of(2026, 5, 8))),
            settings = settings,
            today = today,
        )
        assertTrue(oneEpisodePrediction.hasPeriodData)
        assertEquals(ConfidenceLevel.BASELINE, oneEpisodePrediction.confidenceLevel)
        assertEquals(11, oneEpisodePrediction.currentCycleDay)
        assertEquals(LocalDate.of(2026, 6, 4), oneEpisodePrediction.nextPeriodStart)
        assertEquals(6, oneEpisodePrediction.projectedCycles.size)
    }

    @Test
    fun weightedRollingAverageWeightsRecentCyclesHigher_F32() {
        val episodes = buildEpisodesFromCycleLengths(
            firstStart = LocalDate.of(2025, 10, 1),
            lengths = listOf(26, 27, 28, 29, 30, 30),
        )
        val currentStart = episodes.last().startDate
        val today = currentStart.plusDays(5)

        val prediction = engine.predict(episodes = episodes, today = today)

        // (26*1 + 27*2 + 28*3 + 29*4 + 30*5 + 30*6) / 21 = 610 / 21 = 29.0476 -> 29
        assertEquals(29, prediction.predictedCycleLength)
        assertEquals(currentStart.plusDays(29), prediction.nextPeriodStart)
        val ovDate = prediction.ovulationDate!!
        assertEquals(currentStart.plusDays(29 - 14), ovDate)
        assertEquals(ovDate.minusDays(5), prediction.fertileWindowStart)
        assertEquals(ovDate.plusDays(1), prediction.fertileWindowEnd)
    }

    @Test
    fun outlierCyclesAreFlaggedAndExcludedFromRollingAverage_F33() {
        val episodes = buildEpisodesFromCycleLengths(
            firstStart = LocalDate.of(2025, 10, 1),
            lengths = listOf(28, 29, 28, 52, 28, 29),
        )
        val today = episodes.last().startDate.plusDays(5)

        val prediction = engine.predict(episodes = episodes, today = today)

        val outlierCycles = prediction.analyzedCycles.filter { it.isOutlier }
        assertEquals(1, outlierCycles.size)
        assertEquals(52, outlierCycles.first().cycleLengthDays)
        // [28, 29, 28, 28, 29] weighted = (28+58+84+112+145)/15 = 427/15 = 28.47 -> 28
        assertEquals(28, prediction.predictedCycleLength)
        assertEquals(7, prediction.analyzedCycles.size) // kept in history

        // Median deviation (> +-10d when >= 4 completed cycles)
        val medianOutlierEpisodes = buildEpisodesFromCycleLengths(
            firstStart = LocalDate.of(2026, 1, 1),
            lengths = listOf(26, 27, 27, 40),
        )
        val medianPred = engine.predict(
            episodes = medianOutlierEpisodes,
            today = medianOutlierEpisodes.last().startDate.plusDays(4),
        )
        assertTrue(medianPred.analyzedCycles[3].isOutlier)
    }

    @Test
    fun allExtremeOutliersFallbackSafelyWithoutNaNOrDivisionByZero_E11() {
        val shortEpisodes = buildEpisodesFromCycleLengths(
            firstStart = LocalDate.of(2026, 3, 1),
            lengths = listOf(14, 15),
        )
        val shortPred = engine.predict(
            episodes = shortEpisodes,
            today = shortEpisodes.last().startDate.plusDays(3),
        )
        assertEquals(15, shortPred.predictedCycleLength)
        assertFalse(shortPred.standardDeviationDays!!.isNaN())

        val longEpisodes = buildEpisodesFromCycleLengths(
            firstStart = LocalDate.of(2025, 11, 1),
            lengths = listOf(65, 70),
        )
        val longPred = engine.predict(
            episodes = longEpisodes,
            today = longEpisodes.last().startDate.plusDays(3),
        )
        assertEquals(60, longPred.predictedCycleLength)
        assertFalse(longPred.standardDeviationDays!!.isNaN())
    }

    @Test
    fun regularityAndConfidenceCohortsMatchSdThresholds_F35() {
        // 1 completed -> INSUFFICIENT_DATA, LOW
        val oneDone = buildEpisodesFromCycleLengths(LocalDate.of(2026, 4, 1), listOf(28))
        val p1 = engine.predict(oneDone, today = oneDone.last().startDate.plusDays(2))
        assertEquals(RegularityStatus.INSUFFICIENT_DATA, p1.regularityStatus)
        assertEquals(ConfidenceLevel.LOW, p1.confidenceLevel)

        // SD <= 3 -> REGULAR, HIGH
        val regular = buildEpisodesFromCycleLengths(LocalDate.of(2026, 1, 1), listOf(28, 29, 28, 27))
        val pReg = engine.predict(regular, today = regular.last().startDate.plusDays(2))
        assertEquals(RegularityStatus.REGULAR, pReg.regularityStatus)
        assertEquals(ConfidenceLevel.HIGH, pReg.confidenceLevel)
        assertTrue(pReg.standardDeviationDays!! <= 3.0)

        // 3 < SD <= 7 -> SLIGHTLY_VARIABLE, MEDIUM (lengths 23, 33 -> SD = 5.0)
        val variable = buildEpisodesFromCycleLengths(LocalDate.of(2026, 1, 1), listOf(23, 33))
        val pVar = engine.predict(variable, today = variable.last().startDate.plusDays(2))
        assertEquals(RegularityStatus.SLIGHTLY_VARIABLE, pVar.regularityStatus)
        assertEquals(ConfidenceLevel.MEDIUM, pVar.confidenceLevel)

        // SD > 7 -> IRREGULAR, LOW (lengths 20, 40 -> SD = 10.0)
        val irregular = buildEpisodesFromCycleLengths(LocalDate.of(2026, 1, 1), listOf(20, 40))
        val pIrr = engine.predict(irregular, today = irregular.last().startDate.plusDays(2))
        assertEquals(RegularityStatus.IRREGULAR, pIrr.regularityStatus)
        assertEquals(ConfidenceLevel.LOW, pIrr.confidenceLevel)
        assertEquals(10, pIrr.uncertaintyDays)
    }

    @Test
    fun shortCycleClampsOvulationAfterPeriodAndInsideCycle_E12() {
        val episodes = buildEpisodesFromCycleLengths(
            firstStart = LocalDate.of(2026, 3, 1),
            lengths = listOf(16, 16, 16),
            periodLength = 5,
        )
        val currentStart = episodes.last().startDate
        val today = currentStart.plusDays(6)

        val prediction = engine.predict(
            episodes = episodes,
            settings = UserSettings(defaultLutealPhaseDays = 14),
            today = today,
        )

        assertEquals(16, prediction.predictedCycleLength)
        // Must be clamped >= cycleStart + 5 (ZT 6) and <= nextPeriodStart - 1
        assertFalse(prediction.ovulationDate!!.isBefore(currentStart.plusDays(5)))
        assertTrue(prediction.ovulationDate.isBefore(prediction.nextPeriodStart!!))
        assertFalse(prediction.fertileWindowStart!!.isBefore(currentStart))
        assertTrue(prediction.fertileWindowEnd!!.isBefore(prediction.nextPeriodStart))
    }

    @Test
    fun bbtThreeOverSixAndLhRefinementConfirmOvulationWhileIgnoringDisturbedBbt_F34() {
        val cycleStart = LocalDate.of(2026, 5, 1)
        val episodes = listOf(
            PeriodEpisode(id = 1L, startDate = cycleStart, endDate = cycleStart.plusDays(4)),
        )
        val today = LocalDate.of(2026, 5, 20)

        // Disturbed fever spike alone MUST NOT confirm ovulation
        val disturbedLogs = (6..14).map { day ->
            DailyLog(
                date = cycleStart.plusDays((day - 1).toLong()),
                bbtCelsius = if (day >= 12) 38.20 else 36.35,
                bbtDisturbed = day >= 12,
            )
        }
        val disturbedPred = engine.predict(episodes, disturbedLogs, today = today)
        assertFalse(disturbedPred.ovulationConfirmed)
        assertNull(disturbedPred.bbtCoverlineCelsius)

        // Valid 6 pre-shift readings (max 36.40) + 3-over-6 thermal shift (36.75, 36.78, 36.82) + disturbed spike ignored + LH.PEAK
        val validLogs = listOf(
            DailyLog(date = LocalDate.of(2026, 5, 8), bbtCelsius = 36.30),
            DailyLog(date = LocalDate.of(2026, 5, 9), bbtCelsius = 36.35),
            DailyLog(date = LocalDate.of(2026, 5, 10), bbtCelsius = 36.40),
            DailyLog(date = LocalDate.of(2026, 5, 11), bbtCelsius = 36.32),
            DailyLog(date = LocalDate.of(2026, 5, 12), bbtCelsius = 38.50, bbtDisturbed = true), // ignored!
            DailyLog(date = LocalDate.of(2026, 5, 12 + 1), bbtCelsius = 36.38, lhTest = LhTestResult.PEAK),
            DailyLog(date = LocalDate.of(2026, 5, 14), bbtCelsius = 36.36),
            DailyLog(date = LocalDate.of(2026, 5, 15), bbtCelsius = 36.75),
            DailyLog(date = LocalDate.of(2026, 5, 16), bbtCelsius = 36.78),
            DailyLog(date = LocalDate.of(2026, 5, 17), bbtCelsius = 36.82),
        )

        val confirmedPred = engine.predict(episodes, validLogs, today = today)
        assertTrue(confirmedPred.ovulationConfirmed)
        assertEquals(36.40, confirmedPred.bbtCoverlineCelsius!!, 0.001)
        assertEquals(LocalDate.of(2026, 5, 14), confirmedPred.ovulationDate)

        // LH.PEAK alone without 3-over-6 BBT refines ovulation and marks confirmed (with null coverline)
        val lhOnlyLogs = listOf(
            DailyLog(date = LocalDate.of(2026, 5, 12), lhTest = LhTestResult.PEAK),
        )
        val lhOnlyPred = engine.predict(episodes, lhOnlyLogs, today = today)
        assertTrue(lhOnlyPred.ovulationConfirmed)
        assertNull(lhOnlyPred.bbtCoverlineCelsius)
        assertEquals(LocalDate.of(2026, 5, 13), lhOnlyPred.ovulationDate)
    }

    @Test
    fun overduePredictionShiftsEffectiveDatesAndProjectionsForward_E10() {
        val episodes = buildEpisodesFromCycleLengths(
            firstStart = LocalDate.of(2026, 3, 1),
            lengths = listOf(28, 28),
        )
        val currentStart = episodes.last().startDate // 2026-04-26
        val expectedNextStart = currentStart.plusDays(28) // 2026-05-24
        val today = expectedNextStart.plusDays(3) // 2026-05-27 (3 days overdue)

        val pred = engine.predict(episodes = episodes, today = today)

        assertTrue(pred.isOverdue)
        assertEquals(3, pred.daysOverdue)
        assertEquals(0, pred.daysUntilNextPeriod)
        assertEquals(expectedNextStart, pred.nextPeriodStart)
        assertEquals(today.plusDays(1), pred.effectiveNextPeriodStart)
        assertEquals(6, pred.projectedCycles.size)
        assertEquals(today.plusDays(1), pred.projectedCycles.first().startDate)
    }

    @Test
    fun currentPhaseTransitionsProperlyAndCapsRunawayOngoingBleeding_E08_F06() {
        val start = LocalDate.of(2026, 5, 1)
        val closedEp = listOf(PeriodEpisode(id = 1L, startDate = start, endDate = LocalDate.of(2026, 5, 5)))

        assertEquals(CyclePhase.MENSTRUATION, engine.predict(closedEp, today = LocalDate.of(2026, 5, 2)).currentPhase)
        assertEquals(CyclePhase.FOLLICULAR, engine.predict(closedEp, today = LocalDate.of(2026, 5, 8)).currentPhase)
        assertEquals(CyclePhase.OVULATION, engine.predict(closedEp, today = LocalDate.of(2026, 5, 14)).currentPhase)
        assertEquals(CyclePhase.LUTEAL, engine.predict(closedEp, today = LocalDate.of(2026, 5, 22)).currentPhase)

        // Runaway ongoing episode (14 days) triggers warning and does NOT stick phase in MENSTRUATION at ZT 14
        val runaway = listOf(PeriodEpisode(id = 1L, startDate = start, endDate = null))
        val zt14 = engine.predict(runaway, today = LocalDate.of(2026, 5, 14))
        assertTrue(zt14.longBleedingWarning)
        assertEquals(14, zt14.ongoingBleedingDays)
        assertEquals(CyclePhase.OVULATION, zt14.currentPhase)
    }

    @Test
    fun statisticsAggregateSymptomsAndMoodsByCyclePhase_F39() {
        val start = LocalDate.of(2026, 5, 1)
        val episodes = listOf(
            PeriodEpisode(id = 1L, startDate = start, endDate = LocalDate.of(2026, 5, 5)),
        )
        val logs = listOf(
            DailyLog(
                date = LocalDate.of(2026, 5, 2), // MENSTRUATION
                symptoms = setOf(Symptom.CRAMPS, Symptom.FATIGUE),
                moods = setOf(Mood.IRRITABLE),
            ),
            DailyLog(
                date = LocalDate.of(2026, 5, 3), // MENSTRUATION
                symptoms = setOf(Symptom.CRAMPS),
                moods = setOf(Mood.SENSITIVE),
            ),
            DailyLog(
                date = LocalDate.of(2026, 5, 22), // LUTEAL
                symptoms = setOf(Symptom.BLOATING),
                moods = setOf(Mood.IRRITABLE),
            ),
        )

        val pred = engine.predict(episodes, logs, today = LocalDate.of(2026, 5, 23))
        val stats = pred.statistics

        assertNotNull(stats)
        assertEquals(3, stats.totalDailyLogsCount)
        assertEquals(Symptom.CRAMPS, stats.symptomFrequencies.first().symptom)
        assertEquals(2, stats.symptomFrequencies.first().count)
        assertEquals(2, stats.symptomByPhase[CyclePhase.MENSTRUATION]?.get(Symptom.CRAMPS))
        assertEquals(1, stats.symptomByPhase[CyclePhase.LUTEAL]?.get(Symptom.BLOATING))
        assertEquals(Mood.IRRITABLE, stats.moodFrequencies.first().mood)
        assertEquals(2, stats.moodFrequencies.first().count)
        assertEquals(1, stats.moodByPhase[CyclePhase.MENSTRUATION]?.get(Mood.IRRITABLE))
        assertEquals(1, stats.moodByPhase[CyclePhase.LUTEAL]?.get(Mood.IRRITABLE))
    }

    @Test
    fun phaseForDateResolvesHistoricalCurrentAndProjectedCycles() {
        val episodes = buildEpisodesFromCycleLengths(
            firstStart = LocalDate.of(2026, 4, 1),
            lengths = listOf(28),
        )
        val today = LocalDate.of(2026, 5, 10)
        val pred = engine.predict(episodes, today = today)

        // Before first cycle -> null
        assertNull(engine.phaseForDate(LocalDate.of(2026, 3, 25), pred))
        // Historical cycle (Apr 1..Apr 28)
        assertEquals(CyclePhase.MENSTRUATION, engine.phaseForDate(LocalDate.of(2026, 4, 2), pred))
        assertEquals(CyclePhase.OVULATION, engine.phaseForDate(LocalDate.of(2026, 4, 15), pred))
        // Current cycle (Apr 29..May 26)
        assertEquals(CyclePhase.FOLLICULAR, engine.phaseForDate(LocalDate.of(2026, 5, 8), pred))
        assertEquals(CyclePhase.OVULATION, engine.phaseForDate(LocalDate.of(2026, 5, 13), pred))
        assertEquals(CyclePhase.LUTEAL, engine.phaseForDate(LocalDate.of(2026, 5, 20), pred))
        // Projected cycle 1 (May 27..)
        assertEquals(CyclePhase.MENSTRUATION, engine.phaseForDate(LocalDate.of(2026, 5, 28), pred))
        assertEquals(CyclePhase.OVULATION, engine.phaseForDate(LocalDate.of(2026, 6, 10), pred))
    }

    @Test
    fun multipleBbtReadingsOnSameDateDoNotFalselyTriggerThreeOverSix_F34() {
        val cycleStart = LocalDate.of(2026, 3, 1)
        val episodes = listOf(
            PeriodEpisode(id = 1L, startDate = cycleStart, endDate = cycleStart.plusDays(4)),
        )
        val today = LocalDate.of(2026, 3, 21)

        // 6 baseline days + 3 elevated readings all on the SAME calendar date (2026-03-12)
        val sameDateLogs = listOf(
            DailyLog(date = LocalDate.of(2026, 3, 6), bbtCelsius = 36.20),
            DailyLog(date = LocalDate.of(2026, 3, 7), bbtCelsius = 36.25),
            DailyLog(date = LocalDate.of(2026, 3, 8), bbtCelsius = 36.15),
            DailyLog(date = LocalDate.of(2026, 3, 9), bbtCelsius = 36.30),
            DailyLog(date = LocalDate.of(2026, 3, 10), bbtCelsius = 36.20),
            DailyLog(date = LocalDate.of(2026, 3, 11), bbtCelsius = 36.25),
            DailyLog(date = LocalDate.of(2026, 3, 12), bbtCelsius = 36.45, bbtTime = LocalTime.of(6, 0)),
            DailyLog(date = LocalDate.of(2026, 3, 12), bbtCelsius = 36.50, bbtTime = LocalTime.of(7, 0)),
            DailyLog(date = LocalDate.of(2026, 3, 12), bbtCelsius = 36.60, bbtTime = LocalTime.of(8, 0)),
        )

        val pred = engine.predict(episodes, sameDateLogs, today = today)
        assertFalse(pred.ovulationConfirmed)
        assertNull(pred.bbtCoverlineCelsius)

        // When 3 distinct elevated dates follow 6 baseline dates, latest reading by bbtTime per date is used
        val validDistinctDays = sameDateLogs + listOf(
            DailyLog(date = LocalDate.of(2026, 3, 13), bbtCelsius = 36.55, bbtTime = LocalTime.of(6, 30)),
            DailyLog(date = LocalDate.of(2026, 3, 14), bbtCelsius = 36.60, bbtTime = LocalTime.of(6, 30)),
        )
        val confirmed = engine.predict(episodes, validDistinctDays, today = today)
        assertTrue(confirmed.ovulationConfirmed)
        assertEquals(36.30, confirmed.bbtCoverlineCelsius!!, 0.001)
        assertEquals(LocalDate.of(2026, 3, 11), confirmed.ovulationDate)
    }

    @Test
    fun earlyLhPeakDuringActiveMensesClampsOvulationOutsideMenstruation_E12() {
        val cycleStart = LocalDate.of(2026, 3, 1)
        val episodes = listOf(
            PeriodEpisode(id = 1L, startDate = cycleStart, endDate = LocalDate.of(2026, 3, 5)),
        )
        val logs = listOf(
            DailyLog(date = LocalDate.of(2026, 3, 2), lhTest = LhTestResult.PEAK),
        )
        val pred = engine.predict(episodes, logs, today = LocalDate.of(2026, 3, 21))

        assertTrue(pred.ovulationConfirmed)
        assertEquals(LocalDate.of(2026, 3, 6), pred.ovulationDate)
        assertEquals(CyclePhase.MENSTRUATION, engine.phaseForDate(LocalDate.of(2026, 3, 5), pred))
        assertEquals(CyclePhase.OVULATION, engine.phaseForDate(LocalDate.of(2026, 3, 6), pred))
        assertEquals(CyclePhase.OVULATION, engine.phaseForDate(LocalDate.of(2026, 3, 7), pred))
        assertEquals(CyclePhase.LUTEAL, engine.phaseForDate(LocalDate.of(2026, 3, 8), pred))
    }
}
