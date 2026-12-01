package de.lunacycle.core.data.repository

import androidx.room.withTransaction
import de.lunacycle.core.data.db.CycleDatabase
import de.lunacycle.core.data.db.DailyLogDao
import de.lunacycle.core.data.db.PeriodDao
import de.lunacycle.core.data.db.toDomain
import de.lunacycle.core.data.db.toEntity
import de.lunacycle.core.domain.engine.CycleCalculator
import de.lunacycle.core.domain.engine.DateValidator
import de.lunacycle.core.domain.engine.ValidationResult
import de.lunacycle.core.domain.model.DailyLog
import de.lunacycle.core.domain.model.PeriodEpisode
import de.lunacycle.core.domain.repository.ClockProvider
import de.lunacycle.core.domain.repository.CycleRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CycleRepositoryImpl(
    private val database: CycleDatabase,
    private val periodDao: PeriodDao,
    private val dailyLogDao: DailyLogDao,
    private val cycleCalculator: CycleCalculator,
    private val clockProvider: ClockProvider,
) : CycleRepository {

    override fun observeEpisodes(): Flow<List<PeriodEpisode>> =
        periodDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override fun observeDailyLogs(): Flow<List<DailyLog>> =
        dailyLogDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override fun observeDailyLog(date: LocalDate): Flow<DailyLog?> =
        dailyLogDao.observeByDate(date).map { it?.toDomain() }

    override suspend fun togglePeriodDay(date: LocalDate, defaultDurationDays: Int) {
        database.withTransaction {
            val today = clockProvider.today()
            if (date.isAfter(today)) return@withTransaction
            val existing = periodDao.getAll().map { it.toDomain() }
            val updated = cycleCalculator.togglePeriodDate(
                existingEpisodes = existing,
                date = date,
                defaultDurationDays = defaultDurationDays,
                today = today,
            )
            periodDao.replaceAll(updated.map { it.toEntity() })
        }
    }

    override suspend fun upsertPeriodEpisode(episode: PeriodEpisode) {
        database.withTransaction {
            val today = clockProvider.today()
            val validation = DateValidator.validatePeriodRange(
                startDate = episode.startDate,
                endDate = episode.endDate,
                today = today,
            )
            if (validation is ValidationResult.Invalid) {
                throw IllegalArgumentException("Invalid period episode: ${validation.error}")
            }

            val existing = periodDao.getAll().map { it.toDomain() }
            val combined = if (episode.id > 0L && existing.any { it.id == episode.id }) {
                existing.map { if (it.id == episode.id) episode else it }
            } else {
                existing + episode
            }
            val normalized = cycleCalculator.normalizeEpisodes(combined, today)
            periodDao.replaceAll(normalized.map { it.toEntity() })
        }
    }

    override suspend fun savePeriodDatesBatch(
        selectedPeriodDates: Set<LocalDate>,
        rangeStart: LocalDate,
        rangeEnd: LocalDate,
    ) {
        database.withTransaction {
            if (rangeEnd.isBefore(rangeStart)) return@withTransaction
            val today = clockProvider.today()
            val existing = periodDao.getAll().map { it.toDomain() }
            val reconciled = cycleCalculator.reconcilePeriodDatesBatch(
                existingEpisodes = existing,
                selectedPeriodDates = selectedPeriodDates,
                rangeStart = rangeStart,
                rangeEnd = rangeEnd,
                today = today,
            )
            periodDao.replaceAll(reconciled.map { it.toEntity() })
        }
    }

    override suspend fun deletePeriodEpisode(id: Long) {
        database.withTransaction {
            periodDao.deleteById(id)
        }
    }

    override suspend fun saveDailyLog(log: DailyLog) {
        database.withTransaction {
            val today = clockProvider.today()
            val validation = DateValidator.validateDailyLog(log, today)
            if (validation is ValidationResult.Invalid) {
                throw IllegalArgumentException("Invalid daily log: ${validation.error}")
            }

            if (!log.hasAnyContent) {
                dailyLogDao.deleteByDate(log.date)
            } else {
                dailyLogDao.upsert(log.toEntity())
            }

            if (cycleCalculator.isMenstrualFlow(log.flow)) {
                val existing = periodDao.getAll().map { it.toDomain() }
                val synced = cycleCalculator.applyDailyLogFlow(
                    existingEpisodes = existing,
                    date = log.date,
                    flow = log.flow,
                    today = today,
                )
                if (synced != existing) {
                    periodDao.replaceAll(synced.map { it.toEntity() })
                }
            }
        }
    }

    override suspend fun deleteDailyLog(date: LocalDate) {
        database.withTransaction {
            dailyLogDao.deleteByDate(date)
        }
    }

    override suspend fun clearAllCycleData() {
        database.withTransaction {
            periodDao.deleteAll()
            dailyLogDao.deleteAll()
        }
    }
}
