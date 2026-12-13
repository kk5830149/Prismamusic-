package com.example.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SortOption
import com.example.ui.theme.LocalLiquidPalette
import com.example.ui.theme.PlusJakartaFontFamily
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Immutable
data class LiquidBackdropState(
    val rootSize: IntSize = IntSize.Zero,
    val hostPositionInRoot: Offset = Offset.Zero,
    val drift: Float = 0f,
    val energyScale: Float = 1f,
    val coverColor1: Color = Color.White,
    val coverColor2: Color = Color.White,
    val coverColor3: Color = Color.White,
    val coverMix: Float = 0f
)

private val LocalLiquidBackdropState = staticCompositionLocalOf { LiquidBackdropState() }

/**
 * Draws the app backdrop:
 * - Normal mode (paused or no song cover image): luminous white canvas with warm red radial glows.
 * - Active playing cover mode: crossfades seamlessly into the 3 most common colors from the song cover.
 */
private fun DrawScope.drawPrismaBackdropAtSize(
    canvasSize: Size,
    drift: Float,
    energyScale: Float,
    coverColor1: Color,
    coverColor2: Color,
    coverColor3: Color,
    coverMix: Float
) {
    val w = canvasSize.width
    val h = canvasSize.height
    if (w <= 0f || h <= 0f) return

    val redWhiteAlpha = (1f - coverMix).coerceIn(0f, 1f)
    if (redWhiteAlpha > 0.001f) {
        // Luminous mostly-white base
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color(0xFFFFFFFF).copy(alpha = redWhiteAlpha),
                    Color(0xFFFAFBFD).copy(alpha = redWhiteAlpha),
                    Color(0xFFF6F7FB).copy(alpha = redWhiteAlpha)
                )
            ),
            size = canvasSize
        )

        // Primary warm red ambient glow centered across the canvas
        val mainGlowCenter = Offset(
            x = w * (0.52f + 0.04f * cos(drift)),
            y = h * (0.48f + 0.03f * sin(drift))
        )
        val mainGlowRadius = (maxOf(w, h) * 0.56f) * energyScale
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color(0x6BFF3B30).copy(alpha = 0.42f * redWhiteAlpha),
                0.28f to Color(0x4DFF5442).copy(alpha = 0.30f * redWhiteAlpha),
                0.55f to Color(0x28FF7968).copy(alpha = 0.16f * redWhiteAlpha),
                0.80f to Color(0x0DFF9E92).copy(alpha = 0.05f * redWhiteAlpha),
                1.0f to Color.Transparent,
                center = mainGlowCenter,
                radius = mainGlowRadius
            ),
            radius = mainGlowRadius,
            center = mainGlowCenter
        )

        // Warm crimson-rose secondary glow accents
        val upperGlowCenter = Offset(
            x = w * (0.80f + 0.04f * sin(drift * 0.85f)),
            y = h * (0.14f + 0.025f * cos(drift * 0.85f))
        )
        val upperGlowRadius = w * 0.55f
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color(0x47FF4236).copy(alpha = 0.28f * redWhiteAlpha),
                0.45f to Color(0x21FF6D5E).copy(alpha = 0.13f * redWhiteAlpha),
                1.0f to Color.Transparent,
                center = upperGlowCenter,
                radius = upperGlowRadius
            ),
            radius = upperGlowRadius,
            center = upperGlowCenter
        )

        val lowerGlowCenter = Offset(
            x = w * (0.34f + 0.05f * sin(drift * 1.15f)),
            y = h * (0.80f + 0.02f * cos(drift * 1.1f))
        )
        val lowerGlowRadius = w * 0.62f * energyScale
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to Color(0x52E62028).copy(alpha = 0.32f * redWhiteAlpha),
                0.45f to Color(0x24FF584A).copy(alpha = 0.14f * redWhiteAlpha),
                1.0f to Color.Transparent,
                center = lowerGlowCenter,
                radius = lowerGlowRadius
            ),
            radius = lowerGlowRadius,
            center = lowerGlowCenter
        )
    }

    val coverAlpha = coverMix.coerceIn(0f, 1f)
    if (coverAlpha > 0.001f) {
        // Base 3-color gradient anchored by the 3 most common cover colors
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    coverColor1.copy(alpha = coverAlpha),
                    coverColor2.copy(alpha = coverAlpha),
                    coverColor3.copy(alpha = coverAlpha)
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h)
            ),
            size = canvasSize
        )

        // Drifting radial bloom of 2nd most common cover color
        val orb2Center = Offset(
            x = w * (0.76f + 0.07f * cos(drift)),
            y = h * (0.24f + 0.05f * sin(drift))
        )
        val orb2Radius = maxOf(w, h) * 0.65f * energyScale
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to coverColor2.copy(alpha = 0.85f * coverAlpha),
                0.55f to coverColor2.copy(alpha = 0.36f * coverAlpha),
                1.0f to Color.Transparent,
                center = orb2Center,
                radius = orb2Radius
            ),
            radius = orb2Radius,
            center = orb2Center
        )

        // Drifting radial bloom of 3rd most common cover color
        val orb3Center = Offset(
            x = w * (0.26f + 0.08f * sin(drift * 1.1f)),
            y = h * (0.74f + 0.05f * cos(drift * 0.9f))
        )
        val orb3Radius = maxOf(w, h) * 0.68f * energyScale
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to coverColor3.copy(alpha = 0.88f * coverAlpha),
                0.55f to coverColor3.copy(alpha = 0.40f * coverAlpha),
                1.0f to Color.Transparent,
                center = orb3Center,
                radius = orb3Radius
            ),
            radius = orb3Radius,
            center = orb3Center
        )

        // Soft highlight bloom of the primary cover color near center
        val orb1Center = Offset(
            x = w * (0.48f + 0.05f * sin(drift * 0.7f)),
            y = h * (0.48f + 0.04f * cos(drift * 0.8f))
        )
        val orb1Radius = maxOf(w, h) * 0.50f
        drawCircle(
            brush = Brush.radialGradient(
                0.0f to coverColor1.copy(alpha = 0.55f * coverAlpha),
                1.0f to Color.Transparent,
                center = orb1Center,
                radius = orb1Radius
            ),
            radius = orb1Radius,
            center = orb1Center
        )
    }
}

