package com.remlive.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.os.Handler
import android.os.Looper
import kotlin.math.sin
import kotlin.math.min

class RemWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = RemEngine()

    inner class RemEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private var touchX = 0f
        private var touchY = 0f
        private var touchedAt = 0L
        private var visible = false
        private var frame = 0L
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val drawFrame = object : Runnable {
            override fun run() {
                draw()
                if (visible) handler.postDelayed(this, 32)
            }
        }

        init { setTouchEventsEnabled(true) }

        override fun onVisibilityChanged(visibleNow: Boolean) {
            visible = visibleNow
            handler.removeCallbacks(drawFrame)
            if (visible) handler.post(drawFrame)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            draw()
        }

        override fun onTouchEvent(event: MotionEvent) {
            if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
                touchX = event.x
                touchY = event.y
                touchedAt = System.currentTimeMillis()
                draw()
            }
        }

        private fun draw() {
            var canvas: Canvas? = null
            try {
                canvas = surfaceHolder.lockCanvas()
                if (canvas != null) render(canvas)
            } finally {
                if (canvas != null) surfaceHolder.unlockCanvasAndPost(canvas)
            }
        }

        private fun color(value: Int) { paint.color = value; paint.style = Paint.Style.FILL }
        private fun oval(c: Canvas, l: Float, t: Float, r: Float, b: Float, value: Int) {
            color(value); c.drawOval(l, t, r, b, paint)
        }
        private fun round(c: Canvas, l: Float, t: Float, r: Float, b: Float, radius: Float, value: Int) {
            color(value); c.drawRoundRect(l, t, r, b, radius, radius, paint)
        }
        private fun path(c: Canvas, value: Int, vararg xy: Float) {
            color(value)
            val p = Path()
            p.moveTo(xy[0], xy[1])
            var i = 2
            while (i < xy.size) { p.lineTo(xy[i], xy[i + 1]); i += 2 }
            p.close()
            c.drawPath(p, paint)
        }

        private fun render(c: Canvas) {
            val w = c.width.toFloat()
            val h = c.height.toFloat()
            val s = min(w / 420f, h / 840f)
            val offsetX = (w - 420f * s) / 2f
            val offsetY = (h - 840f * s) / 2f
            c.save()
            c.translate(offsetX, offsetY)
            c.scale(s, s)
            val t = frame++ * .045f
            val now = System.currentTimeMillis()
            val reacting = now - touchedAt < 1500
            val sway = sin(t).toFloat() * 3.5f + if (reacting) (((touchX - offsetX) / s) / 420f - .5f) * 9f else 0f
            val bob = sin(t * 1.4f).toFloat() * 3f
            val blink = (now % 4300L) in 0L..150L
            val cx = 210f + sway
            val top = 235f + bob

            c.drawColor(Color.rgb(17, 25, 45))
            // Subtle night-sky glow
            color(Color.rgb(34, 57, 91)); c.drawCircle(210f, 390f, 245f, paint)
            color(Color.rgb(47, 76, 112)); c.drawCircle(210f, 385f, 180f, paint)
            color(Color.rgb(29, 48, 78)); c.drawCircle(210f, 450f, 260f, paint)
            color(Color.rgb(39, 67, 105)); c.drawCircle(210f, 420f, 195f, paint)

            // Hair behind shoulders
            oval(c, cx - 105f, top + 5f, cx + 105f, top + 250f, Color.rgb(80, 177, 220))
            // Maid dress and shoulders
            path(c, Color.rgb(245, 246, 250), cx-82, top+185, cx+82, top+185, cx+112, top+390, cx-112, top+390)
            path(c, Color.rgb(35, 57, 91), cx-48, top+195, cx+48, top+195, cx+74, top+390, cx-74, top+390)
            path(c, Color.rgb(255,255,255), cx-48, top+205, cx, top+245, cx+48, top+205, cx+30, top+330, cx-30, top+330)
            // Neck
            round(c, cx-22, top+145, cx+22, top+205, 12f, Color.rgb(255, 218, 198))
            // Face
            oval(c, cx-75, top-12, cx+75, top+177, Color.rgb(255, 224, 207))
            // Ears
            oval(c, cx-86, top+62, cx-59, top+105, Color.rgb(255, 211, 194))
            oval(c, cx+59, top+62, cx+86, top+105, Color.rgb(255, 211, 194))
            // Blue bob, fringe and side locks
            oval(c, cx-92, top-48, cx+92, top+74, Color.rgb(117, 204, 235))
            path(c, Color.rgb(112, 199, 232), cx-88,top+8, cx-66,top-52, cx-22,top-70, cx+20,top-54, cx+82,top-31, cx+65,top+30, cx+30,top+4, cx-8,top+26, cx-46,top+10, cx-73,top+54)
            path(c, Color.rgb(92, 178, 219), cx-82,top+28, cx-103,top+150, cx-70,top+207, cx-55,top+96)
            path(c, Color.rgb(92, 178, 219), cx+82,top+28, cx+103,top+150, cx+70,top+207, cx+55,top+96)
            // Eyes, lashes and expression
            if (blink) {
                round(c, cx-48, top+72, cx-15, top+76, 2f, Color.rgb(45, 80, 116))
                round(c, cx+15, top+72, cx+48, top+76, 2f, Color.rgb(45, 80, 116))
            } else {
                oval(c, cx-49, top+54, cx-14, top+101, Color.rgb(50, 112, 164))
                oval(c, cx+14, top+54, cx+49, top+101, Color.rgb(50, 112, 164))
                oval(c, cx-40, top+59, cx-22, top+92, Color.rgb(20, 42, 69))
                oval(c, cx+22, top+59, cx+40, top+92, Color.rgb(20, 42, 69))
                oval(c, cx-39, top+59, cx-28, top+73, Color.WHITE)
                oval(c, cx+28, top+59, cx+39, top+73, Color.WHITE)
            }
            oval(c, cx-66, top+107, cx-37, top+121, Color.rgb(248, 160, 167))
            oval(c, cx+37, top+107, cx+66, top+121, Color.rgb(248, 160, 167))
            round(c, cx-8, top+127, cx+8, top+130, 2f, Color.rgb(171, 91, 94))
            // Maid headband and blue flower/ribbon
            round(c, cx-88, top-45, cx+88, top-27, 8f, Color.WHITE)
            for (i in 0..6) oval(c, cx-76+i*25f, top-54, cx-58+i*25f, top-34, Color.rgb(255,255,255))
            path(c, Color.rgb(35, 111, 178), cx+68,top-28, cx+105,top-58, cx+101,top-17, cx+123,top+3, cx+82,top+5)
            oval(c, cx+72, top-35, cx+88, top-19, Color.rgb(25, 91, 158))

            // Touch sparkle
            if (reacting) {
                color(Color.rgb(255, 232, 170))
                val sx = ((touchX - offsetX) / s).coerceIn(18f, 402f)
                val sy = ((touchY - offsetY) / s).coerceIn(30f, 810f)
                c.drawCircle(sx, sy, 5f + (now % 500L) / 100f, paint)
            }
            color(Color.WHITE)
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 17f
            c.drawText(if (reacting) "Рем рада тебя видеть!" else "Рем всегда рядом.", 210f, 770f, paint)
            c.restore()
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacks(drawFrame)
            super.onDestroy()
        }
    }
}