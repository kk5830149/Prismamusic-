package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import com.example.model.formatDuration

/**
 * Apple SwiftUI `.contentTransition(.numericText())` style rolling digit timer:
 * Only digits that change animate. When counting up, the new digit glides up from below
 * while sharpening from soft optical blur into focus, and the previous digit rolls upward,
 * subtly scales down, and melts into blur and mist.
 */
@Composable
fun AppleRollingTimeText(
    positionMs: Long,
    textStyle: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    val totalSeconds = (positionMs.coerceAtLeast(0L) / 1000L)
    var previousSeconds by remember { mutableStateOf(totalSeconds) }
    var isIncrementing by remember { mutableStateOf(true) }

    if (totalSeconds != previousSeconds) {
        isIncrementing = totalSeconds >= previousSeconds
        previousSeconds = totalSeconds
    }

    val formatted = formatDuration(totalSeconds * 1000L)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start
    ) {
        // Key slots from the right so tens/ones digits preserve identity when minute length grows
        val len = formatted.length
        for (i in formatted.indices) {
            val ch = formatted[i]
            val slotKey = len - 1 - i
            if (ch.isDigit()) {
                androidx.compose.runtime.key(slotKey) {
                    RollingDigitSlot(
                        digit = ch,
                        isIncrementing = isIncrementing,
                        textStyle = textStyle,
                        color = color
                    )
                }
            } else {
                Text(
                    text = ch.toString(),
                    style = textStyle,
                    color = color,
                    softWrap = false
                )
            }
        }
    }
}

/**
 * Apple-style rolling numeric counter for integers (e.g., track count).
 */
@Composable
fun AppleRollingCountText(
    count: Int,
    textStyle: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    var previousCount by remember { mutableIntStateOf(count) }
    var isIncrementing by remember { mutableStateOf(true) }

    if (count != previousCount) {
        isIncrementing = count >= previousCount
        previousCount = count
    }

    val formatted = count.toString()
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val len = formatted.length
        for (i in formatted.indices) {
            val ch = formatted[i]
            val slotKey = len - 1 - i
            androidx.compose.runtime.key(slotKey) {
                RollingDigitSlot(
                    digit = ch,
                    isIncrementing = isIncrementing,
                    textStyle = textStyle,
                    color = color
                )
            }
        }
    }
}

@Composable
private fun RollingDigitSlot(
    digit: Char,
    isIncrementing: Boolean,
    textStyle: TextStyle,
    color: Color
) {
    var displayedDigit by remember { mutableStateOf(digit) }
    var outgoingDigit by remember { mutableStateOf<Char?>(null) }
    var direction by remember { mutableIntStateOf(1) }
    val progress = remember { Animatable(1f) }
    var glyphHeightPx by remember { mutableIntStateOf(64) }

    LaunchedEffect(digit) {
        if (digit != displayedDigit) {
            outgoingDigit = displayedDigit
            displayedDigit = digit
            direction = if (isIncrementing) 1 else -1
            progress.snapTo(0f)
            // Apple SwiftUI spring curve (~460ms settle) so the rise & optical blur read smoothly
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = 220f
                )
            )
            outgoingDigit = null
        }
    }

    val p = progress.value.coerceIn(0f, 1.05f)
    val isAnimating = outgoingDigit != null && p < 0.995f
    val padH = 8.dp
    val padV = 12.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            // Report exact glyph footprint to the Row while giving the Offscreen blur layer
            // generous bleed room so Gaussian blur never gets hard-clipped at edges.
            .layout { measurable, constraints ->
                val padHPx = padH.roundToPx()
                val padVPx = padV.roundToPx()
                val placeable = measurable.measure(
                    constraints.copy(
                        minWidth = 0,
                        minHeight = 0
                    )
                )
                val layoutW = (placeable.width - padHPx * 2).coerceAtLeast(1)
                val layoutH = (placeable.height - padVPx * 2).coerceAtLeast(1)
                layout(layoutW, layoutH) {
                    placeable.placeRelative(-padHPx, -padVPx)
                }
            }
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                if (isAnimating) {
                    // Feathered top & bottom mist mask so blurred digits melt smoothly at boundaries
                    drawRect(
                        brush = Brush.verticalGradient(
                            0.0f to Color.Transparent,
                            0.20f to Color.Black,
                            0.80f to Color.Black,
                            1.0f to Color.Transparent
                        ),
                        blendMode = BlendMode.DstIn
                    )
                }
            }
            .padding(horizontal = padH, vertical = padV)
    ) {
        // Invisible widest digit keeps tabular slot width rock-solid and measures glyphHeightPx
        Text(
            text = "0",
            style = textStyle,
            color = Color.Transparent,
            softWrap = false,
            modifier = Modifier.onSizeChanged { size ->
                if (size.height > 0) glyphHeightPx = size.height
            }
        )

        if (isAnimating && outgoingDigit != null) {
            val outChar = outgoingDigit!!
            val outP = p.coerceIn(0f, 1f)
            val outBlur = (11f * outP).dp
            val outAlpha = (1f - outP * 1.18f).coerceIn(0f, 1f)
            val outScale = 1f - 0.20f * outP
            val outOffsetY = -direction * glyphHeightPx * 0.58f * outP

            Text(
                text = outChar.toString(),
                style = textStyle,
                color = color,
                softWrap = false,
                modifier = Modifier
                    .graphicsLayer {
                        translationY = outOffsetY
                        alpha = outAlpha
                        scaleX = outScale
                        scaleY = outScale
                    }
                    .then(
                        if (outBlur > 0.25.dp) {
                            Modifier.blur(
                                radius = outBlur,
                                edgeTreatment = BlurredEdgeTreatment.Unbounded
                            )
                        } else {
                            Modifier
                        }
                    )
            )

            val inP = p.coerceIn(0f, 1f)
            val inBlur = (11f * (1f - inP)).dp
            val inAlpha = (inP * 1.15f).coerceIn(0f, 1f)
            val inScale = 0.80f + 0.20f * inP
            val inOffsetY = direction * glyphHeightPx * 0.62f * (1f - inP)

            Text(
                text = displayedDigit.toString(),
                style = textStyle,
                color = color,
                softWrap = false,
                modifier = Modifier
                    .graphicsLayer {
                        translationY = inOffsetY
                        alpha = inAlpha
                        scaleX = inScale
                        scaleY = inScale
                    }
                    .then(
                        if (inBlur > 0.25.dp) {
                            Modifier.blur(
                                radius = inBlur,
                                edgeTreatment = BlurredEdgeTreatment.Unbounded
                            )
                        } else {
                            Modifier
                        }
                    )
            )
        } else {
            Text(
                text = displayedDigit.toString(),
                style = textStyle,
                color = color,
                softWrap = false
            )
        }
    }
}
