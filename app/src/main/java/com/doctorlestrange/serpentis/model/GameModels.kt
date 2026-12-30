package com.doctorlestrange.serpentis.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import java.util.Locale

@Immutable
data class GridPoint(val x: Int, val y: Int) {
    fun step(direction: Direction): GridPoint = GridPoint(x + direction.dx, y + direction.dy)

    fun wrap(width: Int, height: Int): GridPoint = GridPoint(
        x = ((x % width) + width) % width,
        y = ((y % height) + height) % height
    )

    fun isInside(width: Int, height: Int): Boolean = x in 0 until width && y in 0 until height

    fun manhattanTo(other: GridPoint): Int = abs(x - other.x) + abs(y - other.y)

    fun chebyshevTo(other: GridPoint): Int = maxOf(abs(x - other.x), abs(y - other.y))
}

enum class Direction(val dx: Int, val dy: Int) {
    UP(0, -1),
    DOWN(0, 1),
    LEFT(-1, 0),
    RIGHT(1, 0);

    fun isOpposite(other: Direction): Boolean = (dx + other.dx == 0) && (dy + other.dy == 0)

    fun turnLeft(): Direction = when (this) {
        UP -> LEFT
        LEFT -> DOWN
        DOWN -> RIGHT
        RIGHT -> UP
    }

    fun turnRight(): Direction = when (this) {
        UP -> RIGHT
        RIGHT -> DOWN
        DOWN -> LEFT
        LEFT -> UP
    }
}

enum class GameMode(
    val title: String,
    val subtitle: String,
    val description: String,
    val scoreMultiplier: Float,
    val wrapsWalls: Boolean,
    val hasObstacles: Boolean,
    val hasPortals: Boolean,
    val isTimedBlitz: Boolean
) {
    CLASSIC(
        title = "Classic Arena",
        subtitle = "Walled Perimeter",
        description = "Pure arcade survival. Avoid the outer containment walls and your own tail as your serpent accelerates.",
        scoreMultiplier = 1.0f,
        wrapsWalls = false,
        hasObstacles = false,
        hasPortals = false,
        isTimedBlitz = false
    ),
    ZEN(
        title = "Zen Hyperspace",
        subtitle = "Wrap-Around Edges",
        description = "No outer walls—glide seamlessly across opposing edges of the grid for flow-state high-length runs.",
        scoreMultiplier = 0.85f,
        wrapsWalls = true,
        hasObstacles = false,
        hasPortals = false,
        isTimedBlitz = false
    ),
    LABYRINTH(
        title = "Tactical Labyrinth",
        subtitle = "4 Obstacle Layouts",
        description = "Navigate fortified interior walls and tight corridors. Tighter sector layouts grant higher multipliers.",
        scoreMultiplier = 1.35f,
        wrapsWalls = false,
        hasObstacles = true,
        hasPortals = false,
        isTimedBlitz = false
    ),
    PORTAL_FLUX(
        title = "Portal Flux",
        subtitle = "Quantum Wormholes",
        description = "Paired dimensional portals warp your serpent across the arena instantly and grant bonus Flux points.",
        scoreMultiplier = 1.2f,
        wrapsWalls = true,
        hasObstacles = false,
        hasPortals = true,
        isTimedBlitz = false
    ),
    TIME_BLITZ(
        title = "Time Blitz 120s",
        subtitle = "Overdrive Clock Rush",
        description = "120-second score attack! Eating orbs adds bonus seconds. Wall impacts trim your tail instead of ending the run.",
        scoreMultiplier = 1.25f,
        wrapsWalls = false,
        hasObstacles = false,
        hasPortals = true,
        isTimedBlitz = true
    )
}

enum class LabyrinthLayout(val id: Int, val title: String, val scoreMultiplier: Float) {
    CORNER_BUNKERS(3, "Quadrant Bunkers", 1.00f),
    CROSSHAIR_PILLARS(0, "Crosshair Pillars", 1.08f),
    TWIN_GATES(1, "Twin Bastion Gates", 1.14f),
    CENTRAL_VAULT(2, "Split Vault Corridors", 1.20f)
}

enum class Difficulty(
    val title: String,
    val baseTickMs: Long,
    val minTickMs: Long,
    val speedStepMs: Long,
    val scoreMultiplier: Float,
    val badgeText: String,
    val defaultPoisonEnabled: Boolean
) {
    CHILL(
        title = "Chill",
        baseTickMs = 185L,
        minTickMs = 115L,
        speedStepMs = 2L,
        scoreMultiplier = 0.75f,
        badgeText = "RELAXED",
        defaultPoisonEnabled = false
    ),
    ARCADE(
        title = "Arcade",
        baseTickMs = 135L,
        minTickMs = 75L,
        speedStepMs = 2L,
        scoreMultiplier = 1.0f,
        badgeText = "STANDARD",
        defaultPoisonEnabled = false
    ),
    HYPER(
        title = "Hyper",
        baseTickMs = 96L,
        minTickMs = 56L,
        speedStepMs = 2L,
        scoreMultiplier = 1.35f,
        badgeText = "FAST",
        defaultPoisonEnabled = true
    ),
    OVERCLOCKED(
        title = "Overclocked",
        baseTickMs = 70L,
        minTickMs = 46L,
        speedStepMs = 1L,
        scoreMultiplier = 1.75f,
        badgeText = "EXTREME",
        defaultPoisonEnabled = true
    )
}

