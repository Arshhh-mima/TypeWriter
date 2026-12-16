package com.vintagetypewriter.ime

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class MechanicalSoundEngine {

    enum class KeySoundType {
        CHAR,
        SPACE,
        BACKSPACE,
        ENTER,
        MODIFIER
    }

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private val sampleRate = 22050

    fun play(type: KeySoundType, volumePercent: Int, pitchShift: Float = 0f) {
        if (volumePercent <= 0) return
        val gain = (volumePercent / 100f).coerceIn(0f, 1f)

        executor.execute {
            val pcm = synthesizePcm(type, gain, pitchShift)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            try {
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(65)
            } catch (_: Throwable) {
                // Ignore audio hardware interruption
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Throwable) {
                }
            }
        }
    }

    private fun synthesizePcm(type: KeySoundType, gain: Float, pitchShift: Float): ShortArray {
        val durationMs = when (type) {
            KeySoundType.ENTER -> 110
            KeySoundType.SPACE -> 55
            else -> 42
        }
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)

        val baseFreq = when (type) {
            KeySoundType.SPACE -> 150f
            KeySoundType.BACKSPACE -> 320f
            KeySoundType.ENTER -> 240f
            KeySoundType.MODIFIER -> 270f
            KeySoundType.CHAR -> 660f * (1f + pitchShift)
        }

        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * 95f)
            val noise = (Random.nextFloat() * 2f - 1f) * env * 0.55f
            val body = sin(2.0 * Math.PI * baseFreq * t).toFloat() * env * 0.45f
            val bell = if (type == KeySoundType.ENTER) {
                sin(2.0 * Math.PI * 2180.0 * t).toFloat() * exp(-t * 24f) * 0.22f
            } else {
                0f
            }
            val sample = ((noise + body + bell) * gain).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    fun release() {
        executor.shutdownNow()
    }
}
