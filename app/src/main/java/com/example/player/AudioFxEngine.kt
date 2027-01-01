package com.example.player

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/**
 * Persistent audio effects configuration shared between Video Player and Background Music Service.
 */
data class AudioFxSettings(
    val enabled: Boolean = false,
    /** Normalized band levels in range -1000..+1000 mapped to device Equalizer millibels. */
    val bandLevelsNormalized: List<Int> = listOf(0, 0, 0, 0, 0),
    /** Bass boost strength 0..1000 */
    val bassBoostStrength: Int = 0,
    /** Virtualizer strength 0..1000 */
    val virtualizerStrength: Int = 0,
    /** Software/hardware loudness amplification gain in millibels (0..1500 mB ≈ +15 dB) */
    val loudnessGainMb: Int = 0,
    /** Left/right stereo balance: -1f = full left, 0f = center, +1f = full right */
    val balance: Float = 0f,
    /** Downmix stereo to mono */
    val mono: Boolean = false,
)

data class EqBandInfo(
    val index: Short,
    val centerFreqHz: Int,
    val normalizedLevel: Int,
) {
    val label: String
        get() = if (centerFreqHz >= 1000) "${centerFreqHz / 1000} kHz" else "$centerFreqHz Hz"
}

enum class EqPreset(val label: String, val bands: List<Int>) {
    FLAT("Flat", listOf(0, 0, 0, 0, 0)),
    BASS("Bass", listOf(700, 450, 100, 0, 150)),
    ROCK("Rock", listOf(550, 250, -150, 300, 600)),
    POP("Pop", listOf(-100, 300, 500, 300, -100)),
    VOCAL("Vocal", listOf(-250, 0, 550, 500, 100)),
    CINEMA("Cinema", listOf(500, 200, -100, 250, 450)),
    TREBLE("Treble", listOf(-100, 0, 200, 550, 750)),
}

/**
 * Real PCM 16-bit AudioProcessor for Left/Right Stereo Balance and Mono downmix inside ExoPlayer.
 */
@OptIn(UnstableApi::class)
class BalanceMonoAudioProcessor(
    private val settingsProvider: () -> AudioFxSettings,
) : BaseAudioProcessor() {

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat,
    ): AudioProcessor.AudioFormat {
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount >= 1) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val fx = settingsProvider()
        val channels = inputAudioFormat.channelCount
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        val balance = fx.balance.coerceIn(-1f, 1f)
        val mono = fx.mono

        if ((balance == 0f && !mono) || channels < 2) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val leftGain = if (balance > 0f) (1f - balance).coerceIn(0f, 1f) else 1f
        val rightGain = if (balance < 0f) (1f + balance).coerceIn(0f, 1f) else 1f
        val frameSize = channels * 2

        while (inputBuffer.remaining() >= frameSize) {
            val lRaw = inputBuffer.short.toInt()
            val rRaw = inputBuffer.short.toInt()
            if (mono) {
                val mixed = ((lRaw + rRaw) / 2f)
                val outL = (mixed * leftGain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                val outR = (mixed * rightGain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                outputBuffer.putShort(outL.toShort())
                outputBuffer.putShort(outR.toShort())
            } else {
                val outL = (lRaw * leftGain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                val outR = (rRaw * rightGain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                outputBuffer.putShort(outL.toShort())
                outputBuffer.putShort(outR.toShort())
            }
            for (c in 2 until channels) {
                outputBuffer.putShort(inputBuffer.short)
            }
        }
        while (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer.get())
        }
        outputBuffer.flip()
    }
}

/**
 * Shared live FX bridge holding the latest AudioFxSettings so both ExoPlayer's
 * BalanceMonoAudioProcessor and android.media.audiofx sessions stay in sync.
 */
object LiveAudioFxBridge {
    @Volatile
    var current: AudioFxSettings = AudioFxSettings()

    private val managers = mutableSetOf<AudioFxManager>()

    @Synchronized
    fun register(manager: AudioFxManager) {
        managers.add(manager)
        manager.apply(current)
    }

    @Synchronized
    fun unregister(manager: AudioFxManager) {
        managers.remove(manager)
    }

    @Synchronized
    fun update(settings: AudioFxSettings) {
        current = settings
        managers.forEach { it.apply(settings) }
    }
}

/**
 * Wraps real Android Equalizer, BassBoost, Virtualizer, and LoudnessEnhancer attached
 * to an ExoPlayer audioSessionId. All failures on unsupported OEM devices/emulators are caught safely.
 */
class AudioFxManager(private val audioSessionId: Int) {
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    val isEqualizerSupported: Boolean get() = equalizer != null
    val isBassBoostSupported: Boolean get() = bassBoost != null
    val isVirtualizerSupported: Boolean get() = virtualizer != null
    val isLoudnessSupported: Boolean get() = loudnessEnhancer != null

    init {
        if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) {
            equalizer = runCatching { Equalizer(0, audioSessionId) }.getOrNull()
            bassBoost = runCatching { BassBoost(0, audioSessionId) }.getOrNull()
            virtualizer = runCatching { Virtualizer(0, audioSessionId) }.getOrNull()
            loudnessEnhancer = runCatching { LoudnessEnhancer(audioSessionId) }.getOrNull()
        }
        LiveAudioFxBridge.register(this)
    }

    fun bandInfos(current: AudioFxSettings): List<EqBandInfo> {
        val eq = equalizer ?: return emptyList()
        return runCatching {
            val count = eq.numberOfBands.toInt().coerceAtLeast(0)
            List(count) { i ->
                val band = i.toShort()
                val freqHz = eq.getCenterFreq(band) / 1000
                val norm = current.bandLevelsNormalized.getOrElse(i) { 0 }
                EqBandInfo(index = band, centerFreqHz = freqHz, normalizedLevel = norm)
            }
        }.getOrDefault(emptyList())
    }

    fun apply(settings: AudioFxSettings) {
        runCatching {
            equalizer?.let { eq ->
                eq.enabled = settings.enabled
                val range = eq.bandLevelRange
                if (range != null && range.size >= 2) {
                    val minMb = range[0].toInt()
                    val maxMb = range[1].toInt()
                    val bands = eq.numberOfBands.toInt()
                    for (i in 0 until bands) {
                        val norm = settings.bandLevelsNormalized.getOrElse(i) { 0 }.coerceIn(-1000, 1000)
                        val mapped = if (norm >= 0) {
                            (norm / 1000f * maxMb).roundToInt()
                        } else {
                            (-norm / 1000f * minMb).roundToInt()
                        }.coerceIn(minMb, maxMb).toShort()
                        eq.setBandLevel(i.toShort(), mapped)
                    }
                }
            }
        }
        runCatching {
            bassBoost?.let { bb ->
                bb.enabled = settings.enabled && settings.bassBoostStrength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(settings.bassBoostStrength.coerceIn(0, 1000).toShort())
                }
            }
        }
        runCatching {
            virtualizer?.let { v ->
                v.enabled = settings.enabled && settings.virtualizerStrength > 0
                if (v.strengthSupported) {
                    v.setStrength(settings.virtualizerStrength.coerceIn(0, 1000).toShort())
                }
            }
        }
        runCatching {
            loudnessEnhancer?.let { le ->
                le.enabled = settings.enabled && settings.loudnessGainMb > 0
                le.setTargetGain(settings.loudnessGainMb.coerceIn(0, 1500))
            }
        }
    }

    fun release() {
        LiveAudioFxBridge.unregister(this)
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
    }
}
