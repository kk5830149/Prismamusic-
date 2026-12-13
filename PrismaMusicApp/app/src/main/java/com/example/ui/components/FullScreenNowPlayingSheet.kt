package com.example.ui.components

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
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
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.MusicUiState
import com.example.model.RepeatMode
import com.example.model.Song
import com.example.model.formatDuration
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalLiquidPalette
import com.example.ui.theme.PlusJakartaFontFamily

/**
 * Renders the song's real cover photo (embedded device artwork or bundled cover photo),
 * falling back to a styled Liquid Glass gradient emblem if unavailable.
 */
@Composable
fun SongPhotoArtwork(
    song: Song,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(cornerRadius)
    val primary = Color(song.artPrimaryHex)
    val secondary = Color(song.artSecondaryHex)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(secondary, primary)
                )
            )
    ) {
        when {
            song.albumArt != null -> {
                Image(
                    bitmap = song.albumArt,
                    contentDescription = stringResource(R.string.cd_album_art),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            song.artworkResId != null -> {
                Image(
                    painter = painterResource(id = song.artworkResId),
                    contentDescription = stringResource(R.string.cd_album_art),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = stringResource(R.string.cd_album_art),
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.fillMaxSize(0.46f)
                )
            }
        }

        // Subtle optical glass surface sheen over the photo edge
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.62f),
                            Color.White.copy(alpha = 0.12f)
                        )
                    ),
                    shape = shape
                )
        )
    }
}

@Composable
fun FullScreenNowPlayingSheet(
    uiState: MusicUiState,
    onCollapse: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onScrubPreview: (Long) -> Unit,
    onScrubCommit: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    val song = uiState.currentSong
    val artScale by animateFloatAsState(
        targetValue = if (uiState.isPlaying) 1.0f else 0.93f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessLow
        ),
        label = "hero_art_scale"
    )

    LiquidGlassSurface(
        shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
        elevation = 24.dp,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Pull-down handle pill
            Box(
                modifier = Modifier
                    .width(44.dp)
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(palette.textMuted.copy(alpha = 0.45f))
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Top header bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 540.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassSurface(
                    shape = CircleShape,
                    elevation = 6.dp,
                    onClick = onCollapse,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("collapse_fullscreen_button")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = stringResource(R.string.cd_collapse_player),
                            tint = palette.textPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.now_playing_label),
                    fontFamily = PlusJakartaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = palette.textSecondary
                )

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(48.dp)
                ) {
                    LiquidGlassEqualizer(
                        isPlaying = uiState.isPlaying,
                        audioEnergy = uiState.audioEnergy,
                        color = palette.accent
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.55f))

            // Hero Song Photo framed in Liquid Glass with liquid track-switch morph
            AnimatedContent(
                targetState = song,
                transitionSpec = {
                    (fadeIn(tween(260)) + scaleIn(
                        initialScale = 0.86f,
                        animationSpec = spring(dampingRatio = 0.68f, stiffness = 300f)
                    )).togetherWith(
                        fadeOut(tween(180)) + scaleOut(targetScale = 1.08f, animationSpec = tween(180))
                    )
                },
                label = "fs_art_morph"
            ) { activeSong ->
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .widthIn(max = 310.dp)
                        .fillMaxWidth(0.78f)
                        .aspectRatio(1f)
                        .graphicsLayer {
                            scaleX = artScale
                            scaleY = artScale
                        }
                        .shadow(
                            elevation = 26.dp,
                            shape = RoundedCornerShape(28.dp),
                            ambientColor = Color(activeSong.artSecondaryHex).copy(alpha = 0.48f),
                            spotColor = palette.accent.copy(alpha = 0.36f)
                        )
                ) {
                    SongPhotoArtwork(
                        song = activeSong,
                        cornerRadius = 28.dp,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.55f))

            // Track Title & Artist
            AnimatedContent(
                targetState = song,
                transitionSpec = {
                    (fadeIn(tween(220)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220)))
                        .togetherWith(fadeOut(tween(160)))
                },
                label = "fs_title_morph"
            ) { activeSong ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                ) {
                    Text(
                        text = activeSong.title,
                        fontFamily = PlusJakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = palette.textPrimary,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee()
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = activeSong.artist,
                        fontFamily = InterFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 16.sp,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Hero Apple Rolling Blurred Numeric Timer
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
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
                    fontSize = 18.sp,
                    color = palette.textSecondary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Interactive Liquid Glass Scrubber
            LiquidGlassScrubber(
                positionMs = uiState.displayPositionMs,
                durationMs = song.durationMs,
                onScrubPreview = onScrubPreview,
                onScrubCommit = onScrubCommit,
                modifier = Modifier.widthIn(max = 520.dp)
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Full Transport Controls
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onToggleShuffle,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shuffle,
                        contentDescription = stringResource(R.string.cd_shuffle),
                        tint = if (uiState.isShuffleEnabled) palette.accent else palette.textMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }

                FullScreenGlassButton(
                    onClick = onPrevious,
                    contentDescription = stringResource(R.string.cd_previous_track)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipPrevious,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                FullScreenPlayButton(
                    isPlaying = uiState.isPlaying,
                    onClick = onTogglePlayPause
                )

                FullScreenGlassButton(
                    onClick = onNext,
                    contentDescription = stringResource(R.string.cd_next_track)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }

                IconButton(
                    onClick = onCycleRepeat,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (uiState.repeatMode == RepeatMode.ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        },
                        contentDescription = stringResource(R.string.cd_repeat),
                        tint = if (uiState.repeatMode != RepeatMode.OFF) palette.accent else palette.textMuted,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.weight(0.35f))
        }
    }
}

