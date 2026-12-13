package com.example.audio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.luminance
import com.example.model.Song
import java.util.concurrent.ConcurrentHashMap

/**
 * Extracts the three most common distinct colors from a song's cover image.
 * Returns null if the song does not have an image cover.
 */
object CoverColorExtractor {
    private const val SAMPLE_DIM = 48
    private const val MIN_COLOR_DIST_SQ = 36 * 36
    private val cache = ConcurrentHashMap<String, List<Color>>()

    fun extractForSong(context: Context, song: Song): List<Color>? {
        val albumBitmap = song.albumArt
        val artworkResId = song.artworkResId
        if (albumBitmap == null && artworkResId == null) {
            return null
        }

        val cacheKey = when {
            albumBitmap != null -> "art_${song.id}_${albumBitmap.width}x${albumBitmap.height}"
            else -> "res_$artworkResId"
        }

        cache[cacheKey]?.let { return it }

        val sourceBitmap: Bitmap? = when {
            albumBitmap != null -> runCatching { albumBitmap.asAndroidBitmap() }.getOrNull()
            artworkResId != null -> decodeSampledResource(context, artworkResId)
            else -> null
        }

        val colors = sourceBitmap?.let { bmp ->
            val tiny = if (bmp.width > SAMPLE_DIM || bmp.height > SAMPLE_DIM) {
                Bitmap.createScaledBitmap(bmp, SAMPLE_DIM, SAMPLE_DIM, true)
            } else {
                bmp
            }
            val pixels = IntArray(tiny.width * tiny.height)
            tiny.getPixels(pixels, 0, tiny.width, 0, 0, tiny.width, tiny.height)
            if (tiny !== bmp) {
                tiny.recycle()
            }
            extractTopThreeColorsFromPixels(pixels)
        }?.takeIf { it.isNotEmpty() }

        if (colors != null) {
            cache[cacheKey] = colors
        }
        return colors
    }

    private fun decodeSampledResource(context: Context, resId: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, resId, bounds)
        val maxDim = maxOf(bounds.outWidth, bounds.outHeight)
        val sampleSize = if (maxDim > SAMPLE_DIM * 2) (maxDim / (SAMPLE_DIM * 2)).coerceAtLeast(1) else 1
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeResource(context.resources, resId, opts)
    }
}

private class ColorBucket(
    var count: Int = 0,
    var sumR: Long = 0L,
    var sumG: Long = 0L,
    var sumB: Long = 0L
) {
    fun avgR(): Int = (sumR / count).toInt().coerceIn(0, 255)
    fun avgG(): Int = (sumG / count).toInt().coerceIn(0, 255)
    fun avgB(): Int = (sumB / count).toInt().coerceIn(0, 255)
}

/**
 * Quantizes ARGB pixels into 5-bit-per-channel buckets, counts frequencies,
 * and returns up to the 3 most common distinct colors sorted from most frequent to 3rd.
 */
fun extractTopThreeColorsFromPixels(pixels: IntArray): List<Color> {
    if (pixels.isEmpty()) return emptyList()

    val buckets = HashMap<Int, ColorBucket>(256)
    for (pixel in pixels) {
        val alpha = (pixel ushr 24) and 0xFF
        if (alpha < 128) continue

        val r = (pixel ushr 16) and 0xFF
        val g = (pixel ushr 8) and 0xFF
        val b = pixel and 0xFF

        val key = ((r shr 3) shl 10) or ((g shr 3) shl 5) or (b shr 3)
        val bucket = buckets.getOrPut(key) { ColorBucket() }
        bucket.count += 1
        bucket.sumR += r
        bucket.sumG += g
        bucket.sumB += b
    }

    if (buckets.isEmpty()) return emptyList()

    val sorted = buckets.values.sortedByDescending { it.count }
    val picked = ArrayList<ColorBucket>(3)

    // First pass: pick the top 3 most common visually distinct colors
    for (candidate in sorted) {
        val distinct = picked.all { existing ->
            val dr = candidate.avgR() - existing.avgR()
            val dg = candidate.avgG() - existing.avgG()
            val db = candidate.avgB() - existing.avgB()
            (dr * dr + dg * dg + db * db) >= 36 * 36
        }
        if (distinct) {
            picked.add(candidate)
            if (picked.size == 3) break
        }
    }

    // Second pass: if image is nearly monochrome, fill remaining slots with most frequent buckets
    if (picked.size < 3) {
        for (candidate in sorted) {
            if (!picked.contains(candidate)) {
                picked.add(candidate)
                if (picked.size == 3) break
            }
        }
    }

    while (picked.size < 3) {
        picked.add(picked.last())
    }

    return picked.map { b ->
        Color(
            red = b.avgR() / 255f,
            green = b.avgG() / 255f,
            blue = b.avgB() / 255f,
            alpha = 1f
        )
    }
}

fun isCoverPaletteDark(colors: List<Color>): Boolean {
    if (colors.isEmpty()) return false
    // Weight primary color slightly higher since it anchors the largest backdrop area
    val weighted = when (colors.size) {
        1 -> colors[0].luminance()
        2 -> colors[0].luminance() * 0.6f + colors[1].luminance() * 0.4f
        else -> colors[0].luminance() * 0.50f + colors[1].luminance() * 0.30f + colors[2].luminance() * 0.20f
    }
    return weighted < 0.46f
}
