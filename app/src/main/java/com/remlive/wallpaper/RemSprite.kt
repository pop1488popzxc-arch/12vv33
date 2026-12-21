package com.remlive.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import java.util.ArrayDeque

/**
 * Eight complete character poses, authored as a 4x2 transparent pixel-art atlas.
 * Each cell is 48x64 logical pixels and is drawn without smoothing.
 */
internal object RemSprite {
    private const val FRAME_W = 48
    private const val FRAME_H = 64
    private const val COLUMNS = 4

    @Volatile private var cachedBitmap: Bitmap? = null

    private fun bitmap(context: Context): Bitmap = cachedBitmap ?: synchronized(this) {
        cachedBitmap ?: (run {
            val encoded = context.resources.openRawResource(R.raw.rem_sprite_atlas)
                .bufferedReader().use { it.readText() }
            val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?.also { cleanDetachedPixels(it) }
                ?: error("Unable to decode Rem sprite atlas")
        }).also { cachedBitmap = it }
    }


    // Remove tiny isolated alpha islands (stray limb/outline pixels) in each pose.
    private fun cleanDetachedPixels(bitmap: Bitmap) {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        for (frame in 0 until 8) {
            val left = (frame % COLUMNS) * FRAME_W
            val top = (frame / COLUMNS) * FRAME_H
            val visited = BooleanArray(FRAME_W * FRAME_H)
            for (sy in 0 until FRAME_H) for (sx in 0 until FRAME_W) {
                val start = sy * FRAME_W + sx
                if (visited[start]) continue
                val color = pixels[(top + sy) * bitmap.width + left + sx]
                if ((color ushr 24) == 0) { visited[start] = true; continue }
                val queue = ArrayDeque<Int>()
                val component = ArrayList<Int>()
                queue.add(start)
                visited[start] = true
                while (queue.isNotEmpty()) {
                    val at = queue.removeFirst()
                    component.add(at)
                    val px = at % FRAME_W
                    val py = at / FRAME_W
                    for (dy in -1..1) for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val nx = px + dx
                        val ny = py + dy
                        if (nx !in 0 until FRAME_W || ny !in 0 until FRAME_H) continue
                        val ni = ny * FRAME_W + nx
                        if (visited[ni]) continue
                        visited[ni] = true
                        if ((pixels[(top + ny) * bitmap.width + left + nx] ushr 24) != 0) queue.add(ni)
                    }
                }
                if (component.size <= 2) {
                    for (at in component) {
                        val px = at % FRAME_W
                        val py = at / FRAME_W
                        pixels[(top + py) * bitmap.width + left + px] = 0
                    }
                }
            }
        }
        bitmap.setPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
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
