package com.remlive.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect

internal object RemBackground {
    private var cachedBitmap: Bitmap? = null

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
        val paint = Paint().apply {
            isFilterBitmap = false
            isAntiAlias = false
            isDither = false
        }
        // The supplied artwork is already composed for the portrait wallpaper ratio.
        canvas.drawBitmap(image, null, Rect(0, 0, 160, 320), paint)
    }
}
