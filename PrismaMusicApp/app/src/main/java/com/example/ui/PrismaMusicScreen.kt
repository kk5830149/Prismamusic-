package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.CoverColorExtractor
import com.example.audio.MusicUiState
import com.example.audio.isCoverPaletteDark
import com.example.model.RepeatMode
import com.example.model.Song
import com.example.model.TrackSource
import com.example.model.formatDuration
import com.example.ui.components.AppleRollingCountText
import com.example.ui.components.AppleRollingTimeText
import com.example.ui.components.FullScreenNowPlayingSheet
import com.example.ui.components.LiquidGlassBackdropHost
import com.example.ui.components.LiquidGlassEqualizer
import com.example.ui.components.LiquidGlassScrubber
import com.example.ui.components.LiquidGlassSegmentedControl
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.SongPhotoArtwork
import com.example.ui.theme.DarkLiquidPalette
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LightLiquidPalette
import com.example.ui.theme.LocalLiquidPalette
import com.example.ui.theme.PlusJakartaFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun PrismaMusicScreen(
    viewModel: MusicViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val expandProgress = remember { Animatable(0f) }

    BackHandler(enabled = expandProgress.value > 0.15f) {
        scope.launch {
            expandProgress.animateTo(
                targetValue = 0f,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 360f)
            )
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(uiState.isPlaying) {
        if (uiState.isPlaying && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importAudioFiles(uris)
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearStatusMessage()
        }
    }

    var extractedCoverColors by remember { mutableStateOf<List<Color>?>(null) }
    val currentSong = uiState.currentSong
    LaunchedEffect(currentSong.id, currentSong.artworkResId, currentSong.albumArt) {
        extractedCoverColors = withContext(Dispatchers.Default) {
            CoverColorExtractor.extractForSong(context, currentSong)
        }
    }

    // Apply the 3 most common cover colors ONLY while playing; revert to red & white when paused.
    val activeCoverColors = if (uiState.isPlaying) extractedCoverColors else null
    val useDarkPalette = activeCoverColors != null && isCoverPaletteDark(activeCoverColors)
    val basePalette = if (useDarkPalette) DarkLiquidPalette else LightLiquidPalette
    val animTextPrimary by animateColorAsState(basePalette.textPrimary, tween(520), label = "pal_tp")
    val animTextSecondary by animateColorAsState(basePalette.textSecondary, tween(520), label = "pal_ts")
    val animTextMuted by animateColorAsState(basePalette.textMuted, tween(520), label = "pal_tm")
    val animAccent by animateColorAsState(basePalette.accent, tween(520), label = "pal_acc")
    val animAccentBright by animateColorAsState(basePalette.accentBright, tween(520), label = "pal_accb")
    val adaptivePalette = basePalette.copy(
        textPrimary = animTextPrimary,
        textSecondary = animTextSecondary,
        textMuted = animTextMuted,
        accent = animAccent,
        accentBright = animAccentBright
    )

    CompositionLocalProvider(LocalLiquidPalette provides adaptivePalette) {
        LiquidGlassBackdropHost(
            isPlaying = uiState.isPlaying,
            audioEnergy = uiState.audioEnergy,
            coverColors = activeCoverColors,
            modifier = modifier
        ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val screenHeightPx = constraints.maxHeight.toFloat().coerceAtLeast(600f)
            val pullTravelPx = (screenHeightPx * 0.55f).coerceAtLeast(300f)
            val isWideLayout = maxWidth >= 680.dp
            val progress = expandProgress.value
            val supportsHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                        .graphicsLayer {
                            val bgScale = 1f - 0.06f * progress
                            scaleX = bgScale
                            scaleY = bgScale
                            alpha = (1f - 0.88f * progress).coerceIn(0f, 1f)
                        }
                        .then(
                            if (supportsHardwareBlur && progress > 0.02f) {
                                Modifier.blur((14f * progress).dp)
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.TopCenter
                ) {
                    if (isWideLayout) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 1040.dp),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1.05f)
                                    .fillMaxHeight()
                            ) {
                                LibraryHeader(
                                    songCount = uiState.sortedSongs.size,
                                    isPlaying = uiState.isPlaying,
                                    audioEnergy = uiState.audioEnergy,
                                    onImportClick = { audioPickerLauncher.launch(arrayOf("audio/*")) }
                                )
                                Spacer(modifier = Modifier.height(18.dp))
                                LiquidGlassSegmentedControl(
                                    selectedOption = uiState.sortOption,
                                    onSelectOption = viewModel::selectSortOption,
                                    modifier = Modifier.testTag("sort_segmented_control")
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                                SongLibraryList(
                                    songs = uiState.sortedSongs,
                                    currentSong = uiState.currentSong,
                                    onSelectSong = { viewModel.selectSong(it, autoPlay = true) },
                                    onRemoveSong = viewModel::removeImportedSong,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .weight(0.95f)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                NowPlayingGlassDeck(
                                    uiState = uiState,
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onPrevious = viewModel::skipToPrevious,
                                    onNext = viewModel::skipToNext,
                                    onScrubPreview = viewModel::updateScrubPreview,
                                    onScrubCommit = viewModel::commitScrub,
                                    onToggleShuffle = viewModel::toggleShuffle,
                                    onCycleRepeat = viewModel::cycleRepeatMode,
                                    onExpandFullScreen = {
                                        scope.launch {
                                            expandProgress.animateTo(
                                                1f,
                                                spring(dampingRatio = 0.82f, stiffness = 340f)
                                            )
                                        }
                                    },
                                    onVerticalPullDelta = { dy ->
                                        val next = (expandProgress.value - dy / pullTravelPx).coerceIn(0f, 1f)
                                        scope.launch { expandProgress.snapTo(next) }
                                    },
                                    onVerticalPullFinish = {
                                        scope.launch {
                                            val target = if (expandProgress.value > 0.24f) 1f else 0f
                                            expandProgress.animateTo(
                                                target,
                                                spring(dampingRatio = 0.84f, stiffness = 350f)
                                            )
                                        }
                                    },
                                    artworkSize = 62.dp,
                                    modifier = Modifier
                                        .widthIn(max = 460.dp)
                                        .graphicsLayer {
                                            alpha = (1f - progress * 2.2f).coerceIn(0f, 1f)
                                            scaleX = 1f + 0.05f * progress
                                            scaleY = 1f + 0.05f * progress
                                        }
                                )
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 520.dp)
                        ) {
                            LibraryHeader(
                                songCount = uiState.sortedSongs.size,
                                isPlaying = uiState.isPlaying,
                                audioEnergy = uiState.audioEnergy,
                                onImportClick = { audioPickerLauncher.launch(arrayOf("audio/*")) }
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            LiquidGlassSegmentedControl(
                                selectedOption = uiState.sortOption,
                                onSelectOption = viewModel::selectSortOption,
                                modifier = Modifier.testTag("sort_segmented_control")
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            SongLibraryList(
                                songs = uiState.sortedSongs,
                                currentSong = uiState.currentSong,
                                onSelectSong = { viewModel.selectSong(it, autoPlay = true) },
                                onRemoveSong = viewModel::removeImportedSong,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            NowPlayingGlassDeck(
                                uiState = uiState,
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onPrevious = viewModel::skipToPrevious,
                                onNext = viewModel::skipToNext,
                                onScrubPreview = viewModel::updateScrubPreview,
                                onScrubCommit = viewModel::commitScrub,
                                onToggleShuffle = viewModel::toggleShuffle,
                                onCycleRepeat = viewModel::cycleRepeatMode,
                                onExpandFullScreen = {
                                    scope.launch {
                                        expandProgress.animateTo(
                                            1f,
                                            spring(dampingRatio = 0.76f, stiffness = 300f)
                                        )
                                    }
                                },
                                onVerticalPullDelta = { dy ->
                                    val next = (expandProgress.value - dy / pullTravelPx).coerceIn(0f, 1f)
                                    scope.launch { expandProgress.snapTo(next) }
                                },
                                onVerticalPullFinish = {
                                    scope.launch {
                                        val target = if (expandProgress.value > 0.24f) 1f else 0f
                                        expandProgress.animateTo(
                                            target,
                                            spring(dampingRatio = 0.78f, stiffness = 310f)
                                        )
                                    }
                                },
                                modifier = Modifier.graphicsLayer {
                                    alpha = (1f - progress * 2.2f).coerceIn(0f, 1f)
                                    scaleX = 1f + 0.05f * progress
                                    scaleY = 1f + 0.05f * progress
                                }
                            )
                        }
                    }
                }
            }

            // Pull-up / Tap Liquid Morphing Full-Screen Now Playing Sheet
            if (progress > 0.005f) {
                val morphShape = RoundedCornerShape(((1f - progress) * 38f).dp)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .offset {
                            IntOffset(0, ((1f - progress) * screenHeightPx * 0.42f).roundToInt())
                        }
                        .graphicsLayer {
                            val s = 0.88f + 0.12f * progress
                            scaleX = s
                            scaleY = s
                            transformOrigin = TransformOrigin(0.5f, 0.82f)
                            alpha = (progress * 1.85f).coerceIn(0f, 1f)
                        }
                        .clip(morphShape)
                        .pointerInput(pullTravelPx) {
                            detectVerticalDragGestures(
                                onVerticalDrag = { change, dragAmount ->
                                    change.consume()
                                    val next = (expandProgress.value - dragAmount / pullTravelPx)
                                        .coerceIn(0f, 1f)
                                    scope.launch { expandProgress.snapTo(next) }
                                },
                                onDragEnd = {
                                    scope.launch {
                                        val target = if (expandProgress.value < 0.76f) 0f else 1f
                                        expandProgress.animateTo(
                                            target,
                                            spring(dampingRatio = 0.84f, stiffness = 350f)
                                        )
                                    }
                                },
                                onDragCancel = {
                                    scope.launch {
                                        expandProgress.animateTo(
                                            1f,
                                            spring(dampingRatio = 0.84f, stiffness = 350f)
                                        )
                                    }
                                }
                            )
                        }
                ) {
                    FullScreenNowPlayingSheet(
                        uiState = uiState,
                        onCollapse = {
                            scope.launch {
                                expandProgress.animateTo(
                                    0f,
                                    spring(dampingRatio = 0.85f, stiffness = 360f)
                                )
                            }
                        },
                        onTogglePlayPause = viewModel::togglePlayPause,
                        onPrevious = viewModel::skipToPrevious,
                        onNext = viewModel::skipToNext,
                        onScrubPreview = viewModel::updateScrubPreview,
                        onScrubCommit = viewModel::commitScrub,
                        onToggleShuffle = viewModel::toggleShuffle,
                        onCycleRepeat = viewModel::cycleRepeatMode
                    )
                }
            }
        }
    }
    }
}

