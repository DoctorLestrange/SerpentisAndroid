package com.doctorlestrange.serpentis.engine

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

class ArcadeFeedbackManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val poolLock = Any()

    private val vibrator: Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()

    private val soundPool: SoundPool? = runCatching {
        SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
    }.getOrNull()

    @Volatile
    private var turnSoundId: Int = 0
    @Volatile
    private var appleSoundId: Int = 0
    @Volatile
    private var goldenSoundId: Int = 0
    @Volatile
    private var portalSoundId: Int = 0
    @Volatile
    private var gameOverSoundId: Int = 0
    @Volatile
    private var victorySoundId: Int = 0
    @Volatile
    private var isReleased: Boolean = false

    private data class ToneStep(
        val freqHz: Double,
        val durationMs: Int,
        val volume: Float
    )

    init {
        if (soundPool != null) {
            scope.launch {
                preloadSounds()
            }
        }
    }

    private fun preloadSounds() {
        runCatching {
            val pool = soundPool ?: return
            val dir = File(appContext.cacheDir, SFX_CACHE_DIR)
            if (!dir.exists()) {
                dir.mkdirs()
            }

            turnSoundId = loadOrCreateWav(
                pool = pool,
                file = File(dir, "turn.wav"),
                steps = listOf(ToneStep(540.0, 22, 0.22f))
            )
            appleSoundId = loadOrCreateWav(
                pool = pool,
                file = File(dir, "apple.wav"),
                steps = listOf(
                    ToneStep(575.0, 42, 0.34f),
                    ToneStep(720.0, 62, 0.38f)
                )
            )
            goldenSoundId = loadOrCreateWav(
                pool = pool,
                file = File(dir, "golden.wav"),
                steps = listOf(
                    ToneStep(587.33, 45, 0.34f),
                    ToneStep(783.99, 45, 0.36f),
                    ToneStep(1046.50, 85, 0.40f)
                )
            )
            portalSoundId = loadOrCreateWav(
                pool = pool,
                file = File(dir, "portal.wav"),
                steps = listOf(
                    ToneStep(380.0, 35, 0.30f),
                    ToneStep(620.0, 35, 0.32f),
                    ToneStep(920.0, 45, 0.32f)
                )
            )
            gameOverSoundId = loadOrCreateWav(
                pool = pool,
                file = File(dir, "gameover.wav"),
                steps = listOf(
                    ToneStep(440.0, 90, 0.38f),
                    ToneStep(370.0, 90, 0.36f),
                    ToneStep(311.13, 100, 0.34f),
                    ToneStep(220.0, 180, 0.38f)
                )
            )
            victorySoundId = loadOrCreateWav(
                pool = pool,
                file = File(dir, "victory.wav"),
                steps = listOf(
                    ToneStep(523.25, 65, 0.36f),
                    ToneStep(659.25, 65, 0.36f),
                    ToneStep(783.99, 65, 0.38f),
                    ToneStep(1046.50, 150, 0.42f)
                )
            )
        }
    }

    private fun loadOrCreateWav(pool: SoundPool, file: File, steps: List<ToneStep>): Int {
        if (isReleased) return 0
        if (!file.exists() || file.length() <= 44L) {
            val pcm = synthesizePcm(steps)
            writeWavFile(file, pcm, SAMPLE_RATE)
        }
        return synchronized(poolLock) {
            if (isReleased) 0 else pool.load(file.absolutePath, 1)
        }
    }

    fun onTurn(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (hapticsEnabled) {
            vibrateTickAsync(12L, 45)
        }
        if (soundEnabled) {
            playSound(turnSoundId, volume = 0.85f, rate = 1.0f)
        }
    }

    fun onEatApple(combo: Int, soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (hapticsEnabled) {
            vibrateTickAsync(24L, 120)
        }
        if (soundEnabled) {
            // Pitch-shift a single cached clip cleanly across combos 1x..8x with zero extra memory
            val rate = (1.0f + (combo.coerceIn(1, 8) - 1) * 0.085f).coerceIn(0.8f, 1.8f)
            playSound(appleSoundId, volume = 1.0f, rate = rate)
        }
    }

    fun onEatGoldenOrPowerUp(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (hapticsEnabled) {
            vibratePatternAsync(longArrayOf(0, 25, 30, 40), intArrayOf(0, 160, 0, 220))
        }
        if (soundEnabled) {
            playSound(goldenSoundId, volume = 1.0f, rate = 1.0f)
        }
    }

    fun onPortalWarp(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (hapticsEnabled) {
            vibrateTickAsync(32L, 150)
        }
        if (soundEnabled) {
            playSound(portalSoundId, volume = 1.0f, rate = 1.0f)
        }
    }

    fun onGameOver(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (hapticsEnabled) {
            vibratePatternAsync(longArrayOf(0, 60, 40, 110), intArrayOf(0, 200, 0, 255))
        }
        if (soundEnabled) {
            playSound(gameOverSoundId, volume = 1.0f, rate = 1.0f)
        }
    }

    fun onVictory(soundEnabled: Boolean, hapticsEnabled: Boolean) {
        if (hapticsEnabled) {
            vibratePatternAsync(longArrayOf(0, 40, 30, 40, 30, 90), intArrayOf(0, 180, 0, 200, 0, 255))
        }
        if (soundEnabled) {
            playSound(victorySoundId, volume = 1.0f, rate = 1.0f)
        }
    }

    private fun playSound(soundId: Int, volume: Float, rate: Float) {
        if (isReleased || soundId == 0) return
        val pool = soundPool ?: return
        scope.launch {
            runCatching {
                synchronized(poolLock) {
                    if (!isReleased) {
                        pool.play(soundId, volume, volume, 1, 0, rate)
                    }
                }
            }
        }
    }

    private fun vibrateTickAsync(durationMs: Long, amplitude: Int) {
        if (isReleased) return
        val v = vibrator ?: return
        scope.launch {
            runCatching {
                if (!v.hasVibrator()) return@runCatching
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val safeAmplitude = if (v.hasAmplitudeControl()) {
                        amplitude.coerceIn(1, 255)
                    } else {
                        VibrationEffect.DEFAULT_AMPLITUDE
                    }
                    v.vibrate(VibrationEffect.createOneShot(durationMs, safeAmplitude))
                } else {
                    @Suppress("DEPRECATION")
                    v.vibrate(durationMs)
                }
            }
        }
    }

    private fun vibratePatternAsync(timings: LongArray, amplitudes: IntArray) {
        if (isReleased) return
        val v = vibrator ?: return
        scope.launch {
            runCatching {
                if (!v.hasVibrator()) return@runCatching
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val effect = if (v.hasAmplitudeControl()) {
                        VibrationEffect.createWaveform(timings, amplitudes, -1)
                    } else {
                        VibrationEffect.createWaveform(timings, -1)
                    }
                    v.vibrate(effect)
                } else {
                    @Suppress("DEPRECATION")
                    v.vibrate(timings, -1)
                }
            }
        }
    }

    private fun synthesizePcm(steps: List<ToneStep>): ShortArray {
        val totalDurationMs = steps.sumOf { it.durationMs }
        val totalSamples = ((SAMPLE_RATE * totalDurationMs) / 1000).coerceAtLeast(1)
        val pcm = ShortArray(totalSamples)
        var sampleIndex = 0

        for (step in steps) {
            val stepSamples = (SAMPLE_RATE * step.durationMs) / 1000
            val fadeSamples = (stepSamples / 6).coerceAtLeast(1)
            for (i in 0 until stepSamples) {
                if (sampleIndex >= totalSamples) break
                val env = when {
                    i < fadeSamples -> i.toFloat() / fadeSamples
                    i > stepSamples - fadeSamples -> (stepSamples - i).toFloat() / fadeSamples
                    else -> 1f
                }
                val angle = 2.0 * PI * i * step.freqHz / SAMPLE_RATE
                val rawSine = sin(angle)
                val wave = (rawSine * 0.7 + (if (rawSine >= 0) 0.3 else -0.3))
                val sampleValue = (wave * step.volume * env * Short.MAX_VALUE).toInt()
                    .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                    .toShort()
                pcm[sampleIndex++] = sampleValue
            }
        }
        return pcm
    }

    private fun writeWavFile(file: File, pcm: ShortArray, sampleRate: Int) {
        val dataSize = pcm.size * 2
        val totalSize = 36 + dataSize
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put('R'.code.toByte())
            put('I'.code.toByte())
            put('F'.code.toByte())
            put('F'.code.toByte())
            putInt(totalSize)
            put('W'.code.toByte())
            put('A'.code.toByte())
            put('V'.code.toByte())
            put('E'.code.toByte())
            put('f'.code.toByte())
            put('m'.code.toByte())
            put('t'.code.toByte())
            put(' '.code.toByte())
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(1) // Mono
            putInt(sampleRate)
            putInt(sampleRate * 2) // Byte rate (16-bit mono)
            putShort(2) // Block align
            putShort(16) // Bits per sample
            put('d'.code.toByte())
            put('a'.code.toByte())
            put('t'.code.toByte())
            put('a'.code.toByte())
            putInt(dataSize)
        }

        val pcmBytes = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (sample in pcm) {
            pcmBytes.putShort(sample)
        }

        val tmpFile = File(file.parentFile, "${file.name}.tmp")
        FileOutputStream(tmpFile).use { out ->
            out.write(header.array())
            out.write(pcmBytes.array())
        }
        if (!tmpFile.renameTo(file)) {
            tmpFile.copyTo(file, overwrite = true)
            tmpFile.delete()
        }
    }

    fun release() {
        synchronized(poolLock) {
            isReleased = true
            runCatching {
                soundPool?.release()
            }
        }
        scope.cancel()
    }

    companion object {
        private const val SAMPLE_RATE = 22050
        private const val SFX_CACHE_DIR = "serpentis_sfx_v1"
    }
}