enum class BoardSize(
    val title: String,
    val columns: Int,
    val rows: Int,
    val subtitle: String
) {
    COMPACT("Compact", 15, 15, "15×15 Tight CQC"),
    STANDARD("Standard", 20, 20, "20×20 Classic Balanced"),
    EXPANSIVE("Expansive", 24, 24, "24×24 Grand Tactical");

    companion object {
        fun fromDimensions(width: Int, height: Int): BoardSize {
            val minDim = minOf(width, height)
            return when {
                minDim <= 16 -> COMPACT
                minDim >= 23 -> EXPANSIVE
                else -> STANDARD
            }
        }
    }
}

enum class ControlScheme(
    val title: String,
    val shortLabel: String,
    val description: String
) {
    DPAD(
        title = "Tactical D-Pad + Swipe",
        shortLabel = "D-Pad",
        description = "Precision 4-way directional pad below the arena plus full-area swipe support."
    ),
    SPLIT_BUTTONS(
        title = "Pro Dual-Thumb Split",
        shortLabel = "Dual Split",
        description = "Left thumb steers Left/Right, Right thumb steers Up/Down for zero-travel arcade speed."
    ),
    RELATIVE_STEER(
        title = "2-Button Relative Turn",
        shortLabel = "2-Btn Turn",
        description = "Two oversized buttons: Turn Left (↺) and Turn Right (↻) relative to your serpent's heading."
    ),
    SWIPE_ONLY(
        title = "Pure Gesture Arena",
        shortLabel = "Swipe Only",
        description = "Hides bottom controls to maximize play area. Glide or swipe anywhere between header and bottom bar."
    )
}

enum class SnakeSkin(
    val title: String,
    val subtitle: String,
    val headColor: Color,
    val bodyStartColor: Color,
    val bodyEndColor: Color,
    val eyeColor: Color,
    val glowColor: Color
) {
    CYBER_EMERALD(
        title = "Cyber Emerald",
        subtitle = "Signature Serpentis",
        headColor = Color(0xFF00FFAA),
        bodyStartColor = Color(0xFF00E676),
        bodyEndColor = Color(0xFF00897B),
        eyeColor = Color(0xFF070B19),
        glowColor = Color(0xFF00F59B)
    ),
    SOLAR_FLARE(
        title = "Solar Flare",
        subtitle = "Molten Gold & Ignis",
        headColor = Color(0xFFFFEA00),
        bodyStartColor = Color(0xFFFF9100),
        bodyEndColor = Color(0xFFFF1744),
        eyeColor = Color(0xFF1A0505),
        glowColor = Color(0xFFFFAB00)
    ),
    PLASMA_VIOLET(
        title = "Plasma Violet",
        subtitle = "Synthwave Outrun",
        headColor = Color(0xFF00E5FF),
        bodyStartColor = Color(0xFFD500F9),
        bodyEndColor = Color(0xFF651FFF),
        eyeColor = Color(0xFF0A001A),
        glowColor = Color(0xFFE040FB)
    ),
    GLACIER_FROST(
        title = "Glacier Frost",
        subtitle = "Cryo Sub-Zero",
        headColor = Color(0xFFFFFFFF),
        bodyStartColor = Color(0xFF40C4FF),
        bodyEndColor = Color(0xFF0277BD),
        eyeColor = Color(0xFF001929),
        glowColor = Color(0xFF80D8FF)
    ),
    RETRO_NOKIA(
        title = "Matrix 3310",
        subtitle = "Classic Monochrome LCD",
        headColor = Color(0xFF1B2A0A),
        bodyStartColor = Color(0xFF263812),
        bodyEndColor = Color(0xFF394F1D),
        eyeColor = Color(0xFF9BBC0F),
        glowColor = Color(0xFF8BAC0F)
    ),
    ROYAL_OBSIDIAN(
        title = "Imperial Gold",
        subtitle = "Aurum & Deep Indigo",
        headColor = Color(0xFFFFD740),
        bodyStartColor = Color(0xFFB388FF),
        bodyEndColor = Color(0xFF311B92),
        eyeColor = Color(0xFF0B0719),
        glowColor = Color(0xFFFFD740)
    ),
    INK_CHARCOAL(
        title = "Charcoal Ink",
        subtitle = "Matte Black & Slate Grey",
        headColor = Color(0xFF17191D),
        bodyStartColor = Color(0xFF2D3138),
        bodyEndColor = Color(0xFF606672),
        eyeColor = Color(0xFFF2EFE9),
        glowColor = Color(0xFF2D3138)
    ),
    IVORY_CHALK(
        title = "Soft Ivory",
        subtitle = "Warm Off-White & Stone",
        headColor = Color(0xFFF4F1EA),
        bodyStartColor = Color(0xFFE0DCD2),
        bodyEndColor = Color(0xFFAFA99C),
        eyeColor = Color(0xFF1A1C20),
        glowColor = Color(0xFFE6E2D8)
    )
}

enum class AppThemeMode(
    val title: String,
    val subtitle: String
) {
    DARK_GRAPHITE("Dark Graphite", "Matte charcoal grey (Default)"),
    MIDNIGHT_CYBER("Midnight Cyber", "Classic deep obsidian navy"),
    AMOLED_BLACK("AMOLED Black", "Pure #000000 true black"),
    SOFT_LIGHT("Soft Light", "Warm off-white, easy on eyes"),
    SYSTEM("Match Device", "Follows system light or dark")
}

