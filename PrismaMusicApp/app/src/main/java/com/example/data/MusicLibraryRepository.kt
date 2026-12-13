package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.BuiltInCatalog
import com.example.model.Song
import com.example.model.SortOption
import com.example.model.TrackSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.prismaDataStore: DataStore<Preferences> by preferencesDataStore(name = "prisma_music_prefs")

class MusicLibraryRepository(private val context: Context) {

    private object Keys {
        val IMPORTED_URIS = stringPreferencesKey("imported_audio_uris")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val LAST_SONG_ID = stringPreferencesKey("last_song_id")
    }

    val sortOptionFlow: Flow<SortOption> = context.prismaDataStore.data.map { prefs ->
        val saved = prefs[Keys.SORT_OPTION] ?: SortOption.TITLE.name
        runCatching { SortOption.valueOf(saved) }.getOrDefault(SortOption.TITLE)
    }

    suspend fun saveSortOption(sortOption: SortOption) {
        context.prismaDataStore.edit { prefs ->
            prefs[Keys.SORT_OPTION] = sortOption.name
        }
    }

    suspend fun saveLastSongId(songId: String) {
        context.prismaDataStore.edit { prefs ->
            prefs[Keys.LAST_SONG_ID] = songId
        }
    }

    suspend fun getLastSongId(): String {
        return context.prismaDataStore.data.first()[Keys.LAST_SONG_ID]
            ?: "builtin_paper_moons"
    }

    suspend fun loadAllSongs(): List<Song> = withContext(Dispatchers.IO) {
        val importedRaw = context.prismaDataStore.data.first()[Keys.IMPORTED_URIS].orEmpty()
        val uriStrings = importedRaw
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        val importedSongs = uriStrings.mapNotNull { uriStr ->
            extractSongFromUri(Uri.parse(uriStr))
        }

        BuiltInCatalog.defaultSongs + importedSongs
    }

    suspend fun importDeviceAudioUris(uris: List<Uri>): List<Song> = withContext(Dispatchers.IO) {
        val existingRaw = context.prismaDataStore.data.first()[Keys.IMPORTED_URIS].orEmpty()
        val existingSet = existingRaw
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toMutableSet()

        val newlyAdded = mutableListOf<Song>()
        for (uri in uris) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val uriStr = uri.toString()
            if (existingSet.add(uriStr)) {
                extractSongFromUri(uri)?.let { newlyAdded.add(it) }
            }
        }

        context.prismaDataStore.edit { prefs ->
            prefs[Keys.IMPORTED_URIS] = existingSet.joinToString("\n")
        }
        newlyAdded
    }

    suspend fun removeImportedSong(song: Song) {
        if (song.source != TrackSource.DEVICE_URI || song.contentUri == null) return
        context.prismaDataStore.edit { prefs ->
            val current = prefs[Keys.IMPORTED_URIS].orEmpty()
                .split("\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() && it != song.contentUri }
            prefs[Keys.IMPORTED_URIS] = current.joinToString("\n")
        }
    }

    private fun extractSongFromUri(uri: Uri): Song? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() }
                ?: uri.lastPathSegment
                    ?.substringAfterLast('/')
                    ?.substringBeforeLast('.')
                    ?.takeIf { it.isNotBlank() }
                ?: "Audio Track"

            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }
                ?: "Device Audio"

            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.coerceAtLeast(1000L)
                ?: 180_000L

            val artBitmap: ImageBitmap? = retriever.embeddedPicture?.let { bytes ->
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }

            Song(
                id = "uri_${uri.toString().hashCode()}",
                title = title,
                artist = artist,
                durationMs = durationMs,
                source = TrackSource.DEVICE_URI,
                contentUri = uri.toString(),
                artPrimaryHex = 0xFFE89998,
                artSecondaryHex = 0xFFC92027,
                albumArt = artBitmap
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}
