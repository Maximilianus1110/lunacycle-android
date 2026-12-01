package de.lunacycle.core.domain.repository

import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.PeriodEpisode
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

interface CycleRepository {
    fun observeEpisodes(): Flow<List<PeriodEpisode>>
    fun observeDailyLogs(): Flow<List<DailyLog>>
    fun observeDailyLog(date: LocalDate): Flow<DailyLog?>
    suspend fun togglePeriodDay(date: LocalDate, defaultDurationDays: Int)
    suspend fun upsertPeriodEpisode(episode: PeriodEpisode)
    suspend fun savePeriodDatesBatch(
        selectedPeriodDates: Set<LocalDate>,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
    )
    suspend fun deletePeriodEpisode(id: Long)
    suspend fun saveDailyLog(log: DailyLog)
    suspend fun deleteDailyLog(date: LocalDate)
    suspend fun clearAllCycleData()
}
