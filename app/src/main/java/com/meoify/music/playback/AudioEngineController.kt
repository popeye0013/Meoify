package com.meoify.music.playback

import android.content.Context
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.cos
import kotlin.math.sin

enum class SoundMode(val label: String) {
    DYNAMIC("Dynamic AI"),
    MUSIC("Music"),
    CINEMA("Cinema"),
    VOICE("Voice"),
    GAMING("Gaming"),
    BASS_BOOST("Bass Boost"),
    CUSTOM("Custom"),
}

enum class OutputDeviceProfile(val label: String) {
    OVER_EAR("Over-Ear"),
    TWS_EARBUDS("TWS Earbuds"),
    PHONE_SPEAKER("Phone Speaker"),
    CAR_AUDIO("Car Audio"),
    BLUETOOTH_SPEAKER("BT Speaker"),
}

enum class RoomAcoustics(val label: String, val reverbPreset: Short) {
    OFF("Off", PresetReverb.PRESET_NONE),
    STUDIO("Studio", PresetReverb.PRESET_SMALLROOM),
    CONCERT_HALL("Concert Hall", PresetReverb.PRESET_LARGEHALL),
    ARENA("Arena", PresetReverb.PRESET_PLATE),
}

enum class AvlMode(val label: String) {
    OFF("Off"),
    NIGHT("Night"),
    MEDIUM("Medium"),
    MAX("Max"),
}

enum class EqBandCount(val count: Int, val label: String) {
    TEN(10, "10-Band"),
    THIRTY_ONE(31, "31-Band"),
}

@Serializable
data class EqualizerState(
    val enabled: Boolean = true,
    val bypassed: Boolean = false,
    val soundMode: SoundMode = SoundMode.MUSIC,
    val aiAutoTune: Boolean = false,
    val deviceProfile: OutputDeviceProfile = OutputDeviceProfile.OVER_EAR,
    val bandCount: EqBandCount = EqBandCount.TEN,
    val bands10: List<Float> = List(10) { 0f },
    val bands31: List<Float> = List(31) { 0f },
    val qFactor: Float = 1.4f,
    val preAmpDb: Float = 0f,
    val surroundVirtualizer: Float = 0.35f,
    val subBassEnhancer: Float = 0.25f,
    val vocalClarity: Float = 0.20f,
    val airBrilliance: Float = 0.25f,
    val roomAcoustics: RoomAcoustics = RoomAcoustics.OFF,
    val avlMode: AvlMode = AvlMode.OFF,
    val limiterEnabled: Boolean = true,
    val targetLufs: Float = -14f,
    val detectedGenre: String = "Balanced",
    val vocalsStem: Float = 0.72f,
    val bassStem: Float = 0.65f,
    val drumsStem: Float = 0.68f,
    val highsStem: Float = 0.60f,
) {
    fun activeBands(): List<Float> = if (bandCount == EqBandCount.TEN) bands10 else bands31
}

/**
 * Dolby Atmos-inspired audio DSP engine backed by Android's DynamicsProcessing
 * (API 28+), Equalizer, BassBoost, Virtualizer, and PresetReverb attached to
 * the active ExoPlayer audioSessionId.
 */
