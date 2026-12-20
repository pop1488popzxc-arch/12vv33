package com.remlive.wallpaper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.util.Base64

/** Pixel-art Rem sprite sheet: standing, seated gaming, and tea pose. */
internal object RemSprite {
    private const val DATA = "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"
    private val bitmap: Bitmap by lazy {
        val bytes = Base64.decode(DATA, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    fun draw(canvas: Canvas, x: Float, y: Float, pose: Int = 0) {
        val frame = pose.coerceIn(0, 2)
        val src = Rect(frame * 32, 0, (frame + 1) * 32, 72)
        val dst = RectF(x, y, x + 48f, y + 88f)
        val paint = android.graphics.Paint().apply {
            isFilterBitmap = false
            isAntiAlias = false
        }
        canvas.drawBitmap(bitmap, src, dst, paint)
    }
}
