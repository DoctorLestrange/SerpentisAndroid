package com.doctorlestrange.serpentis.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class CareerStatsRow(
    val totalRuns: Int,
    val bestScoreOverall: Int,
    val totalApplesEaten: Int,
    val totalGoldenEaten: Int,
    val longestSnakeEver: Int,
    val highestComboEver: Int,
    val totalPlayTimeMillis: Long
)

data class ModeHighScoreRow(
    val gameMode: String,
    val bestScore: Int
)

@Dao
interface GameDao {

    @Query("SELECT * FROM run_records ORDER BY score DESC, timestamp DESC LIMIT :limit")
    fun getTopRunsFlow(limit: Int): Flow<List<RunRecordEntity>>

    @Query("SELECT * FROM run_records WHERE gameMode = :mode ORDER BY score DESC, timestamp DESC LIMIT :limit")
    fun getTopRunsByModeFlow(mode: String, limit: Int): Flow<List<RunRecordEntity>>

    @Query("SELECT COUNT(*) FROM run_records")
    fun getTotalRunCountFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM run_records WHERE gameMode = :mode")
    fun getRunCountByModeFlow(mode: String): Flow<Int>

    @Query(
        """
        SELECT
            COUNT(*) AS totalRuns,
            COALESCE(MAX(score), 0) AS bestScoreOverall,
            COALESCE(SUM(applesEaten), 0) AS totalApplesEaten,
            COALESCE(SUM(goldenEaten), 0) AS totalGoldenEaten,
            COALESCE(MAX(finalLength), 3) AS longestSnakeEver,
            COALESCE(MAX(maxCombo), 1) AS highestComboEver,
            COALESCE(SUM(durationMillis), 0) AS totalPlayTimeMillis
        FROM run_records
        """
    )
    fun getCareerStatsAggregateFlow(): Flow<CareerStatsRow>

    @Query("SELECT gameMode, COALESCE(MAX(score), 0) AS bestScore FROM run_records GROUP BY gameMode")
    fun getHighScoresByModeFlow(): Flow<List<ModeHighScoreRow>>

    @Query("SELECT * FROM run_records ORDER BY score DESC, timestamp DESC")
    fun getAllRunsSortedByScore(): Flow<List<RunRecordEntity>>

    @Query("SELECT * FROM run_records ORDER BY timestamp DESC")
    fun getAllRunsRecent(): Flow<List<RunRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRunRecord(record: RunRecordEntity)

    @Query("DELETE FROM run_records")
    suspend fun clearAllRuns()

    @Query("SELECT * FROM saved_game WHERE slotId = 1 LIMIT 1")
    fun getSavedGameFlow(): Flow<SavedGameEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedGame(savedGame: SavedGameEntity)

    @Query("DELETE FROM saved_game WHERE slotId = 1")
    suspend fun clearSavedGame()

    @Query("SELECT * FROM achievements")
    fun getAllAchievementsFlow(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements")
    suspend fun getAllAchievementsSnapshot(): List<AchievementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAchievements(items: List<AchievementEntity>)
}