class AudioEngineController(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences("meoify_audio_dsp", Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _state = MutableStateFlow(loadPersistedState())
    val state: StateFlow<EqualizerState> = _state.asStateFlow()

    @Volatile
    private var attachedSessionId: Int = 0

    private var dynamicsProcessing: DynamicsProcessing? = null
    private var legacyEqualizer: Equalizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var reverb: PresetReverb? = null

    fun attachSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == attachedSessionId) return
        attachedSessionId = audioSessionId
        rebuildEffects()
    }

    fun releaseSession() {
        attachedSessionId = 0
        releaseEffects()
    }

    fun toggleBypass() {
        updateState { it.copy(bypassed = !it.bypassed) }
    }

    fun selectSoundMode(mode: SoundMode) {
        updateState { current ->
            val preset10 = preset10For(mode)
            val preset31 = interpolateTo31(preset10)
            current.copy(
                soundMode = mode,
                aiAutoTune = mode == SoundMode.DYNAMIC,
                bands10 = if (mode == SoundMode.CUSTOM) current.bands10 else preset10,
                bands31 = if (mode == SoundMode.CUSTOM) current.bands31 else preset31,
            )
        }
    }

    fun setAiAutoTune(enabled: Boolean) {
        updateState { current ->
            val nextMode = if (enabled) SoundMode.DYNAMIC else current.soundMode
            val tuned = if (enabled) computeAiBands10(current.deviceProfile) else current.bands10
            current.copy(
                aiAutoTune = enabled,
                soundMode = nextMode,
                bands10 = tuned,
                bands31 = interpolateTo31(tuned),
                detectedGenre = if (enabled) "Adaptive Spatial" else "Balanced",
                vocalsStem = if (enabled) 0.84f else 0.72f,
                bassStem = if (enabled) 0.78f else 0.65f,
                drumsStem = if (enabled) 0.75f else 0.68f,
                highsStem = if (enabled) 0.70f else 0.60f,
            )
        }
    }

    fun selectDeviceProfile(profile: OutputDeviceProfile) {
        updateState { current ->
            if (current.aiAutoTune) {
                val tuned = computeAiBands10(profile)
                current.copy(
                    deviceProfile = profile,
                    bands10 = tuned,
                    bands31 = interpolateTo31(tuned),
                )
            } else {
                current.copy(deviceProfile = profile)
            }
        }
    }

    fun setBandCount(count: EqBandCount) {
        updateState { current ->
            if (current.bandCount == count) return@updateState current
            if (count == EqBandCount.THIRTY_ONE) {
                current.copy(bandCount = count, bands31 = interpolateTo31(current.bands10))
            } else {
                current.copy(bandCount = count, bands10 = downsampleTo10(current.bands31))
            }
        }
        if (attachedSessionId > 0) rebuildEffects()
    }

    fun setBandGain(index: Int, gainDb: Float) {
        val clamped = gainDb.coerceIn(-12f, 12f)
        updateState { current ->
            if (current.bandCount == EqBandCount.TEN) {
                if (index !in current.bands10.indices) return@updateState current
                val updated10 = current.bands10.toMutableList().apply { this[index] = clamped }
                current.copy(
                    soundMode = SoundMode.CUSTOM,
                    aiAutoTune = false,
                    bands10 = updated10,
                    bands31 = interpolateTo31(updated10),
                )
            } else {
                if (index !in current.bands31.indices) return@updateState current
                val updated31 = current.bands31.toMutableList().apply { this[index] = clamped }
                current.copy(
                    soundMode = SoundMode.CUSTOM,
                    aiAutoTune = false,
                    bands31 = updated31,
                    bands10 = downsampleTo10(updated31),
                )
            }
        }
    }

    fun setQFactor(q: Float) {
        updateState { it.copy(qFactor = q.coerceIn(0.5f, 4.0f)) }
    }

    fun setPreAmp(db: Float) {
        updateState { it.copy(preAmpDb = db.coerceIn(-12f, 12f)) }
    }

    fun setSurroundVirtualizer(value: Float) {
        updateState { it.copy(surroundVirtualizer = value.coerceIn(0f, 1f)) }
    }

    fun setSubBassEnhancer(value: Float) {
        updateState { it.copy(subBassEnhancer = value.coerceIn(0f, 1f)) }
    }

    fun setVocalClarity(value: Float) {
        updateState { it.copy(vocalClarity = value.coerceIn(0f, 1f)) }
    }

    fun setAirBrilliance(value: Float) {
        updateState { it.copy(airBrilliance = value.coerceIn(0f, 1f)) }
    }

    fun setRoomAcoustics(acoustics: RoomAcoustics) {
        updateState { it.copy(roomAcoustics = acoustics) }
    }

    fun setAvlMode(mode: AvlMode) {
        updateState { it.copy(avlMode = mode) }
    }

    fun setLimiterEnabled(enabled: Boolean) {
        updateState { it.copy(limiterEnabled = enabled) }
    }

    fun setTargetLufs(lufs: Float) {
        updateState { it.copy(targetLufs = lufs.coerceIn(-23f, -8f)) }
    }

    fun reset() {
        updateState { EqualizerState() }
        if (attachedSessionId > 0) rebuildEffects()
    }

    private fun updateState(transform: (EqualizerState) -> EqualizerState) {
        _state.update(transform)
        val snapshot = _state.value
        persistState(snapshot)
        applyToAttachedEffects(snapshot)
    }

    private fun releaseEffects() {
        runCatching { dynamicsProcessing?.release() }
        runCatching { legacyEqualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { reverb?.release() }
        dynamicsProcessing = null
        legacyEqualizer = null
        loudnessEnhancer = null
        bassBoost = null
        virtualizer = null
        reverb = null
    }

    private fun rebuildEffects() {
        releaseEffects()
        val sessionId = attachedSessionId
        if (sessionId <= 0) return

        val st = _state.value
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            fun tryCreateDp(bandCount: Int): DynamicsProcessing? = runCatching {
                val config = DynamicsProcessing.Config.Builder(
                    DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                    1,
                    true,
                    bandCount,
                    true,
                    4,
                    true,
                    bandCount,
                    true,
                ).build()
                DynamicsProcessing(0, sessionId, config)
            }.getOrNull()

            dynamicsProcessing = tryCreateDp(st.bandCount.count)
                ?: if (st.bandCount != EqBandCount.TEN) tryCreateDp(10) else null
        }
        if (dynamicsProcessing == null) {
            runCatching { legacyEqualizer = Equalizer(0, sessionId) }
            runCatching { loudnessEnhancer = LoudnessEnhancer(sessionId) }
        }
        runCatching { bassBoost = BassBoost(0, sessionId) }
        runCatching { virtualizer = Virtualizer(0, sessionId) }
        runCatching { reverb = PresetReverb(0, sessionId) }

        applyToAttachedEffects(st)
    }

    private fun applyToAttachedEffects(st: EqualizerState) {
        val active = st.enabled && !st.bypassed

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dynamicsProcessing?.let { dp ->
                runCatching {
                    dp.enabled = active
                    if (active) {
                        val lufsOffset = ((st.targetLufs + 14f) * 0.5f).coerceIn(-6f, 6f)
                        dp.setInputGainAllChannelsTo(st.preAmpDb + lufsOffset)

                        val freqs = if (st.bandCount == EqBandCount.TEN) FREQS_10 else FREQS_31
                        val gains = st.activeBands()
                        val eq = dp.getPreEqByChannelIndex(0)
                        eq.isEnabled = true
                        for (i in freqs.indices) {
                            val vocalBoost = if (freqs[i] in 1000f..3500f) st.vocalClarity * 3.5f else 0f
                            val airBoost = if (freqs[i] >= 8000f) st.airBrilliance * 4.0f else 0f
                            val subBoost = if (freqs[i] <= 80f) st.subBassEnhancer * 4.5f else 0f
                            val band = eq.getBand(i)
                            band.isEnabled = true
                            band.cutoffFrequency = freqs[i]
                            band.gain = (gains.getOrElse(i) { 0f } + vocalBoost + airBoost + subBoost)
                                .coerceIn(-15f, 15f)
                            eq.setBand(i, band)
                        }
                        dp.setPreEqAllChannelsTo(eq)

                        // Adaptive Volume Leveler via Multi-Band Compressor
                        val mbc = dp.getMbcByChannelIndex(0)
                        mbc.isEnabled = st.avlMode != AvlMode.OFF
                        val ratio = when (st.avlMode) {
                            AvlMode.OFF -> 1f
                            AvlMode.NIGHT -> 6f
                            AvlMode.MEDIUM -> 3f
                            AvlMode.MAX -> 8f
                        }
                        val thresh = when (st.avlMode) {
                            AvlMode.OFF -> 0f
                            AvlMode.NIGHT -> -28f
                            AvlMode.MEDIUM -> -18f
                            AvlMode.MAX -> -14f
                        }
                        for (b in 0 until mbc.bandCount) {
                            val mb = mbc.getBand(b)
                            mb.isEnabled = st.avlMode != AvlMode.OFF
                            mb.ratio = ratio
                            mb.threshold = thresh
                            mb.attackTime = 8f
                            mb.releaseTime = 120f
                            mbc.setBand(b, mb)
                        }
                        dp.setMbcAllChannelsTo(mbc)

                        // True-Peak Limiter at -0.1 dBFS
                        val limiter = dp.getLimiterByChannelIndex(0)
                        limiter.isEnabled = st.limiterEnabled
                        limiter.threshold = -0.1f
                        limiter.attackTime = 1f
                        limiter.releaseTime = 60f
                        limiter.ratio = 10f
                        limiter.postGain = 0f
                        dp.setLimiterAllChannelsTo(limiter)
                    }
                }
            }
        }

        legacyEqualizer?.let { eq ->
            runCatching {
                eq.enabled = active
                if (active) {
                    val range = eq.bandLevelRange
                    val minMb = range[0].toFloat()
                    val maxMb = range[1].toFloat()
                    val numBands = eq.numberOfBands.toInt()
                    val bands = st.bands10
                    for (i in 0 until numBands) {
                        val centerHz = eq.getCenterFreq(i.toShort()) / 1000f
                        val mappedIdx = ((i.toFloat() / numBands.coerceAtLeast(1)) * bands.size)
                            .toInt().coerceIn(0, bands.lastIndex)
                        val vocalBoost = if (centerHz in 1000f..3500f) st.vocalClarity * 3.5f else 0f
                        val airBoost = if (centerHz >= 8000f) st.airBrilliance * 4.0f else 0f
                        val subBoost = if (centerHz <= 80f) st.subBassEnhancer * 4.5f else 0f
                        val db = (bands[mappedIdx] + vocalBoost + airBoost + subBoost).coerceIn(-12f, 12f)
                        val mb = ((db / 12f) * maxMb).coerceIn(minMb, maxMb).toInt().toShort()
                        eq.setBandLevel(i.toShort(), mb)
                    }
                }
            }
        }

        loudnessEnhancer?.let { le ->
            runCatching {
                le.enabled = active
                if (active) {
                    val lufsOffsetDb = ((st.targetLufs + 14f) * 0.5f).coerceIn(-6f, 6f)
                    val avlBoostDb = when (st.avlMode) {
                        AvlMode.OFF -> 0f
                        AvlMode.NIGHT -> 2.5f
                        AvlMode.MEDIUM -> 4.0f
                        AvlMode.MAX -> 6.0f
                    }
                    val totalMb = ((st.preAmpDb + lufsOffsetDb + avlBoostDb) * 100f)
                        .toInt().coerceIn(-1200, 1500)
                    le.setTargetGain(totalMb)
                }
            }
        }

        bassBoost?.let { bb ->
            runCatching {
                bb.enabled = active && st.subBassEnhancer > 0.02f
                if (bb.strengthSupported) {
                    bb.setStrength((st.subBassEnhancer * 1000f).toInt().coerceIn(0, 1000).toShort())
                }
            }
        }

        virtualizer?.let { vz ->
            runCatching {
                vz.enabled = active && st.surroundVirtualizer > 0.02f
                if (vz.strengthSupported) {
                    vz.setStrength((st.surroundVirtualizer * 1000f).toInt().coerceIn(0, 1000).toShort())
                }
            }
        }

        reverb?.let { rv ->
            runCatching {
                rv.enabled = active && st.roomAcoustics != RoomAcoustics.OFF
                rv.preset = st.roomAcoustics.reverbPreset
            }
        }
    }

    private fun loadPersistedState(): EqualizerState {
        val raw = prefs.getString("state_json", null) ?: return EqualizerState()
        return runCatching { json.decodeFromString<EqualizerState>(raw) }.getOrDefault(EqualizerState())
    }

    private fun persistState(state: EqualizerState) {
        prefs.edit().putString("state_json", json.encodeToString(state)).apply()
    }

    companion object {
        val FREQS_10 = listOf(
            31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f,
        )
        val LABELS_10 = listOf(
            "31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k",
        )
        val FREQS_31 = listOf(
            20f, 25f, 31.5f, 40f, 50f, 63f, 80f, 100f, 125f, 160f,
            200f, 250f, 315f, 400f, 500f, 630f, 800f, 1000f, 1250f, 1600f,
            2000f, 2500f, 3150f, 4000f, 5000f, 6300f, 8000f, 10000f, 12500f, 16000f, 20000f,
        )

        fun preset10For(mode: SoundMode): List<Float> = when (mode) {
            SoundMode.DYNAMIC -> listOf(2.5f, 2.0f, 1.0f, 0.0f, 0.5f, 1.0f, 1.5f, 2.0f, 2.5f, 2.0f)
            SoundMode.MUSIC -> listOf(1.5f, 1.0f, 0.5f, 0.0f, 0.0f, 0.5f, 1.0f, 1.5f, 2.0f, 1.5f)
            SoundMode.CINEMA -> listOf(4.0f, 3.5f, 1.5f, 0.0f, -0.5f, 1.5f, 2.5f, 2.0f, 1.5f, 1.0f)
            SoundMode.VOICE -> listOf(-3.0f, -2.0f, -1.0f, 1.0f, 2.5f, 4.0f, 4.5f, 3.0f, 1.0f, 0.0f)
            SoundMode.GAMING -> listOf(3.0f, 2.0f, 0.5f, -0.5f, 0.5f, 1.5f, 3.0f, 4.0f, 3.0f, 2.0f)
            SoundMode.BASS_BOOST -> listOf(7.0f, 6.0f, 4.0f, 2.0f, 0.5f, 0.0f, 0.5f, 1.0f, 1.5f, 1.0f)
            SoundMode.CUSTOM -> List(10) { 0f }
        }

        fun computeAiBands10(profile: OutputDeviceProfile): List<Float> = when (profile) {
            OutputDeviceProfile.OVER_EAR -> listOf(2.0f, 1.5f, 0.5f, 0.0f, 0.5f, 1.0f, 1.5f, 2.0f, 2.5f, 2.0f)
            OutputDeviceProfile.TWS_EARBUDS -> listOf(3.5f, 2.5f, 1.0f, 0.0f, 0.5f, 1.5f, 2.0f, 1.0f, 1.5f, 2.5f)
            OutputDeviceProfile.PHONE_SPEAKER -> listOf(-2.0f, 1.0f, 3.5f, 4.0f, 2.5f, 2.0f, 1.5f, 2.5f, 1.5f, 0.5f)
            OutputDeviceProfile.CAR_AUDIO -> listOf(4.0f, 3.0f, 1.0f, -1.0f, 0.0f, 1.5f, 2.5f, 2.0f, 1.5f, 1.0f)
            OutputDeviceProfile.BLUETOOTH_SPEAKER -> listOf(3.0f, 3.5f, 2.0f, 0.5f, 0.0f, 1.0f, 2.0f, 2.5f, 2.0f, 1.5f)
        }

        fun interpolateTo31(bands10: List<Float>): List<Float> {
            if (bands10.size < 2) return List(31) { 0f }
            return List(31) { idx ->
                val pos = (idx.toFloat() / 30f) * (bands10.size - 1)
                val lo = pos.toInt().coerceIn(0, bands10.lastIndex)
                val hi = (lo + 1).coerceIn(0, bands10.lastIndex)
                val frac = pos - lo
                bands10[lo] + (bands10[hi] - bands10[lo]) * frac
            }
        }

        fun downsampleTo10(bands31: List<Float>): List<Float> {
            if (bands31.size < 31) return List(10) { 0f }
            return List(10) { idx ->
                val center = ((idx.toFloat() / 9f) * 30f).toInt().coerceIn(0, 30)
                bands31[center]
            }
        }

        fun sampleSpectrum(bands: List<Float>, phase: Float, playing: Boolean): List<Float> {
            val barCount = 28
            return List(barCount) { i ->
                val norm = i.toFloat() / (barCount - 1)
                val bandIdx = (norm * (bands.size - 1)).toInt().coerceIn(0, bands.lastIndex)
                val eqBoost = ((bands[bandIdx] + 12f) / 24f).coerceIn(0.1f, 1f)
                if (!playing) {
                    (0.14f + eqBoost * 0.25f).coerceIn(0.08f, 0.95f)
                } else {
                    val wave = 0.5f + 0.5f * sin(phase * 2.4f + i * 0.55f) * cos(phase * 1.1f - i * 0.3f)
                    (0.18f + eqBoost * 0.45f + wave * 0.35f).coerceIn(0.1f, 1f)
                }
            }
        }
    }
}
