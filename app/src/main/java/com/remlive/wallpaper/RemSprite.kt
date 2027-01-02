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
    @Volatile private var cachedPoseBounds: Array<Rect>? = null
    @Volatile private var cachedMotionBounds: Array<Rect>? = null
    @Volatile private var cachedSnackCookieBitmap: Bitmap? = null
    @Volatile private var cachedSnackBowlBitmap: Bitmap? = null

    // Reuse one pixel-art paint for tiny sprite details instead of allocating a
    // new Paint for every pixel on every 80 ms wallpaper frame.
    private val pixelPaint = Paint().apply { isAntiAlias = false; isDither = false; isFilterBitmap = false }
    // High-resolution anime cutouts are downscaled into the live wallpaper.
    // Bilinear filtering + antialiasing prevents authored detail from turning
    // into jagged pixel blocks. Pixel-authored props keep their own nearest-neighbour paint.
    private val posePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = true
        isDither = true
    }
    private val motionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        isFilterBitmap = true
        isDither = true
    }
    private val propPaint = Paint().apply { isFilterBitmap = false; isAntiAlias = false; isDither = false }

    private fun bitmap(context: Context): Bitmap = cachedBitmap ?: synchronized(this) {
        cachedBitmap ?: run {
            val encoded = context.resources.openRawResource(R.raw.rem_sprite_atlas)
                .bufferedReader().use { it.readText() }
            val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: error("Unable to decode Rem sprite atlas")
            // Work on our own mutable copy. Remove tiny disconnected fragments
            // independently inside every 48x64 cell; this cleans stray motion-atlas
            // pixels without cutting any connected hair, lace, face or clothing detail.
            val mutable = decoded.copy(Bitmap.Config.ARGB_8888, true)
                ?: error("Unable to copy Rem sprite atlas")
            val pixels = IntArray(mutable.width * mutable.height)
            mutable.getPixels(pixels, 0, mutable.width, 0, 0, mutable.width, mutable.height)
            val sourceFrameW = mutable.width / COLUMNS
            val sourceFrameH = mutable.height / 2
            if (sourceFrameW == FRAME_W && sourceFrameH == FRAME_H) {
                // Preserve the carefully hand-tuned finish for the legacy 48x64 atlas.
                removeTinyComponents(pixels, mutable.width, mutable.height, minComponentSize = 2)
                polishPalette(pixels)
                polishPixelDetail(pixels, mutable.width, mutable.height)
            } else {
                // High-resolution replacement atlases keep their authored detail and
                // color grading. Only invisible alpha noise is normalized.
                for (i in pixels.indices) {
                    if (Color.alpha(pixels[i]) < 8) pixels[i] = Color.TRANSPARENT
                }
            }
            mutable.setPixels(pixels, 0, mutable.width, 0, 0, mutable.width, mutable.height)
            cachedPoseBounds = calculateFrameBounds(pixels, mutable.width, mutable.height)
            mutable.also { cachedBitmap = it }
        }
    }

    private fun motionBitmap(context: Context): Bitmap = cachedMotionBitmap ?: synchronized(this) {
        cachedMotionBitmap ?: run {
            val encoded = context.resources.openRawResource(R.raw.rem_motion_atlas)
                .bufferedReader().use { it.readText() }
            val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: error("Unable to decode Rem motion atlas")
            val mutable = decoded.copy(Bitmap.Config.ARGB_8888, true)
                ?: error("Unable to copy Rem motion atlas")
            val pixels = IntArray(mutable.width * mutable.height)
            mutable.getPixels(pixels, 0, mutable.width, 0, 0, mutable.width, mutable.height)
            val sourceFrameW = mutable.width / COLUMNS
            val sourceFrameH = mutable.height / 2
            if (sourceFrameW == FRAME_W && sourceFrameH == FRAME_H) {
                removeTinyComponents(pixels, mutable.width, mutable.height, minComponentSize = 4)
                polishPalette(pixels)
                polishPixelDetail(pixels, mutable.width, mutable.height)
            } else {
                for (i in pixels.indices) {
                    if (Color.alpha(pixels[i]) < 8) pixels[i] = Color.TRANSPARENT
                }
            }
            mutable.setPixels(pixels, 0, mutable.width, 0, 0, mutable.width, mutable.height)
            cachedMotionBounds = calculateMotionFrameBounds(pixels, mutable.width, mutable.height)
            mutable
        }.also { cachedMotionBitmap = it }
    }

    /**
     * Walking frames share one union silhouette box. Per-frame auto-fit made
     * Rem subtly grow/shrink on every step, which reads as squash rather than gait.
     */
    private fun calculateMotionFrameBounds(pixels: IntArray, width: Int, height: Int): Array<Rect> {
        val bounds = calculateFrameBounds(pixels, width, height)
        if (bounds.size < 4) return bounds
        val cellW = width / COLUMNS

        // Compute a shared bounding box in CELL-LOCAL coordinates. Each Rect
        // must still point into its own atlas cell. Using one absolute union here
        // accidentally selected the entire four-character row and drew four Rems.
        var minX = bounds[0].left
        var minY = bounds[0].top
        var maxX = bounds[0].right
        var maxY = bounds[0].bottom
        for (i in 1..3) {
            minX = minOf(minX, bounds[i].left - i * cellW)
            minY = minOf(minY, bounds[i].top)
            maxX = maxOf(maxX, bounds[i].right - i * cellW)
            maxY = maxOf(maxY, bounds[i].bottom)
        }
        for (i in 0..3) {
            val left = i * cellW + minX
            bounds[i] = Rect(left, minY, left + (maxX - minX), maxY)
        }
        return bounds
    }

    /** Find the authored non-transparent silhouette independently in every atlas cell. */
    private fun calculateFrameBounds(pixels: IntArray, width: Int, height: Int): Array<Rect> {
        val cellW = width / COLUMNS
        val cellH = height / 2
        return Array(8) { index ->
            val left = (index % COLUMNS) * cellW
            val top = (index / COLUMNS) * cellH
            var minX = cellW
            var minY = cellH
            var maxX = -1
            var maxY = -1
            for (localY in 0 until cellH) {
                val rowOffset = (top + localY) * width + left
                for (localX in 0 until cellW) {
                    if (Color.alpha(pixels[rowOffset + localX]) <= 8) continue
                    if (localX < minX) minX = localX
                    if (localY < minY) minY = localY
                    if (localX > maxX) maxX = localX
                    if (localY > maxY) maxY = localY
                }
            }
            if (maxX < minX || maxY < minY) {
                Rect(left, top, left + cellW, top + cellH)
            } else {
                Rect(left + minX, top + minY, left + maxX + 1, top + maxY + 1)
            }
        }
    }

    /**
     * Fit a character silhouette into a 48x96 logical viewport without stretching.
     * Its bottom edge stays anchored at y + 64, so the existing room coordinates remain valid.
     */
    private fun characterDestination(src: Rect, x: Float, y: Float): RectF {
        // The source is a high-resolution anime cutout. Fill the character's
        // screen footprint more confidently, but keep the exact source aspect ratio.
        val maxW = 58f
        val maxH = 120f
        val scale = minOf(maxW / src.width().toFloat(), maxH / src.height().toFloat())
        val drawW = src.width() * scale
        val drawH = src.height() * scale
        val left = x + (FRAME_W - drawW) * 0.5f
        val bottom = y + FRAME_H.toFloat()
        return RectF(left, bottom - drawH, left + drawW, bottom)
    }

    private fun frameBounds(index: Int, motion: Boolean): Rect {
        val bounds = if (motion) cachedMotionBounds else cachedPoseBounds
        return bounds?.get(index.coerceIn(0, 7)) ?: Rect(0, 0, FRAME_W, FRAME_H)
    }

    /**
     * Removes only tiny disconnected opaque components, frame by frame.
     * Eight-neighbour connectivity preserves diagonal pixel-art contours.
     * The queue is bounded to one 48x64 frame and runs once when an atlas is decoded.
     */
    private fun removeTinyComponents(
        pixels: IntArray,
        width: Int,
        height: Int,
        minComponentSize: Int
    ) {
        if (width < FRAME_W * COLUMNS || height < FRAME_H * 2) return
        // PNG palette transparency in these old atlases includes alpha values
        // of 1-2, not just 0. Normalize that invisible fringe first; otherwise
        // those near-transparent debug pixels survive as colored edge specks.
        for (i in pixels.indices) {
            if (Color.alpha(pixels[i]) < 16) pixels[i] = Color.TRANSPARENT
        }
        val visited = BooleanArray(width * height)
        val queue = IntArray(FRAME_W * FRAME_H)
        for (frameY in 0 until height / FRAME_H) {
            for (frameX in 0 until width / FRAME_W) {
                val left = frameX * FRAME_W
                val top = frameY * FRAME_H
                for (localY in 0 until FRAME_H) {
                    for (localX in 0 until FRAME_W) {
                        val start = (top + localY) * width + left + localX
                        if (visited[start] || Color.alpha(pixels[start]) < 16) continue
                        var read = 0
                        var write = 0
                        queue[write++] = start
                        visited[start] = true
                        while (read < write) {
                            val index = queue[read++]
                            val px = index % width
                            val py = index / width
                            for (dy in -1..1) for (dx in -1..1) {
                                if (dx == 0 && dy == 0) continue
                                val nx = px + dx
                                val ny = py + dy
                                if (nx !in left until left + FRAME_W ||
                                    ny !in top until top + FRAME_H) continue
                                val next = ny * width + nx
                                if (!visited[next] && Color.alpha(pixels[next]) >= 16) {
                                    visited[next] = true
                                    if (write < queue.size) queue[write++] = next
                                }
                            }
                        }
                        if (write < minComponentSize) {
                            for (i in 0 until write) pixels[queue[i]] = Color.TRANSPARENT
                        }
                    }
                }
            }
        }
    }

    /**
     * Add restrained, edge-aware pixel shading inside existing opaque clusters.
     * This creates finer strand/fabric separation without adding pixels, changing
     * the silhouette, moving facial features, or altering any animation frame.
     */
    private fun polishPixelDetail(pixels: IntArray, width: Int, height: Int) {
        val source = pixels.copyOf()
        for (y in 1 until height - 1) for (x in 1 until width - 1) {
            val index = y * width + x
            val color = source[index]
            if (Color.alpha(color) == 0) continue
            val r = Color.red(color)
            val g = Color.green(color)
            val b = Color.blue(color)
            val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
            val blueCluster = b >= r + 18 && b >= g + 7 && luma in 78f..198f
            val warmSkin = r >= g + 8 && g >= b + 3 && luma in 105f..220f
            val paleFabric = minOf(r, g, b) >= 175 && maxOf(r, g, b) - minOf(r, g, b) <= 62
            if (!blueCluster && !warmSkin && !paleFabric) continue

            val neighbors = intArrayOf(source[index - 1], source[index - width],
                source[index + 1], source[index + width])
            var darker = 0
            var brighter = 0
            for (neighbor in neighbors) {
                if (Color.alpha(neighbor) == 0) continue
                val nr = Color.red(neighbor)
                val ng = Color.green(neighbor)
                val nb = Color.blue(neighbor)
                val neighborMatches = when {
                    blueCluster -> nb >= nr + 18 && nb >= ng + 7
                    warmSkin -> nr >= ng + 6 && ng >= nb + 2
                    else -> minOf(nr, ng, nb) >= 160
                }
                if (!neighborMatches) continue
                val nl = 0.2126f * nr + 0.7152f * ng + 0.0722f * nb
                if (nl < luma - 9f) darker++
                if (nl > luma + 12f) brighter++
            }

            // Preserve the pixel grid: only existing pixels receive tiny tonal
            // accents. Blue locks gain cool strand separation, skin gains warmth,
            // and pale lace/apron folds gain a cleaner light-to-shadow transition.
            when {
                darker >= 1 && brighter == 0 && blueCluster ->
                    pixels[index] = Color.argb(Color.alpha(color), (r + 2).coerceAtMost(255),
                        (g + 4).coerceAtMost(255), (b + 10).coerceAtMost(255))
                brighter >= 2 && darker == 0 && blueCluster ->
                    pixels[index] = Color.argb(Color.alpha(color), (r - 2).coerceAtLeast(0),
                        (g - 3).coerceAtLeast(0), (b - 7).coerceAtLeast(0))
                darker >= 1 && brighter == 0 && warmSkin ->
                    pixels[index] = Color.argb(Color.alpha(color), (r + 3).coerceAtMost(255),
                        (g + 1).coerceAtMost(255), b)
                darker >= 1 && brighter == 0 && paleFabric ->
                    pixels[index] = Color.argb(Color.alpha(color), (r + 2).coerceAtMost(255),
                        (g + 2).coerceAtMost(255), (b + 3).coerceAtMost(255))
                brighter >= 2 && darker == 0 && paleFabric ->
                    pixels[index] = Color.argb(Color.alpha(color), (r - 2).coerceAtLeast(0),
                        (g - 2).coerceAtLeast(0), (b - 1).coerceAtLeast(0))
            }
        }
        // Apply the hand-placed accents last so the general tonal pass cannot flatten them.
        addHairStrandGlints(pixels, width, height)
        addHairRimHighlights(pixels, width, height)
        addMaidFabricAccents(pixels, width, height)
    }

    /**
     * Hand-placed one-pixel strand glints for the eight 48x64 pose cells.
     * These are deliberately painted only over existing blue hair pixels:
     * no silhouette, face placement, outfit shape or pose is changed.
     */
    private fun addHairStrandGlints(pixels: IntArray, width: Int, height: Int) {
        if (width < 192 || height < 128) return
        val paths = arrayOf(
            arrayOf(intArrayOf(12,12), intArrayOf(13,13), intArrayOf(14,14), intArrayOf(15,15), intArrayOf(16,16)),
            arrayOf(intArrayOf(18,8), intArrayOf(19,9), intArrayOf(20,10), intArrayOf(21,11), intArrayOf(22,12)),
            arrayOf(intArrayOf(25,9), intArrayOf(26,10), intArrayOf(27,11), intArrayOf(28,12)),
            arrayOf(intArrayOf(10,18), intArrayOf(11,19), intArrayOf(12,20), intArrayOf(13,21))
        )
        val extraPaths = arrayOf(
            arrayOf(intArrayOf(29,8), intArrayOf(30,9), intArrayOf(31,10), intArrayOf(32,11)),
            arrayOf(intArrayOf(31,10), intArrayOf(32,11), intArrayOf(33,12)),
            arrayOf(intArrayOf(28,12), intArrayOf(29,13), intArrayOf(30,14)),
            arrayOf(intArrayOf(11,14), intArrayOf(10,15), intArrayOf(10,16)),
            arrayOf(intArrayOf(30,9), intArrayOf(31,10), intArrayOf(32,11)),
            arrayOf(intArrayOf(12,13), intArrayOf(11,14), intArrayOf(10,15)),
            arrayOf(intArrayOf(29,11), intArrayOf(30,12), intArrayOf(31,13)),
            arrayOf(intArrayOf(33,12), intArrayOf(34,13), intArrayOf(34,14))
        )
        val shifts = arrayOf(
            intArrayOf(0,0), intArrayOf(1,0), intArrayOf(0,2), intArrayOf(1,1),
            intArrayOf(0,0), intArrayOf(1,2), intArrayOf(0,0), intArrayOf(1,0)
        )
        for (frame in 0 until 8) {
            val ox = (frame % 4) * 48
            val oy = (frame / 4) * 64
            // Fine blue-violet folds in the dark maid fabric break up broad flat
            // areas while keeping the original skirt and sleeve silhouette intact.
            for (y in 33 until 51) for (x in 10 until 39) {
                val index = (oy + y) * width + ox + x
                val color = pixels[index]
                if (Color.alpha(color) < 180) continue
                val r = Color.red(color)
                val g = Color.green(color)
                val b = Color.blue(color)
                if (r !in 18..105 || g !in 18..118 || b !in 42..158 || b < r + 4) continue
                if ((x * 3 + y * 5 + frame * 7) % 13 != 0) continue
                var fabricNeighbors = 0
                for ((nx, ny) in arrayOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1)) {
                    if (nx !in 0 until 48 || ny !in 0 until 64) continue
                    val neighbor = pixels[(oy + ny) * width + ox + nx]
                    val nr = Color.red(neighbor)
                    val ng = Color.green(neighbor)
                    val nb = Color.blue(neighbor)
                    if (Color.alpha(neighbor) > 180 && nr in 18..115 && ng in 18..125 && nb in 42..165) {
                        fabricNeighbors++
                    }
                }
                if (fabricNeighbors >= 2) {
                    pixels[index] = Color.argb(Color.alpha(color),
                        (r + 9).coerceAtMost(255),
                        (g + 9).coerceAtMost(255),
                        (b + 17).coerceAtMost(255))
                }
            }
            for (path in paths + extraPaths) for (point in path) {
                val x = point[0] + shifts[frame][0]
                val y = point[1] + shifts[frame][1]
                if (x !in 0 until 48 || y !in 0 until 64) continue
                val index = (oy + y) * width + ox + x
                val color = pixels[index]
                if (Color.alpha(color) < 180) continue
                val r = Color.red(color)
                val g = Color.green(color)
                val b = Color.blue(color)
                val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                if (b > r + 15 && b > g + 6 && luma in 70f..205f) {
                    pixels[index] = Color.argb(
                        Color.alpha(color),
                        (r + 8).coerceAtMost(255),
                        (g + 16).coerceAtMost(255),
                        (b + 27).coerceAtMost(255)
                    )
                }
            }
        }
    }

    /**
     * Add a restrained cool rim to existing blue hair pixels beside darker locks.
     * This sharpens strand separation while preserving every original pixel's
     * position, alpha and silhouette.
     */
    private fun addHairRimHighlights(pixels: IntArray, width: Int, height: Int) {
        if (width < 192 || height < 128) return
        val source = pixels.copyOf()
        for (frame in 0 until 8) {
            val ox = (frame % 4) * FRAME_W
            val oy = (frame / 4) * FRAME_H
            for (y in 6 until 34) for (x in 6 until 42) {
                val index = (oy + y) * width + ox + x
                val color = source[index]
                if (Color.alpha(color) < 190) continue
                val r = Color.red(color)
                val g = Color.green(color)
                val b = Color.blue(color)
                if (b < r + 16 || b < g + 4 || b !in 90..220) continue
                if ((x * 7 + y * 11 + frame * 5) % 5 != 0) continue
                var deepLockNeighbors = 0
                for ((dx, dy) in arrayOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)) {
                    val neighbor = source[(oy + y + dy) * width + ox + x + dx]
                    if (Color.alpha(neighbor) < 180) continue
                    val nr = Color.red(neighbor)
                    val ng = Color.green(neighbor)
                    val nb = Color.blue(neighbor)
                    if (nb > nr + 10 && nb > ng + 2 && nb < b - 8) deepLockNeighbors++
                }
                if (deepLockNeighbors > 0) {
                    pixels[index] = Color.argb(Color.alpha(color),
                        (r + 1).coerceAtMost(255),
                        (g + 4).coerceAtMost(255),
                        (b + 8).coerceAtMost(255))
                }
            }
        }
    }

    /**
     * Add tiny cool highlights to the existing pale lace and apron folds.
     * Only already-opaque near-neutral fabric pixels on an edge beside the
     * dark uniform are touched; no new pixels or silhouette changes are made.
     */
    private fun addMaidFabricAccents(pixels: IntArray, width: Int, height: Int) {
        if (width < 192 || height < 128) return
        val source = pixels.copyOf()
        for (frame in 0 until 8) {
            val ox = (frame % 4) * FRAME_W
            val oy = (frame / 4) * FRAME_H
            for (y in 26 until 59) for (x in 7 until 42) {
                val index = (oy + y) * width + ox + x
                val color = source[index]
                if (Color.alpha(color) < 210) continue
                val r = Color.red(color)
                val g = Color.green(color)
                val b = Color.blue(color)
                if (r < 178 || g < 174 || b < 178) continue
                if (maxOf(r, g, b) - minOf(r, g, b) > 82) continue
                if ((x * 5 + y * 3 + frame * 7) % 17 != 0) continue
                var darkNeighbors = 0
                for ((dx, dy) in arrayOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)) {
                    val nx = x + dx
                    val ny = y + dy
                    if (nx !in 0 until FRAME_W || ny !in 0 until FRAME_H) continue
                    val neighbor = source[(oy + ny) * width + ox + nx]
                    if (Color.alpha(neighbor) < 180) continue
                    val nr = Color.red(neighbor)
                    val ng = Color.green(neighbor)
                    val nb = Color.blue(neighbor)
                    if (nr < 95 && ng < 105 && nb < 145) darkNeighbors++
                }
                if (darkNeighbors > 0) {
                    pixels[index] = Color.argb(Color.alpha(color),
                        (r + 2).coerceAtMost(255),
                        (g + 3).coerceAtMost(255),
                        (b + 6).coerceAtMost(255))
                }
            }
        }
    }

    /**
     * Pixel-preserving finish pass for both atlases. It does not redraw, reshape,
     * resize, or move any part of Rem: it gives existing clusters clearer tonal
     * separation, richer blue midtones, cleaner pale fabric, and warmer skin.
     * Deep outline pixels are deliberately left alone.
     */
    private fun polishPalette(pixels: IntArray) {
        for (i in pixels.indices) {
            val color = pixels[i]
            if (Color.alpha(color) == 0) continue
            var r = Color.red(color).toFloat()
            var g = Color.green(color).toFloat()
            var b = Color.blue(color).toFloat()
            val low = minOf(r, g, b)
            val high = maxOf(r, g, b)
            val luma = 0.2126f * r + 0.7152f * g + 0.0722f * b

            if (high >= 72f) {
                val blueHairOrCloth = b >= r + 12f && b >= g + 5f
                if (blueHairOrCloth) {
                    // Keep Rem's familiar cool palette, but separate the blue
                    // hair highlights from the navy outline a little more clearly.
                    when {
                        luma < 105f -> {
                            r *= 0.965f
                            g *= 0.975f
                            b *= 0.98f
                        }
                        luma < 185f -> {
                            r *= 0.94f
                            g *= 0.98f
                            b *= 1.17f
                        }
                        else -> {
                            g *= 1.055f
                            b *= 1.15f
                        }
                    }
                } else if (low >= 145f && high - low <= 78f) {
                    // Preserve the pale face and maid details without bleaching them.
                    r = r * 1.045f + 2f
                    g = g * 1.04f + 2f
                    b = b * 1.025f + 1f
                } else if (r > g + 10f && g > b + 3f && luma in 65f..205f) {
                    // Warm skin and small peach accents stay warm, not orange.
                    r = r * 1.045f + 1f
                    g *= 1.018f
                    b *= 0.99f
                } else {
                    // A restrained contrast lift gives the original pixel clusters
                    // cleaner separation; coordinates, alpha and silhouettes stay intact.
                    val contrast = if (luma < 130f) 0.945f else 1.055f
                    r = (r - 128f) * contrast + 128f
                    g = (g - 128f) * contrast + 128f
                    b = (b - 128f) * contrast + 128f
                }
                val adjustedLuma = 0.2126f * r + 0.7152f * g + 0.0722f * b
                val saturation = 1.035f
                r = adjustedLuma + (r - adjustedLuma) * saturation
                g = adjustedLuma + (g - adjustedLuma) * saturation
                b = adjustedLuma + (b - adjustedLuma) * saturation
            }

            pixels[i] = Color.argb(
                Color.alpha(color),
                r.toInt().coerceIn(0, 255),
                g.toInt().coerceIn(0, 255),
                b.toInt().coerceIn(0, 255)
            )
        }
    }

    /** Frames 0-3 keep one side profile; the remaining frames are activity poses. */
    fun drawMotion(canvas: Canvas, context: Context, x: Float, y: Float, frame: Int, facingLeft: Boolean = false, alpha: Int = 255) {
        val index = frame.coerceIn(0, 7)
        val image = motionBitmap(context)
        val src = frameBounds(index, motion = true)
        val dst = characterDestination(src, x, y)
        val paint = motionPaint
        paint.isFilterBitmap = true
        paint.isAntiAlias = true
        paint.alpha = alpha.coerceIn(0, 255)
        // The authored walk cutouts are side-profile sprites facing LEFT.
        // Keep them unmirrored while travelling left; mirror only for rightward
        // travel, otherwise the character visibly walks backwards.
        if (facingLeft) {
            canvas.drawBitmap(image, src, dst, paint)
        } else {
            canvas.save()
            canvas.scale(-1f, 1f, dst.centerX(), dst.centerY())
            canvas.drawBitmap(image, src, dst, paint)
            canvas.restore()
        }
        paint.alpha = 255
        paint.isFilterBitmap = false
        paint.isAntiAlias = false
    }

    private fun drawPose(canvas: Canvas, context: Context, x: Float, y: Float, pose: Int,
                         facingLeft: Boolean, alpha: Int = 255, scaleY: Float = 1f) {
        val frame = pose.coerceIn(0, 7)
        val image = bitmap(context)
        val src = frameBounds(frame, motion = false)
        val dst = characterDestination(src, x, y)
        posePaint.isFilterBitmap = true
        posePaint.isAntiAlias = true
        posePaint.alpha = alpha.coerceIn(0, 255)
        canvas.save()
        if (scaleY != 1f) {
            canvas.translate(0f, y + FRAME_H)
            canvas.scale(1f, scaleY)
            canvas.translate(0f, -(y + FRAME_H))
        }
        // Keep the new character's handedness and hair ornament orientation fixed.
        canvas.drawBitmap(image, src, dst, posePaint)
        canvas.restore()
        posePaint.alpha = 255
        posePaint.isFilterBitmap = false
        posePaint.isAntiAlias = false
    }

    /**
     * A short physical-feeling transition built around the feet: the standing
     * silhouette lowers/squashes before the seated silhouette resolves. Standing
     * reverses the action, lifting the torso before any walking begins.
     */
    fun drawTransition(canvas: Canvas, context: Context, x: Float, y: Float,
                       fromPose: Int, toPose: Int, progress: Float,
                       sittingDown: Boolean, facingLeft: Boolean = false) {
        val t = progress.coerceIn(0f, 1f)
        val eased = t * t * (3f - 2f * t)
        if (sittingDown) {
            // Keep the standing pose solid while the body lowers; only blend to
            // the seated pose near the end. This avoids the old early "dissolve".
            val lower = 4.5f * eased
            val squash = 1f - 0.16f * eased
            val standFade = ((eased - 0.56f) / 0.30f).coerceIn(0f, 1f)
            val standAlpha = (255f * (1f - standFade)).toInt()
            drawPose(canvas, context, x, y + lower, fromPose, facingLeft, standAlpha, squash)
            val seatFade = ((eased - 0.58f) / 0.42f).coerceIn(0f, 1f)
            val seatAlpha = (255f * seatFade).toInt()
            if (seatAlpha > 0) drawPose(canvas, context, x, y + 1.5f * eased, toPose, facingLeft, seatAlpha)
        } else {
            // On standing, the torso rises first; the seated silhouette remains
            // visible briefly so the character does not pop upright in one frame.
            val seatFade = (1f - (eased / 0.42f).coerceIn(0f, 1f))
            val seatAlpha = (255f * seatFade).toInt()
            if (seatAlpha > 0) drawPose(canvas, context, x, y + 1.5f * (1f - eased), fromPose, facingLeft, seatAlpha)
            val rise = ((eased - 0.20f) / 0.80f).coerceIn(0f, 1f)
            val standAlpha = (255f * rise).toInt()
            if (standAlpha > 0) drawPose(canvas, context, x, y - 4.5f * (1f - rise), toPose, facingLeft, standAlpha)
        }
    }

    private fun pixel(canvas: Canvas, x: Float, y: Float, w: Float, h: Float, color: Int) {
        pixelPaint.color = color
        canvas.drawRect(x, y, x + w, y + h, pixelPaint)
    }

    private fun snackCookieBitmap(context: Context): Bitmap = cachedSnackCookieBitmap ?: synchronized(this) {
        cachedSnackCookieBitmap ?: run {
            val encoded = context.resources.openRawResource(R.raw.snack_cookies)
                .bufferedReader().use { it.readText() }
            val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: error("Unable to decode snack cookie sprite")
            decoded.also { cachedSnackCookieBitmap = it }
        }
    }

    private fun snackBowlBitmap(context: Context): Bitmap = cachedSnackBowlBitmap ?: synchronized(this) {
        cachedSnackBowlBitmap ?: run {
            val encoded = context.resources.openRawResource(R.raw.snack_bowl)
                .bufferedReader().use { it.readText() }
            val bytes = android.util.Base64.decode(encoded, android.util.Base64.DEFAULT)
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: error("Unable to decode snack bowl sprite")
            decoded.also { cachedSnackBowlBitmap = it }
        }
    }

    /** Phone break: the small accessories are composed in the character's own pixel grid. */
    fun drawPhoneListening(canvas: Canvas, context: Context, x: Float, y: Float, pose: Int, sway: Float, now: Long) {
        canvas.save()
        canvas.translate(0f, sway)
        drawPose(canvas, context, x, y, pose, false)

        val outline = Color.rgb(28, 29, 57)
        val navy = Color.rgb(48, 65, 112)
        val blue = Color.rgb(76, 151, 194)
        val glint = Color.rgb(163, 221, 239)
        // Headband follows the crown; ear pads sit outside the hair silhouette.
        canvas.save()
        pixel(canvas, x + 17f, y + 4f, 14f, 2f, outline)
        pixel(canvas, x + 19f, y + 4f, 10f, 1f, blue)
        pixel(canvas, x + 14f, y + 7f, 3f, 8f, outline)
        pixel(canvas, x + 31f, y + 7f, 3f, 8f, outline)
        pixel(canvas, x + 13f, y + 13f, 4f, 7f, navy)
        pixel(canvas, x + 32f, y + 13f, 4f, 7f, navy)
        pixel(canvas, x + 14f, y + 14f, 2f, 4f, blue)
        pixel(canvas, x + 33f, y + 14f, 2f, 4f, blue)
        pixel(canvas, x + 14f, y + 14f, 1f, 1f, glint)
        pixel(canvas, x + 33f, y + 14f, 1f, 1f, glint)
        canvas.restore()

        // A small rounded phone with a layered metal rim and a readable music screen.
        val caseSide = Color.rgb(36, 43, 76)
        val caseEdge = Color.rgb(105, 129, 166)
        val screen = Color.rgb(22, 52, 91)
        val screenMid = Color.rgb(39, 91, 137)
        val screenLight = Color.rgb(78, 159, 196)
        pixel(canvas, x + 20f, y + 37f, 8f, 1f, outline)
        pixel(canvas, x + 19f, y + 38f, 10f, 11f, outline)
        pixel(canvas, x + 20f, y + 49f, 8f, 1f, outline)
        pixel(canvas, x + 20f, y + 38f, 1f, 10f, caseEdge)
        pixel(canvas, x + 21f, y + 38f, 7f, 10f, caseSide)
        pixel(canvas, x + 21f, y + 39f, 7f, 8f, screen)
        pixel(canvas, x + 22f, y + 39f, 5f, 1f, Color.rgb(48, 69, 108))
        pixel(canvas, x + 23f, y + 39f, 2f, 1f, glint)
        // Album tile and a compact equalizer make the display read as music playback.
        pixel(canvas, x + 23f, y + 41f, 3f, 3f, screenMid)
        pixel(canvas, x + 24f, y + 41f, 1f, 1f, Color.rgb(177, 201, 230))
        pixel(canvas, x + 23f, y + 42f, 2f, 1f, screenLight)
        val beat = now / 210L
        for (i in 0..2) {
            val height = 1 + ((beat + i) % 3L).toInt()
            pixel(canvas, x + 22f + i * 2f, y + 47f - height,
                1f, height.toFloat(),
                if (i == 1) Color.rgb(123, 194, 215) else Color.rgb(91, 174, 206))
        }
        pixel(canvas, x + 23f, y + 48f, 3f, 1f, Color.rgb(188, 208, 222))
        // Fingers overlap the case edges so it reads as held, not floating.
        pixel(canvas, x + 18f, y + 42f, 2f, 3f, Color.rgb(244, 194, 181))
        pixel(canvas, x + 28f, y + 42f, 2f, 3f, Color.rgb(244, 194, 181))
        canvas.restore()
    }

    /** The new high-resolution seated pose already contains its book and hands. */
    fun drawReading(canvas: Canvas, context: Context, x: Float, y: Float, pose: Int) {
        drawPose(canvas, context, x, y, pose, false)
    }

    /** Handheld game break, separate from the phone/music activity and reading props. */
    fun drawHandheldGame(canvas: Canvas, context: Context, x: Float, y: Float, pose: Int, now: Long) {
        drawPose(canvas, context, x, y, pose, false)
        val outline = Color.rgb(31, 31, 57)
        val shell = Color.rgb(80, 91, 137)
        val edge = Color.rgb(145, 165, 196)
        val screen = Color.rgb(22, 43, 82)
        val pulse = (now / 340L) % 4L
        // Smaller rounded handheld with distinct grips, screen, d-pad and buttons.
        pixel(canvas, x + 17f, y + 39f, 16f, 1f, outline)
        pixel(canvas, x + 15f, y + 40f, 20f, 6f, outline)
        pixel(canvas, x + 16f, y + 45f, 3f, 2f, outline)
        pixel(canvas, x + 31f, y + 45f, 3f, 2f, outline)
        pixel(canvas, x + 18f, y + 41f, 14f, 4f, shell)
        pixel(canvas, x + 20f, y + 41f, 9f, 4f, edge)
        pixel(canvas, x + 21f, y + 42f, 7f, 2f, screen)
        // Tiny platform scene moves only inside the display.
        canvas.save()
        canvas.clipRect(x + 21f, y + 42f, x + 28f, y + 44f)
        pixel(canvas, x + 21f + (pulse % 3L).toFloat(), y + 43f, 2f, 1f,
            Color.rgb(104, 190, 211))
        pixel(canvas, x + 25f, y + 42f, 1f, 1f, Color.rgb(250, 210, 135))
        canvas.restore()
        // Left-hand d-pad and two bright action buttons on the right grip.
        pixel(canvas, x + 17f, y + 41f, 1f, 4f, outline)
        pixel(canvas, x + 16f, y + 42f, 3f, 1f, outline)
        pixel(canvas, x + 31f, y + 41f, 1f, 1f, Color.rgb(230, 129, 158))
        pixel(canvas, x + 33f, y + 43f, 1f, 1f, Color.rgb(126, 185, 224))
        pixel(canvas, x + 19f, y + 46f, 2f, 1f, Color.rgb(52, 62, 100))
        pixel(canvas, x + 30f, y + 46f, 2f, 1f, Color.rgb(52, 62, 100))
    }

    /** Desk gaming: monitor graphics sit behind Rem; the controller stays in her hands. */
    fun drawDeskGaming(canvas: Canvas, context: Context, x: Float, y: Float, now: Long) {
        val phase = ((now / 300L) % 8L).toInt()
        val playerX = x + 29f + (phase % 6) * 3f

        // Draw the animated game screen first, so it can never paint over Rem's hair.
        canvas.save()
        canvas.clipRect(x + 24f, y - 17f, x + 72f, y + 7f)
        pixel(canvas, x + 27f, y - 13f, 38f, 19f, Color.argb(12, 111, 203, 255))
        pixel(canvas, playerX, y - 7f - (phase % 2), 2f, 2f,
            Color.argb(165, 165, 224, 255))
        pixel(canvas, x + 43f, y - 2f, 3f, 1f, Color.argb(105, 242, 174, 135))
        pixel(canvas, x + 56f, y - 12f + (phase % 3), 1f, 1f,
            Color.argb(130, 255, 215, 164))
        if (phase % 4 == 0) pixel(canvas, x + 64f, y + 2f, 2f, 1f,
            Color.argb(95, 125, 219, 194))
        canvas.restore()

        // Rem is foreground over the monitor. Only the handheld controller is
        // layered on top of her lap, exactly where her hands meet.
        drawPose(canvas, context, x, y, 4, false)
        val outline = Color.rgb(31, 32, 58)
        val shell = Color.rgb(93, 106, 151)
        val edge = Color.rgb(161, 179, 207)
        val button = Color.rgb(232, 150, 171)
        // Compact rounded body and two short grips, not a bar across her stomach.
        pixel(canvas, x + 21f, y + 42f, 7f, 1f, outline)
        pixel(canvas, x + 19f, y + 43f, 11f, 2f, outline)
        pixel(canvas, x + 20f, y + 45f, 3f, 1f, outline)
        pixel(canvas, x + 26f, y + 45f, 3f, 1f, outline)
        pixel(canvas, x + 21f, y + 46f, 7f, 1f, outline)
        pixel(canvas, x + 21f, y + 43f, 7f, 1f, edge)
        pixel(canvas, x + 21f, y + 44f, 7f, 1f, shell)
        // D-pad on the left and responsive buttons on the right.
        pixel(canvas, x + 21f, y + 43f, 1f, 3f, outline)
        pixel(canvas, x + 20f, y + 44f, 3f, 1f, outline)
        pixel(canvas, x + 27f, y + 43f, 1f, 1f,
            if (phase in 1..3) Color.rgb(255, 190, 192) else button)
        pixel(canvas, x + 29f, y + 44f, 1f, 1f,
            if (phase in 5..7) Color.rgb(154, 220, 239) else Color.rgb(129, 194, 225))
        pixel(canvas, x + 27f, y + 45f, 1f, 1f, Color.rgb(143, 222, 193))
        pixel(canvas, x + 29f, y + 43f, 1f, 1f, Color.rgb(239, 202, 132))
    }

    /** Quiet sketchbook break: paper and pencil stay tucked into Rem's lap and hand. */
    fun drawSketching(canvas: Canvas, context: Context, x: Float, y: Float, now: Long) {
        drawPose(canvas, context, x, y, 2, false)
        val ink = Color.rgb(67, 63, 91)
        val paper = Color.rgb(239, 226, 205)
        val pageLight = Color.rgb(255, 242, 219)
        val pageShade = Color.rgb(190, 166, 157)
        val cover = Color.rgb(76, 82, 125)
        // A small open notebook rests against the skirt, not in empty room space.
        pixel(canvas, x + 17f, y + 42f, 15f, 1f, ink)
        pixel(canvas, x + 16f, y + 43f, 17f, 5f, ink)
        pixel(canvas, x + 18f, y + 44f, 6f, 3f, paper)
        pixel(canvas, x + 25f, y + 44f, 6f, 3f, pageLight)
        pixel(canvas, x + 24f, y + 43f, 1f, 5f, pageShade)
        pixel(canvas, x + 18f, y + 48f, 13f, 1f, cover)
        // The pencil is short and angled into the right hand; its tip moves over
        // a tiny drawing in two deliberate strokes every few seconds.
        val stroke = ((now / 1_100L) % 4L).toInt()
        val pencilX = x + 27f + (stroke % 2)
        val pencilY = y + 40f + (stroke / 2)
        pixel(canvas, pencilX, pencilY, 1f, 4f, Color.rgb(221, 170, 105))
        pixel(canvas, pencilX, pencilY, 1f, 1f, Color.rgb(91, 73, 83))
        pixel(canvas, pencilX, pencilY + 3f, 1f, 1f, Color.rgb(226, 205, 176))
        // A small changing flower/star doodle gives the page a readable purpose.
        pixel(canvas, x + 20f, y + 45f, 1f, 1f, Color.rgb(177, 123, 151))
        pixel(canvas, x + 21f, y + 46f, 1f, 1f, Color.rgb(177, 123, 151))
        pixel(canvas, x + 22f, y + 45f, 1f, 1f, Color.rgb(177, 123, 151))
        pixel(canvas, x + 21f, y + 44f, 1f, 1f, Color.rgb(177, 123, 151))
        if (stroke % 2 == 0) {
            pixel(canvas, x + 27f, y + 45f, 2f, 1f, Color.rgb(154, 171, 194))
        } else {
            pixel(canvas, x + 27f, y + 46f, 2f, 1f, Color.rgb(154, 171, 194))
        }
    }

    /** Tea pause: a cup rests on the desk, then Rem raises it for a sip. */
    fun drawTeaBreak(canvas: Canvas, context: Context, x: Float, y: Float, sipBlend: Float, now: Long) {
        val blend = sipBlend.coerceIn(0f, 1f)
        val poseBlend = ((blend - 0.28f) / 0.38f).coerceIn(0f, 1f)
        val restAlpha = (255f * (1f - poseBlend)).toInt()
        val sipAlpha = (255f * poseBlend).toInt()
        if (restAlpha > 0) drawPose(canvas, context, x, y, 2, false, restAlpha)
        if (sipAlpha > 0) drawMotion(canvas, context, x, y, 6, false, sipAlpha)

        // The small cup travels from the clear right edge of the desktop to
        // Rem's hand. As the authored high-resolution sip pose fades in, the
        // separate cup fades out so the two never appear as duplicate cups.
        val cupX = x + 66f - 52f * blend
        val cupY = y - 9f + 25f * blend
        if (blend < 0.56f) {
            val propAlpha = ((0.56f - blend) / 0.56f * 255f).toInt().coerceIn(0, 255)
            val bounds = RectF(cupX - 2f, cupY - 12f, cupX + 11f, cupY + 9f)
            val save = canvas.saveLayerAlpha(bounds, propAlpha)
            if (blend < 0.08f) {
                pixel(canvas, cupX - 1f, cupY + 7f, 10f, 1f,
                    Color.rgb(102, 83, 112))
            }
            // Ceramic cup with dark rim, tea surface, pale body and a small handle.
            pixel(canvas, cupX, cupY, 7f, 1f, Color.rgb(58, 43, 69))
            pixel(canvas, cupX + 1f, cupY + 1f, 5f, 1f, Color.rgb(183, 123, 111))
            pixel(canvas, cupX + 1f, cupY + 2f, 5f, 4f, Color.rgb(226, 211, 199))
            pixel(canvas, cupX + 2f, cupY + 2f, 3f, 1f, Color.rgb(174, 104, 76))
            pixel(canvas, cupX + 6f, cupY + 2f, 2f, 2f, Color.rgb(226, 211, 199))
            pixel(canvas, cupX + 2f, cupY + 6f, 3f, 1f, Color.rgb(115, 91, 112))

            // Three soft steam wisps remain visible on the warm desktop tea.
            val fade = (1f - blend / 0.56f).coerceIn(0f, 1f)
            val steamAlpha = (188f * fade).toInt().coerceIn(0, 188)
            val phase = now / 260L
            val driftA = ((phase % 5L) - 2L).toFloat()
            val driftB = (((phase + 2L) % 5L) - 2L).toFloat()
            val driftC = (((phase + 4L) % 5L) - 2L).toFloat()
            val steam = Color.argb(steamAlpha, 239, 230, 226)
            val softSteam = Color.argb((steamAlpha * 0.72f).toInt(), 205, 211, 230)
            pixel(canvas, cupX + 1f + driftA * 0.35f, cupY - 2f, 1f, 2f, steam)
            pixel(canvas, cupX + driftA * 0.55f, cupY - 4f, 2f, 1f, softSteam)
            pixel(canvas, cupX + 1f + driftA, cupY - 6f, 1f, 2f, steam)
            if (phase % 4L != 0L) {
                pixel(canvas, cupX + 4f + driftB * 0.35f, cupY - 2f, 1f, 2f, softSteam)
                pixel(canvas, cupX + 5f + driftB * 0.55f, cupY - 4f, 1f, 2f, steam)
                pixel(canvas, cupX + 4f + driftB, cupY - 7f, 1f, 1f, softSteam)
            }
            if (phase % 6L < 4L) {
                pixel(canvas, cupX + 2f + driftC, cupY - 8f, 1f, 2f,
                    Color.argb((steamAlpha * 0.48f).toInt(), 214, 218, 232))
            }
            canvas.restoreToCount(save)
        }
    }

    /** Window cigarette and ember are anchored to the raised-hand area of the sill pose. */
    fun drawWindowSmoking(canvas: Canvas, context: Context, x: Float, y: Float, now: Long) {
        // Reuse the existing raised-hand motion frame so the cigarette sits in
        // a real hand-to-mouth pose instead of being pasted beside a resting arm.
        drawMotion(canvas, context, x, y, 7, false)
        val phase = now % 7_200L
        val ember = if (phase < 1_100L) Color.rgb(255, 183, 104) else Color.rgb(205, 91, 83)
        // The cigarette remains tucked into the raised fingers; the ember brightens
        // during the inhale, then settles to a dim red between puffs.
        pixel(canvas, x + 27f, y + 27f, 3f, 1f, Color.rgb(240, 228, 205))
        pixel(canvas, x + 29f, y + 26f, 1f, 2f, ember)
        if (phase < 1_100L) {
            // A short wisp rises from the lit tip while she inhales.
            pixel(canvas, x + 30f, y + 23f, 1f, 2f, Color.argb(150, 220, 218, 224))
            pixel(canvas, x + 31f, y + 20f, 1f, 2f, Color.argb(95, 205, 206, 220))
        } else if (phase in 2_500L..4_700L) {
            // Exhale: a tiny staggered plume starts at the mouth and drifts upward,
            // breaking into separate soft pixels rather than a detached smoke cloud.
            val puff = ((phase - 2_500L) / 180L).toInt()
            val drift = (puff % 3) - 1
            val fade = (150 - puff * 10).coerceIn(55, 150)
            pixel(canvas, x + 25f + drift, y + 21f, 1f, 1f,
                Color.argb(fade, 213, 215, 226))
            if (puff >= 2) {
                pixel(canvas, x + 24f + drift, y + 18f, 1f, 2f,
                    Color.argb((fade * 0.72f).toInt(), 205, 208, 222))
            }
            if (puff >= 4) {
                pixel(canvas, x + 26f + drift, y + 16f, 1f, 1f,
                    Color.argb((fade * 0.54f).toInt(), 198, 202, 220))
            }
            if (puff >= 6) {
                pixel(canvas, x + 23f + drift, y + 14f, 1f, 1f,
                    Color.argb((fade * 0.38f).toInt(), 198, 202, 220))
            }
            if (puff >= 8) {
                pixel(canvas, x + 25f + drift, y + 12f, 1f, 1f,
                    Color.argb((fade * 0.24f).toInt(), 190, 196, 216))
            }
        }
    }

    /** Small snack break: the hand reaches into the bowl, lifts a bite, pauses, then returns. */
    fun drawSnackBreak(canvas: Canvas, context: Context, x: Float, y: Float, pose: Int, elapsedMs: Long) {
        drawPose(canvas, context, x, y, pose, false)
        propPaint.alpha = 255
        canvas.drawBitmap(
            snackBowlBitmap(context), null,
            RectF(x + 23f, y + 43f, x + 31f, y + 49f), propPaint
        )

        val cookiePaint = propPaint
        val cycle = ((elapsedMs.coerceAtLeast(0L) % 7_200L).toFloat() / 7_200f)
        // Reach to the bowl, lift to the mouth, pause for a bite, then lower the hand.
        val reach = when {
            cycle < 0.20f -> smoothSnack(cycle / 0.20f)
            cycle < 0.42f -> 1f
            cycle < 0.52f -> 1f
            cycle < 0.82f -> 1f - smoothSnack((cycle - 0.52f) / 0.30f)
            else -> 0f
        }
        val eating = cycle in 0.42f..0.52f
        val handX = x + 27f - reach * 1.2f
        val handY = y + 43f - reach * 17f

        // The sleeve is drawn as a connected, stepped path from shoulder to elbow
        // and wrist. It moves with the hand instead of appearing as a detached blob.
        if (reach > 0.04f) {
            val sleeve = Color.rgb(177, 198, 226)
            val sleeveShade = Color.rgb(93, 119, 164)
            val skin = Color.rgb(244, 194, 181)
            val shoulderX = x + 28f
            val shoulderY = y + 33f
            val elbowX = x + 31f - reach * 2f
            val elbowY = y + 37f - reach * 5f
            for (step in 0..5) {
                val t = step / 5f
                val px = shoulderX + (elbowX - shoulderX) * t
                val py = shoulderY + (elbowY - shoulderY) * t
                pixel(canvas, px, py, 2f, 2f, if (step < 2) sleeveShade else sleeve)
            }
            for (step in 0..5) {
                val t = step / 5f
                val px = elbowX + (handX - elbowX) * t
                val py = elbowY + (handY - elbowY) * t
                pixel(canvas, px, py, 2f, 2f, sleeve)
            }
            // Small warm hand sits directly against the biscuit.
            pixel(canvas, handX + 1f, handY + 1f, 3f, 3f, skin)
            pixel(canvas, handX + 2f, handY, 2f, 2f, Color.rgb(255, 211, 192))
        }

        // Cookie is visible in the bowl at rest, held in front of her mouth while
        // lifting, and briefly hidden during the bite. No free-floating crumb.
        if (!eating) {
            val cookieX = if (reach < 0.04f) x + 24f else handX + 1f
            val cookieY = if (reach < 0.04f) y + 43f else handY - 1f
            canvas.drawBitmap(
                snackCookieBitmap(context), null,
                RectF(cookieX, cookieY, cookieX + 5f, cookieY + 5f), cookiePaint
            )
        } else {
            // Tiny two-frame chew cue, kept close to the mouth and within the face silhouette.
            val chew = ((elapsedMs / 120L) % 2L).toInt()
            pixel(canvas, x + 26f, y + 26f + chew, 1f, 1f, Color.rgb(244, 194, 181))
        }
    }

    private fun smoothSnack(value: Float): Float {
        val t = value.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /** Subtle eye sparkle positioned relative to the fitted high-resolution silhouette. */
    fun drawEyeCatchlight(canvas: Canvas, x: Float, y: Float, pose: Int, now: Long) {
        val src = cachedPoseBounds?.get(pose.coerceIn(0, 7)) ?: return
        val dst = characterDestination(src, x, y)
        val eyeX = dst.left + dst.width() * 0.63f
        val eyeY = dst.top + dst.height() * 0.19f
        val pulse = ((kotlin.math.sin(now / 900.0) + 1.0) * 0.5).toFloat()
        val alpha = (30f + pulse * 45f).toInt()
        pixel(canvas, eyeX, eyeY, 1.2f, 1.2f, Color.argb(alpha, 218, 237, 255))
    }

    /** A brief eyelid line follows the same eye anchor without painting across the fringe. */
    fun drawBlink(canvas: Canvas, x: Float, y: Float, pose: Int) {
        val src = cachedPoseBounds?.get(pose.coerceIn(0, 7)) ?: return
        val dst = characterDestination(src, x, y)
        val eyeX = dst.left + dst.width() * 0.63f
        val eyeY = dst.top + dst.height() * 0.19f
        pixel(canvas, eyeX - 1f, eyeY, 3f, 1.2f, Color.rgb(80, 105, 154))
    }

    /** Barely perceptible breathing keeps settled poses alive without changing the model. */
    fun drawBreathing(canvas: Canvas, context: Context, x: Float, y: Float, pose: Int,
                      facingLeft: Boolean, now: Long) {
        val phase = kotlin.math.sin(now / 930.0).toFloat()
        val scale = 1f + phase * 0.0045f
        val lift = phase * 0.28f
        canvas.save()
        canvas.translate(0f, lift)
        canvas.scale(1f, scale, x + FRAME_W / 2f, y + FRAME_H - 3f)
        drawPose(canvas, context, x, y, pose, facingLeft)
        canvas.restore()
    }

    fun draw(canvas: Canvas, context: Context, x: Float, y: Float, pose: Int = 0, alternateWalkStep: Boolean = false, facingLeft: Boolean = false) {
        drawPose(canvas, context, x, y, pose, facingLeft)
    }
}
