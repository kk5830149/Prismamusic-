package com.example.audio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.compose.ui.graphics.asAndroidBitmap
import com.example.model.Song

object ArtworkBitmapGenerator {
    private val cache = mutableMapOf<String, Bitmap>()
    private const val TARGET_SIZE = 256

    fun getOrCreateArtworkBitmap(context: Context, song: Song): Bitmap {
        song.albumArt?.let { img ->
            return runCatching {
                scaleDownIfNeeded(img.asAndroidBitmap())
            }.getOrElse { createFallbackBitmap(song) }
        }
        song.artworkResId?.let { resId ->
            return cache.getOrPut("res_$resId") {
                val opts = BitmapFactory.Options().apply {
                    inJustDecodeBounds = true
                }
                BitmapFactory.decodeResource(context.resources, resId, opts)
                val maxDim = maxOf(opts.outWidth, opts.outHeight)
                val sampleSize = if (maxDim > TARGET_SIZE) (maxDim / TARGET_SIZE).coerceAtLeast(1) else 1
                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                }
                val decoded = BitmapFactory.decodeResource(context.resources, resId, decodeOpts)
                if (decoded != null) {
                    scaleDownIfNeeded(decoded)
                } else {
                    createFallbackBitmap(song)
                }
            }
        }
        return cache.getOrPut(song.id) { createFallbackBitmap(song) }
    }

    private fun scaleDownIfNeeded(source: Bitmap): Bitmap {
        if (source.width <= TARGET_SIZE && source.height <= TARGET_SIZE) {
            return source
        }
        return Bitmap.createScaledBitmap(source, TARGET_SIZE, TARGET_SIZE, true)
    }

    private fun createFallbackBitmap(song: Song): Bitmap {
        val size = TARGET_SIZE
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val primary = song.artPrimaryHex.toInt()
        val secondary = song.artSecondaryHex.toInt()

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                secondary, primary, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

        val emblemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(220, 255, 255, 255)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(size * 0.44f, size * 0.64f, 18f, emblemPaint)
        canvas.drawRoundRect(
            RectF(size * 0.49f, size * 0.32f, size * 0.54f, size * 0.65f),
            6f, 6f, emblemPaint
        )
        canvas.drawRoundRect(
            RectF(size * 0.49f, size * 0.32f, size * 0.66f, size * 0.39f),
            6f, 6f, emblemPaint
        )

        return bitmap
    }
}
