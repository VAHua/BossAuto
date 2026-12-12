package io.github.vahuaer.bosshelper.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import io.github.vahuaer.bosshelper.data.dao.BossDao
import io.github.vahuaer.bosshelper.data.entity.*

@Database(
    entities = [
        DeliveryLogEntity::class,
        StatsEntity::class,
        BlackCompanyEntity::class,
        DeliveredJobEntity::class,
        ConfigProfileEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bossDao(): BossDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "boss_auto_database"
                )
                    .fallbackToDestructiveMigration()
                    .allowMainThreadQueries()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