@Composable
fun LiquidGlassBackdropHost(
    isPlaying: Boolean,
    audioEnergy: Float,
    coverColors: List<Color>? = null,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ambient_glow")
    val drift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "drift"
    )
    val energyScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f + audioEnergy * 0.14f else 0.96f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 190f),
        label = "energy_scale"
    )

    val hasActiveCover = isPlaying && !coverColors.isNullOrEmpty()
    var lastCoverColors by remember {
        mutableStateOf(listOf(Color(0xFFF6F7FB), Color(0xFFFF5442), Color(0xFFE62028)))
    }
    if (!coverColors.isNullOrEmpty()) {
        lastCoverColors = coverColors
    }

    val coverMix by animateFloatAsState(
        targetValue = if (hasActiveCover) 1f else 0f,
        animationSpec = tween(durationMillis = 720, easing = FastOutSlowInEasing),
        label = "cover_bg_mix"
    )
    val animatedCover1 by animateColorAsState(
        targetValue = lastCoverColors.getOrElse(0) { Color(0xFFF6F7FB) },
        animationSpec = tween(durationMillis = 640),
        label = "cover_c1"
    )
    val animatedCover2 by animateColorAsState(
        targetValue = lastCoverColors.getOrElse(1) { animatedCover1 },
        animationSpec = tween(durationMillis = 640),
        label = "cover_c2"
    )
    val animatedCover3 by animateColorAsState(
        targetValue = lastCoverColors.getOrElse(2) { animatedCover2 },
        animationSpec = tween(durationMillis = 640),
        label = "cover_c3"
    )

    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    var hostPosInRoot by remember { mutableStateOf(Offset.Zero) }
    val backdropState = remember(
        rootSize,
        hostPosInRoot,
        drift,
        energyScale,
        animatedCover1,
        animatedCover2,
        animatedCover3,
        coverMix
    ) {
        LiquidBackdropState(
            rootSize = rootSize,
            hostPositionInRoot = hostPosInRoot,
            drift = drift,
            energyScale = energyScale,
            coverColor1 = animatedCover1,
            coverColor2 = animatedCover2,
            coverColor3 = animatedCover3,
            coverMix = coverMix
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onGloballyPositioned { coords ->
                if (coords.size != rootSize) {
                    rootSize = coords.size
                }
                val pos = coords.positionInRoot()
                if (pos != hostPosInRoot) {
                    hostPosInRoot = pos
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawPrismaBackdropAtSize(
                canvasSize = size,
                drift = drift,
                energyScale = energyScale,
                coverColor1 = animatedCover1,
                coverColor2 = animatedCover2,
                coverColor3 = animatedCover3,
                coverMix = coverMix
            )
        }

        CompositionLocalProvider(LocalLiquidBackdropState provides backdropState) {
            content()
        }
    }
}

/**
 * Optical Apple / ClotCode Liquid Glass lens:
 * - Real blurred & magnified (1.08x) background refraction clipped to the glass shape
 * - Crystal-clear water-drop interior with delicate optical tint (never flat milky white)
 * - Bright top & bottom specular meniscus highlight fading along the edges
 * - Crisp thin outer refractive contour + soft floating shadow
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    isActive: Boolean = false,
    elevation: Dp = 14.dp,
    tintAlpha: Float = 1f,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val palette = LocalLiquidPalette.current
    val backdropState = LocalLiquidBackdropState.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    var positionInRoot by remember { mutableStateOf(Offset.Zero) }

    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null) 0.962f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "glass_press"
    )

    val rimColor by animateColorAsState(
        targetValue = if (isActive) palette.activeGlassBorder else Color.White,
        animationSpec = tween(220),
        label = "glass_rim"
    )

    val shadowColor = if (isActive) {
        palette.accent.copy(alpha = 0.28f)
    } else {
        Color(0xFF141C2B).copy(alpha = 0.16f)
    }

    val outerSpecularBrush = Brush.verticalGradient(
        0.0f to Color.White.copy(alpha = 0.98f),
        0.24f to Color.White.copy(alpha = 0.44f),
        0.52f to (if (isActive) rimColor.copy(alpha = 0.55f) else Color(0x34141C2B)),
        0.78f to Color.White.copy(alpha = 0.48f),
        1.0f to (if (isActive) rimColor.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.94f))
    )

    val supportsHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    Box(
        propagateMinConstraints = true,
        modifier = modifier
            .onGloballyPositioned { coords ->
                positionInRoot = coords.positionInRoot()
            }
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = shadowColor,
                spotColor = shadowColor
            )
            .border(
                width = 0.75.dp,
                color = if (isActive) palette.accent.copy(alpha = 0.52f) else Color(0x2A141C2B),
                shape = shape
            )
            .clip(shape)
    ) {
        if (backdropState.rootSize.width > 0 && backdropState.rootSize.height > 0) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .then(if (supportsHardwareBlur) Modifier.blur(22.dp) else Modifier)
            ) {
                val rootW = backdropState.rootSize.width.toFloat()
                val rootH = backdropState.rootSize.height.toFloat()
                val relX = positionInRoot.x - backdropState.hostPositionInRoot.x
                val relY = positionInRoot.y - backdropState.hostPositionInRoot.y
                val cx = size.width / 2f
                val cy = size.height / 2f
                scale(scaleX = 1.08f, scaleY = 1.08f, pivot = Offset(cx, cy)) {
                    translate(left = -relX, top = -relY) {
                        drawPrismaBackdropAtSize(
                            canvasSize = Size(rootW, rootH),
                            drift = backdropState.drift,
                            energyScale = backdropState.energyScale,
                            coverColor1 = backdropState.coverColor1,
                            coverColor2 = backdropState.coverColor2,
                            coverColor3 = backdropState.coverColor3,
                            coverMix = backdropState.coverMix
                        )
                    }
                }
            }
        }

        val topFill = if (palette.isDark) {
            Color.White.copy(alpha = (if (supportsHardwareBlur) 0.18f else 0.28f) * tintAlpha)
        } else {
            Color.White.copy(alpha = (if (supportsHardwareBlur) 0.34f else 0.62f) * tintAlpha)
        }
        val midFill = if (palette.isDark) {
            Color(0xFF141824).copy(alpha = (if (supportsHardwareBlur) 0.24f else 0.38f) * tintAlpha)
        } else {
            Color(0xFFF6F7FB).copy(alpha = (if (supportsHardwareBlur) 0.16f else 0.46f) * tintAlpha)
        }
        val botFill = if (palette.isDark) {
            Color.White.copy(alpha = (if (supportsHardwareBlur) 0.14f else 0.24f) * tintAlpha)
        } else {
            Color.White.copy(alpha = (if (supportsHardwareBlur) 0.28f else 0.56f) * tintAlpha)
        }

        Box(
            modifier = Modifier
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(topFill, midFill, botFill)
                    )
                )
                .drawBehind {
                    // Optical top & bottom meniscus glow
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.White.copy(alpha = 0.88f),
                            0.11f to Color.White.copy(alpha = 0.20f),
                            0.46f to Color.Transparent,
                            0.86f to Color.Transparent,
                            1.0f to Color.White.copy(alpha = 0.60f)
                        )
                    )
                    // Subtle spherical lens vignette around the perimeter
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.Transparent,
                                Color(0x16141C2B)
                            ),
                            center = center,
                            radius = size.maxDimension * 0.70f
                        )
                    )
                }
                .border(
                    width = if (isActive) 1.75.dp else 1.5.dp,
                    brush = outerSpecularBrush,
                    shape = shape
                )
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            interactionSource = interactionSource,
                            indication = ripple(color = palette.accent.copy(alpha = 0.16f)),
                            onClick = onClick
                        )
                    } else {
                        Modifier
                    }
                ),
            content = content
        )
    }
}

/**
 * Seamless slidable & tappable Apple / ClotCode Liquid Glass upper bar (Title | Artist | Length).
 * Pressing or dragging swells the active pill above & below the bar into a crystal-clear
 * magnifying-lens water droplet that visually refracts & magnifies (1.26x) the labels underneath.
 */
@Composable
fun LiquidGlassSegmentedControl(
    selectedOption: SortOption,
    onSelectOption: (SortOption) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    val backdropState = LocalLiquidBackdropState.current
    val options = SortOption.entries
    val selectedIndex = options.indexOf(selectedOption).coerceAtLeast(0)
    val density = LocalDensity.current
    val supportsHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val currentSelectedOption by rememberUpdatedState(selectedOption)
    val currentOnSelectOption by rememberUpdatedState(onSelectOption)

    var isTouching by remember { mutableStateOf(false) }
    var isSliding by remember { mutableStateOf(false) }
    var slideOffsetPx by remember { mutableFloatStateOf(0f) }
    var barPositionInRoot by remember { mutableStateOf(Offset.Zero) }

    val lensGrow by animateFloatAsState(
        targetValue = if (isTouching || isSliding) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 340f),
        label = "lens_grow"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .onGloballyPositioned { coords ->
                barPositionInRoot = coords.positionInRoot()
            }
    ) {
        // Base Liquid Glass capsule track (does not clip the floating lens sibling above it)
        LiquidGlassSurface(
            shape = CircleShape,
            elevation = 10.dp,
            tintAlpha = 0.86f,
            modifier = Modifier.fillMaxSize()
        ) {}

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        ) {
            val trackWidthDp = maxWidth
            val segmentWidthDp = trackWidthDp / options.size
            val segmentWidthPx = with(density) { segmentWidthDp.toPx() }
            val maxOffsetPx = (segmentWidthPx * (options.size - 1)).coerceAtLeast(1f)

            val springOffsetPx by animateFloatAsState(
                targetValue = segmentWidthPx * selectedIndex,
                animationSpec = spring(
                    dampingRatio = 0.68f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                label = "pill_slide_px"
            )

            val activeOffsetPx = if (isSliding) slideOffsetPx else springOffsetPx

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(options.size, segmentWidthPx) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val touchSlop = viewConfiguration.touchSlop
                            var totalDeltaX = 0f
                            var dragged = false
                            val startIdx = options.indexOf(currentSelectedOption).coerceAtLeast(0)
                            val startPillOffset = (segmentWidthPx * startIdx)
                                .coerceIn(0f, maxOffsetPx)

                            slideOffsetPx = startPillOffset
                            isTouching = true

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                    ?: event.changes.firstOrNull()
                                    ?: break

                                if (!change.pressed) {
                                    if (!dragged) {
                                        val tapIdx = (down.position.x / segmentWidthPx)
                                            .toInt()
                                            .coerceIn(0, options.lastIndex)
                                        currentOnSelectOption(options[tapIdx])
                                    } else {
                                        val dropIdx = ((slideOffsetPx + segmentWidthPx / 2f) / segmentWidthPx)
                                            .toInt()
                                            .coerceIn(0, options.lastIndex)
                                        currentOnSelectOption(options[dropIdx])
                                    }
                                    isSliding = false
                                    isTouching = false
                                    break
                                }

                                val dx = change.position.x - change.previousPosition.x
                                totalDeltaX += dx

                                if (!dragged && abs(totalDeltaX) > touchSlop) {
                                    dragged = true
                                    isSliding = true
                                    slideOffsetPx = (change.position.x - segmentWidthPx / 2f)
                                        .coerceIn(0f, maxOffsetPx)
                                } else if (dragged) {
                                    change.consume()
                                    slideOffsetPx = (slideOffsetPx + dx).coerceIn(0f, maxOffsetPx)
                                    val hoveredIdx = ((slideOffsetPx + segmentWidthPx / 2f) / segmentWidthPx)
                                        .toInt()
                                        .coerceIn(0, options.lastIndex)
                                    if (options[hoveredIdx] != currentSelectedOption) {
                                        currentOnSelectOption(options[hoveredIdx])
                                    }
                                }
                            }
                            isSliding = false
                            isTouching = false
                        }
                    }
            ) {
                // Base row of tab labels (visible inside track & seen behind crystal pill)
                Row(modifier = Modifier.fillMaxSize()) {
                    options.forEach { option ->
                        val isSelected = option == selectedOption
                        val labelColor by animateColorAsState(
                            targetValue = if (isSelected) palette.textPrimary else palette.textSecondary,
                            animationSpec = tween(160),
                            label = "seg_text"
                        )

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Text(
                                text = option.labelResName,
                                fontFamily = PlusJakartaFontFamily,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                fontSize = 14.sp,
                                color = labelColor,
                                maxLines = 1
                            )
                        }
                    }
                }

                // Floating crystal Liquid Glass droplet pill.
                // Swells taller and wider (1.16x width, +16dp height) above & below the bar on slide,
                // magnifying the underlying labels inside the water-clear optical lens.
                val extraWidthDp = 18.dp * lensGrow
                val extraHeightDp = 16.dp * lensGrow
                val lensWidthDp = segmentWidthDp + extraWidthDp
                val lensHeightDp = 44.dp + extraHeightDp
                val extraWidthPx = with(density) { extraWidthDp.toPx() }
                val extraHeightPx = with(density) { extraHeightDp.toPx() }

                val lensX = activeOffsetPx - extraWidthPx / 2f
                val lensY = -extraHeightPx / 2f
                val magnification = 1f + 0.28f * lensGrow

                Box(
                    modifier = Modifier
                        .offset { IntOffset(lensX.roundToInt(), lensY.roundToInt()) }
                        .width(lensWidthDp)
                        .height(lensHeightDp)
                        .shadow(
                            elevation = (8f + 12f * lensGrow).dp,
                            shape = CircleShape,
                            ambientColor = Color(0xFF141C2B).copy(alpha = 0.24f),
                            spotColor = palette.accent.copy(alpha = 0.14f + 0.12f * lensGrow)
                        )
                        .border(
                            width = 0.8.dp,
                            color = Color(0x36141C2B),
                            shape = CircleShape
                        )
                        .clip(CircleShape)
                ) {
                    // Magnified refracted red-and-white backdrop inside the water droplet
                    if (backdropState.rootSize.width > 0 && backdropState.rootSize.height > 0) {
                        Canvas(
                            modifier = Modifier
                                .matchParentSize()
                                .then(
                                    if (supportsHardwareBlur && lensGrow < 0.7f) {
                                        Modifier.blur((10f * (1f - lensGrow)).dp)
                                    } else {
                                        Modifier
                                    }
                                )
                        ) {
                            val rootW = backdropState.rootSize.width.toFloat()
                            val rootH = backdropState.rootSize.height.toFloat()
                            val padPx = 4.dp.toPx()
                            val relX = (barPositionInRoot.x + padPx + lensX) - backdropState.hostPositionInRoot.x
                            val relY = (barPositionInRoot.y + padPx + lensY) - backdropState.hostPositionInRoot.y
                            scale(
                                scaleX = 1.12f + 0.12f * lensGrow,
                                scaleY = 1.12f + 0.12f * lensGrow,
                                pivot = Offset(size.width / 2f, size.height / 2f)
                            ) {
                                translate(left = -relX, top = -relY) {
                                    drawPrismaBackdropAtSize(
                                        canvasSize = Size(rootW, rootH),
                                        drift = backdropState.drift,
                                        energyScale = backdropState.energyScale,
                                        coverColor1 = backdropState.coverColor1,
                                        coverColor2 = backdropState.coverColor2,
                                        coverColor3 = backdropState.coverColor3,
                                        coverMix = backdropState.coverMix
                                    )
                                }
                            }
                        }
                    }

                    // Magnified tab strip visible cleanly through the crystal glass lens while sliding!
                    Box(
                        modifier = Modifier
                            .wrapContentSize(align = Alignment.TopStart, unbounded = true)
                            .offset {
                                IntOffset(
                                    (-lensX).roundToInt(),
                                    (-lensY).roundToInt()
                                )
                            }
                            .width(trackWidthDp)
                            .height(44.dp)
                            .graphicsLayer {
                                alpha = (0.35f + 0.65f * lensGrow).coerceIn(0f, 1f)
                                val pivotInTrackX = activeOffsetPx + segmentWidthPx / 2f
                                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(
                                    pivotFractionX = (pivotInTrackX / size.width.coerceAtLeast(1f)).coerceIn(0f, 1f),
                                    pivotFractionY = 0.5f
                                )
                                scaleX = magnification
                                scaleY = magnification
                            }
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            options.forEach { option ->
                                val isSelected = option == selectedOption
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                ) {
                                    Text(
                                        text = option.labelResName,
                                        fontFamily = PlusJakartaFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.sp,
                                        color = if (isSelected) palette.textPrimary else palette.textSecondary.copy(alpha = 0.85f),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Water-clear optical glass coating & crisp top/bottom specular bevel rims
                    val lensTopAlpha = if (palette.isDark) 0.24f - 0.14f * lensGrow else 0.44f - 0.24f * lensGrow
                    val lensMidAlpha = if (palette.isDark) 0.08f - 0.04f * lensGrow else 0.14f - 0.08f * lensGrow
                    val lensBotAlpha = if (palette.isDark) 0.20f - 0.10f * lensGrow else 0.36f - 0.18f * lensGrow
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = lensTopAlpha),
                                        Color.White.copy(alpha = lensMidAlpha),
                                        Color(0xFFF2F5FA).copy(alpha = lensBotAlpha)
                                    )
                                )
                            )
                            .drawBehind {
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0.0f to Color.White.copy(alpha = 0.94f),
                                        0.18f to Color.White.copy(alpha = 0.20f),
                                        0.50f to Color.Transparent,
                                        0.84f to Color.Transparent,
                                        1.0f to Color.White.copy(alpha = 0.72f)
                                    )
                                )
                                // Subtle curved lens edge tint
                                drawRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.Transparent,
                                            Color(0x18141C2B)
                                        ),
                                        center = center,
                                        radius = size.maxDimension * 0.65f
                                    )
                                )
                            }
                            .border(
                                width = 1.6.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White,
                                        Color(0x45FFFFFF),
                                        Color(0x2A141C2B),
                                        Color.White.copy(alpha = 0.96f)
                                    )
                                ),
                                shape = CircleShape
                            )
                    )
                }
            }
        }
    }
}

