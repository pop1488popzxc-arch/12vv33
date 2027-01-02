package com.remlive.wallpaper

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.service.wallpaper.WallpaperService
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.os.Handler
import android.os.SystemClock
import android.os.Looper
import kotlin.math.sin
import kotlin.random.Random

class RemWallpaperService : WallpaperService() {
    override fun onCreateEngine(): Engine = RoomEngine()

    inner class RoomEngine : Engine() {
        private val handler = Handler(Looper.getMainLooper())
        private val p = Paint().apply { isAntiAlias = false; isFilterBitmap = false }
        private val characterShadowPaint = Paint().apply {
            isAntiAlias = true
            style = Paint.Style.FILL
        }
        private var visible = false
        private var tick = 0L
        private var touchAt = 0L
        private var touchX = 80f
        private var touchY = 150f
        private var characterTappedAt = 0L
        private var currentActivity = 0 // Start at the gaming desk so the seated pose is immediately visible
        private var nextActivityChangeAt = 0L
        private var activityStartedAt = 0L
        private var moveFromX = 22f
        private var moveFromY = 195f
        private var moveToX = 22f
        private var moveToY = 195f
        private var moveStartedAt = 0L
        private var moveDuration = 1L
        private var facingLeft = false
        // Lock the facing direction for the whole route. Waypoint turns must not
        // flip the side-profile sprite every few frames while Rem is still walking.
        private var walkFacingLeft = false
        // 1 = stand up before leaving; 2 = sit down after arriving.
        private var transitionKind = 0
        private var transitionStartedAt = 0L
        private val transitionDuration = 1_100L
        private var pendingActivity = -1
        private var movementWaypoints: List<Pair<Float, Float>> = emptyList()
        private var previousActivity = -1
        private var nextPageTurnAt = SystemClock.uptimeMillis() + Random.nextLong(7_000L, 13_000L)
        private var pageTurnUntil = 0L
        // Natural, irregular blink timing; the eyelid is visible for only a few frames.
        private var nextBlinkAt = SystemClock.uptimeMillis() + Random.nextLong(2_800L, 5_800L)
        private var blinkUntil = 0L
        private var renderStage = "starting"
        // Keep rain visible in every session so the window ambience is actually noticed.
        private val rainyEvening = true
        private val loop = object : Runnable {
            override fun run() {
                drawRoom()
                if (visible) handler.postDelayed(this, 40L)
            }
        }

        init {
            setTouchEventsEnabled(true)
            val initial = activityPosition(currentActivity)
            moveFromX = initial.first
            moveFromY = initial.second
            moveToX = initial.first
            moveToY = initial.second
            moveStartedAt = SystemClock.uptimeMillis()
            nextActivityChangeAt = moveStartedAt + Random.nextLong(16_000L, 25_000L)
        }

        private fun isSeatedActivity(activity: Int): Boolean =
            activity == 0 || activity == 1 || activity == 3 || activity == 4 || activity == 7 || activity == 9 || activity == 10 || activity == 11 || activity == 12 || activity == 14 || activity == 15

        private fun isDeskChairActivity(activity: Int): Boolean =
            activity == 0 || activity == 1 || activity == 12 || activity == 15

        // Each destination has its own final silhouette: gaming chair, curled-up bed,
        // and dangling-leg window-sill poses are deliberately not interchangeable.
        private fun seatedPose(activity: Int): Int = when (activity) {
            0 -> 7 // full seated chair pose with legs visible
            9, 11 -> 7 // window: smoke break or quiet rain watching
            12, 14, 15 -> 7 // full seated chair pose with legs visible
            4 -> 5 // lying-down sleep
            1, 10 -> 7 // full seated tea / phone-listening pose
            3 -> 6 // reading with the book already integrated into the pose
            7 -> 3 // curled-up rest on the bed
            else -> 0
        }

        private fun activityDuration(activity: Int): Long = when (activity) {
            0 -> Random.nextLong(14_000L, 22_000L)
            2 -> Random.nextLong(4_500L, 7_000L)
            5 -> Random.nextLong(6_500L, 10_000L)
            7 -> Random.nextLong(9_000L, 14_000L)
            6, 8 -> Random.nextLong(4_500L, 7_500L)
            4 -> Random.nextLong(16_000L, 24_000L)
            9 -> Random.nextLong(14_000L, 21_000L)
            10 -> Random.nextLong(10_000L, 17_000L)
            11 -> Random.nextLong(8_000L, 14_000L)
            12 -> Random.nextLong(16_000L, 22_000L)
            13 -> Random.nextLong(8_000L, 13_000L)
            14 -> Random.nextLong(12_000L, 18_000L)
            15 -> Random.nextLong(18_000L, 27_000L)
            1 -> Random.nextLong(13_000L, 19_000L)
            3 -> Random.nextLong(10_000L, 17_000L)
            else -> Random.nextLong(10_000L, 17_000L)
        }

        private fun startMovementToPending(now: Long) {
            if (pendingActivity < 0) return
            // Capture the exact old position before changing activity, so she leaves
            // the seat she was actually using rather than snapping to a default anchor.
            val oldPos = movementPosition(now)
            val oldActivity = currentActivity
            val targetActivity = pendingActivity
            pendingActivity = -1
            previousActivity = oldActivity
            currentActivity = targetActivity
            val target = activityPosition(targetActivity)
            moveFromX = oldPos.first
            moveFromY = oldPos.second
            moveToX = target.first
            moveToY = target.second
            // Leaving the bed is a separate route: get off the mattress, lower
            // both feet to the floor, then walk across the room to the next seat.
            val oldOnBed = oldActivity == 3 || oldActivity == 4 || oldActivity == 7 || oldActivity == 10 || oldActivity == 14
            val targetOnBed = targetActivity == 3 || targetActivity == 4 || targetActivity == 7 || targetActivity == 10 || targetActivity == 14
            val oldAtWindow = oldActivity == 9 || oldActivity == 11
            val targetAtWindow = targetActivity == 9 || targetActivity == 11
            val oldAtDeskChair = isDeskChairActivity(oldActivity)
            val targetAtDeskChair = isDeskChairActivity(targetActivity)
            val sameDeskChair = oldAtDeskChair && targetAtDeskChair
            movementWaypoints = if (sameDeskChair) {
                // Tea, snack, gaming and sketching share one chair. Switch the
                // activity in place instead of standing up and walking through it.
                listOf(oldPos.first to oldPos.second, target.first to target.second)
            } else if ((oldOnBed && targetOnBed) || (oldAtWindow && targetAtWindow)) {
                // Activities that share one piece of furniture switch in place;
                // don't make Rem climb off the bed or sill just to change what she's doing.
                listOf(oldPos.first to oldPos.second, target.first to target.second)
            } else if (targetActivity == 13 && oldOnBed) {
                // Step off the bed at its right edge, then use the narrow clear
                // aisle left of the desk. Never pass through the desk surface.
                listOf(oldPos.first to oldPos.second, 42f to oldPos.second,
                    56f to oldPos.second, 56f to 220f, 70f to 220f,
                    70f to 140f, target.first to target.second)
            } else if (targetActivity == 13 && (oldActivity == 9 || oldActivity == 11)) {
                // The window sill and plant shelf share the same upper-left aisle.
                // Walk off the sill horizontally instead of dropping through furniture.
                listOf(oldPos.first to oldPos.second, 48f to oldPos.second,
                    55f to oldPos.second, target.first to target.second)
            } else if (oldAtDeskChair) {
                // Leave the desk chair on its clear left side, then descend into
                // the open floor aisle. Never drop vertically through the seat.
                val exit = listOf(
                    oldPos.first to oldPos.second,
                    84f to oldPos.second,
                    74f to 176f,
                    66f to 198f,
                    64f to 220f
                )
                val onward = when {
                    targetActivity == 13 -> listOf(
                        64f to 220f, 64f to 180f, 66f to 148f, target.first to target.second
                    )
                    targetOnBed -> listOf(
                        64f to 220f, 70f to 220f, 50f to 208f, 32f to 188f,
                        target.first to target.second
                    )
                    targetAtWindow -> listOf(
                        64f to 220f, 64f to 190f, 54f to 158f, 44f to 132f,
                        target.first to target.second
                    )
                    else -> listOf(
                        64f to 220f, target.first to 220f, target.first to target.second
                    )
                }
                exit + onward.drop(1)
            } else if (oldOnBed) {
                listOf(
                    // The mattress extends well past Rem's starting anchor.
                    // Walk to its right edge before descending; stopping at x=45
                    // made her leave the bed from its middle and appear to float.
                    oldPos.first to oldPos.second,
                    42f to oldPos.second,
                    56f to oldPos.second,
                    64f to oldPos.second,
                    // Lower beside the bed in short, grounded stages.
                    65f to 180f,
                    66f to 200f,
                    66f to 220f,
                    // Only now cross the floor to the next piece of furniture.
                    72f to 220f,
                    target.first to 220f,
                    target.first to target.second
                )
            } else {
                emptyList()
            }
            // Initialize facing from the first horizontal segment; subsequent
            // corners update it only when the route actually enters a new segment.
            walkFacingLeft = facingLeft
            val initialRoute = movementRoute()
            for (i in 0 until initialRoute.lastIndex) {
                val dx = initialRoute[i + 1].first - initialRoute[i].first
                if (kotlin.math.abs(dx) > 1.5f) {
                    walkFacingLeft = dx < 0f
                    break
                }
            }
            // A same-chair activity change is instantaneous and must not trigger
            // another stand/sit cycle. Mark the previous transition window as elapsed.
            moveStartedAt = if (sameDeskChair) now - transitionDuration - 1L else now
            // Duration follows actual route length so long trips never become sprints.
            val route = movementRoute()
            var routeLength = 0f
            for (i in 0 until route.size - 1) {
                routeLength += kotlin.math.hypot(
                    route[i + 1].first - route[i].first,
                    route[i + 1].second - route[i].second
                )
            }
            val walkingSpeed = Random.nextFloat() * 1.5f + 10.5f // 10.5–12 px/sec
            moveDuration = if (sameDeskChair || (oldOnBed && targetOnBed) || (oldAtWindow && targetAtWindow)) 1L
                else ((routeLength / walkingSpeed) * 1_000f).toLong().coerceIn(3_800L, 13_000L)
            activityStartedAt = if (sameDeskChair) now
                else now + moveDuration + (if (isSeatedActivity(targetActivity)) transitionDuration else 0L)
            nextActivityChangeAt = activityStartedAt + activityDuration(targetActivity)
        }

        // Activity coordinates are Rem's center anchor; the sprite is drawn 24px left and 2px up.
        // Furniture stays fixed in the room; only Rem changes pose and position.
        private fun activityPosition(activity: Int): Pair<Float, Float> = when(activity) {
            0 -> 100f to 148f  // lower onto the desk-chair seat instead of hovering above it
            1 -> 100f to 148f  // tea break uses the same desk chair
            2 -> 72f to 188f   // walking path across the floor
            3 -> 24f to 164f   // fixed seated spot at the bed/sofa edge
            4 -> 24f to 160f   // horizontal sleep pose on the bed
            5 -> 52f to 184f   // full-body stretch
            6 -> 64f to 184f   // relaxed idle
            7 -> 24f to 164f   // same fixed seated spot; no drifting between poses
            8 -> 70f to 184f   // quiet idle
            9, 11 -> 38f to 112f   // seated on the actual sill, not down at the bed edge
            10 -> 24f to 164f // relaxed on the bed/sofa with phone and headphones
            12 -> 100f to 148f // seated snack break in the visible desk chair
            15 -> 100f to 148f // sketchbook break in the desk chair
            13 -> 76f to 150f // stand beside the window-sill plant
            14 -> 24f to 164f  // handheld console on the bed-side seat
            else -> 58f to 180f
        }

        private fun movementRoute(): List<Pair<Float, Float>> {
            if (movementWaypoints.isNotEmpty()) return movementWaypoints
            val floorY = 220f
            return when (currentActivity) {
                // Approach the gaming chair from the open left side of the desk.
                // The final approach stays below the tabletop; desk foreground is
                // repainted over Rem so she is correctly behind the furniture.
                0, 1, 12, 15 -> if (previousActivity == 13) {
                    // Leave the plant shelf to the right, stay outside the bed,
                    // then approach the gaming chair from its open left side.
                    listOf(moveFromX to moveFromY, 74f to moveFromY,
                        74f to 140f, 74f to 170f, 84f to 170f, moveToX to moveToY)
                } else listOf(moveFromX to moveFromY, moveFromX to floorY,
                    70f to floorY, 70f to 190f, 76f to 178f,
                    84f to 170f, moveToX to moveToY)
                9, 11 -> if (previousActivity == 13) {
                    // The plant shelf is just right of the window; approach the sill
                    // horizontally so Rem never drops through the bed below it.
                    listOf(moveFromX to moveFromY, 48f to moveFromY,
                        44f to 106f, 38f to 112f, moveToX to moveToY)
                } else listOf(moveFromX to moveFromY, moveFromX to floorY,
                    72f to floorY, 54f to 160f, 38f to 112f, moveToX to moveToY)
                13 -> if (previousActivity == 9 || previousActivity == 11) {
                    listOf(moveFromX to moveFromY, 48f to 112f, 55f to 112f,
                        moveToX to moveToY)
                } else listOf(moveFromX to moveFromY, moveFromX to floorY,
                    70f to floorY, 70f to 140f, moveToX to moveToY)
                3, 4, 7, 10, 14 -> if (previousActivity == 13) {
                    // Go down the right-hand aisle and step onto the mattress at
                    // its edge instead of crossing it from the side.
                    listOf(moveFromX to moveFromY, 74f to moveFromY,
                        74f to floorY, 74f to 188f, 72f to 188f,
                        moveToX to moveToY)
                } else listOf(moveFromX to moveFromY, moveFromX to floorY,
                    72f to floorY, 48f to 208f, 30f to 188f, moveToX to moveToY)
                else -> if (previousActivity == 13) {
                    listOf(moveFromX to moveFromY, 74f to moveFromY,
                        74f to floorY, moveToX to floorY, moveToX to moveToY)
                } else listOf(moveFromX to moveFromY,
                    moveFromX to floorY, moveToX to floorY, moveToX to moveToY)
            }
        }

        private fun movementPosition(now: Long): Pair<Float, Float> {
            // Linear distance progress gives a steady pace from first step to last.
            val t = ((now - moveStartedAt).toFloat() / moveDuration.toFloat()).coerceIn(0f, 1f)
            val points = movementRoute()
            if (points.size < 2) return moveToX to moveToY
            var total = 0f
            val lengths = FloatArray(points.size - 1)
            for (i in 0 until points.size - 1) {
                val dx = points[i + 1].first - points[i].first
                val dy = points[i + 1].second - points[i].second
                lengths[i] = kotlin.math.hypot(dx, dy)
                total += lengths[i]
            }
            if (total <= 0.001f) return moveToX to moveToY
            var remaining = total * t
            for (i in lengths.indices) {
                val segmentLength = lengths[i]
                if (remaining <= segmentLength || i == lengths.lastIndex) {
                    val q = if (segmentLength <= 0.001f) 1f else (remaining / segmentLength).coerceIn(0f, 1f)
                    val from = points[i]
                    val to = points[i + 1]
                    val segmentDx = to.first - from.first
                    if (kotlin.math.abs(segmentDx) > 1.5f) {
                        walkFacingLeft = segmentDx < 0f
                    }
                    return (from.first + (to.first - from.first) * q) to
                        (from.second + (to.second - from.second) * q)
                }
                remaining -= segmentLength
            }
            return moveToX to moveToY
        }

        private fun chooseNextActivity(previous: Int): Int {
            // Give the room a broader rhythm: more wandering, window pauses and
            // small spontaneous moments; avoid immediately repeating either of
            // the last two destinations.
            val pool = listOf(
                0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2, 3, 3, 3, 4,
                5, 5, 5, 6, 6, 6, 7, 7, 8, 8, 9, 9, 9, 9, 9, 9, 9, 10, 10, 10, 10, 10, 10,
                11, 11, 12, 12, 12, 12, 12, 12, 12, 13, 13, 13, 14, 14, 14, 15, 15, 15, 15
            ).filter { it != previous && it != previousActivity }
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

        private fun requestActivityFromTouch(x: Float, y: Float, holdMs: Long, tappedCharacter: Boolean) {
            // A direct tap on Rem is a greeting only. Do not let the same
            // coordinate also trigger the bed/chair/window hotspot underneath her.
            if (tappedCharacter) return
            // Furniture hotspots use the same room coordinates as the rendered scene.
            // A tap on a place asks Rem to visit it; it never teleports her there.
            val target = when {
                x in 82f..126f && y in 140f..222f -> 0  // actual desk chair
                x in 88f..155f && y in 92f..184f -> 0  // gaming desk
                x in 2f..49f && y in 38f..126f -> if (holdMs >= 600L) 11 else 9  // quick tap = smoke, hold = watch rain
                x in 63f..89f && y in 132f..166f -> 13 // window-sill plant
                x in 0f..70f && y in 150f..218f -> if (holdMs >= 600L) 4 else if (Random.nextBoolean()) 10 else 14 // hold bed to sleep; tap for music or handheld game
                x in 42f..150f && y in 236f..310f -> if (holdMs >= 1_200L) 15 else 1 // tap for tea, long-press for sketchbook
                else -> -1
            }
            if (target < 0 || target == currentActivity || pendingActivity >= 0) return
            val now = SystemClock.uptimeMillis()
            // Do not queue a destination halfway through a walk or sit/stand blend.
            // This keeps touch requests deterministic and prevents a stale pending trip.
            if (transitionKind != 0 || now - moveStartedAt < moveDuration) return
            pendingActivity = target
            nextActivityChangeAt = Long.MAX_VALUE
            if (transitionKind == 0 && !(now - moveStartedAt < moveDuration)) {
                if (isDeskChairActivity(currentActivity) && isDeskChairActivity(target)) {
                    startMovementToPending(now)
                } else if (isSeatedActivity(currentActivity)) {
                    transitionKind = 1
                    transitionStartedAt = now
                } else {
                    startMovementToPending(now)
                }
            }
        }

        override fun onTouchEvent(event: MotionEvent) {
            if (event.action == MotionEvent.ACTION_DOWN || event.action == MotionEvent.ACTION_MOVE ||
                event.action == MotionEvent.ACTION_UP) {
                val s = kotlin.math.min(surfaceHolder.surfaceFrame.width() / 160f, surfaceHolder.surfaceFrame.height() / 320f)
                touchX = (event.x - (surfaceHolder.surfaceFrame.width() - 160f*s)/2f) / s
                touchY = (event.y - (surfaceHolder.surfaceFrame.height() - 320f*s)/2f) / s
                if (event.action == MotionEvent.ACTION_DOWN) touchAt = SystemClock.uptimeMillis()
                if (event.action == MotionEvent.ACTION_UP) {
                    val now = SystemClock.uptimeMillis()
                    val characterPos = movementPosition(now)
                    val tappedCharacter =
                        kotlin.math.abs(touchX - characterPos.first) <= 24f &&
                        kotlin.math.abs(touchY - characterPos.second) <= 34f
                    if (tappedCharacter) characterTappedAt = now
                    requestActivityFromTouch(touchX, touchY, now - touchAt, tappedCharacter)
                }
                drawRoom()
            }
        }

        private fun rect(c: Canvas, x: Int, y: Int, w: Int, h: Int, color: Int) {
            p.color = color
            c.drawRect(x.toFloat(), y.toFloat(), (x+w).toFloat(), (y+h).toFloat(), p)
        }

        private fun drawPixelShadow(c: Canvas, rx: Int, footY: Int, walking: Boolean, phase: Int) {
            // Three stepped violet-black pixel clusters anchor Rem to the floor.
            // Keep the shadow compact during a walk and omit it for bed/chair poses.
            val width = if (walking && phase % 2 == 0) 7 else 9
            val left = rx - width / 2
            rect(c, left + 2, footY, width - 4, 1, Color.argb(42, 8, 7, 23))
            rect(c, left + 1, footY + 1, width - 2, 1, Color.argb(29, 8, 7, 23))
            if (!walking || phase % 2 == 0) {
                rect(c, left + 3, footY - 1, width - 6, 1, Color.argb(18, 106, 72, 132))
            }
        }

        /** A quiet plant-care pause; the watering can rests on the shelf, not by Rem's hand. */
        private fun drawPlantCare(c: Canvas, now: Long) {
            // A quiet pause beside the potted plant on the window sill. Keep
            // movement confined to leaf tips; no detached watering props.
            val pulse = ((now / 680L) % 5L).toInt()
            val breeze = ((now / 760L) % 4L).toInt()
            rect(c, 72 + (breeze % 2), 143, 2, 1, Color.argb(68, 145, 190, 132))
            rect(c, 78 - (breeze % 2), 146, 2, 1, Color.argb(58, 135, 181, 125))
            rect(c, 75, 147, 1, 2, Color.argb(45, 122, 160, 113))
            if (pulse == 1) {
                rect(c, 73 + (breeze % 2), 142, 1, 1, Color.argb(105, 198, 226, 166))
                rect(c, 79 - (breeze % 2), 148, 1, 1, Color.argb(78, 198, 226, 166))
            } else if (pulse == 3) {
                rect(c, 71 + (breeze % 2), 149, 1, 1, Color.argb(88, 198, 226, 166))
            }
        }
        /** Subtle contact shadow keeps Rem grounded against the more realistic room art. */
        private fun drawCharacterShadow(c: Canvas, rx: Int, ry: Int, activity: Int, walking: Boolean) {
            val wide = activity == 4 || activity == 10
            val halfWidth = if (wide) 22f else if (walking) 10f else 14f
            val y = ry + if (activity == 9 || activity == 11) 59f else 60f
            val alpha = if (walking) 28 else 42
            characterShadowPaint.color = Color.argb(alpha, 7, 8, 24)
            c.drawOval(rx - halfWidth, y - 2f, rx + halfWidth, y + 2f, characterShadowPaint)
            characterShadowPaint.color = Color.argb(13, 92, 75, 186)
            c.drawOval(rx - halfWidth * 0.72f, y - 1f, rx + halfWidth * 0.72f, y + 1f, characterShadowPaint)
        }

        /** Small drifting sleep marks appear only during the settled sleep activity. */
        private fun drawSleepZ(c: Canvas, rx: Int, ry: Int, now: Long) {
            val cycle = now % 3_600L
            val progress = cycle / 3_600f
            val alpha = (118f * (1f - progress)).toInt().coerceIn(0, 118)
            val color = Color.argb(alpha, 193, 197, 237)
            val baseX = rx - 7 + (progress * 3f).toInt()
            val baseY = ry - 11 - (progress * 6f).toInt()
            // Three short rows and one stepped diagonal form a tiny pixel Z.
            rect(c, baseX, baseY, 3, 1, color)
            rect(c, baseX + 2, baseY + 1, 1, 1, color)
            rect(c, baseX + 1, baseY + 2, 1, 1, color)
            rect(c, baseX, baseY + 3, 3, 1, color)
            if (progress > 0.42f) {
                val secondAlpha = (72f * (1f - progress)).toInt().coerceIn(0, 72)
                val second = Color.argb(secondAlpha, 176, 183, 226)
                val sx = baseX + 7
                val sy = baseY - 5
                rect(c, sx, sy, 2, 1, second)
                rect(c, sx + 1, sy + 1, 1, 1, second)
                rect(c, sx, sy + 2, 2, 1, second)
            }
        }

        private fun drawReadingPageTurn(c: Canvas, rx: Int, ry: Int, now: Long) {
            // A small page edge lifts and settles over the book during a reading pause.
            val elapsed = (now - (pageTurnUntil - 520L)).coerceIn(0L, 520L)
            val lift = if (elapsed < 260L) elapsed / 65L else (520L - elapsed) / 65L
            val x = rx - 24 + 28
            val y = ry - 2 - 2 - lift.toInt().coerceIn(0, 4)
            rect(c, x, y, 4, 1, Color.rgb(246, 224, 202))
            rect(c, x + 3, y - 1, 1, 2, Color.rgb(255, 239, 218))
        }

        // Subtle pixel-level light from the monitor and television keeps the
        // room alive without changing the original background artwork.
        // Static, restrained screen glow. Avoid animated scanlines: the old
        // moving horizontal rows looked like two bright strips falling down
        // the desk monitor and television.
        private fun drawRoomAmbience(c: Canvas, now: Long) {
            // Screen shimmer is clipped to the actual monitor glass. Keep all
            // glints below the top bezel; none may float above the display.
            val screenPulse = ((now / 520L) % 4L).toInt()
            val screenAlpha = intArrayOf(24, 38, 30, 44)[screenPulse]
            c.save()
            c.clipRect(103f, 128f, 153f, 163f)
            rect(c, 108, 134, 1, 1, Color.argb(screenAlpha, 145, 224, 255))
            rect(c, 126, 140, 1, 1, Color.argb(screenAlpha / 2, 116, 205, 255))
            if (screenPulse == 1 || screenPulse == 3) {
                rect(c, 116, 146, 2, 1, Color.argb(34, 112, 207, 255))
                rect(c, 133, 132, 1, 2, Color.argb(28, 173, 235, 255))
            }
            // A tiny slow screensaver glint drifts across the idle display.
            // Desk-gaming draws its own scene later, so this remains a quiet
            // background detail and never competes with the character.
            val screenDrift = ((now / 760L) % 18L).toInt()
            val driftAlpha = 34 + ((now / 1_300L) % 3L).toInt() * 9
            rect(c, 108 + screenDrift, 137 + (screenDrift % 3), 1, 1,
                Color.argb(driftAlpha, 154, 218, 242))
            if (screenDrift % 6 < 3) {
                rect(c, 107 + screenDrift, 138 + (screenDrift % 3), 1, 1,
                    Color.argb(driftAlpha / 2, 111, 178, 221))
            }
            c.restore()

            // Warm spill from the bedside lamp lands on the nearby floor and
            // cabinet, not on the old room's now-empty coordinates.
            val lampPulse = ((now / 1_100L) % 3L).toInt()
            val lampAlpha = intArrayOf(28, 44, 36)[lampPulse]
            rect(c, 62, 171, 2, 2, Color.argb(lampAlpha, 255, 174, 112))
            rect(c, 66, 177, 2, 1, Color.argb(lampAlpha / 2, 255, 150, 103))
            rect(c, 69, 184, 2, 2, Color.argb(lampAlpha / 2, 255, 177, 123))
            rect(c, 72, 179, 3, 2, Color.argb(lampAlpha / 3, 255, 157, 111))
            rect(c, 57, 185, 4, 1, Color.argb(lampAlpha / 3, 255, 150, 103))
            rect(c, 60, 178, 1, 2, Color.argb(lampAlpha / 2, 255, 157, 111))
            // A few slow dust motes catch the warm lamp light. They stay near
            // the lamp's pool and never drift across Rem, the window, or furniture.
            val moteBeat = now / 520L
            for (i in 0 until 3) {
                val drift = ((moteBeat / (2 + i) + i * 7L) % 13L).toInt()
                val moteX = 59 + ((i * 6 + drift) % 18)
                val moteY = 168 + ((i * 5 + (moteBeat / 3L).toInt()) % 18)
                val moteAlpha = 34 + ((moteBeat + i * 13L) % 24L).toInt()
                rect(c, moteX, moteY, 1, 1, Color.argb(moteAlpha, 255, 211, 166))
                if ((moteBeat + i * 5L) % 7L == 0L) {
                    rect(c, moteX + 1, moteY, 1, 1,
                        Color.argb(moteAlpha / 2, 255, 194, 143))
                }
            }

            // A few restrained reflections on the floorboards below the desk.
            if (screenPulse == 2) {
                rect(c, 111, 187, 2, 1, Color.argb(24, 86, 175, 218))
                rect(c, 128, 194, 1, 1, Color.argb(20, 111, 160, 221))
                rect(c, 119, 202, 2, 1, Color.argb(17, 104, 151, 220))
            }

            // Rain is outside the room: fine, subdued diagonal drops enter at the
            // upper window frame and drift down behind the glass, never across the wall.
            if (rainyEvening) {
                c.save()
                // Keep the rainfall a little lower behind the window frame;
                // the previous top edge made drops read as if they were inside.
                c.translate(0f, 10f)
                c.clipRect(9f, 43f, 80f, 158f)
                val rainStep = now / 120L
                // Distant rainfall: short, sparse blue-grey dashes with gentle diagonal drift.
                for (i in 0 until 27) {
                    val speed = 1 + (i % 2)
                    val phase = (i * 29 + rainStep * speed / 2L) % 104L
                    val y = 37 + phase.toInt()
                    val drift = ((rainStep / 5L + i * 3L) % 5L).toInt()
                    val x = 11 + ((i * 17 + drift) % 68)
                    val alpha = 58 + (i * 7 % 55)
                    rect(c, x, y, 1, if (i % 5 == 0) 3 else 2,
                        Color.argb(alpha, 139, 174, 218))
                }
                // A few nearer drops catch the window light without turning into white bars.
                for (i in 0 until 8) {
                    val phase = (i * 23 + rainStep * (2 + i % 2)) % 101L
                    val y = 40 + phase.toInt()
                    val x = 12 + ((i * 19 + rainStep / 3L) % 66L).toInt()
                    rect(c, x, y, 1, 3, Color.argb(92, 176, 202, 235))
                    if (i % 2 == 0) rect(c, x + 1, y + 2, 1, 1,
                        Color.argb(48, 147, 184, 225))
                }
                // Slow, faint beads cling to the glass; unlike the distant rain,
                // these barely move and make the pane itself readable.
                for (i in 0 until 4) {
                    val x = 12 + i * 16
                    val y = 45 + ((i * 27 + now / 680L).toInt() % 75)
                    rect(c, x, y, 1, 2, Color.argb(92, 185, 207, 235))
                    rect(c, x, y + 2, 1, 2, Color.argb(42, 155, 187, 224))
                }
                // A tiny pair of headlights glides through the distant street
                // every so often, entirely behind the window frame.
                val trafficPhase = (now % 38_000L).toInt()
                if (trafficPhase in 2_000..7_500) {
                    val progress = (trafficPhase - 2_000) / 5_500f
                    val carX = (12f + progress * 58f).toInt()
                    val carY = 108 + (progress * 3f).toInt()
                    rect(c, carX, carY, 2, 1, Color.argb(115, 255, 190, 133))
                    rect(c, carX + 3, carY, 2, 1, Color.argb(100, 255, 211, 157))
                    rect(c, carX + 1, carY + 1, 4, 1, Color.argb(35, 255, 151, 129))
                }
                // Rare distant lightning softly brightens only the outdoor view.
                // No flash is drawn over Rem or the room interior.
                val lightningPhase = now % 53_000L
                if (lightningPhase < 180L) {
                    // Keep lightning outside and localized: a few short, broken
                    // strokes instead of tinting the entire pane with a rectangle.
                    rect(c, 49, 51, 1, 3, Color.argb(92, 216, 225, 255))
                    rect(c, 47, 54, 2, 2, Color.argb(78, 216, 225, 255))
                    rect(c, 48, 56, 1, 4, Color.argb(68, 216, 225, 255))
                    rect(c, 46, 60, 2, 1, Color.argb(48, 190, 211, 250))
                    rect(c, 50, 63, 1, 2, Color.argb(38, 190, 211, 250))
                }
                // Barely visible pane reflections sit above the distant drops,
                // reinforcing that the rain is beyond the glass, not in the room.
                rect(c, 11, 68, 66, 1, Color.argb(12, 185, 204, 242))
                rect(c, 12, 128, 64, 1, Color.argb(10, 177, 198, 236))
                c.restore()
            }

                        // Distant city lights twinkle very slowly in the window. Their
            // positions stay fixed so the skyline never looks like falling pixels.
            val nightBeat = ((now / 1_700L) % 4L).toInt()
            val starColor = if (nightBeat == 1) Color.argb(92, 255, 190, 211)
                else Color.argb(48, 147, 176, 255)
            if (nightBeat != 3) {
                rect(c, 19, 62, 1, 1, starColor)
                rect(c, 66, 79, 1, 1, starColor)
            }
            if (nightBeat == 0 || nightBeat == 2) {
                rect(c, 43, 53, 1, 1, Color.argb(68, 210, 207, 255))
                rect(c, 58, 89, 1, 1, Color.argb(54, 255, 174, 193))
            }
        }

        private fun drawRoom() {
            if (!surfaceHolder.surface.isValid) return
            var c: Canvas? = null
            try {
                c = surfaceHolder.lockCanvas() ?: return
                try {
                    render(c)
                } catch (e: RuntimeException) {
                    android.util.Log.e("RemWallpaper", "Frame rendering failed", e)
                    // Diagnostic fallback: expose the exact failing render stage on-device.
                    c.drawColor(Color.rgb(18, 8, 24))
                    p.color = Color.rgb(255, 120, 150)
                    p.textSize = (c.width / 28f).coerceAtLeast(18f)
                    p.isAntiAlias = true
                    c.drawText("REM WALLPAPER ERROR", 18f, 42f, p)
                    p.textSize = (c.width / 42f).coerceAtLeast(13f)
                    p.color = Color.WHITE
                    c.drawText(renderStage.take(34), 18f, 76f, p)
                    c.drawText(e.javaClass.simpleName.take(42), 18f, 106f, p)
                    c.drawText((e.message ?: "no message").take(52), 18f, 136f, p)
                    p.isAntiAlias = false
                }
            } catch (e: RuntimeException) {
                android.util.Log.e("RemWallpaper", "Unable to lock wallpaper surface", e)
            } finally {
                if (c != null) {
                    try {
                        surfaceHolder.unlockCanvasAndPost(c)
                    } catch (e: RuntimeException) {
                        android.util.Log.w("RemWallpaper", "Unable to post wallpaper frame", e)
                    }
                }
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
            // No animated scanline: the live ambience is rendered in drawRoomAmbience().
            if(sleeping) rect(c,13,130,11,9,Color.rgb(190,104,98))
        }

        // Tea-table visit is deliberately staged: Rem arrives standing, pauses,
        // then sits with her book. No autonomous pour/cup overlay is drawn here;
        // the old overlay was detached from the actual furniture artwork.
        
        private fun render(c: Canvas) {
            val scale = kotlin.math.max(c.width / 160f, c.height / 320f)
            c.drawColor(Color.rgb(13, 19, 34))
            // The room artwork is a high-resolution independent layer. Draw it
            // against the physical surface first; character sprites and their
            // pixel-authored effects retain the existing logical coordinate grid.
            RemBackground.draw(c, this@RemWallpaperService)
            c.save()
            c.translate((c.width-160f*scale)/2f, (c.height-320f*scale)/2f)
            c.scale(scale, scale)
            val now = SystemClock.uptimeMillis()
            if (transitionKind == 1 && now - transitionStartedAt >= transitionDuration) {
                transitionKind = 0
                startMovementToPending(now)
            }
            if (transitionKind == 0 && pendingActivity < 0 && now >= nextActivityChangeAt) {
                pendingActivity = chooseNextActivity(currentActivity)
                if (isDeskChairActivity(currentActivity) && isDeskChairActivity(pendingActivity)) {
                    startMovementToPending(now)
                } else if (isSeatedActivity(currentActivity)) {
                    // Get upright at the current seat first; only then begin walking.
                    transitionKind = 1
                    transitionStartedAt = now
                } else {
                    startMovementToPending(now)
                }
            }
            val activity = currentActivity
            if (activity == 3 && now >= nextPageTurnAt) {
                pageTurnUntil = now + 520L
                nextPageTurnAt = now + Random.nextLong(8_000L, 15_000L)
            }
            // Dynamic weather, screen glints and character effects stay on
            // the logical layer above the high-resolution room artwork.
            renderStage = "room ambience"
            drawRoomAmbience(c, now)
            // Smoothly walk from the previous spot to the next one instead of teleporting.
            val pos = movementPosition(now)
            val walking = transitionKind != 1 && now - moveStartedAt < moveDuration
            // Every seated activity, including tea, uses the same arrival -> sit
            // transition. Tea must not trigger a second delayed sit after she is
            // already seated; that briefly made her pop back to a standing pose.
            val sitting = transitionKind == 0 && !walking &&
                isSeatedActivity(activity) &&
                now >= moveStartedAt + moveDuration &&
                now < moveStartedAt + moveDuration + transitionDuration
            // The hand-held cup sprite is a brief sip, not a permanent costume:
            // Rem settles, raises the cup for a moment, then rests and repeats later.
            val rx = pos.first.toInt()
            val ry = pos.second.toInt()
            // Four complete walk-cycle frames alternate only the legs; head, hair and
            // torso keep the same orientation throughout the movement.
            val walkPhase = ((now - moveStartedAt) / 220L % 2L).toInt()
            // Keep one facing direction throughout the route. Re-evaluating the
            // local x slope at every waypoint made Rem snap left/right on curved paths.
            if (walking) facingLeft = walkFacingLeft
            val walkFrame = walkPhase % 2
            val motionFrame = if (walking) -1 else when (activity) {
                1 -> -1 // the tea renderer switches between table and sip pose
                3 -> -1 // use the clean seated reading pose; avoid the mismatched motion-atlas frame
                5 -> 4 // full-body stretch
                6 -> 5 // yawn
                else -> -1
            }
            val pose = if (walking) -1 else when (activity) {
                0 -> 7 // full seated desk-chair pose with legs visible
                1 -> 7 // full seated tea pose
                2 -> 0
                3 -> 6 // reading pose with book and hands
                7 -> 3 // curled-up rest on the bed
                10 -> 7 // seated phone-listening pose with legs visible
                4 -> 5 // horizontal sleep pose
                9, 11 -> 7 // window sill, legs dangling
                12, 14, 15 -> 7 // snack / handheld game / sketching in the chair
                else -> 0
            }
            renderStage = "Rem sprite decode/draw motion=$motionFrame pose=$pose transition=$transitionKind"
            if (walking || (!isSeatedActivity(activity) && activity != 4 && activity != 9)) {
                drawPixelShadow(c, rx, ry + 60, walking, walkPhase)
            }
            val breathe = !walking && !sitting && transitionKind == 0
            val tapAge = now - characterTappedAt
            val tapBounce = if (breathe && tapAge in 0L..620L) {
                -sin((tapAge / 620.0) * Math.PI).toFloat() * 1.2f
            } else 0f
            val animateBody = breathe || tapBounce != 0f
            if (animateBody) {
                val phase = if (breathe) sin(now / 930.0).toFloat() else 0f
                c.save()
                c.translate(0f, phase * 0.28f + tapBounce)
                if (breathe) {
                    c.scale(1f, 1f + phase * 0.0045f, rx.toFloat(), (ry + 59).toFloat())
                }
            }
            drawCharacterShadow(c, rx, ry, activity, walking)
            if (transitionKind == 1) {
                val progress = ((now - transitionStartedAt).toFloat() / transitionDuration).coerceIn(0f, 1f)
                val oldPos = activityPosition(activity)
                RemSprite.drawTransition(c, this@RemWallpaperService,
                    oldPos.first - 24f, oldPos.second - 2f,
                    seatedPose(activity), 0, progress, sittingDown = false, facingLeft = facingLeft)
            } else if (walking) {
                // The available walk source contains two different view angles, not
                // two clean gait phases. Keep one stable profile to prevent the torso
                // snapping toward the viewer every other step; add a subtle body bob.
                val walkBob = kotlin.math.abs(kotlin.math.sin((now - moveStartedAt) / 170.0)).toFloat() * 1.25f
                RemSprite.drawMotion(c, this@RemWallpaperService, rx - 24f, ry - 2f - walkBob, walkFrame, facingLeft = facingLeft)
            } else if (sitting) {
                val sitStart = moveStartedAt + moveDuration
                val destinationPose = seatedPose(activity)
                val progress = ((now - sitStart).toFloat() / transitionDuration).coerceIn(0f, 1f)
                // Keep the sleep sprite in one fixed orientation through the blend
                // and the final frame; the old facingLeft state caused a sudden flip.
                val transitionFacing = if (activity == 4) false else facingLeft
                RemSprite.drawTransition(c, this@RemWallpaperService, rx - 24f, ry - 2f,
                    0, destinationPose, progress, sittingDown = true, facingLeft = transitionFacing)
            } else if (activity == 0) {
                // A compact controller and a few moving game pixels make desk gaming
                // distinct from the otherwise static seated chair pose.
                RemSprite.drawDeskGaming(c, this@RemWallpaperService, rx - 24f, ry - 2f, now)
            } else if (activity == 1) {
                val teaElapsed = now - activityStartedAt
                val sipPhase = if (teaElapsed < 3_500L) -1L else (teaElapsed - 3_500L) % 9_000L
                val sipBlend = if (sipPhase < 0L || sipPhase >= 2_700L) 0f else {
                    minOf(1f, sipPhase / 420f, (2_700L - sipPhase) / 420f).coerceIn(0f, 1f)
                }
                RemSprite.drawTeaBreak(c, this@RemWallpaperService, rx - 24f, ry - 2f,
                    sipBlend, now)
            } else if (activity == 10) {
                // Phone and headphones are drawn as one pixel-art accessory pass,
                // only for this activity; reading never inherits these details.
                val sway = sin(now / 520.0).toFloat() * 0.6f
                RemSprite.drawPhoneListening(c, this@RemWallpaperService, rx - 24f, ry - 2f, pose, sway, now)
            } else if (activity == 9) {
                RemSprite.drawWindowSmoking(c, this@RemWallpaperService, rx - 24f, ry - 2f, now)
            } else if (activity == 12) {
                RemSprite.drawSnackBreak(c, this@RemWallpaperService, rx - 24f, ry - 2f, pose, now - activityStartedAt)
            } else if (activity == 14) {
                RemSprite.drawHandheldGame(c, this@RemWallpaperService, rx - 24f, ry - 2f, pose, now)
            } else if (activity == 15) {
                RemSprite.drawSketching(c, this@RemWallpaperService, rx - 24f, ry - 2f, now)
            } else if (activity == 3) {
                RemSprite.drawReading(c, this@RemWallpaperService, rx - 24f, ry - 2f, pose)
            } else if (activity == 13) {
                RemSprite.draw(c, this@RemWallpaperService, rx - 24f, ry - 2f, pose, facingLeft = false)
                drawPlantCare(c, now)
            } else if (motionFrame >= 0) {
                RemSprite.drawMotion(c, this@RemWallpaperService, rx - 24f, ry - 2f, motionFrame, false)
            } else {
                RemSprite.draw(c, this@RemWallpaperService, rx - 24f, ry - 2f, pose,
                    facingLeft = if (activity == 4) false else facingLeft)
            }
            if (animateBody) c.restore()
            // Restore the exact foreground edge of the desk chair over Rem's
            // lower body so she reads as sitting inside the chair, not pasted on top.
            // Do not paint a rectangular chair crop over Rem: on-device it
            // produced a solid black band across her lap. Keep the chair in the
            // room background until a pixel-accurate foreground mask is available.
            if (activity == 3 && !walking && now < pageTurnUntil) {
                drawReadingPageTurn(c, rx, ry, now)
            }
            if (activity == 4 && !walking && transitionKind == 0) {
                drawSleepZ(c, rx, ry, now)
            }
            // Blink only in settled poses, never during walking or sit/stand blends.
            if (!walking && motionFrame < 0 && activity != 9 && transitionKind == 0) {
                if (now >= nextBlinkAt && now >= blinkUntil) {
                    blinkUntil = now + 135L
                    nextBlinkAt = blinkUntil + Random.nextLong(2_500L, 5_200L)
                }
                if (now < blinkUntil) {
                    RemSprite.drawBlink(c, rx - 24f, ry - 2f, pose)
                } else {
                    RemSprite.drawEyeCatchlight(c, rx - 24f, ry - 2f, pose, now)
                }
            }
            // A tiny pixel heart acknowledges a direct tap on Rem. It rises a
            // couple of pixels and fades quickly; it never appears for furniture taps.
            if (tapAge in 0L..980L) {
                val progress = tapAge / 980f
                val hx = (rx + 8).coerceIn(5, 147)
                val hy = ry - 13 - (progress * 3f).toInt()
                val alpha = (190f * (1f - progress)).toInt().coerceIn(0, 190)
                val heart = Color.argb(alpha, 250, 145, 183)
                rect(c, hx + 1, hy, 2, 1, heart)
                rect(c, hx + 4, hy, 2, 1, heart)
                rect(c, hx, hy + 1, 7, 1, heart)
                rect(c, hx + 1, hy + 2, 5, 1, heart)
                rect(c, hx + 2, hy + 3, 3, 1, heart)
                rect(c, hx + 3, hy + 4, 1, 1, heart)
                if (progress < 0.45f) {
                    rect(c, hx + 1, hy - 1, 1, 1,
                        Color.argb(alpha / 2, 255, 224, 235))
                }
            }

            // Smoking details are part of the window-sitting character pass, not room-space overlays.
            renderStage = "touch effects / finish"
            // Touch feedback is a short spark, not a persistent yellow marker.
            val sparkAge = now - touchAt
            if (sparkAge in 0L..900L) {
                val progress = sparkAge / 900f
                val x = touchX.toInt().coerceIn(3,157)
                val y = touchY.toInt().coerceIn(3,317)
                val alpha = (190f * (1f - progress)).toInt().coerceIn(0,190)
                val ray = Color.argb(alpha, 255, 220, 151)
                val core = Color.argb((alpha * 0.82f).toInt(), 255, 244, 216)
                val arm = if (progress < 0.45f) 2 else 1
                rect(c, x - arm, y, arm * 2 + 1, 1, ray)
                rect(c, x, y - arm, 1, arm * 2 + 1, ray)
                rect(c, x - 1, y - 1, 3, 3, core)
            }
            c.restore()
        }

        override fun onDestroy() {
            visible = false
            handler.removeCallbacks(loop)
            super.onDestroy()
        }
    }
}
