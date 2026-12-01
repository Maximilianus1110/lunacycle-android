package de.lunacycle.core.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyLogDao {
    @Query("SELECT * FROM daily_logs ORDER BY date ASC")
    fun observeAll(): Flow<List<DailyLogEntity>>

    @Query("SELECT * FROM daily_logs ORDER BY date ASC")
    suspend fun getAll(): List<DailyLogEntity>

    @Query("SELECT * FROM daily_logs WHERE date = :date")
    fun observeByDate(date: LocalDate): Flow<DailyLogEntity?>

    @Query("SELECT * FROM daily_logs WHERE date = :date")
    suspend fun getByDate(date: LocalDate): DailyLogEntity?

    @Upsert
    suspend fun upsert(log: DailyLogEntity)

    @Upsert
    suspend fun upsertAll(logs: List<DailyLogEntity>)

    @Query("DELETE FROM daily_logs WHERE date = :date")
    suspend fun deleteByDate(date: LocalDate)

    @Query("DELETE FROM daily_logs")
    suspend fun deleteAll()
}
