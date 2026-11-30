package com.meoify.music.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * A small ReplayGain-style leveler for PCM playback.
 *
 * Media3 has no cross-platform loudness database for the streams Meoify plays,
 * so this measures the first couple of seconds of every track and eases its
 * gain towards a common target. The gain is capped at +/-7 dB so a single
 * over-loud or over-quiet song cannot force an unpleasant jump. It runs on the
 * decoded PCM path (not offload), which is also what Android's own loudness
 * controller requires.
 */
@OptIn(UnstableApi::class)
internal class VolumeNormalizerAudioProcessor(
    private val enabled: AtomicBoolean,
) : BaseAudioProcessor() {

    private var targetGain = 1f
    private var currentGain = 1f
    private var energy = 0.0
    private var measuredSamples = 0
    private var measured = false

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT && inputAudioFormat.channelCount > 0) {
            // The sink converts high-res PCM to 16-bit before the user chain,
            // so this is the only encoding the leveler needs to understand.
            inputAudioFormat
        } else {
            AudioFormat.NOT_SET
        }

    override fun onFlush() = resetMeasurement()

    override fun onReset() = resetMeasurement()

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return
        val output = replaceOutputBuffer(remaining)

        if (!enabled.get()) {
            output.put(inputBuffer)
            output.flip()
            return
        }

        val channels = inputAudioFormat.channelCount
        val frameBytes = channels * BYTES_PER_SAMPLE
        if (frameBytes <= 0 || remaining < frameBytes) {
            output.put(inputBuffer)
            output.flip()
            return
        }
        val frames = remaining / frameBytes
        val sampleRate = inputAudioFormat.sampleRate

        if (!measured) {
            if (sampleRate > 0) {
                val windowSamples = (sampleRate * MEASURE_SECONDS * channels).toInt()
                    .coerceAtLeast(1)
                val reader = inputBuffer.duplicate().order(ByteOrder.nativeOrder())
                repeat(frames) {
                    repeat(channels) {
                        val sample = reader.short.toFloat() / 32768f
                        energy += sample.toDouble() * sample
                        measuredSamples++
                    }
                }
                if (measuredSamples >= windowSamples) {
                    val rms = sqrt(energy / measuredSamples).toFloat()
                    targetGain = if (rms < SILENCE_RMS) {
                        1f
                    } else {
                        (TARGET_RMS / rms).coerceIn(MIN_GAIN, MAX_GAIN)
                    }
                    measured = true
                }
            } else {
                measured = true
            }
        }

        currentGain += (targetGain - currentGain) * GAIN_SMOOTHING
        val reader = inputBuffer.duplicate().order(ByteOrder.nativeOrder())
        repeat(frames) {
            repeat(channels) {
                val sample = reader.short.toFloat() / 32768f
                val gained = (sample * currentGain).coerceIn(-1f, 1f)
                output.putShort((gained * 32767f).roundToInt().toShort())
            }
        }
        inputBuffer.position(inputBuffer.position() + frames * frameBytes)
        output.flip()
    }

    private fun resetMeasurement() {
        targetGain = 1f
        currentGain = 1f
        energy = 0.0
        measuredSamples = 0
        measured = false
    }

    private companion object {
        const val BYTES_PER_SAMPLE = 2
        const val MEASURE_SECONDS = 1.5f
        const val TARGET_RMS = 0.11f
        const val SILENCE_RMS = 0.002f
        const val MIN_GAIN = 0.45f
        const val MAX_GAIN = 2.25f
        const val GAIN_SMOOTHING = 0.12f
    }
}
