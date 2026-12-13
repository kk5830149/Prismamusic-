package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.MediaDescription
import android.media.MediaMetadata
import android.media.browse.MediaBrowser
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.service.media.MediaBrowserService
import com.example.MainActivity
import com.example.R
import com.example.audio.ArtworkBitmapGenerator
import com.example.audio.MusicUiState
import com.example.audio.PlaybackCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground MediaBrowserService + MediaSession + Notification.MediaStyle
 * providing full system media integration for Vivo OriginOS Origin Island,
 * lock screen controls, Control Center media cards, and Bluetooth headsets.
 */
class PrismaPlaybackService : MediaBrowserService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var coordinator: PlaybackCoordinator
    private lateinit var mediaSession: MediaSession
    private lateinit var notificationManager: NotificationManager

    private var collectJob: Job? = null
    private var lastMetadataSongId: String? = null
    private var lastIsPlaying: Boolean? = null
    private var lastReportedSecond: Long = -1L
    private var hasEnteredForeground = false

    override fun onCreate() {
        super.onCreate()
        coordinator = PlaybackCoordinator.getInstance(applicationContext)
        notificationManager = getSystemService(NotificationManager::class.java)
        createNotificationChannel()

        mediaSession = MediaSession(this, "PrismaMusicSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    coordinator.play()
                }

                override fun onPause() {
                    coordinator.pause()
                }

                override fun onSkipToNext() {
                    coordinator.skipToNext()
                }

                override fun onSkipToPrevious() {
                    coordinator.skipToPrevious()
                }

                override fun onSeekTo(pos: Long) {
                    coordinator.seekTo(pos)
                }

                override fun onStop() {
                    coordinator.pause()
                    stopSelfForegroundAware()
                }

                override fun onPlayFromMediaId(mediaId: String?, extras: Bundle?) {
                    if (mediaId != null) {
                        coordinator.selectSongById(mediaId, autoPlay = true)
                    }
                }
            })
            isActive = true
        }
        sessionToken = mediaSession.sessionToken

        collectJob = serviceScope.launch {
            coordinator.uiState.collect { state ->
                syncMediaSessionAndNotification(state)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PREV -> coordinator.skipToPrevious()
            ACTION_PLAY_PAUSE -> coordinator.togglePlayPause()
            ACTION_NEXT -> coordinator.skipToNext()
            ACTION_STOP -> {
                coordinator.pause()
                stopSelfForegroundAware()
                return START_NOT_STICKY
            }
        }

        // Ensure foreground notification is posted promptly on startForegroundService
        val currentState = coordinator.uiState.value
        if (!hasEnteredForeground || currentState.isPlaying) {
            postForegroundNotification(buildMediaNotification(currentState), currentState.isPlaying)
        }
        return START_STICKY
    }

    override fun onGetRoot(
        clientPackageName: String,
        clientUid: Int,
        rootHints: Bundle?
    ): BrowserRoot {
        val extras = Bundle().apply {
            if (rootHints?.getBoolean(BrowserRoot.EXTRA_RECENT) == true) {
                putBoolean(BrowserRoot.EXTRA_RECENT, true)
            }
        }
        return BrowserRoot(MEDIA_ROOT_ID, extras)
    }

    override fun onLoadChildren(
        parentId: String,
        result: Result<MutableList<MediaBrowser.MediaItem>>
    ) {
        val songs = coordinator.uiState.value.sortedSongs
        val items = songs.map { song ->
            val artwork = ArtworkBitmapGenerator.getOrCreateArtworkBitmap(this@PrismaPlaybackService, song)
            val description = MediaDescription.Builder()
                .setMediaId(song.id)
                .setTitle(song.title)
                .setSubtitle(song.artist)
                .setIconBitmap(artwork)
                .build()
            MediaBrowser.MediaItem(description, MediaBrowser.MediaItem.FLAG_PLAYABLE)
        }.toMutableList()
        result.sendResult(items)
    }

    private fun syncMediaSessionAndNotification(state: MusicUiState) {
        val song = state.currentSong
        val currentSecond = state.positionMs / 1000L
        val songChanged = song.id != lastMetadataSongId
        val playStateChanged = state.isPlaying != lastIsPlaying
        val secondChanged = currentSecond != lastReportedSecond

        if (songChanged) {
            lastMetadataSongId = song.id
            val artwork = ArtworkBitmapGenerator.getOrCreateArtworkBitmap(this@PrismaPlaybackService, song)
            val metadata = MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_MEDIA_ID, song.id)
                .putString(MediaMetadata.METADATA_KEY_TITLE, song.title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, song.artist)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, getString(R.string.app_name))
                .putLong(MediaMetadata.METADATA_KEY_DURATION, song.durationMs)
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork)
                .putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, artwork)
                .build()
            mediaSession.setMetadata(metadata)
        }

        if (songChanged || playStateChanged || secondChanged) {
            lastReportedSecond = currentSecond
            val pbState = PlaybackState.Builder()
                .setState(
                    if (state.isPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                    state.positionMs,
                    if (state.isPlaying) 1.0f else 0.0f
                )
                .setActions(
                    PlaybackState.ACTION_PLAY or
                        PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_PLAY_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or
                        PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackState.ACTION_SEEK_TO or
                        PlaybackState.ACTION_STOP
                )
                .build()
            mediaSession.setPlaybackState(pbState)
            mediaSession.isActive = true
        }

        if (songChanged || playStateChanged) {
            lastIsPlaying = state.isPlaying
            val notification = buildMediaNotification(state)
            if (state.isPlaying) {
                postForegroundNotification(notification, isPlaying = true)
            } else if (hasEnteredForeground) {
                // Keep notification & MediaSession posted on pause so Origin Island reflects paused state cleanly
                runCatching {
                    stopForeground(STOP_FOREGROUND_DETACH)
                    hasEnteredForeground = false
                    notificationManager.notify(NOTIFICATION_ID, notification)
                }
            }
        }
    }

    private fun postForegroundNotification(notification: Notification, isPlaying: Boolean) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            hasEnteredForeground = true
            if (!isPlaying) {
                stopForeground(STOP_FOREGROUND_DETACH)
                hasEnteredForeground = false
                notificationManager.notify(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun buildMediaNotification(state: MusicUiState): Notification {
        val song = state.currentSong
        val artwork = ArtworkBitmapGenerator.getOrCreateArtworkBitmap(this, song)

        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevIntent = serviceActionPendingIntent(ACTION_PREV, 1)
        val playPauseIntent = serviceActionPendingIntent(ACTION_PLAY_PAUSE, 2)
        val nextIntent = serviceActionPendingIntent(ACTION_NEXT, 3)

        val prevAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_media_prev),
            getString(R.string.cd_previous_track),
            prevIntent
        ).build()

        val playPauseAction = Notification.Action.Builder(
            Icon.createWithResource(
                this,
                if (state.isPlaying) R.drawable.ic_media_pause else R.drawable.ic_media_play
            ),
            getString(if (state.isPlaying) R.string.cd_pause else R.string.cd_play),
            playPauseIntent
        ).build()

        val nextAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_media_next),
            getString(R.string.cd_next_track),
            nextIntent
        ).build()

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setSmallIcon(R.drawable.ic_prisma_notification)
            .setLargeIcon(artwork)
            .setContentTitle(song.title)
            .setContentText(song.artist)
            .setSubText(getString(R.string.app_name))
            .setContentIntent(contentIntent)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setOngoing(state.isPlaying)
            .setOnlyAlertOnce(true)
            .addAction(prevAction)
            .addAction(playPauseAction)
            .addAction(nextAction)
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(mediaSession.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2)
            )
            .build()
    }

    private fun serviceActionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, PrismaPlaybackService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_playback),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_playback_desc)
                setShowBadge(false)
                setSound(null, null)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun stopSelfForegroundAware() {
        stopForeground(STOP_FOREGROUND_REMOVE)
        hasEnteredForeground = false
        stopSelf()
    }

    override fun onDestroy() {
        collectJob?.cancel()
        mediaSession.isActive = false
        mediaSession.release()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "prisma_media_playback"
        private const val NOTIFICATION_ID = 1001
        private const val MEDIA_ROOT_ID = "prisma_root"

        private const val ACTION_PREV = "com.example.action.PREVIOUS"
        private const val ACTION_PLAY_PAUSE = "com.example.action.PLAY_PAUSE"
        private const val ACTION_NEXT = "com.example.action.NEXT"
        private const val ACTION_STOP = "com.example.action.STOP"
    }
}
