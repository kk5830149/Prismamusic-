package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import com.example.audio.MusicUiState
import com.example.audio.PlaybackCoordinator
import com.example.model.Song
import com.example.model.SortOption
import kotlinx.coroutines.flow.StateFlow

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val coordinator = PlaybackCoordinator.getInstance(application.applicationContext)
    val uiState: StateFlow<MusicUiState> = coordinator.uiState

    fun selectSortOption(option: SortOption) = coordinator.selectSortOption(option)

    fun selectSong(song: Song, autoPlay: Boolean = true) = coordinator.selectSong(song, autoPlay)

    fun togglePlayPause() = coordinator.togglePlayPause()

    fun skipToNext() = coordinator.skipToNext()

    fun skipToPrevious() = coordinator.skipToPrevious()

    fun updateScrubPreview(targetMs: Long) = coordinator.updateScrubPreview(targetMs)

    fun commitScrub() = coordinator.commitScrub()

    fun seekTo(targetMs: Long) = coordinator.seekTo(targetMs)

    fun toggleShuffle() = coordinator.toggleShuffle()

    fun cycleRepeatMode() = coordinator.cycleRepeatMode()

    fun importAudioFiles(uris: List<Uri>) = coordinator.importAudioFiles(uris)

    fun removeImportedSong(song: Song) = coordinator.removeImportedSong(song)

    fun clearStatusMessage() = coordinator.clearStatusMessage()
}
