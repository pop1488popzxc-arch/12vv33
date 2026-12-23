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
    /**
     * Repaint the original chair's front seat edge over Rem after a seated pose.
     * The room art is the source of truth, so the chair keeps its exact palette
     * and pixel texture instead of getting a newly drawn, mismatched overlay.
     */
    fun drawDeskChairSeatFront(canvas: Canvas, context: Context) {
        val image = bitmap(context)
        // The room artwork is already 160x320, exactly matching the logical
        // canvas. Sample the chair lip at its real room coordinates; do not
        // rescale or shift a different part of the chair over Rem.
        canvas.drawBitmap(image, Rect(91, 190, 119, 197), Rect(91, 190, 119, 197), bitmapPaint)
    }

}
