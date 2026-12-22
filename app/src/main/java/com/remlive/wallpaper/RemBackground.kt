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
    /**
     * Repaint the original chair's front seat edge over Rem after a seated pose.
     * The room art is the source of truth, so the chair keeps its exact palette
     * and pixel texture instead of getting a newly drawn, mismatched overlay.
     */
    fun drawDeskChairSeatFront(canvas: Canvas, context: Context) {
        val image = bitmap(context)
        val paint = Paint().apply {
            isFilterBitmap = false
            isAntiAlias = false
            isDither = false
        }
        // Source artwork is 192x320; draw() maps it to a 160x320 room canvas.
        // This narrow strip is the front lip of the desk chair seat.
        canvas.drawBitmap(image, Rect(103, 194, 145, 201), Rect(85, 194, 121, 201), paint)
    }

}