enum class AppAccent(
    val title: String,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkOnPrimaryContainer: Color,
    val darkSecondary: Color,
    val darkOnSecondary: Color,
    val darkSecondaryContainer: Color,
    val darkOnSecondaryContainer: Color,
    val darkTertiary: Color,
    val darkTertiaryContainer: Color,
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color,
    val lightSecondary: Color,
    val lightOnSecondary: Color,
    val lightSecondaryContainer: Color,
    val lightOnSecondaryContainer: Color,
    val lightTertiary: Color,
    val lightTertiaryContainer: Color
) {
    EMERALD_CYAN(
        title = "Emerald & Cyan",
        darkPrimary = Color(0xFF00E696),
        darkOnPrimary = Color(0xFF0B1410),
        darkPrimaryContainer = Color(0xFF0E3829),
        darkOnPrimaryContainer = Color(0xFF6FFFC8),
        darkSecondary = Color(0xFF38D9F5),
        darkOnSecondary = Color(0xFF07161C),
        darkSecondaryContainer = Color(0xFF10343F),
        darkOnSecondaryContainer = Color(0xFF8BEAFF),
        darkTertiary = Color(0xFFFFC837),
        darkTertiaryContainer = Color(0xFF3D300C),
        lightPrimary = Color(0xFF007A4D),
        lightOnPrimary = Color(0xFFF8F6F2),
        lightPrimaryContainer = Color(0xFFCDEEE0),
        lightOnPrimaryContainer = Color(0xFF003821),
        lightSecondary = Color(0xFF006989),
        lightOnSecondary = Color(0xFFF8F6F2),
        lightSecondaryContainer = Color(0xFFCDE9F4),
        lightOnSecondaryContainer = Color(0xFF003242),
        lightTertiary = Color(0xFFA66300),
        lightTertiaryContainer = Color(0xFFF6E3BF)
    ),
    COBALT_TEAL(
        title = "Cobalt & Teal",
        darkPrimary = Color(0xFF5FA2FF),
        darkOnPrimary = Color(0xFF091426),
        darkPrimaryContainer = Color(0xFF192E4F),
        darkOnPrimaryContainer = Color(0xFFB5D4FF),
        darkSecondary = Color(0xFF2DD4BF),
        darkOnSecondary = Color(0xFF061A17),
        darkSecondaryContainer = Color(0xFF103833),
        darkOnSecondaryContainer = Color(0xFF8CF5E5),
        darkTertiary = Color(0xFFFBBF24),
        darkTertiaryContainer = Color(0xFF3D300D),
        lightPrimary = Color(0xFF1D5FD6),
        lightOnPrimary = Color(0xFFF8F6F2),
        lightPrimaryContainer = Color(0xFFD5E3FA),
        lightOnPrimaryContainer = Color(0xFF0B2963),
        lightSecondary = Color(0xFF0F766E),
        lightOnSecondary = Color(0xFFF8F6F2),
        lightSecondaryContainer = Color(0xFFCDEBE6),
        lightOnSecondaryContainer = Color(0xFF063733),
        lightTertiary = Color(0xFFB45309),
        lightTertiaryContainer = Color(0xFFF6E0C2)
    ),
    AMBER_GOLD(
        title = "Amber & Flame",
        darkPrimary = Color(0xFFFFB830),
        darkOnPrimary = Color(0xFF1F1400),
        darkPrimaryContainer = Color(0xFF453108),
        darkOnPrimaryContainer = Color(0xFFFFDF99),
        darkSecondary = Color(0xFFFF7A45),
        darkOnSecondary = Color(0xFF210C03),
        darkSecondaryContainer = Color(0xFF472011),
        darkOnSecondaryContainer = Color(0xFFFFC1A6),
        darkTertiary = Color(0xFF38BDF8),
        darkTertiaryContainer = Color(0xFF103245),
        lightPrimary = Color(0xFFB45309),
        lightOnPrimary = Color(0xFFF8F6F2),
        lightPrimaryContainer = Color(0xFFF7E0C4),
        lightOnPrimaryContainer = Color(0xFF472002),
        lightSecondary = Color(0xFFC2410C),
        lightOnSecondary = Color(0xFFF8F6F2),
        lightSecondaryContainer = Color(0xFFFAD9CA),
        lightOnSecondaryContainer = Color(0xFF4D1804),
        lightTertiary = Color(0xFF0369A1),
        lightTertiaryContainer = Color(0xFFCFE6F7)
    ),
    CRIMSON_CORAL(
        title = "Crimson & Rose",
        darkPrimary = Color(0xFFFF5C77),
        darkOnPrimary = Color(0xFF26050C),
        darkPrimaryContainer = Color(0xFF4A1622),
        darkOnPrimaryContainer = Color(0xFFFFB5C2),
        darkSecondary = Color(0xFFFF9E64),
        darkOnSecondary = Color(0xFF241105),
        darkSecondaryContainer = Color(0xFF472814),
        darkOnSecondaryContainer = Color(0xFFFFD0B3),
        darkTertiary = Color(0xFF38BDF8),
        darkTertiaryContainer = Color(0xFF103245),
        lightPrimary = Color(0xFFC21E43),
        lightOnPrimary = Color(0xFFF8F6F2),
        lightPrimaryContainer = Color(0xFFF8D2DA),
        lightOnPrimaryContainer = Color(0xFF520819),
        lightSecondary = Color(0xFFC2591A),
        lightOnSecondary = Color(0xFFF8F6F2),
        lightSecondaryContainer = Color(0xFFF8DEC9),
        lightOnSecondaryContainer = Color(0xFF4D2106),
        lightTertiary = Color(0xFF0369A1),
        lightTertiaryContainer = Color(0xFFCFE6F7)
    ),
    VIOLET_ORCHID(
        title = "Violet & Orchid",
        darkPrimary = Color(0xFFB77BFF),
        darkOnPrimary = Color(0xFF1B0930),
        darkPrimaryContainer = Color(0xFF341E52),
        darkOnPrimaryContainer = Color(0xFFE0C4FF),
        darkSecondary = Color(0xFFF472B6),
        darkOnSecondary = Color(0xFF260718),
        darkSecondaryContainer = Color(0xFF4A1834),
        darkOnSecondaryContainer = Color(0xFFFFC2E2),
        darkTertiary = Color(0xFF34D399),
        darkTertiaryContainer = Color(0xFF103B2C),
        lightPrimary = Color(0xFF6D28D9),
        lightOnPrimary = Color(0xFFF8F6F2),
        lightPrimaryContainer = Color(0xFFE5D7FA),
        lightOnPrimaryContainer = Color(0xFF2D0D63),
        lightSecondary = Color(0xFFBE185D),
        lightOnSecondary = Color(0xFFF8F6F2),
        lightSecondaryContainer = Color(0xFFF8D2E3),
        lightOnSecondaryContainer = Color(0xFF4F0725),
        lightTertiary = Color(0xFF047857),
        lightTertiaryContainer = Color(0xFFCCEBE0)
    ),
    MONOCHROME_SLATE(
        title = "Monochrome Ink",
        darkPrimary = Color(0xFFE6E8EC),
        darkOnPrimary = Color(0xFF141619),
        darkPrimaryContainer = Color(0xFF32363E),
        darkOnPrimaryContainer = Color(0xFFF2F4F7),
        darkSecondary = Color(0xFFA6AEBC),
        darkOnSecondary = Color(0xFF141619),
        darkSecondaryContainer = Color(0xFF2A2E35),
        darkOnSecondaryContainer = Color(0xFFDCE1E8),
        darkTertiary = Color(0xFFD6B97A),
        darkTertiaryContainer = Color(0xFF3A3220),
        lightPrimary = Color(0xFF272A30),
        lightOnPrimary = Color(0xFFF5F3EE),
        lightPrimaryContainer = Color(0xFFDAD7CE),
        lightOnPrimaryContainer = Color(0xFF17191D),
        lightSecondary = Color(0xFF525864),
        lightOnSecondary = Color(0xFFF5F3EE),
        lightSecondaryContainer = Color(0xFFE2DFD7),
        lightOnSecondaryContainer = Color(0xFF23262C),
        lightTertiary = Color(0xFF7A6332),
        lightTertiaryContainer = Color(0xFFEFE4CC)
    )
}

