package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.delay
import kotlin.math.hypot

/**
 * Every-launch starting animation:
 * 1. Displays the glossy Prisma Music icon on a pure black background for 1 second.
 * 2. Without any falling water drop, radiates warm-red and white liquid waves directly
 *    outward from the centered icon, smoothly revealing and releasing the app UI.
 */
@Composable
fun LiquidDropLaunchContainer(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var introFinished by remember { mutableStateOf(false) }

    val logoReveal = remember { Animatable(0f) }
    val pulseOut = remember { Animatable(0f) }
    val waveExpand = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        logoReveal.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 320, easing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1f))
        )
        // Show the Prisma Music icon on pure black background for 1 full second
        delay(1000L)

        // Subtle in-place liquid pulse on the centered icon (no drop falling)
        pulseOut.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 220, easing = CubicBezierEasing(0.35f, 0f, 0.2f, 1f))
        )

        // Concentric red-and-white liquid waves radiate outward from the center icon to release the UI
        waveExpand.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 840, easing = CubicBezierEasing(0.16f, 0.90f, 0.28f, 1f))
        )
        introFinished = true
    }

    Box(modifier = modifier.fillMaxSize()) {
        if (!introFinished) {
            // Pure black splash backdrop behind the expanding reveal wave
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            )
        }

        val waveVal = waveExpand.value
        val revealShape = remember(waveVal) {
            GenericShape { size, _ ->
                val center = Offset(size.width * 0.5f, size.height * 0.5f)
                val maxRadius = hypot(size.width, size.height) * 0.72f
                val r = maxRadius * waveVal
                if (r > 0f) {
                    addOval(
                        Rect(
                            left = center.x - r,
                            top = center.y - r,
                            right = center.x + r,
                            bottom = center.y + r
                        )
                    )
                }
            }
        }

        // App interface stays mounted so backdrop measurements are ready,
        // and is released smoothly by the expanding liquid wave.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (introFinished) {
                        Modifier
                    } else {
                        Modifier
                            .graphicsLayer {
                                alpha = if (waveVal > 0.002f) 1f else 0f
                            }
                            .clip(revealShape)
                    }
                )
        ) {
            content()
        }

        // Foreground launch animation layer (icon -> center wave pulse -> red & white waves)
        if (!introFinished) {
            val wave = waveExpand.value
            val pulse = pulseOut.value

            // Ambient aura & outward liquid waves radiating from the center icon
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val center = Offset(w * 0.5f, h * 0.5f)

                if (wave < 0.45f) {
                    val auraAlpha = (1f - wave / 0.45f) * 0.34f * logoReveal.value
                    val auraRadius = w * (0.44f + 0.14f * pulse)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFF3B30).copy(alpha = auraAlpha),
                                Color(0xFFFF7A70).copy(alpha = auraAlpha * 0.45f),
                                Color.Transparent
                            ),
                            center = center,
                            radius = auraRadius
                        ),
                        radius = auraRadius,
                        center = center
                    )
                }

                if (wave > 0.001f) {
                    val maxRadius = hypot(w, h) * 0.72f
                    val leadRadius = maxRadius * wave
                    val overallFade = (1f - (wave - 0.72f) / 0.28f).coerceIn(0f, 1f)

                    // Leading liquid wave crest (matching icon's warm-red & frosted-white ribbons)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color(0xFFFF3B30).copy(alpha = 0.36f * overallFade),
                                Color.White.copy(alpha = 0.90f * overallFade),
                                Color.Transparent
                            ),
                            center = center,
                            radius = (leadRadius + 32.dp.toPx()).coerceAtLeast(1f)
                        ),
                        radius = leadRadius,
                        center = center,
                        style = Stroke(width = (18.dp.toPx() * (1f - 0.55f * wave)).coerceAtLeast(2.5f))
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.92f * overallFade),
                        radius = leadRadius,
                        center = center,
                        style = Stroke(width = 2.5.dp.toPx())
                    )

                    // Trailing warm-red ribbon wave
                    val wave2 = ((wave - 0.08f) / 0.92f).coerceIn(0f, 1f)
                    if (wave2 > 0f) {
                        val r2 = maxRadius * wave2 * 0.88f
                        val a2 = (1f - wave2) * 0.78f
                        drawCircle(
                            color = Color(0xFFFF453A).copy(alpha = a2),
                            radius = r2,
                            center = center,
                            style = Stroke(width = 4.dp.toPx())
                        )
                    }

                    // Trailing soft frosted-white inner wave
                    val wave3 = ((wave - 0.16f) / 0.84f).coerceIn(0f, 1f)
                    if (wave3 > 0f) {
                        val r3 = maxRadius * wave3 * 0.74f
                        val a3 = (1f - wave3) * 0.62f
                        drawCircle(
                            color = Color.White.copy(alpha = a3),
                            radius = r3,
                            center = center,
                            style = Stroke(width = 2.5.dp.toPx())
                        )
                    }
                }
            }

            // Centered Prisma Music glossy app icon during black hold -> dissolves cleanly into waves
            val iconFadeOut = (1f - wave * 3.4f).coerceIn(0f, 1f)
            val iconAlpha = logoReveal.value * iconFadeOut
            if (iconAlpha > 0.01f) {
                val iconScale = (0.86f + 0.14f * logoReveal.value) * (1f + 0.06f * pulse + 0.30f * wave)
                val iconShape = RoundedCornerShape(30.dp)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .size(124.dp)
                            .graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                                alpha = iconAlpha
                            }
                            .shadow(
                                elevation = 26.dp,
                                shape = iconShape,
                                ambientColor = Color(0xFFFF3B30).copy(alpha = 0.65f),
                                spotColor = Color(0xFFFF3B30).copy(alpha = 0.65f)
                            )
                            .clip(iconShape)
                            .border(
                                width = 1.6.dp,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.85f),
                                        Color.White.copy(alpha = 0.18f),
                                        Color.White.copy(alpha = 0.55f)
                                    )
                                ),
                                shape = iconShape
                            )
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_prisma_app_icon),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}
