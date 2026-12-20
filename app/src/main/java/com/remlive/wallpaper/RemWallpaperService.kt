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
        private var moveFromX = 22f
        private var moveFromY = 195f
        private var moveToX = 22f
        private var moveToY = 195f
        private var moveStartedAt = 0L
        private var moveDuration = 1L
        private val loop = object : Runnable {
            override fun run() {
                drawRoom()
                if (visible) handler.postDelayed(this, 80L)
            }
        }

        init {
            setTouchEventsEnabled(true)
            val initial = activityPosition(currentActivity)
            moveFromX = initial.first
            moveFromY = initial.second
            moveToX = initial.first
            moveToY = initial.second
            moveStartedAt = System.currentTimeMillis()
            nextActivityChangeAt = moveStartedAt + Random.nextLong(18_000L, 52_000L)
        }

        private fun activityPosition(activity: Int): Pair<Float, Float> = when(activity) {
            0 -> 91f to 73f
            1 -> 69f to 185f
            2 -> 91f to 190f
            3 -> 39f to 184f
            4 -> 22f to 195f
            5 -> 76f to 166f
            6 -> 91f to 185f
            7 -> 22f to 195f
            9 -> 28f to 105f
            else -> 52f to 171f
        }

        private fun movementPosition(now: Long): Pair<Float, Float> {
            val t = ((now - moveStartedAt).toFloat() / moveDuration.toFloat()).coerceIn(0f, 1f)
            // Smooth acceleration and braking, like a tiny character walking across the room.
            val eased = t * t * (3f - 2f * t)
            // Window route: go around the foot of the bed, then approach the sill.
            if (currentActivity == 9) {
                val points = listOf(moveFromX to moveFromY, 88f to 184f, 76f to 160f, 54f to 132f, moveToX to moveToY)
                val scaled = eased * (points.size - 1)
                val segment = scaled.toInt().coerceIn(0, points.size - 2)
                val local = scaled - segment
                val q = local * local * (3f - 2f * local)
                val a = points[segment]
                val b = points[segment + 1]
                return (a.first + (b.first - a.first) * q) to (a.second + (b.second - a.second) * q)
            }
            return (moveFromX + (moveToX - moveFromX) * eased) to
                (moveFromY + (moveToY - moveFromY) * eased)
        }

        private fun chooseNextActivity(previous: Int): Int {
            // Gaming, tea, tidying and reading are common; sleep is a rarer surprise.
            // Short personal moments are mixed into the ordinary activities.
            // Stretching, curling up and yawning appear as occasional little surprises.
            val pool = listOf(0, 0, 0, 1, 1, 1, 2, 2, 3, 3, 4, 5, 5, 6, 6, 7, 7, 8, 8, 9, 9)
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

        private fun drawBackdrop(c: Canvas, now: Long, sleeping: Boolean) {
            val rng = Random(2718)
            rect(c,0,0,160,320,Color.rgb(13,9,29))
            rect(c,0,0,160,184,Color.rgb(42,15,54))
            // Ceiling panels and glowing wall seam.
            for (x in 0..3) { rect(c,x*42,0,40,20,Color.rgb(48,17,58)); rect(c,x*42,19,40,2,Color.rgb(25,10,39)) }
            rect(c,0,20,160,3,Color.rgb(91,29,79))
            repeat(145) { val x=rng.nextInt(2,158); val y=rng.nextInt(27,180); rect(c,x,y,1+rng.nextInt(2),1+rng.nextInt(2),if(rng.nextBoolean()) Color.argb(75,181,62,133) else Color.argb(55,24,105,145)) }
            // Neon window and a tiny city beyond it.
            rect(c,5,39,43,91,Color.rgb(238,83,145)); rect(c,8,42,37,83,Color.rgb(28,24,78))
            rect(c,9,45,35,77,Color.rgb(22,19,65)); rect(c,8,124,38,3,Color.rgb(255,104,151))
            rect(c,11,91,8,31,Color.rgb(54,38,105)); rect(c,21,78,9,44,Color.rgb(67,43,119)); rect(c,32,96,10,26,Color.rgb(48,39,101))
            for(x in listOf(13,16,23,26,34,38)) for(y in listOf(99,108,116)) rect(c,x,y,1,2,Color.rgb(255,139,178))
            rect(c,15,57,2,2,Color.rgb(180,191,255)); rect(c,30,67,2,2,Color.rgb(255,192,212))
            // Framed night sky.
            rect(c,98,36,43,44,Color.rgb(255,95,145)); rect(c,101,39,37,38,Color.rgb(15,10,42)); rect(c,104,67,31,8,Color.rgb(54,37,107))
            repeat(18) { val x=103+rng.nextInt(34); val y=42+rng.nextInt(25); rect(c,x,y,1,1,if((now/700L+it)%2L==0L) Color.rgb(194,187,255) else Color.rgb(94,103,180)) }
            // Shelves, books, trailing plant.
            rect(c,45,83,35,3,Color.rgb(117,48,83)); rect(c,45,86,35,2,Color.rgb(28,13,37))
            val books=listOf(Triple(49,72,4),Triple(54,68,5),Triple(61,72,4),Triple(68,65,5),Triple(73,72,4),Triple(49,91,5),Triple(56,88,5),Triple(64,94,4),Triple(70,89,6))
            for((x,y,w) in books) rect(c,x,y,w,if(y<80) 83-y else 103-y,listOf(Color.rgb(47,105,132),Color.rgb(194,83,111),Color.rgb(55,116,121),Color.rgb(94,64,130))[((x+y)%4)])
            rect(c,79,70,2,13,Color.rgb(40,113,81)); rect(c,82,66,2,9,Color.rgb(45,132,91)); rect(c,77,62,2,8,Color.rgb(49,124,85)); rect(c,80,60,2,6,Color.rgb(53,142,91))
            // Desk, cyan monitor, drawers and bookcase.
            // Lower gaming desk: the monitor now sits on the tabletop instead of floating high.
            rect(c,91,143,60,4,Color.rgb(119,52,70)); rect(c,94,147,3,34,Color.rgb(66,31,51)); rect(c,145,147,4,34,Color.rgb(67,31,51))
            rect(c,101,108,40,30,Color.rgb(12,14,33)); rect(c,103,110,36,26,Color.rgb(28,113,158)); rect(c,106,113,30,21,Color.rgb(20,57,108)); rect(c,109,116,24,14,Color.rgb(20,83,134))
            repeat(22) { rect(c,108+rng.nextInt(26),116+rng.nextInt(14),1,1,Color.rgb(61,181,224)) }
            rect(c,115,138,12,4,Color.rgb(36,40,63)); rect(c,108,142,29,2,Color.rgb(50,124,153)); rect(c,126,148,19,25,Color.rgb(92,43,56))
            // Console and controller on the desk shelf.
            rect(c,101,153,16,4,Color.rgb(29,35,57)); rect(c,103,154,12,2,Color.rgb(80,115,157)); rect(c,118,154,2,1,Color.rgb(76,208,225))
            rect(c,118,140,10,3,Color.rgb(199,208,220)); rect(c,120,139,2,1,Color.rgb(76,208,225))
            for(y in listOf(127,144,160)) { rect(c,128,y,15,if(y==127) 13 else if(y==144) 12 else 10,Color.rgb(119,55,66)); rect(c,134,y+6,4,1,Color.rgb(229,130,117)) }
            rect(c,146,83,12,111,Color.rgb(75,34,56)); rect(c,148,87,8,103,Color.rgb(30,19,43))
            for(y in listOf(112,142,171)) rect(c,147,y,11,3,Color.rgb(132,60,75))
            rect(c,149,91,2,18,Color.rgb(49,105,126)); rect(c,152,94,3,15,Color.rgb(174,83,102)); rect(c,149,119,3,20,Color.rgb(79,64,130)); rect(c,153,120,2,19,Color.rgb(47,117,119))
            // Bed, quilt and warm bedside lamp.
            rect(c,0,150,68,9,Color.rgb(92,42,65)); rect(c,0,159,70,54,Color.rgb(38,30,76)); rect(c,4,156,23,13,Color.rgb(71,61,123)); rect(c,0,172,65,35,Color.rgb(57,48,111))
            rect(c,3,177,60,3,Color.rgb(88,65,143)); rect(c,9,185,49,2,Color.rgb(96,70,153)); rect(c,13,194,44,2,Color.rgb(79,57,132))
            rect(c,17,137,3,15,Color.rgb(115,57,64)); rect(c,13,130,11,9,Color.rgb(255,157,91)); rect(c,11,137,15,2,Color.rgb(222,93,91)); rect(c,9,151,21,3,Color.rgb(125,58,66))
            // Perspective floorboards, reflected neon and violet rug.
            rect(c,0,181,160,139,Color.rgb(25,15,38)); rect(c,0,183,160,2,Color.rgb(91,34,66))
            for(y in listOf(194,210,230,254,283,311)) rect(c,0,y,160,1,Color.rgb(66,28,59))
            for(x in listOf(18,49,83,119,148)) rect(c,x,184,1,136,Color.rgb(48,24,50))
            rect(c,72,221,78,3,Color.rgb(122,37,91)); rect(c,16,224,130,78,Color.rgb(20,20,58)); rect(c,19,227,124,71,Color.rgb(34,30,83)); rect(c,22,230,118,65,Color.rgb(40,34,98))
            rect(c,22,230,118,1,Color.rgb(105,56,122)); rect(c,22,294,118,1,Color.rgb(105,56,122))
            for(x in listOf(28,40,52,64,76,88,100,112,124,136)) { rect(c,x,234,1,1,Color.rgb(104,66,142)); rect(c,x,290,1,1,Color.rgb(104,66,142)) }
            // Tea table and armchair in the foreground.
            rect(c,43,276,54,4,Color.rgb(112,49,67)); rect(c,46,280,3,31,Color.rgb(65,31,50)); rect(c,91,280,3,31,Color.rgb(65,31,50))
            rect(c,57,267,9,10,Color.rgb(224,79,127)); rect(c,59,269,5,6,Color.rgb(255,143,161)); rect(c,66,270,3,5,Color.rgb(222,89,132))
            rect(c,103,250,42,48,Color.rgb(28,25,67)); rect(c,108,239,34,32,Color.rgb(48,42,103)); rect(c,111,243,27,23,Color.rgb(57,49,120))
            rect(c,104,270,7,34,Color.rgb(27,20,54)); rect(c,139,268,7,36,Color.rgb(27,20,54))
            val scan=92+((now/180L)%22L).toInt(); rect(c,105,scan,32,1,Color.argb(75,92,221,255))
            if(sleeping) rect(c,13,130,11,9,Color.rgb(190,104,98))
        }

        private fun render(c: Canvas) {
            val scale = kotlin.math.min(c.width / 160f, c.height / 320f)
            c.drawColor(Color.rgb(13, 19, 34))
            c.save()
            c.translate((c.width-160f*scale)/2f, (c.height-320f*scale)/2f)
            c.scale(scale, scale)
            val now = System.currentTimeMillis()
            if (now >= nextActivityChangeAt) {
                val oldPos = movementPosition(now)
                currentActivity = chooseNextActivity(currentActivity)
                val target = activityPosition(currentActivity)
                moveFromX = oldPos.first
                moveFromY = oldPos.second
                moveToX = target.first
                moveToY = target.second
                moveStartedAt = now
                moveDuration = Random.nextLong(2_200L, 4_200L)
                // Small gestures are brief; longer activities get relaxed, irregular pauses.
                val duration = when (currentActivity) {
                    5, 7 -> Random.nextLong(4_000L, 7_000L)
                    6 -> Random.nextLong(8_000L, 14_000L)
                    8 -> Random.nextLong(12_000L, 24_000L)
                    4 -> Random.nextLong(24_000L, 48_000L)
                    9 -> Random.nextLong(8_000L, 16_000L)
                    else -> Random.nextLong(38_000L, 105_000L)
                }
                nextActivityChangeAt = now + moveDuration + duration
            }
            val activity = currentActivity
            drawBackdrop(c, now, activity == 4)
            // Replace the blocky prototype room with the illustrated pixel-art room.
            RemBackground.draw(c)
            // Smoothly walk from the previous spot to the next one instead of teleporting.
            val pos = movementPosition(now)
            val walking = now - moveStartedAt < moveDuration
            val step = if (walking) (sin(now / 105.0) * 2.0).toInt() else 0
            val bob = if (activity == 4) 0 else (sin(now/280.0)*1.2).toInt()
            val rx = pos.first.toInt()
            val ry = pos.second.toInt()
            if (activity == 0) {
                // Chair is behind Rem, not painted over her body.
                rect(c,rx+1,ry+17,21,19,Color.rgb(43,39,86))
                rect(c,rx+3,ry+19,17,12,Color.rgb(70,62,129))
                rect(c,rx+10,ry+34,3,7,Color.rgb(48,48,69))
                rect(c,rx+6,ry+40,11,2,Color.rgb(35,38,57))
            }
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
                val curled = activity == 6
                val stretching = activity == 5
                val yawning = activity == 7
                val relaxedBob = if (curled) (sin(now / 650.0) * 0.7).toInt() else bob
                rect(c,rx+3,ry+10+relaxedBob,if (curled) 14 else 12,if (curled) 13 else 15,Color.rgb(72,156,194))
                rect(c,rx+1,ry+8+relaxedBob,4,if (stretching) 7 else 12,Color.rgb(66,143,184))
                rect(c,rx+13,ry+8+relaxedBob,4,if (stretching) 7 else 12,Color.rgb(66,143,184))
                // Rem's recognizable silhouette: layered icy-blue bob, swept fringe and twin long locks.
                rect(c,rx+2,ry+2+bob,16,13,Color.rgb(39,105,158))
                rect(c,rx+4,ry+3+bob,12,12,Color.rgb(255,218,197))
                rect(c,rx+3,ry+1+bob,14,5,Color.rgb(83,177,218))
                rect(c,rx+5,ry-2+bob,11,5,Color.rgb(145,220,239))
                rect(c,rx+4,ry-1+bob,7,1,Color.rgb(218,244,249))
                rect(c,rx+3,ry+3+bob,2,4,Color.rgb(153,220,239))
                rect(c,rx+8,ry+3+bob,5,2,Color.rgb(111,194,228))
                rect(c,rx+13,ry+2+bob,3,3,Color.rgb(49,128,184))
                rect(c,rx+3,ry+3+bob,4,5,Color.rgb(112,201,232))
                rect(c,rx+10,ry+1+bob,6,4,Color.rgb(68,158,207))
                rect(c,rx+1,ry+5+bob,4,13,Color.rgb(61,139,193))
                rect(c,rx+3,ry+11+bob,3,6,Color.rgb(119,203,229))
                rect(c,rx+15,ry+4+bob,4,15,Color.rgb(53,127,185))
                rect(c,rx+15,ry+11+bob,3,7,Color.rgb(120,202,229))
                rect(c,rx+4,ry+1+bob,12,2,Color.rgb(247,248,245))
                rect(c,rx+5,ry-1+bob,9,1,Color.rgb(255,255,255))
                rect(c,rx+5,ry+4+bob,3,4,Color.rgb(255,255,255))
                rect(c,rx+12,ry+4+bob,3,4,Color.rgb(255,255,255))
                rect(c,rx+6,ry+7+bob,2,3,Color.rgb(35,137,190))
                rect(c,rx+12,ry+7+bob,2,3,Color.rgb(35,137,190))
                rect(c,rx+7,ry+7+bob,1,1,Color.rgb(245,255,255))
                rect(c,rx+13,ry+7+bob,1,1,Color.rgb(245,255,255))
                rect(c,rx+5,ry+11+bob,3,1,Color.rgb(255,151,164))
                rect(c,rx+12,ry+11+bob,3,1,Color.rgb(255,151,164))
                rect(c,rx+14,ry+3+bob,4,2,Color.rgb(220,72,112))
                rect(c,rx+15,ry+5+bob,3,2,Color.rgb(255,168,184))
                rect(c,rx+16,ry+3+bob,1,1,Color.rgb(255,230,233))
                rect(c,rx+8,ry+13+bob,3,1,Color.rgb(192,102,112))
                val blink = (now % 5200L) < 170L
                if (blink) {
                    rect(c,rx+6,ry+8+bob,2,1,Color.rgb(48,105,153))
                    rect(c,rx+11,ry+8+bob,2,1,Color.rgb(48,105,153))
                } else {
                    rect(c,rx+6,ry+7+bob,2,2,Color.rgb(48,105,153))
                    rect(c,rx+11,ry+7+bob,2,2,Color.rgb(48,105,153))
                }
                rect(c,rx+8,ry+10+relaxedBob,2,if (yawning) 3 else 1,if (yawning) Color.rgb(115,55,81) else Color.rgb(183,112,111))
                rect(c,rx+3,ry+14+relaxedBob,12,if (curled) 8 else 10,Color.rgb(238,240,243))
                rect(c,rx+4,ry+14+relaxedBob,10,2,Color.rgb(255,255,255))
                rect(c,rx+8,ry+15+relaxedBob,2,7,Color.rgb(205,218,229))
                rect(c,rx+7,ry+14+relaxedBob,4,2,Color.rgb(220,82,117))
                // Black maid bodice, crisp apron bib, lace hem and tiny blue ribbon.
                rect(c,rx+5,ry+15+relaxedBob,8,7,Color.rgb(42,48,70))
                rect(c,rx+6,ry+15+relaxedBob,6,6,Color.rgb(235,240,244))
                rect(c,rx+8,ry+17+relaxedBob,2,4,Color.rgb(255,255,255))
                rect(c,rx+4,ry+22+relaxedBob,10,2,Color.rgb(255,255,255))
                rect(c,rx+3,ry+23+relaxedBob,2,1,Color.rgb(180,204,220))
                rect(c,rx+14,ry+23+relaxedBob,2,1,Color.rgb(180,204,220))
                rect(c,rx+7,ry+16+relaxedBob,4,1,Color.rgb(220,82,117))
                rect(c,rx+8,ry+19+relaxedBob,2,1,Color.rgb(69,160,202))
                rect(c,rx+6,ry+14+relaxedBob,6,8,Color.rgb(45,69,105))
                rect(c,rx+7,ry+15+relaxedBob,4,5,Color.rgb(255,255,255))
                if (curled) {
                    // Knees tucked close and hands wrapped around them.
                    rect(c,rx+4,ry+20+relaxedBob,13,5,Color.rgb(64,130,166))
                    rect(c,rx+5,ry+18+relaxedBob,3,5,Color.rgb(255,218,197))
                    rect(c,rx+13,ry+18+relaxedBob,3,5,Color.rgb(255,218,197))
                } else if (activity != 0) {
                    rect(c,rx+4,ry+24+relaxedBob,4,3,Color.rgb(225,220,218))
                    rect(c,rx+11,ry+24+relaxedBob,4,3,Color.rgb(225,220,218))
                }
                if (walking && activity != 0) {
                    // Alternating feet and a gentle arm swing while crossing the room.
                    rect(c,rx+4,ry+26+step,4,3,Color.rgb(226,220,218))
                    rect(c,rx+11,ry+26-step,4,3,Color.rgb(226,220,218))
                    rect(c,rx+1,ry+13-step,3,5,Color.rgb(255,218,197))
                    rect(c,rx+14,ry+13+step,3,5,Color.rgb(255,218,197))
                }
                if (stretching) {
                    // Both sleeves lift and sway gently as she stretches.
                    val lift = (sin(now / 260.0) * 2.0).toInt()
                    rect(c,rx-1,ry+1+lift,4,10,Color.rgb(66,143,184))
                    rect(c,rx+14,ry+1-lift,4,10,Color.rgb(66,143,184))
                    rect(c,rx-2,ry+lift,3,3,Color.rgb(255,218,197))
                    rect(c,rx+16,ry-lift,3,3,Color.rgb(255,218,197))
                } else if (curled) {
                    rect(c,rx+1,ry+17+relaxedBob,5,3,Color.rgb(255,218,197))
                    rect(c,rx+13,ry+17+relaxedBob,5,3,Color.rgb(255,218,197))
                } else if (yawning) {
                    rect(c,rx+2,ry+7+relaxedBob,3,3,Color.rgb(255,218,197))
                }
                rect(c,rx+14,ry+2+bob,3,2,Color.rgb(40,119,177))
                if (activity == 0) { // seated with bent knees and controller held in both hands
                    rect(c,rx+3,ry+25,7,5,Color.rgb(64,130,166))
                    rect(c,rx+11,ry+25,7,5,Color.rgb(64,130,166))
                    rect(c,rx+5,ry+29,7,4,Color.rgb(225,229,239))
                    rect(c,rx+12,ry+29,7,4,Color.rgb(225,229,239))
                    rect(c,rx+3,ry+32,7,3,Color.rgb(35,39,58))
                    rect(c,rx+12,ry+32,7,3,Color.rgb(35,39,58))
                    // Both hands wrap around the controller at chest height.
                    rect(c,rx+1,ry+17,5,4,Color.rgb(255,218,197))
                    rect(c,rx+14,ry+17,5,4,Color.rgb(255,218,197))
                    rect(c,rx+3,ry+17,14,5,Color.rgb(203,211,224))
                    rect(c,rx+5,ry+18,2,2,Color.rgb(62,105,140))
                    rect(c,rx+13,ry+18,2,2,Color.rgb(62,105,140))
                    rect(c,rx+9,ry+18,2,1,Color.rgb(65,190,224))
                }
                // Crisp authored sprite overlays the temporary primitive prototype.
                // Gaming uses a genuinely seated frame; other activities use the standing frame.
                if (activity != 4) {
                    RemSprite.draw(c, (rx - 6).toFloat(), (ry - 2).toFloat(), if (activity == 0) 1 else if (activity == 1 || activity == 9) 2 else 0)
                }
                if (activity == 1) { // tea in hand
                    rect(c,rx-2,ry+17+bob,5,4,Color.rgb(220,226,222))
                    rect(c,rx-1,ry+18+bob,3,2,Color.rgb(153,93,72))
                }
                if (activity == 9) { // pauses by the window with a warm mug
                    rect(c,rx-2,ry+17+bob,6,5,Color.rgb(220,226,222))
                    rect(c,rx-1,ry+18+bob,4,2,Color.rgb(153,93,72))
                    rect(c,rx,ry+14+bob,1,3,Color.rgb(255,194,151))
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
                4 -> "SWEET DREAMS"
                5 -> "A LITTLE STRETCH"
                6 -> "COZY MOMENT"
                7 -> "YAWN... SO SLEEPY"
                else -> "WINDOW WATCHING"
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