enum class ArenaTheme(
    val title: String,
    val subtitle: String,
    val boardBgStart: Color,
    val boardBgEnd: Color,
    val gridLineColor: Color,
    val wallColor: Color,
    val obstacleColor: Color,
    val isRetroLcd: Boolean = false,
    val isLightBoard: Boolean = false,
    val recommendedSkin: SnakeSkin? = null
) {
    GRAPHITE_MINIMAL(
        title = "Graphite Matte",
        subtitle = "Dark Grey & Off-White Serpent",
        boardBgStart = Color(0xFF24272C),
        boardBgEnd = Color(0xFF1B1E22),
        gridLineColor = Color(0xFF353941),
        wallColor = Color(0xFFE8E4DB),
        obstacleColor = Color(0xFF4D525D),
        isLightBoard = false,
        recommendedSkin = SnakeSkin.IVORY_CHALK
    ),
    PAPER_MINIMAL(
        title = "Soft Paper",
        subtitle = "Off-White & Charcoal Serpent",
        boardBgStart = Color(0xFFF2EFE9),
        boardBgEnd = Color(0xFFEAE6DE),
        gridLineColor = Color(0xFFD4CFC4),
        wallColor = Color(0xFF2A2D33),
        obstacleColor = Color(0xFF8B877E),
        isLightBoard = true,
        recommendedSkin = SnakeSkin.INK_CHARCOAL
    ),
    OBSIDIAN_GRID(
        title = "Obsidian Grid",
        subtitle = "Deep Cyber Navy",
        boardBgStart = Color(0xFF091024),
        boardBgEnd = Color(0xFF060A17),
        gridLineColor = Color(0xFF162447),
        wallColor = Color(0xFF00E5FF),
        obstacleColor = Color(0xFF334155)
    ),
    NOKIA_LCD(
        title = "Retro 1998 LCD",
        subtitle = "Backlit Olive Pixel Matrix",
        boardBgStart = Color(0xFF9BBC0F),
        boardBgEnd = Color(0xFF8BAC0F),
        gridLineColor = Color(0xFF7B9B0C),
        wallColor = Color(0xFF0F380F),
        obstacleColor = Color(0xFF306230),
        isRetroLcd = true
    ),
    SYNTHWAVE_DUSK(
        title = "Synthwave Dusk",
        subtitle = "Horizon Magenta & Violet",
        boardBgStart = Color(0xFF190A28),
        boardBgEnd = Color(0xFF0D0417),
        gridLineColor = Color(0xFF321450),
        wallColor = Color(0xFFFF2A85),
        obstacleColor = Color(0xFF4A1E75)
    ),
    AMOLED_PURE_BLACK(
        title = "AMOLED Black",
        subtitle = "True #000000 Pitch Black",
        boardBgStart = Color(0xFF000000),
        boardBgEnd = Color(0xFF000000),
        gridLineColor = Color(0xFF1A1A1F),
        wallColor = Color(0xFFE5E7EB),
        obstacleColor = Color(0xFF2D2D35),
        isLightBoard = false,
        recommendedSkin = null
    ),
    CARBON_TACTICAL(
        title = "Carbon Tactical",
        subtitle = "Matte Stealth Gunmetal",
        boardBgStart = Color(0xFF12151A),
        boardBgEnd = Color(0xFF0B0D10),
        gridLineColor = Color(0xFF222730),
        wallColor = Color(0xFF00F59B),
        obstacleColor = Color(0xFF3F4756)
    )
}

