package com.remlive.wallpaper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.util.Base64

internal object RemBackground {
    private const val DATA = "${b64}"
    private val bitmap: Bitmap by lazy {
        val bytes = Base64.decode(DATA, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    fun draw(canvas: Canvas) {
        val dst = RectF(0f, 0f, 160f, 320f)
        val paint = android.graphics.Paint().apply {
            isFilterBitmap = true
            isAntiAlias = true
        }
        canvas.drawBitmap(bitmap, null, dst, paint)
    }
}
