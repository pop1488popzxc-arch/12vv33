package com.remlive.wallpaper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.util.Base64

internal object RemBackground {
    private const val DATA = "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"
    private val bitmap: Bitmap by lazy {
        val bytes = Base64.decode(DATA, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    fun draw(canvas: Canvas) {
        val paint = android.graphics.Paint().apply {
            isFilterBitmap = false
            isAntiAlias = false
            isDither = false
        }
        // Keep the room's proportions. The previous full-stretch draw distorted
        // the furniture and wall; center-crop only the excess dimension instead.
        val targetRatio = 160f / 320f
        val sourceRatio = bitmap.width.toFloat() / bitmap.height.toFloat()
        val src = if (sourceRatio > targetRatio) {
            val cropWidth = (bitmap.height * targetRatio).toInt().coerceAtLeast(1)
            val left = (bitmap.width - cropWidth) / 2
            Rect(left, 0, left + cropWidth, bitmap.height)
        } else {
            val cropHeight = (bitmap.width / targetRatio).toInt().coerceAtLeast(1)
            val top = (bitmap.height - cropHeight) / 2
            Rect(0, top, bitmap.width, top + cropHeight)
        }
        canvas.drawBitmap(bitmap, src, Rect(0, 0, 160, 320), paint)
    }
}