enum class FoodType(
    val title: String,
    val basePoints: Int,
    val growthAmount: Int,
    val color: Color,
    val lifespanTicks: Int?,
    val buffDurationTicks: Int,
    val symbol: String,
    val isHazard: Boolean = false
) {
    CYBER_APPLE(
        title = "Cyber Apple",
        basePoints = 10,
        growthAmount = 1,
        color = Color(0xFFFF2A6D),
        lifespanTicks = null,
        buffDurationTicks = 0,
        symbol = "●",
        isHazard = false
    ),
    GOLDEN_CORE(
        title = "Golden Core",
        basePoints = 50,
        growthAmount = 2,
        color = Color(0xFFFFC837),
        lifespanTicks = 55,
        buffDurationTicks = 0,
        symbol = "★",
        isHazard = false
    ),
    MAGNET_CORE(
        title = "Flux Magnet",
        basePoints = 30,
        growthAmount = 1,
        color = Color(0xFF38BDF8),
        lifespanTicks = 60,
        buffDurationTicks = 55,
        symbol = "🧲",
        isHazard = false
    ),
    CHRONO_SHARD(
        title = "Chrono Slow-Mo",
        basePoints = 25,
        growthAmount = 1,
        color = Color(0xFF00E5FF),
        lifespanTicks = 65,
        buffDurationTicks = 55,
        symbol = "⧗",
        isHazard = false
    ),
    PHASE_GHOST(
        title = "Phase Ghost",
        basePoints = 30,
        growthAmount = 1,
        color = Color(0xFFB565FF),
        lifespanTicks = 60,
        buffDurationTicks = 50,
        symbol = "◈",
        isHazard = false
    ),
    SCORE_OVERDRIVE(
        title = "2x Overdrive",
        basePoints = 25,
        growthAmount = 1,
        color = Color(0xFF00F59B),
        lifespanTicks = 60,
        buffDurationTicks = 65,
        symbol = "⚡",
        isHazard = false
    ),
    SHRINK_CAPSULE(
        title = "Tail Trimmer",
        basePoints = 35,
        growthAmount = -3,
        color = Color(0xFFFF8C42),
        lifespanTicks = 55,
        buffDurationTicks = 0,
        symbol = "✂",
        isHazard = false
    ),
    POISON_SKULL(
        title = "Poison Skull",
        basePoints = 0,
        growthAmount = 0,
        color = Color(0xFFA3E635),
        lifespanTicks = 45,
        buffDurationTicks = 0,
        symbol = "☠",
        isHazard = true
    );

    val isSpecialOrb: Boolean
        get() = this != CYBER_APPLE && !isHazard
}

