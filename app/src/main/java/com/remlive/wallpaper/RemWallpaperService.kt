package com.remlive.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.os.Handler
import android.os.Looper
import kotlin.math.sin

class RemWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = RemEngine()

    inner class RemEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private var touchX = 0f
        private var touchedAt = 0L
        private var visible = false
        private var frame = 0
        private val drawFrame = object : Runnable {
            override fun run() {
                draw()
                if (visible) handler.postDelayed(this, 40)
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

        private fun render(c: Canvas) {
            val w = c.width.toFloat()
            val h = c.height.toFloat()
            val t = frame++ * 0.045f
            c.drawColor(Color.rgb(20, 24, 43))
            val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(45, 68, 105) }
            c.drawCircle(w * .5f, h * .38f, w * .62f, glow)

            val bob = sin(t).toFloat() * 9f
            val reacting = System.currentTimeMillis() - touchedAt < 1200
            val cx = w * .5f + if (reacting) (touchX - w*.5f)*.035f else 0f
            val cy = h * .40f + bob
            val p = Paint(Paint.ANTI_ALIAS_FLAG)

            p.color = Color.rgb(235, 239, 248)
            c.drawOval(cx-w*.20f, cy+h*.13f, cx+w*.20f, cy+h*.43f, p)
            p.color = Color.rgb(35, 54, 91)
            c.drawRoundRect(cx-w*.19f, cy+h*.12f, cx+w*.19f, cy+h*.42f, 35f, 35f, p)
            p.color = Color.rgb(40, 105, 190)
            c.drawOval(cx-w*.24f, cy-h*.19f, cx+w*.24f, cy+h*.19f, p)
            p.color = Color.rgb(225, 238, 255)
            c.drawOval(cx-w*.22f, cy-h*.23f, cx+w*.22f, cy-h*.03f, p)
            p.color = Color.rgb(35, 85, 160)
            c.drawOval(cx-w*.23f, cy-h*.25f, cx-w*.02f, cy+h*.10f, p)
            c.drawOval(cx+w*.02f, cy-h*.25f, cx+w*.23f, cy+h*.10f, p)
            p.color = Color.rgb(245, 190, 202)
            c.drawCircle(cx-w*.095f, cy+h*.015f, w*.018f, p)
            c.drawCircle(cx+w*.095f, cy+h*.015f, w*.018f, p)
            p.color = Color.rgb(25, 35, 55)
            c.drawOval(cx-w*.075f, cy-h*.005f, cx-w*.035f, cy+h*.065f, p)
            c.drawOval(cx+w*.035f, cy-h*.005f, cx+w*.075f, cy+h*.065f, p)

            p.color = Color.WHITE
            p.textAlign = Paint.Align.CENTER
            p.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            p.textSize = w*.055f
            val msg = if (reacting) "Вы позвали Рем?" else "Рем всегда рядом."
            c.drawText(msg, w*.5f, h*.78f, p)
            p.textSize = w*.032f
            p.color = Color.rgb(190, 205, 230)
            c.drawText("Коснись экрана, чтобы разбудить её", w*.5f, h*.83f, p)
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacks(drawFrame)
            super.onDestroy()
        }
    }
}
