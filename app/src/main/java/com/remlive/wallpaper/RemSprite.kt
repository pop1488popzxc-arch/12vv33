package com.remlive.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF

/**
 * Eight complete character poses, authored as a 4x2 transparent pixel-art atlas.
 * Each cell is 48x64 logical pixels and is drawn without smoothing.
 */
internal object RemSprite {
    private const val FRAME_W = 24
    private const val FRAME_H = 32
    private const val COLUMNS = 4

    @Volatile private var cachedBitmap: Bitmap? = null

    private fun bitmap(context: Context): Bitmap = cachedBitmap ?: synchronized(this) {
        cachedBitmap ?: (run {
            val encoded = context.resources.openRawResource(R.raw.rem_sprite_atlas)
                .bufferedReader().use { it.readText() }
            val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: error("Unable to decode Rem sprite atlas")
        }).also { cachedBitmap = it }
    }

    fun draw(canvas: Canvas, context: Context, x: Float, y: Float, pose: Int = 0) {
        val frame = pose.coerceIn(0, 7)
        val column = frame % COLUMNS
        val row = frame / COLUMNS
        val src = Rect(
            column * FRAME_W,
            row * FRAME_H,
            (column + 1) * FRAME_W,
            (row + 1) * FRAME_H
        )
        val dst = RectF(x, y, x + 48f, y + 64f)
        val paint = Paint().apply {
            isFilterBitmap = false
            isAntiAlias = false
            isDither = false
        }
        canvas.drawBitmap(bitmap(context), src, dst, paint)
    }
}
