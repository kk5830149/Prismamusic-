package com.example.audio

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.ContextCompat
import com.example.data.MusicLibraryRepository
import com.example.model.BuiltInCatalog
import com.example.model.RepeatMode
import com.example.model.Song
import com.example.model.SortOption
import com.example.model.sortSongs
import com.example.service.PrismaPlaybackService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MusicUiState(
    val allSongs: List<Song> = BuiltInCatalog.defaultSongs,
    val sortedSongs: List<Song> = sortSongs(BuiltInCatalog.defaultSongs, SortOption.TITLE),
    val currentSong: Song = BuiltInCatalog.defaultSongs.last(),
    val sortOption: SortOption = SortOption.TITLE,
    val isPlaying: Boolean = false,
    val positionMs: Long = 52_000L,
    val scrubPreviewMs: Long? = null,
    val audioEnergy: Float = 0f,
    val isShuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val statusMessage: String? = null
) {
    val displayPositionMs: Long
        get() = scrubPreviewMs ?: positionMs
}

/**
 * Application-scoped playback coordinator shared between the UI ViewModel and
 * PrismaPlaybackService (MediaSession + Vivo Origin Island integration).
 */
class PlaybackCoordinator private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val repository = MusicLibraryRepository(appContext)

    private val _uiState = MutableStateFlow(MusicUiState())
    val uiState: StateFlow<MusicUiState> = _uiState.asStateFlow()

    private val playbackController = MusicPlaybackController(
        context = appContext,
        scope = scope,
        onPositionChanged = { posMs, energy ->
            _uiState.update { state ->
                state.copy(
                    positionMs = posMs.coerceIn(0L, state.currentSong.durationMs),
                    audioEnergy = energy
                )
            }
        },
        onTrackCompleted = { handleTrackCompleted() },
        onPlaybackError = { message ->
            _uiState.update { it.copy(isPlaying = false, audioEnergy = 0f, statusMessage = message) }
        }
    )

    init {
        scope.launch {
            val savedSort = repository.sortOptionFlow.first()
            val songs = repository.loadAllSongs()
            val lastId = repository.getLastSongId()
            val initialSong = songs.firstOrNull { it.id == lastId }
                ?: songs.lastOrNull()
                ?: BuiltInCatalog.defaultSongs.last()
            val startPos = if (initialSong.id == "builtin_paper_moons") 52_000L else 0L

            _uiState.update {
                it.copy(
                    allSongs = songs,
                    sortedSongs = sortSongs(songs, savedSort),
                    currentSong = initialSong,
                    sortOption = savedSort,
                    positionMs = startPos
                )
            }
            playbackController.loadSong(initialSong, startPositionMs = startPos, autoPlay = false)
        }
    }

    fun selectSortOption(option: SortOption) {
        _uiState.update { state ->
            state.copy(
                sortOption = option,
                sortedSongs = sortSongs(state.allSongs, option)
            )
        }
        scope.launch { repository.saveSortOption(option) }
    }

    fun selectSong(song: Song, autoPlay: Boolean = true) {
        _uiState.update { state ->
            state.copy(
                currentSong = song,
                positionMs = 0L,
                scrubPreviewMs = null,
                isPlaying = autoPlay,
                audioEnergy = if (autoPlay) 0.5f else 0f
            )
        }
        playbackController.loadSong(song, startPositionMs = 0L, autoPlay = autoPlay)
        if (autoPlay) {
            ensureMediaServiceRunning()
        }
        scope.launch { repository.saveLastSongId(song.id) }
    }

    fun selectSongById(mediaId: String, autoPlay: Boolean = true) {
        val song = _uiState.value.allSongs.firstOrNull { it.id == mediaId } ?: return
        selectSong(song, autoPlay = autoPlay)
    }

    fun play() {
        val state = _uiState.value
        val startPos = if (state.positionMs >= state.currentSong.durationMs - 400L) {
            playbackController.seekTo(0L)
            0L
        } else {
            state.positionMs
        }
        _uiState.update { it.copy(isPlaying = true, positionMs = startPos) }
        playbackController.play()
        ensureMediaServiceRunning()
    }

    fun pause() {
        playbackController.pause()
        _uiState.update { it.copy(isPlaying = false, audioEnergy = 0f) }
    }

    fun togglePlayPause() {
        if (_uiState.value.isPlaying) pause() else play()
    }

    fun skipToNext() {
        val state = _uiState.value
        val list = state.sortedSongs
        if (list.isEmpty()) return

        val nextSong = if (state.isShuffleEnabled && list.size > 1) {
            list.filter { it.id != state.currentSong.id }.random()
        } else {
            val idx = list.indexOfFirst { it.id == state.currentSong.id }
            val nextIdx = if (idx < 0) 0 else (idx + 1) % list.size
            list[nextIdx]
        }
        selectSong(nextSong, autoPlay = true)
    }

    fun skipToPrevious() {
        val state = _uiState.value
        if (state.positionMs > 4_000L) {
            seekTo(0L)
            return
        }
        val list = state.sortedSongs
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == state.currentSong.id }
        val prevIdx = if (idx <= 0) list.lastIndex else idx - 1
        selectSong(list[prevIdx], autoPlay = true)
    }

    fun updateScrubPreview(targetMs: Long) {
        _uiState.update { state ->
            state.copy(scrubPreviewMs = targetMs.coerceIn(0L, state.currentSong.durationMs))
        }
    }

    fun commitScrub() {
        val target = _uiState.value.scrubPreviewMs ?: return
        _uiState.update { it.copy(positionMs = target, scrubPreviewMs = null) }
        playbackController.seekTo(target)
    }

    fun seekTo(targetMs: Long) {
        val clamped = targetMs.coerceIn(0L, _uiState.value.currentSong.durationMs)
        _uiState.update { it.copy(positionMs = clamped, scrubPreviewMs = null) }
        playbackController.seekTo(clamped)
    }

    fun toggleShuffle() {
        _uiState.update { it.copy(isShuffleEnabled = !it.isShuffleEnabled) }
    }

    fun cycleRepeatMode() {
        _uiState.update { state ->
            val next = when (state.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            state.copy(repeatMode = next)
        }
    }

    fun importAudioFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scope.launch {
            val added = repository.importDeviceAudioUris(uris)
            val all = repository.loadAllSongs()
            _uiState.update { state ->
                val sorted = sortSongs(all, state.sortOption)
                val msg = if (added.isNotEmpty()) {
                    "Added ${added.size} track${if (added.size > 1) "s" else ""}"
                } else {
                    "Selected track is already in library"
                }
                state.copy(
                    allSongs = all,
                    sortedSongs = sorted,
                    statusMessage = msg
                )
            }
            if (added.isNotEmpty()) {
                selectSong(added.first(), autoPlay = true)
            }
        }
    }

    fun removeImportedSong(song: Song) {
        scope.launch {
            val wasCurrent = _uiState.value.currentSong.id == song.id
            repository.removeImportedSong(song)
            val all = repository.loadAllSongs()
            _uiState.update { state ->
                val sorted = sortSongs(all, state.sortOption)
                val nextCurrent = if (wasCurrent) {
                    sorted.firstOrNull() ?: BuiltInCatalog.defaultSongs.first()
                } else {
                    state.currentSong
                }
                state.copy(
                    allSongs = all,
                    sortedSongs = sorted,
                    currentSong = nextCurrent,
                    isPlaying = if (wasCurrent) false else state.isPlaying,
                    positionMs = if (wasCurrent) 0L else state.positionMs
                )
            }
            if (wasCurrent) {
                playbackController.loadSong(_uiState.value.currentSong, 0L, autoPlay = false)
            }
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun handleTrackCompleted() {
        val state = _uiState.value
        when (state.repeatMode) {
            RepeatMode.ONE -> {
                playbackController.seekTo(0L)
                playbackController.play()
                _uiState.update { it.copy(positionMs = 0L, isPlaying = true) }
            }
            RepeatMode.ALL -> skipToNext()
            RepeatMode.OFF -> {
                val list = state.sortedSongs
                val idx = list.indexOfFirst { it.id == state.currentSong.id }
                if (idx in 0 until list.lastIndex) {
                    selectSong(list[idx + 1], autoPlay = true)
                } else {
                    _uiState.update {
                        it.copy(
                            isPlaying = false,
                            audioEnergy = 0f,
                            positionMs = state.currentSong.durationMs
                        )
                    }
                }
            }
        }
    }

    fun ensureMediaServiceRunning() {
        val intent = Intent(appContext, PrismaPlaybackService::class.java)
        runCatching {
            ContextCompat.startForegroundService(appContext, intent)
        }
    }

    companion object {
        @Volatile
        private var instance: PlaybackCoordinator? = null

        fun getInstance(context: Context): PlaybackCoordinator {
            return instance ?: synchronized(this) {
                instance ?: PlaybackCoordinator(context.applicationContext).also { instance = it }
            }
        }
    }
}
