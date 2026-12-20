package com.remlive.wallpaper

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.util.Base64

/**
 * Hand-authored 3-pose pixel sprite sheet: standing, gaming, and alternate standing.
 * Filtering stays disabled so the pixel edges remain crisp at wallpaper scale.
 */
internal object RemSprite {
    private const val DATA = "iVBORw0KGgoAAAANSUhEUgAAAGAAAAAoCAYAAAABk/85AAAD1klEQVR42u1aXUgUURg9owNmhvQnhZYVaEi5WKQmRn+boa1BCuZDCEVECqUgsQT6oBIF4UNgvWxEWIZGIRmUrbQKGZmtCpk/mBrGlpJYEYV/kU0P62y7O7O7M7N3ZtfZPbC4c787c+6597vn3jsrEEQQgQxK7A2mL9NM+kqaN9bx4w8AIGN9BCVXg9XGL6ji5b4pBgDKEtcKeuiV/q8AgHJNFJGOUDO/oAbOzM0zUhq+fFkYkQ5QMz/tLphytc1GPLnAfda6UPftYu/vuqiV1BGBwE8Laci1kZ9u44bKWrTdKYH2ZA23kam7vM5ANfNTnkYwR6fhlDc19zlcT5p7UFh5ilMvv/QSpyzeVEOJyUC187udAZPmHhjMPbZrPhJXaGruQ/7i95gn1Rg/qhedeYHAH6LEXleK+EDhp90tHpN2o+8JhspaYt4bSPy0lAbm6DQcH+TDicM5DtOZFNTE73EAXPmeOTfs/0VuOiee+mieiFi184taA8rChnG3thml8ZFIMIw6xBIMo5iNTeaUk4Qa+SVZ0M7y+4LKHbZwOg3HJ6VCTfyK7IKCIDUDWscwFBfKGxoqjANax2z1gGjyrVUhv7gBOLSFU/Sg6jbyK05z44QWQbXze21BNnIfYanzux0AEi+yvEEg8IuyoNnYZABAuKXbY52Z+mxA1yCpUeEh/NN3/2PrW8kXxyJd3svWCXdKrRZjNzanJcLSKL2z5NBPe+qIFmO3nQjAWKy1ieSDsRjIut6GNQUXiGSIPb9zJ8sNJfRLOgcYi7WY+D7NKY9eHUG8E9hs75rfIPre5zINDEn9tJwZZJ89mVnJRJ55tvqe7ftNfYFD7PzUAgDgRlSo7eSq5IyRol+xgxipU+hShSv9tFALsC0yIq2DxaZOEYvd3zCXMeestweb+c742NnvtQXKpZ93ANgfkfdVP2N8kS1UQz0AYGOMBnntiyfNzxXWtr15CgC8Hmzvwym7swEAv+IyRfMrqZ9WqlMtjXrKF4P5OncFShp+49O49f29xUcW5Eq/2zWgXX9EUqcZi7WyC4peHcH7IQkl9HucAdTWPRQAbE/KYNjpLwSJxysw0GsinvWstShmhzLrp/1ZvDP6H1bxlk+Y3ynCL4d+GksAdY1FAIpc7kBWxbo/Y9TlWf8eSDvnd9oED8BAr4lihl8xfNOTBTduUs0+Xi79ggdgZm6emeUpY/8B1VNcCtidiz9ALv1+b0HfZgehSTqo2hNy8DdhH0OQPcRv2+vViXBk8KUoG0rdcYaxnwEk8eF9h2hLlFO/X1qQ+e0tKlBmQNCCgghs/AOB3DrxkaMT3QAAAABJRU5ErkJggg=="
    private val bitmap: Bitmap by lazy {
        val bytes = Base64.decode(DATA, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size).apply {
            isFilterBitmap = false
        }
    }

    fun draw(canvas: Canvas, x: Float, y: Float, pose: Int = 0) {
        val frame = pose.coerceIn(0, 2)
        val src = Rect(frame * 32, 0, (frame + 1) * 32, 40)
        val dst = RectF(x, y, x + 32f, y + 40f)
        val paint = android.graphics.Paint().apply {
            isFilterBitmap = false
            isAntiAlias = false
        }
        canvas.drawBitmap(bitmap, src, dst, paint)
    }
}
