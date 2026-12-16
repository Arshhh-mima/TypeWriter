package com.vintagetypewriter.ime

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.exp
import kotlin.math.sign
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

    fun play(
        type: KeySoundType,
        volumePercent: Int,
        pitchShift: Float = 0f,
        preset: SoundPreset = SoundPreset.REMINGTON
    ) {
        if (volumePercent <= 0) return
        val gain = (volumePercent / 100f).coerceIn(0f, 1f)

        executor.execute {
            val pcm = synthesizePcm(type, gain, pitchShift, preset)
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
                Thread.sleep(if (type == KeySoundType.ENTER) 360 else 75)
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

    private fun synthesizePcm(
        type: KeySoundType,
        gain: Float,
        pitchShift: Float,
        preset: SoundPreset
    ): ShortArray {
        val durationMs = when {
            type == KeySoundType.ENTER -> 340
            type == KeySoundType.SPACE -> 60
            preset == SoundPreset.UNDERWOOD -> 54
            preset == SoundPreset.IBM_SELECTRIC -> 30
            else -> 42
        }
        val count = (sampleRate * durationMs) / 1000
        val out = ShortArray(count)

        val charFreq = when (preset) {
            SoundPreset.REMINGTON -> 690f
            SoundPreset.UNDERWOOD -> 420f
            SoundPreset.IBM_SELECTRIC -> 980f
        }
        val bellFreq = when (preset) {
            SoundPreset.REMINGTON -> 2180.0
            SoundPreset.UNDERWOOD -> 1860.0
            SoundPreset.IBM_SELECTRIC -> 2560.0
        }
        val decayRate = when (preset) {
            SoundPreset.REMINGTON -> 95f
            SoundPreset.UNDERWOOD -> 72f
            SoundPreset.IBM_SELECTRIC -> 135f
        }

        val baseFreq = when (type) {
            KeySoundType.SPACE -> charFreq * 0.24f
            KeySoundType.BACKSPACE -> charFreq * 0.52f
            KeySoundType.ENTER -> charFreq * 0.40f
            KeySoundType.MODIFIER -> charFreq * 0.45f
            KeySoundType.CHAR -> charFreq * (1f + pitchShift)
        }

        val escapementDelaySamples = (sampleRate * 0.014f).toInt()
        val bellStartSample = (sampleRate * 0.015f).toInt()
        val ratchet1Sample = (sampleRate * 0.075f).toInt()
        val ratchet2Sample = (sampleRate * 0.130f).toInt()

        for (i in 0 until count) {
            val t = i.toFloat() / sampleRate
            val env = exp(-t * decayRate)
            val noise = (Random.nextFloat() * 2f - 1f) * env * 0.52f

            val rawWave = sin(2.0 * Math.PI * baseFreq * t).toFloat()
            val body = if (preset == SoundPreset.IBM_SELECTRIC) {
                sign(rawWave) * env * 0.30f
            } else {
                rawWave * env * 0.46f
            }

            val secondaryClick = if (
                preset == SoundPreset.UNDERWOOD &&
                type == KeySoundType.CHAR &&
                i > escapementDelaySamples
            ) {
                val t2 = (i - escapementDelaySamples).toFloat() / sampleRate
                val env2 = exp(-t2 * 140f)
                (Random.nextFloat() * 2f - 1f) * env2 * 0.24f
            } else {
                0f
            }

            var carriageAudio = 0f
            if (type == KeySoundType.ENTER) {
                if (i >= bellStartSample) {
                    val tb = (i - bellStartSample).toFloat() / sampleRate
                    val bellFundamental = sin(2.0 * Math.PI * bellFreq * tb).toFloat() * exp(-tb * 9.5f) * 0.30f
                    val bellOvertone = sin(2.0 * Math.PI * (bellFreq * 2.756) * tb).toFloat() * exp(-tb * 22f) * 0.12f
                    carriageAudio += bellFundamental + bellOvertone
                }
                if (i in ratchet1Sample until (ratchet1Sample + sampleRate / 25)) {
                    val tr = (i - ratchet1Sample).toFloat() / sampleRate
                    carriageAudio += (Random.nextFloat() * 2f - 1f) * exp(-tr * 85f) * 0.22f
                }
                if (i in ratchet2Sample until (ratchet2Sample + sampleRate / 22)) {
                    val tr = (i - ratchet2Sample).toFloat() / sampleRate
                    carriageAudio += (Random.nextFloat() * 2f - 1f) * exp(-tr * 75f) * 0.26f
                }
            }

            val sample = ((noise + body + secondaryClick + carriageAudio) * gain).coerceIn(-1f, 1f)
            out[i] = (sample * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    fun release() {
        executor.shutdownNow()
    }
}