@Composable
private fun FullScreenGlassButton(
    onClick: () -> Unit,
    contentDescription: String,
    content: @Composable () -> Unit
) {
    LiquidGlassSurface(
        shape = CircleShape,
        elevation = 10.dp,
        onClick = onClick,
        modifier = Modifier
            .size(60.dp)
            .semantics { this.contentDescription = contentDescription }
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            content()
        }
    }
}

@Composable
private fun FullScreenPlayButton(
    isPlaying: Boolean,
    onClick: () -> Unit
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
        label = "fs_play_scale"
    )

    val morphSpec = spring<Dp>(dampingRatio = 0.58f, stiffness = 310f)
    val buttonWidth by animateDpAsState(
        targetValue = if (isPlaying) 102.dp else 78.dp,
        animationSpec = morphSpec,
        label = "fs_play_morph_w"
    )
    val buttonHeight by animateDpAsState(
        targetValue = if (isPlaying) 72.dp else 78.dp,
        animationSpec = morphSpec,
        label = "fs_play_morph_h"
    )
    val cornerRadius by animateDpAsState(
        targetValue = if (isPlaying) 24.dp else 39.dp,
        animationSpec = morphSpec,
        label = "fs_play_morph_r"
    )
    val morphShape = RoundedCornerShape(cornerRadius)

    val label = if (isPlaying) stringResource(R.string.cd_pause) else stringResource(R.string.cd_play)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(width = buttonWidth, height = buttonHeight)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .shadow(
                elevation = 22.dp,
                shape = morphShape,
                ambientColor = palette.accent,
                spotColor = palette.accent
            )
            .clip(morphShape)
            .background(
                brush = Brush.radialGradient(
                    colors = listOf(palette.accentBright, palette.accent),
                    center = Offset(66f, 38f),
                    radius = 200f
                )
            )
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        0.0f to Color.White.copy(alpha = 0.44f),
                        0.28f to Color.White.copy(alpha = 0.08f),
                        0.65f to Color.Transparent,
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
            label = "fs_play_morph"
        ) { playing ->
            Icon(
                imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(38.dp)
            )
        }
    }
}
