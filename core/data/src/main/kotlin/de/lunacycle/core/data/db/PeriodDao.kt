package de.lunacycle.core.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PeriodDao {
    @Query("SELECT * FROM period_episodes ORDER BY start_date ASC, id ASC")
    fun observeAll(): Flow<List<PeriodEpisodeEntity>>

    @Query("SELECT * FROM period_episodes ORDER BY start_date ASC, id ASC")
    suspend fun getAll(): List<PeriodEpisodeEntity>

    @Query("SELECT * FROM period_episodes WHERE id = :id")
    suspend fun getById(id: Long): PeriodEpisodeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(episode: PeriodEpisodeEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(episodes: List<PeriodEpisodeEntity>): List<Long>

    @Update
    suspend fun update(episode: PeriodEpisodeEntity)

    @Query("DELETE FROM period_episodes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM period_episodes")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceAll(episodes: List<PeriodEpisodeEntity>) {
        deleteAll()
        if (episodes.isNotEmpty()) {
            insertAll(episodes)
        }
    }
}
