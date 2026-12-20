package com.remlive.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.os.Handler
import android.os.Looper
import kotlin.math.sin
import kotlin.random.Random

class RemWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = RoomEngine()

    inner class RoomEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val p = Paint().apply { isAntiAlias = false; isFilterBitmap = false }
        private var visible = false
        private var tick = 0L
        private var touchAt = 0L
        private var touchX = 80f
        private var touchY = 150f
        private var currentActivity = Random.nextInt(0, 5)
        private var nextActivityChangeAt = 0L
        private val loop = object : Runnable {
            override fun run() {
                drawRoom()
                if (visible) handler.postDelayed(this, 80L)
            }
        }

        init {
            setTouchEventsEnabled(true)
            nextActivityChangeAt = System.currentTimeMillis() + Random.nextLong(18_000L, 52_000L)
        }

        private fun chooseNextActivity(previous: Int): Int {
            // Gaming, tea, tidying and reading are common; sleep is a rarer surprise.
            val pool = listOf(0, 0, 0, 1, 1, 1, 2, 2, 3, 3, 4)
                .filter { it != previous }
            return pool.random()
        }

        override fun onVisibilityChanged(v: Boolean) {
            visible = v
            handler.removeCallbacks(loop)
            if (v) handler.post(loop)
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            handler.removeCallbacks(loop)
            super.onSurfaceDestroyed(holder)
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            drawRoom()
            // A recreated surface needs its animation loop restarted if the wallpaper is visible.
            if (visible) {
                handler.removeCallbacks(loop)
                handler.post(loop)
            }
        }

        override fun onTouchEvent(event: MotionEvent) {
            if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE) {
                val s = kotlin.math.min(surfaceHolder.surfaceFrame.width() / 160f, surfaceHolder.surfaceFrame.height() / 320f)
                touchX = (event.x - (surfaceHolder.surfaceFrame.width() - 160f*s)/2f) / s
                touchY = (event.y - (surfaceHolder.surfaceFrame.height() - 320f*s)/2f) / s
                touchAt = System.currentTimeMillis()
                drawRoom()
            }
        }

        private fun rect(c: Canvas, x: Int, y: Int, w: Int, h: Int, color: Int) {
            p.color = color
            c.drawRect(x.toFloat(), y.toFloat(), (x+w).toFloat(), (y+h).toFloat(), p)
        }

        private fun drawRoom() {
            var c: Canvas? = null
            try {
                c = surfaceHolder.lockCanvas()
                if (c != null) render(c)
            } finally {
                if (c != null) surfaceHolder.unlockCanvasAndPost(c)
            }
        }

        private fun render(c: Canvas) {
            val scale = kotlin.math.min(c.width / 160f, c.height / 320f)
            c.drawColor(Color.rgb(13, 19, 34))
            c.save()
            c.translate((c.width-160f*scale)/2f, (c.height-320f*scale)/2f)
            c.scale(scale, scale)
            val now = System.currentTimeMillis()
            if (now >= nextActivityChangeAt) {
                currentActivity = chooseNextActivity(currentActivity)
                // Uneven pauses make the room feel spontaneous, not like a fixed animation loop.
                nextActivityChangeAt = now + Random.nextLong(32_000L, 118_000L)
            }
            val activity = currentActivity
            val night = activity == 4
            val wall = if (night) Color.rgb(27,35,59) else Color.rgb(39,48,72)
            rect(c,0,0,160,230,wall)
            rect(c,0,230,160,90,Color.rgb(77,57,58))
            // Wallpaper stars and window
            rect(c,12,22,48,66,Color.rgb(12,24,44))
            rect(c,16,26,40,58,Color.rgb(42,67,99))
            rect(c,34,26,3,58,Color.rgb(18,34,58))
            rect(c,16,53,40,3,Color.rgb(18,34,58))
            val starPulse = ((now / 700L) % 2L).toInt()
            rect(c,20,34,2,2,if (starPulse == 0) Color.rgb(240,225,177) else Color.rgb(117,151,184))
            rect(c,48,42,2,2,if (starPulse == 1) Color.rgb(240,225,177) else Color.rgb(117,151,184))
            rect(c,25,70,3,2,Color.rgb(255,221,160))
            // Moon
            rect(c,42,31,9,9,Color.rgb(245,224,172))
            rect(c,46,29,6,9,Color.rgb(42,67,99))
            // Shelves, books, plant
            rect(c,102,37,43,5,Color.rgb(105,72,65))
            rect(c,108,23,5,14,Color.rgb(111,157,184))
            rect(c,115,27,6,10,Color.rgb(207,151,124))
            rect(c,124,20,5,17,Color.rgb(138,177,170))
            rect(c,139,25,4,12,Color.rgb(190,166,124))
            rect(c,145,34,3,10,Color.rgb(63,125,91))
            rect(c,141,31,10,4,Color.rgb(63,125,91))
            // Rug
            rect(c,35,258,92,42,Color.rgb(116,76,82))
            rect(c,41,264,80,30,Color.rgb(151,101,103))
            // Bed
            rect(c,8,184,47,63,Color.rgb(93,111,143))
            rect(c,5,178,53,12,Color.rgb(173,184,197))
            rect(c,9,191,44,48,Color.rgb(76,99,133))
            rect(c,13,194,17,12,Color.rgb(214,221,222))
            rect(c,8,242,48,7,Color.rgb(52,47,62))
            // Desk and Xbox / TV
            rect(c,91,157,61,6,Color.rgb(126,82,62))
            rect(c,96,163,4,58,Color.rgb(91,62,54))
            rect(c,145,163,4,58,Color.rgb(91,62,54))
            rect(c,105,117,43,34,Color.rgb(17,22,31))
            rect(c,109,121,35,26,Color.rgb(83,137,157))
            rect(c,111,124,31,20,Color.rgb(48,83,115))
            val gameFrame = ((now / 520L) % 4L).toInt()
            rect(c,115 + gameFrame,128,4,2,Color.rgb(255,221,162))
            rect(c,122,126 + (gameFrame % 2),3,3,Color.rgb(255,221,162))
            rect(c,131 - gameFrame,134,5,2,Color.rgb(255,221,162))
            if (gameFrame == 2) rect(c,136,124,2,2,Color.rgb(210,232,225))
            // Xbox console and controller
            rect(c,101,151,18,5,Color.rgb(43,49,58))
            rect(c,105,152,3,2,Color.rgb(91,177,142))
            rect(c,122,169,15,5,Color.rgb(205,211,217))
            rect(c,126,170,2,2,Color.rgb(62,95,132))
            // Tea table, cup and kettle
            rect(c,63,217,25,5,Color.rgb(143,91,66))
            rect(c,66,222,3,23,Color.rgb(91,62,54))
            rect(c,83,222,3,23,Color.rgb(91,62,54))
            rect(c,70,209,10,8,Color.rgb(220,225,220))
            rect(c,72,211,6,4,Color.rgb(145,91,72))
            rect(c,80,211,4,4,Color.rgb(220,225,220))
            // A little steam drifts above the freshly poured tea.
            val steam = ((now / 240L) % 5L).toInt()
            if (activity == 1 || activity == 0) {
                rect(c,72 + steam % 3,202 - steam,1,2,Color.rgb(204,218,218))
                rect(c,76 - steam % 2,200 - steam,1,2,Color.rgb(204,218,218))
            }
            rect(c,64,205,5,7,Color.rgb(178,199,207))
            // Small warm lamp
            rect(c,18,144,3,28,Color.rgb(117,84,66))
            rect(c,12,137,15,9,Color.rgb(233,184,120))
            rect(c,9,146,21,2,Color.rgb(166,112,75))
            // Character position / activity
            val bob = if (activity == 4) 0 else (sin(now/280.0)*1.2).toInt()
            val rx = when(activity) { 0 -> 111; 1 -> 69; 2 -> 91; 3 -> 39; else -> 22 }
            val ry = when(activity) { 0 -> 174; 1 -> 185; 2 -> 190; 3 -> 184; else -> 195 }
            if (activity == 4) {
                // sleeping Rem tucked under blanket
                rect(c,14,204,32,18,Color.rgb(104,151,181))
                rect(c,17,199,15,10,Color.rgb(110,194,220))
                rect(c,19,201,3,2,Color.rgb(32,61,91))
                rect(c,28,201,3,2,Color.rgb(32,61,91))
                rect(c,19,208,23,12,Color.rgb(73,119,154))
                rect(c,23,205,5,2,Color.rgb(255,221,170))
            } else {
                // pixel Rem: blue bob, maid headband, face, dress, apron
                rect(c,rx+3,ry+10+bob,12,15,Color.rgb(72,156,194))
                rect(c,rx+1,ry+8+bob,4,12,Color.rgb(66,143,184))
                rect(c,rx+13,ry+8+bob,4,12,Color.rgb(66,143,184))
                rect(c,rx+4,ry+3+bob,10,11,Color.rgb(255,218,197))
                rect(c,rx+3,ry+1+bob,12,6,Color.rgb(103,190,222))
                rect(c,rx+5,ry-1+bob,9,4,Color.rgb(117,205,231))
                rect(c,rx+3,ry+2+bob,3,7,Color.rgb(103,190,222))
                rect(c,rx+13,ry+2+bob,3,7,Color.rgb(103,190,222))
                rect(c,rx+4,ry+1+bob,10,2,Color.rgb(242,244,241))
                val blink = (now % 5200L) < 170L
                if (blink) {
                    rect(c,rx+6,ry+8+bob,2,1,Color.rgb(48,105,153))
                    rect(c,rx+11,ry+8+bob,2,1,Color.rgb(48,105,153))
                } else {
                    rect(c,rx+6,ry+7+bob,2,2,Color.rgb(48,105,153))
                    rect(c,rx+11,ry+7+bob,2,2,Color.rgb(48,105,153))
                }
                rect(c,rx+8,ry+10+bob,2,1,Color.rgb(183,112,111))
                rect(c,rx+3,ry+14+bob,12,10,Color.rgb(238,240,243))
                rect(c,rx+6,ry+14+bob,6,8,Color.rgb(45,69,105))
                rect(c,rx+7,ry+15+bob,4,5,Color.rgb(255,255,255))
                rect(c,rx+4,ry+24+bob,4,3,Color.rgb(225,220,218))
                rect(c,rx+11,ry+24+bob,4,3,Color.rgb(225,220,218))
                rect(c,rx+14,ry+2+bob,3,2,Color.rgb(40,119,177))
                if (activity == 0) { // controller
                    rect(c,rx+14,ry+17+bob,9,4,Color.rgb(203,211,216))
                    rect(c,rx+16,ry+18+bob,2,1,Color.rgb(62,105,140))
                }
                if (activity == 1) { // tea in hand
                    rect(c,rx-2,ry+17+bob,5,4,Color.rgb(220,226,222))
                    rect(c,rx-1,ry+18+bob,3,2,Color.rgb(153,93,72))
                }
                if (activity == 3) { // book
                    rect(c,rx+14,ry+16+bob,9,7,Color.rgb(184,123,83))
                    rect(c,rx+17,ry+17+bob,1,5,Color.rgb(239,221,184))
                }
            }
            // Touch sparkle / greeting
            if (now-touchAt < 1400L) {
                val x = touchX.toInt().coerceIn(3,157)
                val y = touchY.toInt().coerceIn(3,317)
                rect(c,x-2,y,5,1,Color.rgb(255,225,151))
                rect(c,x,y-2,1,5,Color.rgb(255,225,151))
                rect(c,x-1,y-1,3,3,Color.rgb(255,245,210))
            }
            // Caption plaque
            rect(c,39,286,82,17,Color.rgb(35,42,59))
            val caption = when(activity) {
                0 -> "REM IS GAMING"
                1 -> "TEA TIME"
                2 -> "TIDYING UP"
                3 -> "READING"
                else -> "SWEET DREAMS"
            }
            p.color = Color.rgb(226,231,236)
            p.textSize = 6f
            p.textAlign = Paint.Align.CENTER
            c.drawText(caption,80f,297f,p)
            c.restore()
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacks(loop)
            super.onDestroy()
        }
    }
}
