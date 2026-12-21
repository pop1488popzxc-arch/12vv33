package com.remlive.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Color

/**
 * Eight complete character poses in a 4x2 transparent sprite atlas.
 * The decoded bitmap is treated as immutable; drawing only reads from it.
 */
internal object RemSprite {
    private const val FRAME_W = 48
    private const val FRAME_H = 64
    private const val COLUMNS = 4

    @Volatile private var cachedBitmap: Bitmap? = null
    @Volatile private var cachedMotionBitmap: Bitmap? = null

    private fun bitmap(context: Context): Bitmap = cachedBitmap ?: synchronized(this) {
        cachedBitmap ?: run {
            val encoded = context.resources.openRawResource(R.raw.rem_sprite_atlas)
                .bufferedReader().use { it.readText() }
            val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: error("Unable to decode Rem sprite atlas")
            // Work on our own mutable copy. Remove only fully isolated opaque pixels
            // inside each frame (the stray one-pixel artifact seen beside the stretch pose).
            val mutable = decoded.copy(Bitmap.Config.ARGB_8888, true)
                ?: error("Unable to copy Rem sprite atlas")
            val pixels = IntArray(mutable.width * mutable.height)
            mutable.getPixels(pixels, 0, mutable.width, 0, 0, mutable.width, mutable.height)
            for (row in 0 until 2) for (col in 0 until COLUMNS) {
                val left = col * FRAME_W
                val top = row * FRAME_H
                for (y in top until top + FRAME_H) for (x in left until left + FRAME_W) {
                    val index = y * mutable.width + x
                    if (Color.alpha(pixels[index]) == 0) continue
                    var neighbors = 0
                    for (dy in -1..1) for (dx in -1..1) {
                        if (dx == 0 && dy == 0) continue
                        val nx = x + dx
                        val ny = y + dy
                        if (nx in left until left + FRAME_W && ny in top until top + FRAME_H &&
                            Color.alpha(pixels[ny * mutable.width + nx]) > 0) neighbors++
                    }
                    if (neighbors == 0) pixels[index] = Color.TRANSPARENT
                }
            }
            mutable.setPixels(pixels, 0, mutable.width, 0, 0, mutable.width, mutable.height)
            mutable.also { cachedBitmap = it }
        }
    }

    private fun motionBitmap(context: Context): Bitmap = cachedMotionBitmap ?: synchronized(this) {
        cachedMotionBitmap ?: run {
            val encoded = context.resources.openRawResource(R.raw.rem_motion_atlas)
                .bufferedReader().use { it.readText() }
            val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: error("Unable to decode Rem motion atlas")
        }.also { cachedMotionBitmap = it }
    }

    /** Frames 0-3: walk cycle; 4: stretch; 5: yawn; 6: reading; 7: tea. */
    fun drawMotion(canvas: Canvas, context: Context, x: Float, y: Float, frame: Int, facingLeft: Boolean = false) {
        val index = frame.coerceIn(0, 7)
        val column = index % COLUMNS
        val row = index / COLUMNS
        val src = Rect(column * FRAME_W, row * FRAME_H,
            (column + 1) * FRAME_W, (row + 1) * FRAME_H)
        val dst = RectF(x, y, x + FRAME_W.toFloat(), y + FRAME_H.toFloat())
        val paint = Paint().apply {
            isFilterBitmap = false
            isAntiAlias = false
            isDither = false
        }
        if (facingLeft) {
            canvas.save()
            canvas.scale(-1f, 1f, dst.centerX(), dst.centerY())
            canvas.drawBitmap(motionBitmap(context), src, dst, paint)
            canvas.restore()
        } else {
            canvas.drawBitmap(motionBitmap(context), src, dst, paint)
        }
    }

    fun draw(canvas: Canvas, context: Context, x: Float, y: Float, pose: Int = 0, alternateWalkStep: Boolean = false, facingLeft: Boolean = false) {
        val frame = pose.coerceIn(0, 7)
        val column = frame % COLUMNS
        val row = frame / COLUMNS
        val src = Rect(
            column * FRAME_W,
            row * FRAME_H,
            (column + 1) * FRAME_W,
            (row + 1) * FRAME_H
        )
        val dst = RectF(x, y, x + FRAME_W.toFloat(), y + FRAME_H.toFloat())
        val paint = Paint().apply {
            isFilterBitmap = false
            isAntiAlias = false
            isDither = false
        }
        val image = bitmap(context)
        if (frame == 1 && alternateWalkStep) {
            // Keep the head, hair, torso and arms facing the same way. Only redraw
            // the lower leg area mirrored to create an alternating footfall.
            canvas.save()
            canvas.clipRect(dst.left, dst.top, dst.right, dst.top + 40f)
            canvas.drawBitmap(image, src, dst, paint)
            canvas.restore()

            canvas.save()
            canvas.clipRect(dst.left, dst.top + 40f, dst.right, dst.bottom)
            canvas.translate(dst.left + dst.right, 0f)
            canvas.scale(-1f, 1f)
            canvas.drawBitmap(image, src, dst, paint)
            canvas.restore()
        } else if (facingLeft) {
            canvas.save()
            canvas.scale(-1f, 1f, dst.centerX(), dst.centerY())
            canvas.drawBitmap(image, src, dst, paint)
            canvas.restore()
        } else {
            canvas.drawBitmap(image, src, dst, paint)
        }
    }
}
