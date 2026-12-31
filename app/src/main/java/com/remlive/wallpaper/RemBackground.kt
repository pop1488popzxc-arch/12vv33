package com.remlive.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect

internal object RemBackground {
    private var cachedBitmap: Bitmap? = null
    private val bitmapPaint = Paint().apply { isFilterBitmap = false; isAntiAlias = false; isDither = false }

    private fun bitmap(context: Context): Bitmap {
        return cachedBitmap ?: synchronized(this) {
            cachedBitmap ?: run {
                val encoded = context.resources.openRawResource(R.raw.rem_room_image)
                    .bufferedReader().use { it.readText() }
                val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    ?: error("Unable to decode room background")
            }.also { cachedBitmap = it }
        }
    }

    fun draw(canvas: Canvas, context: Context) {
        val image = bitmap(context)
        // Reuse a nearest-neighbour paint; the wallpaper redraws this background
        // continuously for rain and character animation.
        canvas.drawBitmap(image, null, Rect(0, 0, 160, 320), bitmapPaint)
    }

}

