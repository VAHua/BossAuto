package io.github.vahuaer.bosshelper.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.vahuaer.bosshelper.data.dao.BossDao
import io.github.vahuaer.bosshelper.data.entity.*

@Database(
    entities = [
        DeliveryLogEntity::class,
        StatsEntity::class,
        BlackCompanyEntity::class,
        DeliveredJobEntity::class,
        ConfigProfileEntity::class,
        ResumeEntity::class,
        DeliveryRecordEntity::class,
        ChatMessageEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun bossDao(): BossDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE config_profiles ADD COLUMN recruiterStatuses TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `resumes` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`fileName` TEXT NOT NULL, " +
                        "`fileType` TEXT NOT NULL, " +
                        "`rawText` TEXT NOT NULL, " +
                        "`coreSkills` TEXT NOT NULL, " +
                        "`workExperience` TEXT NOT NULL, " +
                        "`education` TEXT NOT NULL, " +
                        "`summary` TEXT NOT NULL, " +
                        "`targetJobKeywords` TEXT NOT NULL, " +
                        "`isDefault` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `delivery_records` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`jobKey` TEXT NOT NULL, " +
                        "`jobTitle` TEXT NOT NULL, " +
                        "`companyName` TEXT NOT NULL, " +
                        "`salary` TEXT NOT NULL, " +
                        "`region` TEXT NOT NULL, " +
                        "`timestamp` INTEGER NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`note` TEXT NOT NULL, " +
                        "`resumeName` TEXT NOT NULL, " +
                        "`friendId` TEXT NOT NULL, " +
                        "`jobId` TEXT NOT NULL, " +
                        "`statusUpdatedAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `chat_messages` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`friendId` TEXT NOT NULL, " +
                        "`companyName` TEXT NOT NULL, " +
                        "`jobTitle` TEXT NOT NULL, " +
                        "`role` TEXT NOT NULL, " +
                        "`content` TEXT NOT NULL, " +
                        "`timestamp` INTEGER NOT NULL)"
                )
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "boss_auto_database"
                )
                    .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
                    .fallbackToDestructiveMigration()
                    .allowMainThreadQueries()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
