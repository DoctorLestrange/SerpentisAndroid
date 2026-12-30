package com.doctorlestrange.serpentis

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.doctorlestrange.serpentis.data.AppDatabase
import com.doctorlestrange.serpentis.data.GameRepository
import com.doctorlestrange.serpentis.data.SavedGameEntity
import com.doctorlestrange.serpentis.engine.SnakeGameEngine
import com.doctorlestrange.serpentis.model.Difficulty
import com.doctorlestrange.serpentis.model.FoodType
import com.doctorlestrange.serpentis.model.GameMode
import com.doctorlestrange.serpentis.model.GameSettings
import com.doctorlestrange.serpentis.model.GameStatus
import com.doctorlestrange.serpentis.model.GridPoint
import com.doctorlestrange.serpentis.model.PoisonMode
import com.doctorlestrange.serpentis.model.SpawnedFood
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DatabaseAndRepositoryTest {

    @Test
    fun `room migrates v1 sqlite schema through v2 to v3 preserving records and saved games`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_v1_to_v3.db"
        context.deleteDatabase(dbName)
        val dbFile = context.getDatabasePath(dbName)
        dbFile.parentFile?.mkdirs()

        // Create a raw v1 schema matching the original app version
        SQLiteDatabase.openOrCreateDatabase(dbFile, null).use { sqlDb ->
            sqlDb.version = 1
            sqlDb.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `run_records` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `score` INTEGER NOT NULL,
                    `gameMode` TEXT NOT NULL,
                    `difficulty` TEXT NOT NULL,
                    `boardSize` TEXT NOT NULL,
                    `snakeSkin` TEXT NOT NULL,
                    `applesEaten` INTEGER NOT NULL,
                    `goldenEaten` INTEGER NOT NULL,
                    `powerUpsCollected` INTEGER NOT NULL,
                    `portalsUsed` INTEGER NOT NULL,
                    `maxCombo` INTEGER NOT NULL,
                    `finalLength` INTEGER NOT NULL,
                    `durationMillis` INTEGER NOT NULL,
                    `deathReason` TEXT NOT NULL,
                    `isVictory` INTEGER NOT NULL,
                    `timestamp` INTEGER NOT NULL
                )
                """.trimIndent()
            )
            sqlDb.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `saved_game` (
                    `slotId` INTEGER NOT NULL,
                    `modeName` TEXT NOT NULL,
                    `difficultyName` TEXT NOT NULL,
                    `boardWidth` INTEGER NOT NULL,
                    `boardHeight` INTEGER NOT NULL,
                    `labyrinthLayoutName` TEXT NOT NULL,
                    `snakeEncoded` TEXT NOT NULL,
                    `directionName` TEXT NOT NULL,
                    `obstaclesEncoded` TEXT NOT NULL,
                    `portalsEncoded` TEXT NOT NULL,
                    `foodsEncoded` TEXT NOT NULL,
                    `buffsEncoded` TEXT NOT NULL,
                    `score` INTEGER NOT NULL,
                    `applesEaten` INTEGER NOT NULL,
                    `goldenEaten` INTEGER NOT NULL,
                    `powerUpsCollected` INTEGER NOT NULL,
                    `portalsUsed` INTEGER NOT NULL,
                    `comboCount` INTEGER NOT NULL,
                    `maxComboReached` INTEGER NOT NULL,
                    `ticksSinceLastEat` INTEGER NOT NULL,
                    `currentTick` INTEGER NOT NULL,
                    `currentTickIntervalMs` INTEGER NOT NULL,
                    `remainingBlitzMillis` INTEGER NOT NULL,
                    `elapsedPlayMillis` INTEGER NOT NULL,
                    `pendingGrowth` INTEGER NOT NULL,
                    `savedAtTimestamp` INTEGER NOT NULL,
                    PRIMARY KEY(`slotId`)
                )
                """.trimIndent()
            )
            sqlDb.execSQL(
                """
                CREATE TABLE IF NOT EXISTS `achievements` (
                    `id` TEXT NOT NULL,
                    `currentValue` INTEGER NOT NULL,
                    `isUnlocked` INTEGER NOT NULL,
                    `unlockedAtTimestamp` INTEGER,
                    PRIMARY KEY(`id`)
                )
                """.trimIndent()
            )
            sqlDb.execSQL(
                """
                INSERT INTO `run_records` (
                    `score`, `gameMode`, `difficulty`, `boardSize`, `snakeSkin`,
                    `applesEaten`, `goldenEaten`, `powerUpsCollected`, `portalsUsed`,
                    `maxCombo`, `finalLength`, `durationMillis`, `deathReason`, `isVictory`, `timestamp`
                ) VALUES (420, 'CLASSIC', 'HYPER', 'STANDARD', 'CYBER_EMERALD', 18, 2, 1, 0, 4, 21, 55000, 'WALL_COLLISION', 0, 1700000000000)
                """.trimIndent()
            )
            sqlDb.execSQL(
                """
                INSERT INTO `saved_game` (
                    `slotId`, `modeName`, `difficultyName`, `boardWidth`, `boardHeight`,
                    `labyrinthLayoutName`, `snakeEncoded`, `directionName`, `obstaclesEncoded`,
                    `portalsEncoded`, `foodsEncoded`, `buffsEncoded`, `score`, `applesEaten`,
                    `goldenEaten`, `powerUpsCollected`, `portalsUsed`, `comboCount`,
                    `maxComboReached`, `ticksSinceLastEat`, `currentTick`, `currentTickIntervalMs`,
                    `remainingBlitzMillis`, `elapsedPlayMillis`, `pendingGrowth`, `savedAtTimestamp`
                ) VALUES (
                    1, 'CLASSIC', 'ARCADE', 20, 20, 'CROSSHAIR_PILLARS',
                    '10,10;9,10;8,10', 'RIGHT', '', '', '1,15,10,CYBER_APPLE,0,-1;2,2,2,POISON_SKULL,0,45',
                    '', 80, 4, 0, 0, 0, 2, 2, 3, 12, 135, 120000, 1620, 0, 1700000005000
                )
                """.trimIndent()
            )
        }

        val migratedDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .addMigrations(AppDatabase.MIGRATION_1_2, AppDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()

        try {
            val dao = migratedDb.gameDao()
            val runs = dao.getTopRunsFlow(10).first()
            assertEquals(1, runs.size)
            assertEquals(420, runs.first().score)
            assertEquals(1.0f, runs.first().scoreMultiplier, 0.001f)
            assertEquals("Standard", runs.first().difficultyRating)

            val saved = dao.getSavedGameFlow().first()
            assertNotNull(saved)
            assertEquals(80, saved!!.score)
            assertTrue(saved.dynamicSpeedScaling)
            assertEquals("OFF", saved.poisonModeName)

            // Repository restore should infer PoisonMode.SINGLE so the legacy poison skull isn't dropped
            val repo = GameRepository(dao, context)
            val restored = repo.restoreSavedGame(saved, highScoreForMode = 420)
            assertNotNull(restored)
            assertEquals(PoisonMode.SINGLE, restored!!.poisonMode)
            assertEquals(1, restored.foods.count { it.type == FoodType.POISON_SKULL })
        } finally {
            migratedDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun `restoreSavedGame sanitizes corrupted encoded data safely`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = GameRepository(db.gameDao(), context)
            val corrupted = SavedGameEntity(
                slotId = 1,
                modeName = "UNKNOWN_MODE",
                difficultyName = "INVALID_DIFF",
                boardWidth = 999, // clamped to 48
                boardHeight = 3, // clamped to 10
                labyrinthLayoutName = "BAD_LAYOUT",
                snakeEncoded = "bad;5,5;4,5;99,99", // keeps (5,5),(4,5)
                directionName = "SIDEWAYS",
                obstaclesEncoded = "1,1;100,100;oops",
                portalsEncoded = "1,3,3,3,3,16711680;2,2,2,7,7,16711680", // drops self-loop portal #1
                foodsEncoded = "1,6,6,CYBER_APPLE,-5,-1;2,7,7,BAD_FOOD,0,10",
                buffsEncoded = "PHASE_GHOST,999,50;CHRONO_SHARD,0,50;SCORE_OVERDRIVE,10,-5",
                score = -50,
                applesEaten = -1,
                goldenEaten = 0,
                powerUpsCollected = 0,
                portalsUsed = 0,
                comboCount = 99,
                maxComboReached = 0,
                ticksSinceLastEat = -3,
                currentTick = -1,
                currentTickIntervalMs = 5L,
                remainingBlitzMillis = 0L,
                elapsedPlayMillis = -10L,
                pendingGrowth = 999
            )

            val restored = repo.restoreSavedGame(corrupted, highScoreForMode = 100)
            assertNotNull(restored)
            val state = restored!!
            assertEquals(GameMode.CLASSIC, state.mode)
            assertEquals(Difficulty.ARCADE, state.difficulty)
            assertEquals(48, state.boardWidth)
            assertEquals(10, state.boardHeight)
            assertEquals(listOf(GridPoint(5, 5), GridPoint(4, 5)), state.snake)
            assertEquals(1, state.obstacles.size)
            assertEquals(1, state.portals.size)
            assertEquals(2, state.portals.first().id)
            assertEquals(1, state.foods.size)
            assertEquals(0, state.foods.first().spawnedAtTick)
            assertEquals(1, state.activeBuffs.size)
            assertEquals(50, state.activeBuffs.first().remainingTicks)
            assertEquals(0, state.score)
            assertEquals(8, state.comboCount)
            assertEquals(1, state.maxComboReached)
            assertEquals(40L, state.currentTickIntervalMs)
            assertEquals(1_000L, state.remainingBlitzMillis)
            assertEquals(20, state.pendingGrowth)
            assertEquals(GameStatus.PAUSED, state.status)
        } finally {
            db.close()
        }
    }

    @Test
    fun `late run completion and stale pause saves never corrupt newer session saves`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = GameRepository(db.gameDao(), context)
            val engine = SnakeGameEngine()
            val settings = GameSettings()

            val gen1 = repo.currentGenerationValue()
            val run1 = engine.createNewGame(settings).copy(status = GameStatus.PAUSED, score = 50)
            repo.saveActiveGame(run1, runGeneration = gen1)
            assertEquals(50, db.gameDao().getSavedGameFlow().first()?.score)

            // Player immediately starts run #2 and pauses it
            val gen2 = repo.beginNewSessionGeneration()
            val run2 = engine.createNewGame(settings).copy(status = GameStatus.PAUSED, score = 200)
            repo.saveActiveGame(run2, runGeneration = gen2)
            assertEquals(200, db.gameDao().getSavedGameFlow().first()?.score)

            // Delayed stale pause save from run #1 must be dropped
            repo.saveActiveGame(run1.copy(score = 60), runGeneration = gen1)
            assertEquals(200, db.gameDao().getSavedGameFlow().first()?.score)

            // Delayed completion of run #1 must record the run record WITHOUT wiping run #2's save
            repo.recordCompletedRun(
                run1.copy(status = GameStatus.GAME_OVER, foods = listOf(SpawnedFood(1L, GridPoint(1, 1), FoodType.CYBER_APPLE, 0, null))),
                settings,
                runGeneration = gen1
            )
            assertEquals(1, db.gameDao().getTotalRunCountFlow().first())
            assertEquals(200, db.gameDao().getSavedGameFlow().first()?.score)

            // Completing run #2 itself DOES clear run #2's save
            repo.recordCompletedRun(run2.copy(status = GameStatus.GAME_OVER), settings, runGeneration = gen2)
            assertEquals(2, db.gameDao().getTotalRunCountFlow().first())
            assertNull(db.gameDao().getSavedGameFlow().first())
        } finally {
            db.close()
        }
    }

    @Test
    fun `restoreSavedGame strips special orbs in CLASSIC_NONE and caps poison and apple counts`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = GameRepository(db.gameDao(), context)
            val saved = SavedGameEntity(
                slotId = 1,
                modeName = "CLASSIC",
                difficultyName = "HYPER",
                boardWidth = 20,
                boardHeight = 20,
                labyrinthLayoutName = "CROSSHAIR_PILLARS",
                snakeEncoded = "10,10;9,10;8,10",
                directionName = "RIGHT",
                obstaclesEncoded = "",
                portalsEncoded = "",
                foodsEncoded = "1,1,1,CYBER_APPLE,0,-1;2,2,2,CYBER_APPLE,0,-1;3,3,3,GOLDEN_CORE,0,50;4,4,4,MAGNET_CORE,0,50;5,5,5,POISON_SKULL,0,40;6,6,6,POISON_SKULL,0,40",
                buffsEncoded = "",
                score = 100,
                applesEaten = 5,
                goldenEaten = 0,
                powerUpsCollected = 0,
                portalsUsed = 0,
                comboCount = 1,
                maxComboReached = 1,
                ticksSinceLastEat = 0,
                currentTick = 10,
                currentTickIntervalMs = 96L,
                remainingBlitzMillis = 120_000L,
                elapsedPlayMillis = 960L,
                pendingGrowth = 0,
                poisonModeName = "SINGLE",
                powerUpsModeName = "CLASSIC_NONE",
                foodCountModeName = "ONE"
            )
            val restored = repo.restoreSavedGame(saved, highScoreForMode = 0)!!
            assertTrue(restored.foods.none { it.type.isSpecialOrb })
            assertEquals(1, restored.foods.count { it.type == FoodType.CYBER_APPLE })
            assertEquals(1, restored.foods.count { it.type == FoodType.POISON_SKULL })
        } finally {
            db.close()
        }
    }

    @Test
    fun `fresh repository defaults to SWIPE_ONLY and rejects duplicate-coordinate saved snake`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("serpentis_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = GameRepository(db.gameDao(), context)
            assertEquals(com.doctorlestrange.serpentis.model.ControlScheme.SWIPE_ONLY, repo.settingsFlow.value.controlScheme)

            val badSnakeSave = SavedGameEntity(
                slotId = 1,
                modeName = "CLASSIC",
                difficultyName = "ARCADE",
                boardWidth = 20,
                boardHeight = 20,
                labyrinthLayoutName = "CROSSHAIR_PILLARS",
                snakeEncoded = "10,10;10,10;9,10",
                directionName = "RIGHT",
                obstaclesEncoded = "",
                portalsEncoded = "",
                foodsEncoded = "",
                buffsEncoded = "",
                score = 10,
                applesEaten = 1,
                goldenEaten = 0,
                powerUpsCollected = 0,
                portalsUsed = 0,
                comboCount = 1,
                maxComboReached = 1,
                ticksSinceLastEat = 0,
                currentTick = 1,
                currentTickIntervalMs = 135L,
                remainingBlitzMillis = 120_000L,
                elapsedPlayMillis = 135L,
                pendingGrowth = 0
            )
            assertNull(repo.restoreSavedGame(badSnakeSave, highScoreForMode = 0))
        } finally {
            db.close()
        }
    }
}
