package com.doctorlestrange.serpentis.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RunRecordEntity::class,
        SavedGameEntity::class,
        AchievementEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun gameDao(): GameDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_run_records_score_timestamp` ON `run_records` (`score`, `timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_run_records_gameMode_score_timestamp` ON `run_records` (`gameMode`, `score`, `timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_run_records_timestamp` ON `run_records` (`timestamp`)")
                // Keep saved_game compatible if upgrading from v1 installs missing poison persistence columns
                val cursor = db.query("PRAGMA table_info(`saved_game`)")
                val columns = mutableSetOf<String>()
                cursor.use {
                    val nameIdx = it.getColumnIndex("name")
                    while (it.moveToNext()) {
                        if (nameIdx >= 0) columns.add(it.getString(nameIdx))
                    }
                }
                if ("lastPoisonEncoded" !in columns) {
                    db.execSQL("ALTER TABLE `saved_game` ADD COLUMN `lastPoisonEncoded` TEXT NOT NULL DEFAULT ''")
                }
                if ("nextPoisonSpawnTick" !in columns) {
                    db.execSQL("ALTER TABLE `saved_game` ADD COLUMN `nextPoisonSpawnTick` INTEGER NOT NULL DEFAULT 0")
                }
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `run_records` ADD COLUMN `scoreMultiplier` REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE `run_records` ADD COLUMN `difficultyRating` TEXT NOT NULL DEFAULT 'Standard'")
                db.execSQL("ALTER TABLE `saved_game` ADD COLUMN `dynamicSpeedScaling` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `saved_game` ADD COLUMN `poisonModeName` TEXT NOT NULL DEFAULT 'OFF'")
                db.execSQL("ALTER TABLE `saved_game` ADD COLUMN `powerUpsModeName` TEXT NOT NULL DEFAULT 'STANDARD'")
                db.execSQL("ALTER TABLE `saved_game` ADD COLUMN `foodCountModeName` TEXT NOT NULL DEFAULT 'ONE'")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "serpentis_arcade.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