@Immutable
data class SpawnedFood(
    val id: Long,
    val position: GridPoint,
    val type: FoodType,
    val spawnedAtTick: Int,
    val expiresAtTick: Int?
) {
    fun remainingFraction(currentTick: Int): Float {
        val expires = expiresAtTick ?: return 1f
        val total = (expires - spawnedAtTick).coerceAtLeast(1)
        val left = (expires - currentTick).coerceAtLeast(0)
        return (left.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    }
}

@Immutable
data class PortalPair(
    val id: Int,
    val entryA: GridPoint,
    val entryB: GridPoint,
    val colorHex: Long
)

@Immutable
data class ActiveBuff(
    val type: FoodType,
    val remainingTicks: Int,
    val totalTicks: Int
) {
    val progress: Float
        get() = (remainingTicks.toFloat() / totalTicks.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
}

@Immutable
data class ParticleBurst(
    val id: Long,
    val gridX: Float,
    val gridY: Float,
    val color: Color,
    val createdAtTick: Int
)

enum class GameStatus {
    READY,
    RUNNING,
    PAUSED,
    GAME_OVER,
    VICTORY,
    TIME_UP
}

enum class DeathReason(val message: String) {
    NONE(""),
    WALL_COLLISION("Perimeter Containment Wall Impact"),
    SELF_COLLISION("Self-Body Tail Collision"),
    OBSTACLE_COLLISION("Labyrinth Fortification Impact"),
    POISON_CONSUMED("Ingested a Toxic Poison Skull"),
    TIME_EXPIRED("120s Blitz Clock Expired"),
    BOARD_CLEARED("100% Grid Capacity Reached!")
}

enum class PoisonMode(
    val title: String,
    val shortLabel: String,
    val skullCount: Int,
    val scoreMultiplier: Float
) {
    OFF("No Poison", "Off", 0, 1.00f),
    SINGLE("1 Skull", "1 Skull", 1, 1.15f),
    DOUBLE("2 Skulls", "2 Skulls", 2, 1.30f),
    TRIPLE("3 Skulls", "3 Skulls", 3, 1.48f)
}

enum class PowerUpsMode(
    val title: String,
    val shortLabel: String,
    val description: String,
    val maxSpecialFoods: Int,
    val spawnChance: Float,
    val applesPerGuaranteedSpawn: Int,
    val scoreMultiplier: Float
) {
    CLASSIC_NONE(
        title = "No Power-Ups",
        shortLabel = "None",
        description = "Pure skill: only Cyber Apples (and Poison Skulls if enabled) spawn. No bonus orbs or power-ups.",
        maxSpecialFoods = 0,
        spawnChance = 0f,
        applesPerGuaranteedSpawn = 0,
        scoreMultiplier = 1.20f
    ),
    STANDARD(
        title = "Standard",
        shortLabel = "Standard",
        description = "Balanced power-up frequency (up to 1 special orb).",
        maxSpecialFoods = 1,
        spawnChance = 0.25f,
        applesPerGuaranteedSpawn = 6,
        scoreMultiplier = 1.00f
    ),
    ABUNDANT(
        title = "Frequent",
        shortLabel = "Frequent",
        description = "High-frequency power-ups (up to 2 special orbs at once).",
        maxSpecialFoods = 2,
        spawnChance = 0.55f,
        applesPerGuaranteedSpawn = 3,
        scoreMultiplier = 0.85f
    )
}

enum class FoodCountMode(
    val title: String,
    val shortLabel: String,
    val appleCount: Int,
    val scoreMultiplier: Float
) {
    ONE("1 Apple", "1", 1, 1.00f),
    TWO("2 Apples", "2", 2, 0.92f),
    THREE("3 Apples", "3", 3, 0.84f)
}

enum class DifficultyRating(
    val title: String,
    val color: Color
) {
    RELAXED("Relaxed", Color(0xFF38BDF8)),
    STANDARD("Standard", Color(0xFF00E696)),
    CHALLENGING("Challenging", Color(0xFFFFC837)),
    HARD("Hard", Color(0xFFFF8C42)),
    BRUTAL("Brutal", Color(0xFFFF4D6D)),
    EXTREME("Extreme", Color(0xFFE040FB))
}

@Immutable
data class MultiplierFactor(
    val label: String,
    val valueText: String,
    val multiplier: Float
)

@Immutable
data class ScoreMultiplierBreakdown(
    val totalMultiplier: Float,
    val rating: DifficultyRating,
    val normalizedDifficulty: Float,
    val factors: List<MultiplierFactor>
) {
    fun formatTotal(): String = formatMultiplier(totalMultiplier)

    companion object {
        fun formatMultiplier(value: Float): String = String.format(Locale.ROOT, "%.2f×", value)
    }
}

object ScoreMultiplierCalculator {
    const val BASELINE_AREA_CELLS = 400f // 20x20 Standard grid
    const val AREA_EXPONENT = 0.28
    const val MIN_AREA_MULTIPLIER = 0.75f
    const val MAX_AREA_MULTIPLIER = 1.32f
    const val DYNAMIC_SCALING_ON_MULT = 1.00f
    const val DYNAMIC_SCALING_OFF_MULT = 0.85f
    const val MIN_TOTAL_MULTIPLIER = 0.30f
    const val MAX_TOTAL_MULTIPLIER = 6.00f

    fun computeAreaMultiplier(boardWidth: Int, boardHeight: Int): Float {
        val cells = (boardWidth.coerceAtLeast(1) * boardHeight.coerceAtLeast(1)).coerceIn(100, 2304).toDouble()
        return (BASELINE_AREA_CELLS.toDouble() / cells).pow(AREA_EXPONENT).toFloat()
            .coerceIn(MIN_AREA_MULTIPLIER, MAX_AREA_MULTIPLIER)
    }

    fun calculate(
        mode: GameMode,
        labyrinthLayout: LabyrinthLayout,
        difficulty: Difficulty,
        dynamicSpeedScaling: Boolean,
        boardWidth: Int,
        boardHeight: Int,
        poisonMode: PoisonMode,
        powerUpsMode: PowerUpsMode,
        foodCountMode: FoodCountMode
    ): ScoreMultiplierBreakdown {
        val modeMult = mode.scoreMultiplier
        val layoutMult = if (mode == GameMode.LABYRINTH) labyrinthLayout.scoreMultiplier else 1.00f
        val speedMult = difficulty.scoreMultiplier
        val scalingMult = if (dynamicSpeedScaling) DYNAMIC_SCALING_ON_MULT else DYNAMIC_SCALING_OFF_MULT
        val areaMult = computeAreaMultiplier(boardWidth, boardHeight)
        val poisonMult = poisonMode.scoreMultiplier
        val powerUpsMult = powerUpsMode.scoreMultiplier
        val foodMult = foodCountMode.scoreMultiplier

        val rawProduct = modeMult.toDouble() *
            layoutMult.toDouble() *
            speedMult.toDouble() *
            scalingMult.toDouble() *
            areaMult.toDouble() *
            poisonMult.toDouble() *
            powerUpsMult.toDouble() *
            foodMult.toDouble()
        val roundedTotal = ((rawProduct.coerceIn(MIN_TOTAL_MULTIPLIER.toDouble(), MAX_TOTAL_MULTIPLIER.toDouble())) * 100.0)
            .roundToInt() / 100f

        val rating = ratingForMultiplier(roundedTotal)
        val minLog = ln(MIN_TOTAL_MULTIPLIER.toDouble())
        val maxLog = ln(MAX_TOTAL_MULTIPLIER.toDouble())
        val curLog = ln(roundedTotal.toDouble().coerceIn(MIN_TOTAL_MULTIPLIER.toDouble(), MAX_TOTAL_MULTIPLIER.toDouble()))
        val normalized = ((curLog - minLog) / (maxLog - minLog)).toFloat().coerceIn(0f, 1f)

        val factors = buildList {
            add(MultiplierFactor("Arena Mode", mode.title, modeMult))
            if (mode == GameMode.LABYRINTH) {
                add(MultiplierFactor("Sector Map", labyrinthLayout.title, layoutMult))
            }
            add(MultiplierFactor("Speed Tier", difficulty.title, speedMult))
            add(MultiplierFactor("Speed Scaling", if (dynamicSpeedScaling) "On" else "Off", scalingMult))
            add(MultiplierFactor("Play Area", "${boardWidth}×${boardHeight}", areaMult))
            add(MultiplierFactor("Poison Skulls", poisonMode.shortLabel, poisonMult))
            add(MultiplierFactor("Power-Ups", powerUpsMode.shortLabel, powerUpsMult))
            add(MultiplierFactor("Apples on Grid", foodCountMode.title, foodMult))
        }

        return ScoreMultiplierBreakdown(
            totalMultiplier = roundedTotal,
            rating = rating,
            normalizedDifficulty = normalized,
            factors = factors
        )
    }

    fun calculate(
        settings: GameSettings,
        boardWidth: Int = settings.boardSize.columns,
        boardHeight: Int = settings.boardSize.rows
    ): ScoreMultiplierBreakdown = calculate(
        mode = settings.gameMode,
        labyrinthLayout = settings.labyrinthLayout,
        difficulty = settings.difficulty,
        dynamicSpeedScaling = settings.dynamicSpeedScaling,
        boardWidth = boardWidth,
        boardHeight = boardHeight,
        poisonMode = settings.poisonMode,
        powerUpsMode = settings.powerUpsMode,
        foodCountMode = settings.foodCountMode
    )

    fun ratingForMultiplier(multiplier: Float): DifficultyRating = when {
        multiplier < 0.80f -> DifficultyRating.RELAXED
        multiplier < 1.15f -> DifficultyRating.STANDARD
        multiplier < 1.65f -> DifficultyRating.CHALLENGING
        multiplier < 2.50f -> DifficultyRating.HARD
        multiplier < 3.75f -> DifficultyRating.BRUTAL
        else -> DifficultyRating.EXTREME
    }
}

@Immutable
data class GameSettings(
    val gameMode: GameMode = GameMode.CLASSIC,
    val difficulty: Difficulty = Difficulty.ARCADE,
    val boardSize: BoardSize = BoardSize.STANDARD,
    val fullAreaGrid: Boolean = false,
    val poisonMode: PoisonMode = PoisonMode.OFF,
    val powerUpsMode: PowerUpsMode = PowerUpsMode.STANDARD,
    val foodCountMode: FoodCountMode = FoodCountMode.ONE,
    val controlScheme: ControlScheme = ControlScheme.SWIPE_ONLY,
    val appThemeMode: AppThemeMode = AppThemeMode.DARK_GRAPHITE,
    val appAccent: AppAccent = AppAccent.EMERALD_CYAN,
    val useDynamicColors: Boolean = false,
    val snakeSkin: SnakeSkin = SnakeSkin.CYBER_EMERALD,
    val arenaTheme: ArenaTheme = ArenaTheme.GRAPHITE_MINIMAL,
    val labyrinthLayout: LabyrinthLayout = LabyrinthLayout.CROSSHAIR_PILLARS,
    val dynamicSpeedScaling: Boolean = true,
    val soundEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val showGridLines: Boolean = true,
    val smoothMovement: Boolean = true,
    val swipeSensitivity: Float = 1.0f,
    val reducedMotion: Boolean = false
) {
    val poisonEnabled: Boolean
        get() = poisonMode != PoisonMode.OFF
}

@Immutable
data class GameState(
    val mode: GameMode = GameMode.CLASSIC,
    val difficulty: Difficulty = Difficulty.ARCADE,
    val boardWidth: Int = 20,
    val boardHeight: Int = 20,
    val labyrinthLayout: LabyrinthLayout = LabyrinthLayout.CROSSHAIR_PILLARS,
    val dynamicSpeedScaling: Boolean = true,
    val poisonMode: PoisonMode = PoisonMode.OFF,
    val powerUpsMode: PowerUpsMode = PowerUpsMode.STANDARD,
    val foodCountMode: FoodCountMode = FoodCountMode.ONE,
    val scoreMultiplier: Float = 1.00f,
    val snake: List<GridPoint> = emptyList(),
    val previousSnake: List<GridPoint> = emptyList(),
    val direction: Direction = Direction.RIGHT,
    val queuedDirections: List<Direction> = emptyList(),
    val obstacles: Set<GridPoint> = emptySet(),
    val portals: List<PortalPair> = emptyList(),
    val foods: List<SpawnedFood> = emptyList(),
    val activeBuffs: List<ActiveBuff> = emptyList(),
    val recentBursts: List<ParticleBurst> = emptyList(),
    val lastPoisonPosition: GridPoint? = null,
    val nextPoisonSpawnTick: Int = 0,
    val score: Int = 0,
    val initialHighScoreForMode: Int = 0,
    val highScoreForMode: Int = 0,
    val applesEaten: Int = 0,
    val goldenEaten: Int = 0,
    val powerUpsCollected: Int = 0,
    val portalsUsed: Int = 0,
    val comboCount: Int = 1,
    val maxComboReached: Int = 1,
    val ticksSinceLastEat: Int = 0,
    val comboWindowTicks: Int = 18,
    val currentTick: Int = 0,
    val currentTickIntervalMs: Long = 135L,
    val remainingBlitzMillis: Long = 120_000L,
    val elapsedPlayMillis: Long = 0L,
    val pendingGrowth: Int = 0,
    val status: GameStatus = GameStatus.READY,
    val deathReason: DeathReason = DeathReason.NONE,
    val isNewHighScore: Boolean = false
) {
    val isPhaseGhostActive: Boolean
        get() = activeBuffs.any { it.type == FoodType.PHASE_GHOST && it.remainingTicks > 0 }

    val isSlowMoActive: Boolean
        get() = activeBuffs.any { it.type == FoodType.CHRONO_SHARD && it.remainingTicks > 0 }

    val isOverdriveActive: Boolean
        get() = activeBuffs.any { it.type == FoodType.SCORE_OVERDRIVE && it.remainingTicks > 0 }

    val isMagnetActive: Boolean
        get() = activeBuffs.any { it.type == FoodType.MAGNET_CORE && it.remainingTicks > 0 }

    val snakeLength: Int
        get() = snake.size

    fun matchesSettings(settings: GameSettings, targetGrid: Pair<Int, Int>? = null): Boolean {
        if (mode != settings.gameMode) return false
        if (mode == GameMode.LABYRINTH && labyrinthLayout != settings.labyrinthLayout) return false
        if (difficulty != settings.difficulty) return false
        if (dynamicSpeedScaling != settings.dynamicSpeedScaling) return false
        if (poisonMode != settings.poisonMode) return false
        if (powerUpsMode != settings.powerUpsMode) return false
        if (foodCountMode != settings.foodCountMode) return false
        return if (settings.fullAreaGrid) {
            targetGrid == null || (boardWidth == targetGrid.first && boardHeight == targetGrid.second)
        } else {
            boardWidth == settings.boardSize.columns && boardHeight == settings.boardSize.rows
        }
    }
}

@Immutable
data class AchievementDef(
    val id: String,
    val title: String,
    val description: String,
    val targetValue: Int,
    val badgeSymbol: String
)

object AchievementCatalog {
    val ALL = listOf(
        AchievementDef(
            id = "first_byte",
            title = "First Byte",
            description = "Consume your first 10 Cyber Apples across any arena.",
            targetValue = 10,
            badgeSymbol = "●"
        ),
        AchievementDef(
            id = "combo_striker",
            title = "Chain Reactor",
            description = "Reach a 5x Rapid Consumption Combo in a single run.",
            targetValue = 5,
            badgeSymbol = "⚡"
        ),
        AchievementDef(
            id = "golden_hunter",
            title = "Aurum Collector",
            description = "Capture 10 timed Golden Cores before they vanish.",
            targetValue = 10,
            badgeSymbol = "★"
        ),
        AchievementDef(
            id = "serpent_centurion",
            title = "Mega Serpent",
            description = "Grow your serpent to a length of 35 segments in one game.",
            targetValue = 35,
            badgeSymbol = "🐍"
        ),
        AchievementDef(
            id = "labyrinth_master",
            title = "Maze Tactician",
            description = "Score at least 500 points in Tactical Labyrinth mode.",
            targetValue = 500,
            badgeSymbol = "❖"
        ),
        AchievementDef(
            id = "portal_jumper",
            title = "Quantum Navigator",
            description = "Warp through dimensional portals 15 times.",
            targetValue = 15,
            badgeSymbol = "◎"
        ),
        AchievementDef(
            id = "hyper_survivor",
            title = "Overclocked Reflex",
            description = "Score 800+ points on Hyper or Overclocked speed.",
            targetValue = 800,
            badgeSymbol = "🔥"
        ),
        AchievementDef(
            id = "blitz_sprinter",
            title = "Blitz Champion",
            description = "Score 1,000+ points in Time Blitz 120s mode.",
            targetValue = 1000,
            badgeSymbol = "⏱"
        ),
        AchievementDef(
            id = "arcade_veteran",
            title = "Arcade Veteran",
            description = "Complete 15 total arena runs across all game modes.",
            targetValue = 15,
            badgeSymbol = "🏆"
        ),
        AchievementDef(
            id = "high_roller",
            title = "Apex Predator",
            description = "Achieve a single-run score of 2,000 points or higher.",
            targetValue = 2000,
            badgeSymbol = "👑"
        )
    )
}
