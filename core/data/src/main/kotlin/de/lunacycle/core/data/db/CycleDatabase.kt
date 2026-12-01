package de.lunacycle.core.data.db

import android.content.Context
import androidx.annotation.VisibleForTesting
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [PeriodEpisodeEntity::class, DailyLogEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class CycleDatabase : RoomDatabase() {
    abstract fun periodDao(): PeriodDao
    abstract fun dailyLogDao(): DailyLogDao

    companion object {
        const val DATABASE_NAME = "lunacycle.db"

        @Volatile
        private var instance: CycleDatabase? = null

        fun create(context: Context): CycleDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                CycleDatabase::class.java,
                DATABASE_NAME,
            ).build()

        fun getInstance(context: Context): CycleDatabase =
            instance ?: synchronized(this) {
                instance ?: create(context).also { instance = it }
            }

        @VisibleForTesting
        fun createInMemory(
            context: Context,
            allowMainThreadQueries: Boolean = false,
        ): CycleDatabase =
            Room.inMemoryDatabaseBuilder(
                context.applicationContext,
                CycleDatabase::class.java,
            ).apply {
                if (allowMainThreadQueries) allowMainThreadQueries()
            }.build()
    }
}
