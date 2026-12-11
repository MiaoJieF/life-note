package com.local.lifebook.feature.focus.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import com.local.lifebook.feature.focus.domain.FocusNoise
import java.util.Random
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 本地合成白/粉/棕噪声，循环播放。不打包任何音频文件，完全离线且无版权风险。
 */
@Singleton
class NoisePlayer @Inject constructor() {

    private var track: AudioTrack? = null
    private var current: FocusNoise = FocusNoise.SILENCE

    fun play(noise: FocusNoise) {
        if (noise == current && track != null) return
        stop()
        current = noise
        if (noise == FocusNoise.SILENCE) return

        val samples = runCatching { generate(noise) }.getOrNull() ?: return
        val audioTrack = runCatching { buildTrack(samples) }.getOrNull() ?: return
        track = audioTrack
        runCatching { audioTrack.play() }
    }

    fun pause() {
        runCatching { track?.pause() }
    }

    fun resume() {
        runCatching { track?.play() }
    }

    fun stop() {
        track?.let { audioTrack ->
            runCatching { audioTrack.stop() }
            runCatching { audioTrack.release() }
        }
        track = null
        current = FocusNoise.SILENCE
    }

    private fun buildTrack(samples: ShortArray): AudioTrack {
        val sampleRate = SAMPLE_RATE
        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        val minBuffer = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val audioTrack = AudioTrack(
            attributes,
            format,
            maxOf(minBuffer, samples.size * 2),
            AudioTrack.MODE_STATIC,
            AudioManager.AUDIO_SESSION_ID_GENERATE,
        )
        audioTrack.write(samples, 0, samples.size)
        audioTrack.setLoopPoints(0, samples.size, -1)
        audioTrack.setVolume(0.45f)
        return audioTrack
    }

    private fun generate(noise: FocusNoise): ShortArray {
        val size = SAMPLE_RATE * SECONDS
        val output = ShortArray(size)
        val random = Random(20260101L)

        var b0 = 0.0
        var b1 = 0.0
        var b2 = 0.0
        var b3 = 0.0
        var b4 = 0.0
        var b5 = 0.0
        var b6 = 0.0
        var brown = 0.0

        for (index in 0 until size) {
            val white = random.nextDouble() * 2.0 - 1.0
            val value = when (noise) {
                FocusNoise.WHITE -> white
                FocusNoise.PINK -> {
                    b0 = 0.99886 * b0 + white * 0.0555179
                    b1 = 0.99332 * b1 + white * 0.0750759
                    b2 = 0.96900 * b2 + white * 0.1538520
                    b3 = 0.86650 * b3 + white * 0.3104856
                    b4 = 0.55000 * b4 + white * 0.5329522
                    b5 = -0.7616 * b5 - white * 0.0168980
                    val pink = b0 + b1 + b2 + b3 + b4 + b5 + b6 + white * 0.5362
                    b6 = white * 0.115926
                    pink * 0.9
                }

                FocusNoise.BROWN -> {
                    brown = (brown + 0.02 * white) / 1.02
                    brown * 3.2
                }

                FocusNoise.SILENCE -> 0.0
            }
            output[index] = (value.coerceIn(-1.0, 1.0) * Short.MAX_VALUE * MASTER_VOLUME)
                .toInt()
                .toShort()
        }
        return output
    }

    private companion object {
        const val SAMPLE_RATE = 44_100
        const val SECONDS = 2
        const val MASTER_VOLUME = 0.35
    }
}
