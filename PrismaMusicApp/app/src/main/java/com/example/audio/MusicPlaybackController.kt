package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import com.example.model.Song
import com.example.model.TrackSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Coordinates playback across both built-in synthesized tracks and real
 * user-imported device audio files via MediaPlayer.
 */
class MusicPlaybackController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onPositionChanged: (positionMs: Long, energy: Float) -> Unit,
    private val onTrackCompleted: () -> Unit,
    private val onPlaybackError: (String) -> Unit
) {
    private val synthEngine = AmbientSynthEngine(
        context = context,
        scope = scope,
        onPositionUpdate = { pos, energy -> onPositionChanged(pos, energy) },
        onTrackCompleted = { onTrackCompleted() }
    )

    private var mediaPlayer: MediaPlayer? = null
    private var mediaPollJob: Job? = null
    private var activeSong: Song? = null
    private var isMediaPrepared = false
    private var pendingPlayWhenPrepared = false

    fun loadSong(song: Song, startPositionMs: Long = 0L, autoPlay: Boolean = false) {
        stopCurrentEngine()
        activeSong = song

        when (song.source) {
            TrackSource.BUILT_IN_SYNTH -> {
                synthEngine.prepare(
                    preset = song.synthPresetIndex,
                    durationMs = song.durationMs,
                    startPositionMs = startPositionMs
                )
                onPositionChanged(startPositionMs, if (autoPlay) 0.5f else 0f)
                if (autoPlay) {
                    synthEngine.play()
                }
            }

            TrackSource.DEVICE_URI -> {
                val uriString = song.contentUri ?: run {
                    onPlaybackError("Audio file URI is missing.")
                    return
                }
                isMediaPrepared = false
                pendingPlayWhenPrepared = autoPlay
                val mp = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    setOnPreparedListener { player ->
                        isMediaPrepared = true
                        if (startPositionMs > 0L) {
                            player.seekTo(startPositionMs.toInt())
                        }
                        onPositionChanged(player.currentPosition.toLong(), 0f)
                        if (pendingPlayWhenPrepared) {
                            player.start()
                            startMediaPolling()
                        }
                    }
                    setOnCompletionListener {
                        mediaPollJob?.cancel()
                        onPositionChanged(song.durationMs, 0f)
                        onTrackCompleted()
                    }
                    setOnErrorListener { _, _, _ ->
                        mediaPollJob?.cancel()
                        onPlaybackError("Unable to play ${song.title}.")
                        true
                    }
                }
                mediaPlayer = mp
                runCatching {
                    mp.setDataSource(context, Uri.parse(uriString))
                    mp.prepareAsync()
                }.onFailure {
                    onPlaybackError("Could not open audio file.")
                }
            }
        }
    }

    fun play() {
        val song = activeSong ?: return
        when (song.source) {
            TrackSource.BUILT_IN_SYNTH -> synthEngine.play()
            TrackSource.DEVICE_URI -> {
                if (isMediaPrepared) {
                    runCatching {
                        mediaPlayer?.start()
                        startMediaPolling()
                    }
                } else {
                    pendingPlayWhenPrepared = true
                }
            }
        }
    }

    fun pause() {
        val song = activeSong ?: return
        when (song.source) {
            TrackSource.BUILT_IN_SYNTH -> synthEngine.pause()
            TrackSource.DEVICE_URI -> {
                pendingPlayWhenPrepared = false
                mediaPollJob?.cancel()
                runCatching {
                    if (mediaPlayer?.isPlaying == true) {
                        mediaPlayer?.pause()
                    }
                }
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val song = activeSong ?: return
        when (song.source) {
            TrackSource.BUILT_IN_SYNTH -> {
                synthEngine.seekTo(positionMs)
                onPositionChanged(positionMs, 0.45f)
            }
            TrackSource.DEVICE_URI -> {
                if (isMediaPrepared) {
                    runCatching {
                        mediaPlayer?.seekTo(positionMs.toInt())
                        onPositionChanged(positionMs, 0.45f)
                    }
                }
            }
        }
    }

    private fun startMediaPolling() {
        mediaPollJob?.cancel()
        mediaPollJob = scope.launch(Dispatchers.Main) {
            var tick = 0
            while (isActive) {
                val mp = mediaPlayer ?: break
                val playing = runCatching { mp.isPlaying }.getOrDefault(false)
                if (!playing) break
                val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
                // Subtle rhythmic pulse for equalizer visualization on external MP3s
                val pulse = 0.45f + 0.35f * kotlin.math.sin(tick * 0.9f).let { kotlin.math.abs(it) }
                onPositionChanged(pos, pulse)
                tick++
                delay(150L)
            }
        }
    }

    private fun stopCurrentEngine() {
        synthEngine.stopInternal()
        mediaPollJob?.cancel()
        mediaPollJob = null
        isMediaPrepared = false
        pendingPlayWhenPrepared = false
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    fun release() {
        stopCurrentEngine()
        synthEngine.release()
    }
}