/**
 * Animated 4-bar equalizer in Apple Crimson.
 */
@Composable
fun LiquidGlassEqualizer(
    isPlaying: Boolean,
    audioEnergy: Float,
    color: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "eq")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "eq_phase"
    )
    val playFactor by animateFloatAsState(
        targetValue = if (isPlaying) (0.7f + audioEnergy * 0.5f).coerceIn(0.6f, 1.15f) else 0f,
        animationSpec = tween(260, easing = FastOutSlowInEasing),
        label = "eq_play"
    )

    Canvas(modifier = modifier.size(width = 28.dp, height = 22.dp)) {
        val barCount = 4
        val barWidth = 3.5.dp.toPx()
        val gap = (size.width - barCount * barWidth) / (barCount - 1)
        val idleHeights = floatArrayOf(0.45f, 0.85f, 0.60f, 0.38f)

        for (i in 0 until barCount) {
            val dynamicWave = (0.35f + 0.65f * ((sin(phase * 1.4f + i * 1.35f) + 1f) * 0.5f))
            val fraction = if (playFactor > 0.02f) {
                (idleHeights[i] * (1f - playFactor) + dynamicWave * playFactor).coerceIn(0.24f, 1f)
            } else {
                idleHeights[i]
            }
            val barHeight = size.height * fraction
            val x = i * (barWidth + gap)
            val y = size.height - barHeight
            drawRoundRect(
                color = color,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/**
 * Optical Liquid Glass Slider with clear capsule thumb over a warm crimson progress bar.
 */
@Composable
fun LiquidGlassScrubber(
    positionMs: Long,
    durationMs: Long,
    onScrubPreview: (Long) -> Unit,
    onScrubCommit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLiquidPalette.current
    val safeDuration = durationMs.coerceAtLeast(1L)
    val fraction = (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(fraction) }
    val activeFraction = if (isDragging) dragFraction else fraction

    val trackHeight by animateDpAsState(
        targetValue = if (isDragging) 10.dp else 7.dp,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 420f),
        label = "track_height"
    )
    val thumbWidth by animateDpAsState(
        targetValue = if (isDragging) 38.dp else 32.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "thumb_width"
    )
    val thumbHeight by animateDpAsState(
        targetValue = if (isDragging) 24.dp else 20.dp,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "thumb_height"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxWidth()
            .height(42.dp)
            .pointerInput(safeDuration) {
                detectTapGestures { offset ->
                    val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onScrubPreview((ratio * safeDuration).toLong())
                    onScrubCommit()
                }
            }
            .pointerInput(safeDuration) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onScrubPreview((dragFraction * safeDuration).toLong())
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onScrubPreview((dragFraction * safeDuration).toLong())
                    },
                    onDragEnd = {
                        isDragging = false
                        onScrubCommit()
                    },
                    onDragCancel = {
                        isDragging = false
                        onScrubCommit()
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cy = size.height / 2f
            val tw = thumbWidth.toPx()
            val th = thumbHeight.toPx()
            val halfW = tw / 2f
            val usableWidth = (size.width - tw).coerceAtLeast(1f)
            val startX = halfW
            val endX = size.width - halfW
            val thumbCenterX = startX + usableWidth * activeFraction
            val strokePx = trackHeight.toPx()

            drawLine(
                color = Color(0x1E141C2B),
                start = Offset(startX, cy),
                end = Offset(endX, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )

            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(palette.accent, palette.accentBright),
                    startX = startX,
                    endX = thumbCenterX.coerceAtLeast(startX + 1f)
                ),
                start = Offset(startX, cy),
                end = Offset(thumbCenterX, cy),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )

            val capsuleLeft = thumbCenterX - halfW
            val capsuleTop = cy - th / 2f
            val capsuleRadius = CornerRadius(th / 2f, th / 2f)

            drawRoundRect(
                color = Color(0xFF141C2B).copy(alpha = if (isDragging) 0.24f else 0.16f),
                topLeft = Offset(capsuleLeft, capsuleTop + 3.5.dp.toPx()),
                size = Size(tw, th),
                cornerRadius = capsuleRadius
            )

            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        palette.accentBright.copy(alpha = 0.42f),
                        Color.White.copy(alpha = 0.56f),
                        Color.White.copy(alpha = 0.34f)
                    ),
                    startX = capsuleLeft,
                    endX = capsuleLeft + tw
                ),
                topLeft = Offset(capsuleLeft, capsuleTop),
                size = Size(tw, th),
                cornerRadius = capsuleRadius
            )

            drawRoundRect(
                brush = Brush.verticalGradient(
                    0.0f to Color.White.copy(alpha = 0.94f),
                    0.42f to Color.Transparent,
                    1.0f to Color.White.copy(alpha = 0.52f)
                ),
                topLeft = Offset(capsuleLeft + 1.dp.toPx(), capsuleTop + 1.dp.toPx()),
                size = Size(tw - 2.dp.toPx(), th - 2.dp.toPx()),
                cornerRadius = capsuleRadius
            )

            drawRoundRect(
                color = Color(0x2E141C2B),
                topLeft = Offset(capsuleLeft, capsuleTop),
                size = Size(tw, th),
                cornerRadius = capsuleRadius,
                style = Stroke(width = 1.8.dp.toPx())
            )
            drawRoundRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White,
                        Color.White.copy(alpha = 0.24f),
                        Color.White.copy(alpha = 0.90f)
                    ),
                    start = Offset(capsuleLeft, capsuleTop),
                    end = Offset(capsuleLeft + tw, capsuleTop + th)
                ),
                topLeft = Offset(capsuleLeft, capsuleTop),
                size = Size(tw, th),
                cornerRadius = capsuleRadius,
                style = Stroke(width = 1.4.dp.toPx())
            )
        }
    }
}
