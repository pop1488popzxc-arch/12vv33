package com.remlive.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF

internal object RemBackground {
    private var cachedBitmap: Bitmap? = null
    private val bitmapPaint = Paint().apply { isFilterBitmap = false; isAntiAlias = false; isDither = false }

    private fun bitmap(context: Context): Bitmap {
        return cachedBitmap ?: synchronized(this) {
            cachedBitmap ?: run {
                val source = context.resources.openRawResource(R.raw.rem_room_image)
                    .use { it.readBytes() }
                // CI ships the high-resolution room as a PNG. Local source builds
                // still contain the original base64 text asset, so support both
                // formats until the binary artwork is promoted into the repository.
                val bytes = if (source.size >= 8 &&
                    source[0] == 0x89.toByte() && source[1] == 0x50.toByte() &&
                    source[2] == 0x4E.toByte() && source[3] == 0x47.toByte()) {
                    source
                } else {
                    android.util.Base64.decode(source, android.util.Base64.DEFAULT)
                }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: error("Unable to decode room background")
            }.also { cachedBitmap = it }
        }
    }

    fun draw(canvas: Canvas, context: Context) {
        val image = bitmap(context)
        // Draw the room at the device's real resolution before the character's
        // 160x320 logical coordinate transform. This keeps fine room details
        // smooth instead of crushing the artwork into the sprite's pixel grid.
        val targetRatio = canvas.width.toFloat() / canvas.height.toFloat()
        val sourceRatio = image.width.toFloat() / image.height.toFloat()
        val source = if (sourceRatio > targetRatio) {
            val cropWidth = (image.height * targetRatio).toInt().coerceAtLeast(1)
            val left = (image.width - cropWidth) / 2
            Rect(left, 0, left + cropWidth, image.height)
        } else {
            val cropHeight = (image.width / targetRatio).toInt().coerceAtLeast(1)
            val top = (image.height - cropHeight) / 2
            Rect(0, top, image.width, top + cropHeight)
        }
        bitmapPaint.isFilterBitmap = true
        bitmapPaint.isAntiAlias = true
        canvas.drawBitmap(image, source, Rect(0, 0, canvas.width, canvas.height), bitmapPaint)
    }

}

