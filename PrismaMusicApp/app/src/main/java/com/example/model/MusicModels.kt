package com.example.model

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.ImageBitmap
import com.example.R
import java.util.Locale

enum class SortOption(val labelResName: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    LENGTH("Length")
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class TrackSource {
    BUILT_IN_SYNTH,
    DEVICE_URI
}

data class Song(
    val id: String,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val source: TrackSource,
    val contentUri: String? = null,
    val synthPresetIndex: Int = 0,
    val artPrimaryHex: Long = 0xFFE58F8E,
    val artSecondaryHex: Long = 0xFFC92027,
    @DrawableRes val artworkResId: Int? = null,
    val albumArt: ImageBitmap? = null
)

fun formatDuration(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0L) / 1000L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

fun sortSongs(songs: List<Song>, sortOption: SortOption): List<Song> {
    return when (sortOption) {
        SortOption.TITLE -> songs.sortedBy { it.title.lowercase(Locale.US) }
        SortOption.ARTIST -> songs.sortedBy { it.artist.lowercase(Locale.US) }
        SortOption.LENGTH -> songs.sortedBy { it.durationMs }
    }
}

object BuiltInCatalog {
    val defaultSongs: List<Song> = listOf(
        Song(
            id = "builtin_glasswork",
            title = "Glasswork",
            artist = "Kelo",
            durationMs = 161_000L, // 2:41
            source = TrackSource.BUILT_IN_SYNTH,
            synthPresetIndex = 0,
            artPrimaryHex = 0xFFD9E1EB,
            artSecondaryHex = 0xFF7D8FA8,
            artworkResId = R.drawable.img_cover_glasswork_1796952466950
        ),
        Song(
            id = "builtin_midnight_drift",
            title = "Midnight Drift",
            artist = "Nova Reyes",
            durationMs = 238_000L, // 3:58
            source = TrackSource.BUILT_IN_SYNTH,
            synthPresetIndex = 1,
            artPrimaryHex = 0xFF7E5F8F,
            artSecondaryHex = 0xFF2E2240,
            artworkResId = R.drawable.img_cover_midnight_drift_1796952463844
        ),
        Song(
            id = "builtin_paper_moons",
            title = "Paper Moons",
            artist = "Hollow Street",
            durationMs = 252_000L, // 4:12
            source = TrackSource.BUILT_IN_SYNTH,
            synthPresetIndex = 2,
            artPrimaryHex = 0xFFF2796E,
            artSecondaryHex = 0xFFD62828,
            artworkResId = R.drawable.img_cover_paper_moons_1796952468832
        )
    )
}