@Composable
private fun LibraryHeader(
    songCount: Int,
    isPlaying: Boolean,
    audioEnergy: Float,
    onImportClick: () -> Unit
) {
    val palette = LocalLiquidPalette.current
    val eqDesc = stringResource(R.string.cd_equalizer)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.header_title),
                style = MaterialTheme.typography.headlineMedium,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppleRollingCountText(
                    count = songCount,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium
                    ),
                    color = palette.textSecondary
                )
                Text(
                    text = if (songCount == 1) " song on your device" else " songs on your device",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            LiquidGlassSurface(
                shape = CircleShape,
                elevation = 8.dp,
                onClick = onImportClick,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("import_audio_button")
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.cd_import_audio),
                        tint = palette.textPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .semantics { contentDescription = eqDesc }
            ) {
                LiquidGlassEqualizer(
                    isPlaying = isPlaying,
                    audioEnergy = audioEnergy,
                    color = palette.accent
                )
            }
        }
    }
}

@Composable
private fun SongLibraryList(
    songs: List<Song>,
    currentSong: Song,
    onSelectSong: (Song) -> Unit,
    onRemoveSong: (Song) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(
            items = songs,
            key = { it.id }
        ) { song ->
            val isActive = song.id == currentSong.id
            SongRowCard(
                song = song,
                isActive = isActive,
                onClick = { onSelectSong(song) },
                onRemove = if (song.source == TrackSource.DEVICE_URI) {
                    { onRemoveSong(song) }
                } else {
                    null
                },
                modifier = Modifier.animateItem(
                    fadeInSpec = tween(220),
                    fadeOutSpec = tween(180),
                    placementSpec = spring(
                        dampingRatio = 0.78f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            )
        }
    }
}

@Composable
private fun SongRowCard(
    song: Song,
    isActive: Boolean,
    onClick: () -> Unit,
    onRemove: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current

    LiquidGlassSurface(
        shape = RoundedCornerShape(20.dp),
        isActive = isActive,
        elevation = if (isActive) 14.dp else 7.dp,
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("song_card_${song.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SongRowArtworkTile(
                song = song,
                isActive = isActive
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.5.sp,
                    color = if (isActive) palette.accent else palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = song.artist,
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 13.sp,
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = formatDuration(song.durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = if (isActive) palette.accent.copy(alpha = 0.85f) else palette.textSecondary
            )

            if (onRemove != null) {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_remove_track),
                        tint = palette.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SongRowArtworkTile(
    song: Song,
    isActive: Boolean
) {
    val palette = LocalLiquidPalette.current
    val shape = RoundedCornerShape(13.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .then(
                if (isActive) {
                    Modifier.shadow(
                        elevation = 10.dp,
                        shape = shape,
                        ambientColor = palette.accent,
                        spotColor = palette.accent
                    )
                } else {
                    Modifier
                }
            )
    ) {
        SongPhotoArtwork(
            song = song,
            cornerRadius = 13.dp,
            modifier = Modifier.fillMaxSize()
        )
        if (isActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 2.dp,
                        color = palette.accent,
                        shape = shape
                    )
            )
        }
    }
}

@Composable
private fun NowPlayingGlassDeck(
    uiState: MusicUiState,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onScrubPreview: (Long) -> Unit,
    onScrubCommit: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onExpandFullScreen: () -> Unit,
    onVerticalPullDelta: (Float) -> Unit,
    onVerticalPullFinish: () -> Unit,
    modifier: Modifier = Modifier,
    artworkSize: Dp = 54.dp
) {
    val palette = LocalLiquidPalette.current
    val song = uiState.currentSong

    LiquidGlassSurface(
        shape = RoundedCornerShape(30.dp),
        isActive = false,
        elevation = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        onVerticalPullDelta(dragAmount)
                    },
                    onDragEnd = { onVerticalPullFinish() },
                    onDragCancel = { onVerticalPullFinish() }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Pull-up handle bar + tap-to-expand trigger
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .clickable(onClick = onExpandFullScreen)
                    .padding(vertical = 4.dp)
                    .testTag("pull_handle_expand"),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(palette.textMuted.copy(alpha = 0.42f))
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = stringResource(R.string.cd_expand_player),
                    tint = palette.textMuted,
                    modifier = Modifier.size(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Top Track Identity Row with smooth liquid morph on track switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onExpandFullScreen),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedContent(
                    targetState = song,
                    transitionSpec = {
                        (fadeIn(tween(240)) + scaleIn(
                            initialScale = 0.86f,
                            animationSpec = spring(dampingRatio = 0.70f, stiffness = 340f)
                        )).togetherWith(
                            fadeOut(tween(180)) + scaleOut(targetScale = 1.08f, animationSpec = tween(180))
                        )
                    },
                    label = "deck_song_morph",
                    modifier = Modifier.weight(1f)
                ) { activeSong ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(artworkSize)
                                .shadow(
                                    elevation = 8.dp,
                                    shape = RoundedCornerShape(14.dp),
                                    ambientColor = Color(activeSong.artSecondaryHex).copy(alpha = 0.42f),
                                    spotColor = Color(activeSong.artSecondaryHex).copy(alpha = 0.42f)
                                )
                        ) {
                            SongPhotoArtwork(
                                song = activeSong,
                                cornerRadius = 14.dp,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = activeSong.title,
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 18.sp,
                                color = palette.textPrimary,
                                maxLines = 1,
                                modifier = Modifier.basicMarquee()
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = activeSong.artist,
                                fontFamily = InterFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontSize = 14.sp,
                                color = palette.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("shuffle_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.cd_shuffle),
                        tint = if (uiState.isShuffleEnabled) palette.accent else palette.textMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("repeat_button")
                ) {
                    Icon(
                        imageVector = if (uiState.repeatMode == RepeatMode.ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        },
                        contentDescription = stringResource(R.string.cd_repeat),
                        tint = if (uiState.repeatMode != RepeatMode.OFF) palette.accent else palette.textMuted,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Hero Apple Rolling Blurred Numeric Timer
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rolling_timer_row")
            ) {
                AppleRollingTimeText(
                    positionMs = uiState.displayPositionMs,
                    textStyle = MaterialTheme.typography.displayLarge,
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "/ ${formatDuration(song.durationMs)}",
                    fontFamily = InterFontFamily,
                    fontWeight = FontWeight.Normal,
                    fontSize = 17.sp,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            LiquidGlassScrubber(
                positionMs = uiState.displayPositionMs,
                durationMs = song.durationMs,
                onScrubPreview = onScrubPreview,
                onScrubCommit = onScrubCommit,
                modifier = Modifier.testTag("playback_scrubber")
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassTransportIconButton(
                    onClick = onPrevious,
                    contentDescription = stringResource(R.string.cd_previous_track),
                    modifier = Modifier.testTag("previous_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                AppleCrimsonPlayButton(
                    isPlaying = uiState.isPlaying,
                    onClick = onTogglePlayPause,
                    modifier = Modifier.testTag("play_pause_button")
                )

                GlassTransportIconButton(
                    onClick = onNext,
                    contentDescription = stringResource(R.string.cd_next_track),
                    modifier = Modifier.testTag("next_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun GlassTransportIconButton(
    onClick: () -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    LiquidGlassSurface(
        shape = CircleShape,
        elevation = 8.dp,
        onClick = onClick,
        modifier = modifier
            .size(56.dp)
            .semantics { this.contentDescription = contentDescription }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxSize()
        ) {
            content()
        }
    }
}

@Composable
private fun AppleCrimsonPlayButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "play_btn_scale"
    )

    // ClotCode liquid shape morph: circle (paused) <-> wide squircle capsule (playing)
    val morphSpec = spring<Dp>(dampingRatio = 0.58f, stiffness = 310f)
    val buttonWidth by animateDpAsState(
        targetValue = if (isPlaying) 92.dp else 72.dp,
        animationSpec = morphSpec,
        label = "play_morph_w"
    )
    val buttonHeight by animateDpAsState(
        targetValue = if (isPlaying) 68.dp else 72.dp,
        animationSpec = morphSpec,
        label = "play_morph_h"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (isPlaying) 22.dp else 36.dp,
        animationSpec = morphSpec,
        label = "play_morph_r"
    )
    val morphShape = RoundedCornerShape(cornerRadius)

    val label = if (isPlaying) stringResource(R.string.cd_pause) else stringResource(R.string.cd_play)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(width = buttonWidth, height = buttonHeight)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .shadow(
                elevation = 20.dp,
                shape = morphShape,
                ambientColor = palette.accent,
                spotColor = palette.accent
            )
            .clip(morphShape)
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(palette.accentBright, palette.accent),
                    center = Offset(62f, 34f),
                    radius = 185f
                )
            )
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.44f),
                        0.26f to Color.White.copy(alpha = 0.08f),
                        0.66f to Color.Transparent,
                        1.0f to Color.White.copy(alpha = 0.22f)
                    )
                )
            }
            .border(
                width = 1.5.dp,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.86f),
                        Color.White.copy(alpha = 0.16f),
                        Color.White.copy(alpha = 0.58f)
                    )
                ),
                shape = morphShape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = Color.White.copy(alpha = 0.35f)),
                onClick = onClick
            )
            .semantics { contentDescription = label }
    ) {
        AnimatedContent(
            targetState = isPlaying,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(
                    initialScale = 0.72f,
                    animationSpec = spring(dampingRatio = 0.65f, stiffness = 360f)
                )).togetherWith(
                    fadeOut(tween(140)) + scaleOut(targetScale = 0.72f, animationSpec = tween(160))
                )
            },
            label = "play_pause_morph"
        ) { playing ->
            Icon(
                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(34.dp)
            )
        }
    }
}
