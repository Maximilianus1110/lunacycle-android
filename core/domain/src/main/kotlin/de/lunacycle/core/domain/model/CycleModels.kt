package de.lunacycle.core.domain.model

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlinx.serialization.Serializable

@Serializable
data class DateRange(
    @Serializable(with = LocalDateIsoSerializer::class)
    val start: LocalDate,
    @Serializable(with = LocalDateIsoSerializer::class)
    val end: LocalDate,
) {
    operator fun contains(date: LocalDate): Boolean =
        !date.isBefore(start) && !date.isAfter(end)

    val lengthDays: Int
        get() = ChronoUnit.DAYS.between(start, end).toInt() + 1
}

data class CycleRecord(
    val cycleIndex: Int,
    val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val periodEndDate: LocalDate? = null,
    val periodLengthDays: Int,
    val cycleLengthDays: Int? = null,
    val isOutlier: Boolean = false,
    val isOngoing: Boolean = false,
    val isLongBleedingWarning: Boolean = false,
    val ovulationDate: LocalDate? = null,
    val fertileWindow: DateRange? = null,
    val episodeIds: List<Long> = emptyList(),
) {
    val isCompleted: Boolean
        get() = cycleLengthDays != null && endDate != null
}

data class ProjectedCycle(
    val cycleIndex: Int,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val periodEndDate: LocalDate,
    val ovulationDate: LocalDate,
    val fertileWindow: DateRange,
) {
    val periodStartDate: LocalDate
        get() = startDate

    val fertileWindowStart: LocalDate
        get() = fertileWindow.start

    val fertileWindowEnd: LocalDate
        get() = fertileWindow.end
}

data class SymptomFrequency(
    val symptom: Symptom,
    val count: Int,
    val percentage: Double,
    val byPhase: Map<CyclePhase, Int> = emptyMap(),
)

data class MoodFrequency(
    val mood: Mood,
    val count: Int,
    val percentage: Double,
    val byPhase: Map<CyclePhase, Int> = emptyMap(),
)

data class CycleStatistics(
    val completedCycleCount: Int = 0,
    val averageCycleLength: Double? = null,
    val averagePeriodLength: Double? = null,
    val standardDeviationDays: Double? = null,
    val regularityStatus: RegularityStatus = RegularityStatus.INSUFFICIENT_DATA,
    val symptomFrequencies: List<SymptomFrequency> = emptyList(),
    val symptomByPhase: Map<CyclePhase, Map<Symptom, Int>> = emptyMap(),
    val moodFrequencies: List<MoodFrequency> = emptyList(),
    val moodByPhase: Map<CyclePhase, Map<Mood, Int>> = emptyMap(),
    val minCycleLength: Int? = null,
    val maxCycleLength: Int? = null,
    val totalLoggedCycles: Int = 0,
    val totalDailyLogsCount: Int = 0,
)

data class CyclePrediction(
    val nextPeriodStart: LocalDate? = null,
    val nextPeriodEnd: LocalDate? = null,
    val effectiveNextPeriodStart: LocalDate? = null,
    val effectiveNextPeriodEnd: LocalDate? = null,
    val predictedCycleLength: Int = CycleDefaults.DEFAULT_CYCLE_LENGTH_DAYS,
    val predictedPeriodLength: Int = CycleDefaults.DEFAULT_PERIOD_LENGTH_DAYS,
    val ovulationDate: LocalDate? = null,
    val fertileWindowStart: LocalDate? = null,
    val fertileWindowEnd: LocalDate? = null,
    val ovulationConfirmed: Boolean = false,
    val bbtCoverlineCelsius: Double? = null,
    val confidenceLevel: ConfidenceLevel = ConfidenceLevel.BASELINE,
    val regularityStatus: RegularityStatus = RegularityStatus.INSUFFICIENT_DATA,
    val uncertaintyDays: Int = CycleDefaults.DEFAULT_UNCERTAINTY_DAYS,
    val standardDeviationDays: Double? = null,
    val isOverdue: Boolean = false,
    val daysOverdue: Int = 0,
    val daysUntilNextPeriod: Int? = null,
    val currentCycleDay: Int? = null,
    val currentPhase: CyclePhase? = null,
    val projectedCycles: List<ProjectedCycle> = emptyList(),
    val longBleedingWarning: Boolean = false,
    val ongoingBleedingDays: Int = 0,
    val hasPeriodData: Boolean = false,
    val currentCycle: CycleRecord? = null,
    val analyzedCycles: List<CycleRecord> = emptyList(),
    val statistics: CycleStatistics = CycleStatistics(),
)
