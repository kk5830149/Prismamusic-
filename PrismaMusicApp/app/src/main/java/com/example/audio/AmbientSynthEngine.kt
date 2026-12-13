package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Real-time stereo PCM synthesizer using the device's native output sample rate
 * with an automatic MediaPlayer WAV fallback and headless ticker fallback so both
 * sound and UI animations always run reliably.
 */
class AmbientSynthEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onPositionUpdate: (positionMs: Long, audioEnergy: Float) -> Unit,
    private val onTrackCompleted: () -> Unit
) {
    private val sampleRate: Int = runCatching {
        AudioTrack.getNativeOutputSampleRate(AudioManager.STREAM_MUSIC)
            .takeIf { it in 22050..96000 } ?: 44100
    }.getOrDefault(44100)

    private val bufferFrames = 2048

    @Volatile
    private var isPlaying = false

    @Volatile
    private var currentSampleIndex = 0L

    @Volatile
    private var durationSamples = 252L * sampleRate

    @Volatile
    private var presetIndex = 2

    private var playJob: Job? = null

    @Volatile
    private var activeTrack: AudioTrack? = null

    @Volatile
    private var fallbackPlayer: MediaPlayer? = null

    fun prepare(preset: Int, durationMs: Long, startPositionMs: Long = 0L) {
        stopInternal()
        presetIndex = preset
        durationSamples = ((durationMs.coerceAtLeast(1000L)) * sampleRate) / 1000L
        currentSampleIndex = ((startPositionMs.coerceAtLeast(0L)) * sampleRate) / 1000L
    }

    fun play() {
        if (isPlaying) return
        isPlaying = true
        startAudioLoop()
    }

    fun pause() {
        isPlaying = false
        runCatching { activeTrack?.pause() }
        runCatching {
            if (fallbackPlayer?.isPlaying == true) {
                fallbackPlayer?.pause()
            }
        }
        playJob?.cancel()
        playJob = null
    }

    fun seekTo(positionMs: Long) {
        val clampedMs = positionMs.coerceIn(0L, (durationSamples * 1000L) / sampleRate)
        currentSampleIndex = (clampedMs * sampleRate) / 1000L
    }

    fun stopInternal() {
        pause()
        releaseFallbackPlayer()
        currentSampleIndex = 0L
    }

    fun release() {
        stopInternal()
    }

    private fun startAudioLoop() {
        playJob?.cancel()
        playJob = scope.launch(Dispatchers.Default) {
            val minBufBytes = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_STEREO,
                AudioFormat.ENCODING_PCM_16BIT
            )

            val track = if (minBufBytes > 0) {
                val targetBufferBytes = (minBufBytes * 2).coerceAtLeast(bufferFrames * 4)
                runCatching {
                    AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(sampleRate)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                                .build()
                        )
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .setBufferSizeInBytes(targetBufferBytes)
                        .build()
                }.getOrNull()?.takeIf { it.state == AudioTrack.STATE_INITIALIZED }
            } else {
                null
            }

            if (track == null) {
                runWavMediaPlayerOrSilentFallback()
                return@launch
            }

            activeTrack = track
            val started = runCatching {
                track.setVolume(1.0f)
                track.play()
                true
            }.getOrDefault(false)

            if (!started) {
                runCatching { track.release() }
                if (activeTrack === track) activeTrack = null
                runWavMediaPlayerOrSilentFallback()
                return@launch
            }

            val pcm = ShortArray(bufferFrames * 2)
            var fadeSamples = 0
            val fadeInLength = sampleRate / 30 // ~33ms smooth fade-in
            var writeFailed = false

            try {
                while (isActive && isPlaying) {
                    val startSample = currentSampleIndex
                    if (startSample >= durationSamples) {
                        isPlaying = false
                        onPositionUpdate((durationSamples * 1000L) / sampleRate, 0f)
                        onTrackCompleted()
                        break
                    }

                    val avgEnergy = renderStereoBuffer(
                        pcm = pcm,
                        frames = bufferFrames,
                        startSample = startSample,
                        preset = presetIndex,
                        fadeStartSample = fadeSamples,
                        fadeInLength = fadeInLength
                    )
                    fadeSamples = (fadeSamples + bufferFrames).coerceAtMost(fadeInLength)

                    val written = runCatching {
                        track.write(pcm, 0, pcm.size, AudioTrack.WRITE_BLOCKING)
                    }.getOrDefault(-1)

                    if (written <= 0) {
                        writeFailed = true
                        break
                    }

                    currentSampleIndex += bufferFrames
                    val posMs = ((currentSampleIndex.coerceAtMost(durationSamples)) * 1000L) / sampleRate
                    onPositionUpdate(posMs, avgEnergy)
                }
            } finally {
                runCatching {
                    track.pause()
                    track.flush()
                    track.release()
                }
                if (activeTrack === track) {
                    activeTrack = null
                }
            }

            if (writeFailed && isActive && isPlaying) {
                runWavMediaPlayerOrSilentFallback()
            }
        }
    }

    private suspend fun runWavMediaPlayerOrSilentFallback() {
        val wavFile = runCatching { ensureLoopWavFile(presetIndex) }.getOrNull()
        val mp = if (wavFile != null) {
            runCatching {
                MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    setDataSource(wavFile.absolutePath)
                    isLooping = true
                    prepare()
                    setVolume(1.0f, 1.0f)
                    start()
                }
            }.getOrNull()
        } else {
            null
        }

        fallbackPlayer = mp
        try {
            var tick = 0
            val stepMs = 150L
            val stepSamples = (sampleRate * stepMs) / 1000L
            while (isPlaying) {
                delay(stepMs)
                if (!isPlaying) break
                currentSampleIndex += stepSamples
                if (currentSampleIndex >= durationSamples) {
                    isPlaying = false
                    onPositionUpdate((durationSamples * 1000L) / sampleRate, 0f)
                    onTrackCompleted()
                    break
                }
                val posMs = (currentSampleIndex * 1000L) / sampleRate
                val pulse = 0.45f + 0.40f * abs(sin(tick * 0.55f))
                onPositionUpdate(posMs, pulse)
                tick++
            }
        } finally {
            releaseFallbackPlayer()
        }
    }

    private fun releaseFallbackPlayer() {
        runCatching {
            fallbackPlayer?.stop()
            fallbackPlayer?.release()
        }
        fallbackPlayer = null
    }

    private fun ensureLoopWavFile(preset: Int): File {
        val file = File(context.cacheDir, "prisma_synth_preset_${preset}_v1.wav")
        if (file.exists() && file.length() > 1024L) {
            return file
        }
        val wavRate = 44100
        val beatSec = beatDurationForPreset(preset)
        val loopSeconds = beatSec * 16.0 // 4-bar seamless loop
        val totalFrames = (wavRate * loopSeconds).toInt()
        val dataBytes = totalFrames * 4
        val pcm = ShortArray(totalFrames * 2)

        renderStereoBuffer(
            pcm = pcm,
            frames = totalFrames,
            startSample = 0L,
            preset = preset,
            fadeStartSample = 0,
            fadeInLength = wavRate / 25,
            customSampleRate = wavRate
        )

        FileOutputStream(file).use { out ->
            val header = ByteArray(44)
            val totalDataLen = dataBytes + 36
            val byteRate = wavRate * 4
            // RIFF header
            header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte()
            header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
            writeIntLE(header, 4, totalDataLen)
            header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte()
            header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
            header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte()
            header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
            writeIntLE(header, 16, 16) // PCM chunk size
            header[20] = 1; header[21] = 0 // PCM format
            header[22] = 2; header[23] = 0 // Stereo
            writeIntLE(header, 24, wavRate)
            writeIntLE(header, 28, byteRate)
            header[32] = 4; header[33] = 0 // Block align
            header[34] = 16; header[35] = 0 // Bits per sample
            header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte()
            header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
            writeIntLE(header, 40, dataBytes)
            out.write(header)

            val bytes = ByteArray(pcm.size * 2)
            for (i in pcm.indices) {
                val s = pcm[i].toInt()
                bytes[i * 2] = (s and 0xFF).toByte()
                bytes[i * 2 + 1] = ((s shr 8) and 0xFF).toByte()
            }
            out.write(bytes)
        }
        return file
    }

    private fun writeIntLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value shr 8) and 0xFF).toByte()
        buf[offset + 2] = ((value shr 16) and 0xFF).toByte()
        buf[offset + 3] = ((value shr 24) and 0xFF).toByte()
    }

    private fun renderStereoBuffer(
        pcm: ShortArray,
        frames: Int,
        startSample: Long,
        preset: Int,
        fadeStartSample: Int,
        fadeInLength: Int,
        customSampleRate: Int = sampleRate
    ): Float {
        val progression = chordProgressionForPreset(preset)
        val beatSeconds = beatDurationForPreset(preset)
        var energySum = 0.0
        var localFade = fadeStartSample

        for (i in 0 until frames) {
            val sIdx = startSample + i
            val t = sIdx.toDouble() / customSampleRate.toDouble()
            val chordDuration = beatSeconds * 4.0
            val barIndex = ((t / chordDuration).toInt()) % progression.size
            val chord = progression[barIndex]

            val beatPos = (t % beatSeconds) / beatSeconds
            val barPos = (t % chordDuration) / chordDuration

            // Warm electric-piano / glass pad envelope
            val chordEnv = (1.0 - exp(-barPos * 16.0)) * (0.76 + 0.24 * sin(t * 1.4))
            val pulseEnv = exp(-beatPos * 4.2)

            // Punchy warm sub-bass root + soft kick thump on downbeats
            val bass = sin(2.0 * PI * (chord[0] * 0.5) * t) * 0.30 * (0.65 + 0.35 * pulseEnv)
            val kickFreq = 58.0 + 75.0 * exp(-beatPos * 18.0)
            val kick = sin(2.0 * PI * kickFreq * beatPos * beatSeconds) * exp(-beatPos * 11.0) * 0.22

            // Rich 4-voice harmonic Rhodes / pad
            var pad = 0.0
            for (v in chord.indices) {
                val freq = chord[v]
                val detune = if (v % 2 == 0) 1.002 else 0.998
                val shimmer = sin(2.0 * PI * freq * t) +
                    0.34 * sin(2.0 * PI * freq * detune * t) +
                    0.12 * sin(2.0 * PI * freq * 2.0 * t)
                pad += shimmer * (0.16 / chord.size)
            }
            pad *= chordEnv

            // Clear melodic bell / pluck arpeggio per beat
            val arpNote = chord[((t / beatSeconds).toInt()) % chord.size] * 2.0
            val pluck = (sin(2.0 * PI * arpNote * t) + 0.25 * sin(2.0 * PI * arpNote * 2.0 * t)) *
                exp(-beatPos * 6.5) * 0.22

            val pan = 0.5 + 0.16 * sin(t * 0.7)
            val monoCore = bass + kick + pad
            val left = tanh((monoCore * (1.0 - pan * 0.22) + pluck * 0.95) * 1.15)
            val right = tanh((monoCore * (0.78 + pan * 0.22) + pluck * 0.70) * 1.15)

            val fadeGain = if (localFade < fadeInLength) {
                localFade++.toDouble() / fadeInLength
            } else {
                1.0
            }

            val lSample = (left * fadeGain * 23500.0).toInt().coerceIn(-32767, 32767).toShort()
            val rSample = (right * fadeGain * 23500.0).toInt().coerceIn(-32767, 32767).toShort()

            pcm[i * 2] = lSample
            pcm[i * 2 + 1] = rSample
            energySum += abs(left) + abs(right)
        }

        return ((energySum / (frames * 2)) * 2.4).toFloat().coerceIn(0.16f, 1f)
    }

    private fun beatDurationForPreset(preset: Int): Double = when (preset) {
        0 -> 0.56 // ~107 BPM Glasswork
        1 -> 0.72 // ~83 BPM Midnight Drift
        else -> 0.64 // ~94 BPM Paper Moons
    }

    private fun chordProgressionForPreset(preset: Int): List<DoubleArray> {
        return when (preset) {
            // Glasswork: bright crystalline Fmaj7 -> G6 -> Em7 -> Am9
            0 -> listOf(
                doubleArrayOf(174.61, 220.00, 261.63, 329.63),
                doubleArrayOf(196.00, 246.94, 293.66, 329.63),
                doubleArrayOf(164.81, 196.00, 246.94, 293.66),
                doubleArrayOf(220.00, 261.63, 329.63, 392.00)
            )
            // Midnight Drift: deep Dm9 -> Bbmaj7 -> Gm7 -> A7sus4
            1 -> listOf(
                doubleArrayOf(146.83, 220.00, 261.63, 329.63),
                doubleArrayOf(116.54, 174.61, 220.00, 293.66),
                doubleArrayOf(196.00, 233.08, 293.66, 349.23),
                doubleArrayOf(110.00, 164.81, 220.00, 293.66)
            )
            // Paper Moons: warm nostalgic Am7 -> Fmaj7 -> Cmaj7 -> G6
            else -> listOf(
                doubleArrayOf(220.00, 261.63, 329.63, 392.00),
                doubleArrayOf(174.61, 220.00, 261.63, 329.63),
                doubleArrayOf(130.81, 196.00, 246.94, 329.63),
                doubleArrayOf(196.00, 246.94, 293.66, 329.63)
            )
        }
    }
}
