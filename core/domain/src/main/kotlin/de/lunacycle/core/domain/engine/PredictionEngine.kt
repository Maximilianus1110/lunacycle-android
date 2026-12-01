package de.lunacycle.core.domain.engine

import de.lunacycle.core.domain.model.ConfidenceLevel
import de.lunacycle.core.domain.model.CycleDefaults
import de.lunacycle.core.domain.model.CyclePhase
import de.lunacycle.core.domain.model.CyclePrediction
import de.lunacycle.core.domain.model.CycleRecord
import de.lunacycle.core.domain.model.CycleStatistics
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.DateRange
import de.lunacycle.core.domain.model.LhTestResult
import de.lunacycle.core.domain.model.Mood
import de.lunacycle.core.domain.model.MoodFrequency
import de.lunacycle.core.domain.model.PeriodEpisode
import de.lunacycle.core.domain.model.ProjectedCycle
import de.lunacycle.core.domain.model.RegularityStatus
import de.lunacycle.core.domain.model.Symptom
import de.lunacycle.core.domain.model.SymptomFrequency
import de.lunacycle.core.domain.model.UserSettings
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

class PredictionEngine(
    private val cycleCalculator: CycleCalculator = CycleCalculator(),
) {

    fun predict(
        episodes: List<PeriodEpisode>,
        dailyLogs: List<DailyLog> = emptyList(),
        settings: UserSettings = UserSettings(),
        today: LocalDate,
    ): CyclePrediction {
        val defaultCycle = DateValidator.clampCycleLength(settings.defaultCycleLengthDays)
        val defaultPeriod = DateValidator.clampPeriodLength(settings.defaultPeriodLengthDays)
        val lutealLength = DateValidator.clampLutealPhase(settings.defaultLutealPhaseDays)

        val baseCycles = cycleCalculator.buildCycles(episodes, today, dailyLogs)
        if (baseCycles.isEmpty()) {
            val emptyStats = computeStatistics(
                cycles = emptyList(),
                dailyLogs = dailyLogs,
                settings = settings,
                today = today,
            )
            return CyclePrediction(
                predictedCycleLength = defaultCycle,
                predictedPeriodLength = defaultPeriod,
                confidenceLevel = ConfidenceLevel.BASELINE,
                regularityStatus = RegularityStatus.INSUFFICIENT_DATA,
                uncertaintyDays = CycleDefaults.DEFAULT_UNCERTAINTY_DAYS,
                hasPeriodData = false,
                statistics = emptyStats,
            )
        }

        val completedLengths = baseCycles.mapNotNull { it.cycleLengthDays }
        val medianForOutliers = if (completedLengths.size >= CycleDefaults.OUTLIER_MEDIAN_MIN_CYCLES) {
            medianOf(completedLengths)
        } else {
            null
        }

        val enrichedHistory = baseCycles.map { cycle ->
            val len = cycle.cycleLengthDays
            val isOutlier = if (len != null) {
                len < CycleDefaults.OUTLIER_MIN_CYCLE_DAYS ||
                    len > CycleDefaults.OUTLIER_MAX_CYCLE_DAYS ||
                    (medianForOutliers != null &&
                        abs(len - medianForOutliers) > CycleDefaults.OUTLIER_MEDIAN_DEVIATION_DAYS)
            } else {
                false
            }
            if (cycle.endDate != null) {
                val nextStart = cycle.endDate.plusDays(1)
                val ov = clampOvulationDate(
                    cycleStart = cycle.startDate,
                    periodLength = cycle.periodLengthDays.coerceAtMost(CycleDefaults.MAX_PERIOD_LENGTH_DAYS),
                    nextCycleStart = nextStart,
                    lutealLength = lutealLength,
                )
                val fertile = clampFertileWindow(
                    cycleStart = cycle.startDate,
                    nextCycleStart = nextStart,
                    ovulationDate = ov,
                )
                cycle.copy(
                    isOutlier = isOutlier,
                    ovulationDate = ov,
                    fertileWindow = fertile,
                )
            } else {
                cycle.copy(isOutlier = isOutlier)
            }
        }

        val completedCycles = enrichedHistory.filter { it.cycleLengthDays != null }
        val nonOutliers = completedCycles.filter { !it.isOutlier }

        val predictedCycleLength = when {
            completedCycles.isEmpty() -> defaultCycle
            nonOutliers.isNotEmpty() -> {
                val window = nonOutliers.takeLast(CycleDefaults.ROLLING_WINDOW_CYCLES)
                weightedAverageInt(window.map { it.cycleLengthDays!! })
                    .coerceIn(CycleDefaults.MIN_CYCLE_LENGTH_DAYS, CycleDefaults.MAX_CYCLE_LENGTH_DAYS)
            }

            else -> {
                medianOf(completedCycles.map { it.cycleLengthDays!! })
                    .roundToInt()
                    .coerceIn(CycleDefaults.MIN_CYCLE_LENGTH_DAYS, CycleDefaults.MAX_CYCLE_LENGTH_DAYS)
            }
        }

        val completedPeriods = enrichedHistory
            .filter { it.periodEndDate != null }
            .takeLast(CycleDefaults.ROLLING_WINDOW_CYCLES)
        val predictedPeriodLength = if (completedPeriods.isEmpty()) {
            defaultPeriod
        } else {
            weightedAverageInt(
                completedPeriods.map {
                    it.periodLengthDays.coerceIn(
                        CycleDefaults.MIN_PERIOD_LENGTH_DAYS,
                        CycleDefaults.MAX_PERIOD_LENGTH_DAYS,
                    )
                },
            ).coerceIn(CycleDefaults.MIN_PERIOD_LENGTH_DAYS, CycleDefaults.MAX_PERIOD_LENGTH_DAYS)
        }

        val standardDeviationDays = computeStandardDeviation(completedCycles.map { it.cycleLengthDays!! })
        val regularityStatus = regularityFor(completedCycles.size, standardDeviationDays)
        val confidenceLevel = confidenceFor(completedCycles.size, regularityStatus)
        val uncertaintyDays = if (standardDeviationDays != null) {
            ceil(standardDeviationDays).toInt().coerceIn(1, 14)
        } else {
            CycleDefaults.DEFAULT_UNCERTAINTY_DAYS
        }

        val rawCurrentCycle = enrichedHistory.last()
        val currentCycleStart = rawCurrentCycle.startDate
        val currentCycleDay = ChronoUnit.DAYS.between(currentCycleStart, today).toInt()
            .coerceAtLeast(0) + 1
        val ongoingBleedingDays = if (rawCurrentCycle.isOngoing) {
            rawCurrentCycle.periodLengthDays
        } else {
            0
        }
        val longBleedingWarning = rawCurrentCycle.isLongBleedingWarning

        val nextPeriodStart = currentCycleStart.plusDays(predictedCycleLength.toLong())
        val nextPeriodEnd = nextPeriodStart.plusDays((predictedPeriodLength - 1).toLong())
        val isOverdue = today.isAfter(nextPeriodStart)
        val daysOverdue = if (isOverdue) {
            ChronoUnit.DAYS.between(nextPeriodStart, today).toInt()
        } else {
            0
        }
        val daysUntilNextPeriod = if (isOverdue) {
            0
        } else {
            ChronoUnit.DAYS.between(today, nextPeriodStart).toInt().coerceAtLeast(0)
        }
        val effectiveNextPeriodStart = if (isOverdue) today.plusDays(1) else nextPeriodStart
        val effectiveNextPeriodEnd = effectiveNextPeriodStart.plusDays((predictedPeriodLength - 1).toLong())

        val baselineOvulation = clampOvulationDate(
            cycleStart = currentCycleStart,
            periodLength = predictedPeriodLength,
            nextCycleStart = effectiveNextPeriodStart,
            lutealLength = lutealLength,
        )

        val currentCycleLogs = dailyLogs
            .filter { !it.date.isBefore(currentCycleStart) && !it.date.isAfter(today) }
            .sortedBy { it.date }

        val bbtShift = detectBbtThermalShift(currentCycleLogs, currentCycleStart)
        val lhOvulationDate = detectLhOvulationDate(currentCycleLogs, currentCycleStart)

        val ovulationConfirmed = bbtShift != null || lhOvulationDate != null
        val bbtCoverlineCelsius = bbtShift?.coverlineCelsius
        val activePeriodDays = if (rawCurrentCycle.isOngoing) {
            minOf(
                CycleDefaults.MAX_ACTIVE_MENSTRUATION_DISPLAY_DAYS,
                rawCurrentCycle.periodLengthDays.coerceAtLeast(1),
            )
        } else {
            rawCurrentCycle.periodLengthDays.coerceAtLeast(1)
        }
        val resolvedOvulationDate = (bbtShift?.ovulationDate ?: lhOvulationDate ?: baselineOvulation)
            .let { ov ->
                val maxOv = effectiveNextPeriodStart.minusDays(1)
                val minOv = currentCycleStart.plusDays(activePeriodDays.toLong())
                if (minOv.isAfter(maxOv)) maxOv else ov.coerceIn(minOv, maxOv)
            }

        val currentFertileWindow = clampFertileWindow(
            cycleStart = currentCycleStart,
            nextCycleStart = effectiveNextPeriodStart,
            ovulationDate = resolvedOvulationDate,
        )

        val enrichedCurrentCycle = rawCurrentCycle.copy(
            ovulationDate = resolvedOvulationDate,
            fertileWindow = currentFertileWindow,
        )
        val analyzedCycles = enrichedHistory.dropLast(1) + enrichedCurrentCycle

        val projectedCycles = buildProjectedCycles(
            anchorStart = effectiveNextPeriodStart,
            predictedCycleLength = predictedCycleLength,
            predictedPeriodLength = predictedPeriodLength,
            lutealLength = lutealLength,
            count = CycleDefaults.DEFAULT_PROJECTION_COUNT,
        )

        val currentPhase = determineCurrentPhase(
            date = today,
            currentCycle = enrichedCurrentCycle,
            ovulationDate = resolvedOvulationDate,
        )

        val statistics = computeStatistics(
            cycles = analyzedCycles,
            dailyLogs = dailyLogs,
            settings = settings,
            today = today,
        )

        return CyclePrediction(
            nextPeriodStart = nextPeriodStart,
            nextPeriodEnd = nextPeriodEnd,
            effectiveNextPeriodStart = effectiveNextPeriodStart,
            effectiveNextPeriodEnd = effectiveNextPeriodEnd,
            predictedCycleLength = predictedCycleLength,
            predictedPeriodLength = predictedPeriodLength,
            ovulationDate = resolvedOvulationDate,
            fertileWindowStart = currentFertileWindow.start,
            fertileWindowEnd = currentFertileWindow.end,
            ovulationConfirmed = ovulationConfirmed,
            bbtCoverlineCelsius = bbtCoverlineCelsius,
            confidenceLevel = confidenceLevel,
            regularityStatus = regularityStatus,
            uncertaintyDays = uncertaintyDays,
            standardDeviationDays = standardDeviationDays,
            isOverdue = isOverdue,
            daysOverdue = daysOverdue,
            daysUntilNextPeriod = daysUntilNextPeriod,
            currentCycleDay = currentCycleDay,
            currentPhase = currentPhase,
            projectedCycles = projectedCycles,
            longBleedingWarning = longBleedingWarning,
            ongoingBleedingDays = ongoingBleedingDays,
            hasPeriodData = true,
            currentCycle = enrichedCurrentCycle,
            analyzedCycles = analyzedCycles,
            statistics = statistics,
        )
    }

    fun computeStatistics(
        cycles: List<CycleRecord>,
        dailyLogs: List<DailyLog>,
        settings: UserSettings = UserSettings(),
        today: LocalDate,
    ): CycleStatistics {
        val completed = cycles.filter { it.cycleLengthDays != null }
        val nonOutliers = completed.filter { !it.isOutlier }
        val cycleLengthsForMean = if (nonOutliers.isNotEmpty()) nonOutliers else completed
        val averageCycleLength = if (cycleLengthsForMean.isNotEmpty()) {
            cycleLengthsForMean.map { it.cycleLengthDays!!.toDouble() }.average()
        } else {
            null
        }

        val completedPeriods = cycles.filter { it.periodEndDate != null }
        val averagePeriodLength = if (completedPeriods.isNotEmpty()) {
            completedPeriods.map { it.periodLengthDays.toDouble() }.average()
        } else {
            null
        }

        val allCompletedLengths = completed.map { it.cycleLengthDays!! }
        val standardDeviationDays = computeStandardDeviation(allCompletedLengths)
        val regularityStatus = regularityFor(completed.size, standardDeviationDays)

        val symptomCounts = mutableMapOf<Symptom, Int>()
        val symptomPhaseCounts = mutableMapOf<Symptom, MutableMap<CyclePhase, Int>>()
        val symptomByPhaseMap = mutableMapOf<CyclePhase, MutableMap<Symptom, Int>>()

        val moodCounts = mutableMapOf<Mood, Int>()
        val moodPhaseCounts = mutableMapOf<Mood, MutableMap<CyclePhase, Int>>()
        val moodByPhaseMap = mutableMapOf<CyclePhase, MutableMap<Mood, Int>>()

        val lutealLength = DateValidator.clampLutealPhase(settings.defaultLutealPhaseDays)
        val totalLogs = dailyLogs.size

        for (log in dailyLogs) {
            if (log.symptoms.isEmpty() && log.moods.isEmpty()) continue
            val phase = resolvePhaseForHistoricalLog(log.date, cycles, lutealLength, today)

            for (symptom in log.symptoms) {
                symptomCounts[symptom] = (symptomCounts[symptom] ?: 0) + 1
                if (phase != null) {
                    val perSymptom = symptomPhaseCounts.getOrPut(symptom) { mutableMapOf() }
                    perSymptom[phase] = (perSymptom[phase] ?: 0) + 1
                    val perPhase = symptomByPhaseMap.getOrPut(phase) { mutableMapOf() }
                    perPhase[symptom] = (perPhase[symptom] ?: 0) + 1
                }
            }

            for (mood in log.moods) {
                moodCounts[mood] = (moodCounts[mood] ?: 0) + 1
                if (phase != null) {
                    val perMood = moodPhaseCounts.getOrPut(mood) { mutableMapOf() }
                    perMood[phase] = (perMood[phase] ?: 0) + 1
                    val perPhase = moodByPhaseMap.getOrPut(phase) { mutableMapOf() }
                    perPhase[mood] = (perPhase[mood] ?: 0) + 1
                }
            }
        }

        val symptomFrequencies = symptomCounts.entries
            .sortedWith(compareByDescending<Map.Entry<Symptom, Int>> { it.value }.thenBy { it.key.ordinal })
            .map { (symptom, count) ->
                SymptomFrequency(
                    symptom = symptom,
                    count = count,
                    percentage = if (totalLogs > 0) (count * 100.0) / totalLogs else 0.0,
                    byPhase = symptomPhaseCounts[symptom]?.toMap() ?: emptyMap(),
                )
            }

        val moodFrequencies = moodCounts.entries
            .sortedWith(compareByDescending<Map.Entry<Mood, Int>> { it.value }.thenBy { it.key.ordinal })
            .map { (mood, count) ->
                MoodFrequency(
                    mood = mood,
                    count = count,
                    percentage = if (totalLogs > 0) (count * 100.0) / totalLogs else 0.0,
                    byPhase = moodPhaseCounts[mood]?.toMap() ?: emptyMap(),
                )
            }

        return CycleStatistics(
            completedCycleCount = completed.size,
            averageCycleLength = averageCycleLength,
            averagePeriodLength = averagePeriodLength,
            standardDeviationDays = standardDeviationDays,
            regularityStatus = regularityStatus,
            symptomFrequencies = symptomFrequencies,
            symptomByPhase = symptomByPhaseMap.mapValues { it.value.toMap() },
            moodFrequencies = moodFrequencies,
            moodByPhase = moodByPhaseMap.mapValues { it.value.toMap() },
            minCycleLength = allCompletedLengths.minOrNull(),
            maxCycleLength = allCompletedLengths.maxOrNull(),
            totalLoggedCycles = cycles.size,
            totalDailyLogsCount = totalLogs,
        )
    }

    fun phaseForDate(
        date: LocalDate,
        prediction: CyclePrediction,
        settings: UserSettings = UserSettings(),
    ): CyclePhase? {
        if (!prediction.hasPeriodData) return null
        val current = prediction.currentCycle ?: return null

        if (date.isBefore(current.startDate)) {
            val matchingCycle = prediction.analyzedCycles.firstOrNull { cycle ->
                !date.isBefore(cycle.startDate) &&
                    (cycle.endDate == null || !date.isAfter(cycle.endDate))
            } ?: return null
            val periodEnd = matchingCycle.periodEndDate
                ?: matchingCycle.startDate.plusDays((matchingCycle.periodLengthDays - 1).toLong())
            return cycleCalculator.phaseForDate(
                date = date,
                cycleStart = matchingCycle.startDate,
                periodEnd = periodEnd,
                ovulationDate = matchingCycle.ovulationDate,
            )
        }

        val effectiveNextStart = prediction.effectiveNextPeriodStart
        if (effectiveNextStart == null || date.isBefore(effectiveNextStart)) {
            return determineCurrentPhase(date, current, prediction.ovulationDate)
        }

        val projected = prediction.projectedCycles.firstOrNull { proj ->
            !date.isBefore(proj.startDate) && !date.isAfter(proj.endDate)
        } ?: return null

        return cycleCalculator.phaseForDate(
            date = date,
            cycleStart = projected.startDate,
            periodEnd = projected.periodEndDate,
            ovulationDate = projected.ovulationDate,
        )
    }

    private fun resolvePhaseForHistoricalLog(
        date: LocalDate,
        cycles: List<CycleRecord>,
        lutealLength: Int,
        today: LocalDate,
    ): CyclePhase? {
        val matchingCycle = cycles.lastOrNull { cycle ->
            !date.isBefore(cycle.startDate) &&
                (cycle.endDate == null || !date.isAfter(cycle.endDate))
        } ?: return null

        val cappedPeriodEnd = if (matchingCycle.isOngoing) {
            val maxDisplayEnd = matchingCycle.startDate.plusDays(
                (CycleDefaults.MAX_ACTIVE_MENSTRUATION_DISPLAY_DAYS - 1).toLong(),
            )
            minOf(maxDisplayEnd, maxOf(matchingCycle.startDate, today))
        } else {
            matchingCycle.periodEndDate
                ?: matchingCycle.startDate.plusDays((matchingCycle.periodLengthDays - 1).toLong())
        }

        val ovulation = matchingCycle.ovulationDate ?: run {
            val assumedNextStart = matchingCycle.endDate?.plusDays(1)
                ?: matchingCycle.startDate.plusDays(CycleDefaults.DEFAULT_CYCLE_LENGTH_DAYS.toLong())
            clampOvulationDate(
                cycleStart = matchingCycle.startDate,
                periodLength = matchingCycle.periodLengthDays,
                nextCycleStart = assumedNextStart,
                lutealLength = lutealLength,
            )
        }

        return cycleCalculator.phaseForDate(
            date = date,
            cycleStart = matchingCycle.startDate,
            periodEnd = cappedPeriodEnd,
            ovulationDate = ovulation,
        )
    }

    private fun determineCurrentPhase(
        date: LocalDate,
        currentCycle: CycleRecord,
        ovulationDate: LocalDate?,
    ): CyclePhase {
        val activePeriodEnd = if (currentCycle.isOngoing) {
            val cappedDays = minOf(
                CycleDefaults.MAX_ACTIVE_MENSTRUATION_DISPLAY_DAYS,
                currentCycle.periodLengthDays.coerceAtLeast(1),
            )
            currentCycle.startDate.plusDays((cappedDays - 1).toLong())
        } else {
            currentCycle.periodEndDate ?: currentCycle.startDate
        }
        return cycleCalculator.phaseForDate(
            date = date,
            cycleStart = currentCycle.startDate,
            periodEnd = activePeriodEnd,
            ovulationDate = ovulationDate,
        )
    }

    private fun buildProjectedCycles(
        anchorStart: LocalDate,
        predictedCycleLength: Int,
        predictedPeriodLength: Int,
        lutealLength: Int,
        count: Int,
    ): List<ProjectedCycle> = (0 until count).map { idx ->
        val start = anchorStart.plusDays(idx.toLong() * predictedCycleLength.toLong())
        val end = start.plusDays((predictedCycleLength - 1).toLong())
        val nextStart = start.plusDays(predictedCycleLength.toLong())
        val periodEnd = minOf(
            end,
            start.plusDays((predictedPeriodLength - 1).toLong()),
        )
        val ovulation = clampOvulationDate(
            cycleStart = start,
            periodLength = predictedPeriodLength,
            nextCycleStart = nextStart,
            lutealLength = lutealLength,
        )
        val fertile = clampFertileWindow(
            cycleStart = start,
            nextCycleStart = nextStart,
            ovulationDate = ovulation,
        )
        ProjectedCycle(
            cycleIndex = idx + 1,
            startDate = start,
            endDate = end,
            periodEndDate = periodEnd,
            ovulationDate = ovulation,
            fertileWindow = fertile,
        )
    }

    private fun clampOvulationDate(
        cycleStart: LocalDate,
        periodLength: Int,
        nextCycleStart: LocalDate,
        lutealLength: Int,
    ): LocalDate {
        val rawOvulation = nextCycleStart.minusDays(lutealLength.toLong())
        val minOvulation = cycleStart.plusDays(maxOf(1, periodLength).toLong())
        val maxOvulation = nextCycleStart.minusDays(1)
        return if (minOvulation.isAfter(maxOvulation)) {
            maxOvulation
        } else {
            rawOvulation.coerceIn(minOvulation, maxOvulation)
        }
    }

    private fun clampFertileWindow(
        cycleStart: LocalDate,
        nextCycleStart: LocalDate,
        ovulationDate: LocalDate,
    ): DateRange {
        val start = maxOf(cycleStart, ovulationDate.minusDays(5))
        val rawEnd = minOf(nextCycleStart.minusDays(1), ovulationDate.plusDays(1))
        val end = if (rawEnd.isBefore(start)) start else rawEnd
        return DateRange(start = start, end = end)
    }

    private data class BbtShiftResult(
        val ovulationDate: LocalDate,
        val coverlineCelsius: Double,
    )

    private fun detectBbtThermalShift(
        sortedCurrentCycleLogs: List<DailyLog>,
        cycleStart: LocalDate,
    ): BbtShiftResult? {
        val validPoints = sortedCurrentCycleLogs
            .asSequence()
            .filter { log ->
                !log.bbtDisturbed &&
                    log.bbtCelsius != null &&
                    DateValidator.isValidCanonicalBbtCelsius(log.bbtCelsius)
            }
            .withIndex()
            .groupBy { it.value.date }
            .values
            .map { sameDateLogs ->
                sameDateLogs.maxWith(
                    compareBy<IndexedValue<DailyLog>>(
                        { it.value.bbtTime != null },
                        { it.value.bbtTime },
                        { it.index },
                    ),
                ).value
            }
            .sortedBy { it.date }
        if (validPoints.size < 9) return null

        for (i in 6..(validPoints.size - 3)) {
            val coverline = validPoints.subList(i - 6, i).maxOf { it.bbtCelsius!! }
            val t1 = validPoints[i].bbtCelsius!!
            val t2 = validPoints[i + 1].bbtCelsius!!
            val t3 = validPoints[i + 2].bbtCelsius!!
            if (t1 > coverline + 1e-6 &&
                t2 > coverline + 1e-6 &&
                t3 >= coverline + 0.20 - 1e-6
            ) {
                val ovDate = maxOf(cycleStart.plusDays(1), validPoints[i].date.minusDays(1))
                return BbtShiftResult(
                    ovulationDate = ovDate,
                    coverlineCelsius = DateValidator.roundToTwoDecimals(coverline),
                )
            }
        }
        return null
    }

    private fun detectLhOvulationDate(
        sortedCurrentCycleLogs: List<DailyLog>,
        cycleStart: LocalDate,
    ): LocalDate? {
        val peak = sortedCurrentCycleLogs.firstOrNull { it.lhTest == LhTestResult.PEAK }
        val positive = sortedCurrentCycleLogs.firstOrNull { it.lhTest == LhTestResult.POSITIVE }
        val anchor = peak ?: positive ?: return null
        return maxOf(cycleStart.plusDays(1), anchor.date.plusDays(1))
    }

    private fun weightedAverageInt(values: List<Int>): Int {
        val n = values.size
        val weightSum = n * (n + 1) / 2.0
        val weightedSum = values.indices.sumOf { idx -> values[idx] * (idx + 1).toDouble() }
        return (weightedSum / weightSum).roundToInt()
    }

    private fun medianOf(values: List<Int>): Double {
        val sorted = values.sorted()
        val m = sorted.size
        return if (m % 2 == 1) {
            sorted[m / 2].toDouble()
        } else {
            (sorted[m / 2 - 1] + sorted[m / 2]) / 2.0
        }
    }

    private fun computeStandardDeviation(values: List<Int>): Double? {
        if (values.size < 2) return null
        val mean = values.average()
        val variance = values.sumOf { value ->
            val diff = value - mean
            diff * diff
        } / values.size.toDouble()
        return sqrt(variance.coerceAtLeast(0.0))
    }

    private fun regularityFor(completedCount: Int, sd: Double?): RegularityStatus {
        if (completedCount < 2 || sd == null) return RegularityStatus.INSUFFICIENT_DATA
        return when {
            sd <= CycleDefaults.REGULARITY_MAX_SD_DAYS -> RegularityStatus.REGULAR
            sd <= CycleDefaults.SLIGHTLY_VARIABLE_MAX_SD_DAYS -> RegularityStatus.SLIGHTLY_VARIABLE
            else -> RegularityStatus.IRREGULAR
        }
    }

    private fun confidenceFor(completedCount: Int, regularity: RegularityStatus): ConfidenceLevel =
        when {
            completedCount == 0 -> ConfidenceLevel.BASELINE
            completedCount == 1 -> ConfidenceLevel.LOW
            regularity == RegularityStatus.REGULAR -> ConfidenceLevel.HIGH
            regularity == RegularityStatus.SLIGHTLY_VARIABLE -> ConfidenceLevel.MEDIUM
            else -> ConfidenceLevel.LOW
        }
}
