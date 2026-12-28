package com.doctorlestrange.serpentis.data

import androidx.compose.runtime.Immutable
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Immutable
@Entity(
    tableName = "run_records",
    indices = [
        Index(value = ["score", "timestamp"]),
        Index(value = ["gameMode", "score", "timestamp"]),
        Index(value = ["timestamp"])
    ]
)
data class RunRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val score: Int,
    val gameMode: String,
    val difficulty: String,
    val boardSize: String,
    val snakeSkin: String,
    val applesEaten: Int,
    val goldenEaten: Int,
    val powerUpsCollected: Int,
    val portalsUsed: Int,
    val maxCombo: Int,
    val finalLength: Int,
    val durationMillis: Long,
    val deathReason: String,
    val isVictory: Boolean,
    val scoreMultiplier: Float = 1.0f,
    val difficultyRating: String = "Standard",
    val timestamp: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "saved_game")
data class SavedGameEntity(
    @PrimaryKey val slotId: Int = 1,
    val modeName: String,
    val difficultyName: String,
    val boardWidth: Int,
    val boardHeight: Int,
    val labyrinthLayoutName: String,
    val snakeEncoded: String, // "x1,y1;x2,y2;..."
    val directionName: String,
    val obstaclesEncoded: String,
    val portalsEncoded: String, // "id,ax,ay,bx,by,color;..."
    val foodsEncoded: String, // "id,x,y,type,spawnTick,expTick;..."
    val buffsEncoded: String, // "type,remTicks,totTicks;..."
    val score: Int,
    val applesEaten: Int,
    val goldenEaten: Int,
    val powerUpsCollected: Int,
    val portalsUsed: Int,
    val comboCount: Int,
    val maxComboReached: Int,
    val ticksSinceLastEat: Int,
    val currentTick: Int,
    val currentTickIntervalMs: Long,
    val remainingBlitzMillis: Long,
    val elapsedPlayMillis: Long,
    val pendingGrowth: Int,
    val lastPoisonEncoded: String = "",
    val nextPoisonSpawnTick: Int = 0,
    val dynamicSpeedScaling: Boolean = true,
    val poisonModeName: String = "OFF",
    val powerUpsModeName: String = "STANDARD",
    val foodCountModeName: String = "ONE",
    val savedAtTimestamp: Long = System.currentTimeMillis()
)

@Immutable
@Entity(tableName = "achievements")
data class AchievementEntity(
    @PrimaryKey val id: String,
    val currentValue: Int,
    val isUnlocked: Boolean,
    val unlockedAtTimestamp: Long? = null
)
