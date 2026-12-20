package com.remlive.wallpaper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.util.Base64

/**
 * Hand-authored 3-pose pixel sprite sheet: standing, gaming, and alternate standing.
 * Filtering stays disabled so the pixel edges remain crisp at wallpaper scale.
 */
internal object RemSprite {
    private const val DATA = "iVBORw0KGgoAAAANSUhEUgAAAGAAAAAoCAYAAAABk/85AAAD1klEQVR42u1aXUgUURg9owNmhvQnhZYVaEi5WKQmRn+boa1BCuZD"
    private val bitmap: Bitmap by lazy {
        val bytes = Base64.decode(DATA, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size).apply {
            isFilterBitmap = false
        }
    }

    fun draw(canvas: Canvas, x: Float, y: Float, pose: Int = 0) {
        val frame = pose.coerceIn(0, 2)
        val src = Rect(frame * 32, 0, (frame + 1) * 32, 40)
        val dst = RectF(x, y, x + 32f, y + 40f)
        val paint = android.graphics.Paint().apply {
            isFilterBitmap = false
            isAntiAlias = false
        }
        canvas.drawBitmap(bitmap, src, dst, paint)
    }
}
