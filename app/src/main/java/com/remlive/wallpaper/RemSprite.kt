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
    private const val DATA = "iVBORw0KGgoAAAANSUhEUgAAAGAAAAAoCAYAAAABk/85AAAEBklEQVR42u1aXUgUURT+JofMDKlMEjUr0IhysUhNjP42Q9NABZMIQZHIoIwklkAfVKIgfCisBzdCLEOjkAzK1lqFjP42hUyN/MOwlMSMKPyDbHrQ2XZ3ZndnZu+M6+x+L87cc2e+c+4597v3zgp44YUngxL7gPHbBJOwkua1vfr5BwCQGOxPyeWw2vgFdbzYOcYAQFHUGkEvvdT1HQBQrAkiMhBq5hfk4OT0DCPF8eXLfIkMgJr5aUfG2MstZuLRWe671vo49ot9/t15raSB8AR+WogjV/p+ObTrS6vRcusMtDkVXCfjdrhcgWrmp5xlMD1Fw2lvaOy0uh81tSO/NJfTL6vwAqct0lhBialAtfM7nAGjpnboTe3mez4Se2ho7ETW/HXoo3IMH9aJrjxP4F+ixF5XSvCewk87WjxGLbLvDPrSamLa60n8tBQH01M0HB3kw7GD6VbTmRTUxO80AfZ0z5Th+/8mI4Fjj3swQyRYtfOLWgOKfHtxu7oRhZEB2Kzvt7Jt1vdjKjyG004SauSXJEHbi+8KarfawqVoODopFWriV2QX5AWpGdA8iE8RPrymT/kRQPOguR8QQt5bFfKLS8CBjZyme2VVyCrJ49oJLYJq53dZgszkC4TFzu8wASQ+ZLkCT+AXJUFT4TEAAL+hNqd9JmtTgZQ6SU75LeGfvnsfzn2VfJ4WYPdZto+fTWk1GdqwIT4KQ/XSB0uO+GlnA9FkaLMIAjAUaM1B8sFQACRfa0Fg9jkiFWLJbzvIckOJ+CWdAwwFWoz8mOC0h6z2Jz4IbLW/mwkT/ewzmRJDMn5azgqyrJ6k5Bgi7zxRfsd8fUOXbWU7PTYLALge5GM+uSo5Y/jir82NAwCEdlchpzIPqMxjACAsKJCSPQGWIHUKXYwwnD06f/UUyVfnTstfx8aZsKBAihYqAeZFRqR0sFj/RsRi99fXrs226i3BVr4tPr/pclkCpcY/LEWC2B+R95Q/YRaiYqi6WgDAulANMlvnT5pfS+Z8e/sYAHg12FKHY3emAgB+RySJ5lcyfsW+BQ3V66iheh2ldDJfZ6xA7PRSBA/0IHigx23kSNAa0Ko7RCHtpegqMBRoAQd7ZRKQY8clV/ys7kvaBVGbdlEAsDU6kWGnvxBEHSlBd4eReMWz0qKYHMocP+3Owdui634Zb/uI6YMi/HLET2MRoKb+JICTdncgq8IdnzFqMuf+7os/5XaxCU5Ad4eRYnqt9ZCdniy4dqNq9vJyxS84AZPTM8wUTxv7D6jO7FLwZbjTbRIgV/xuL0HjUx+hid6v2lOy9zfhBYYgeYjcstulE2HfxxeiZChu23HGcgaQxEDPK9GSKGf8bilBpvc3KU+ZAV4J8sKz8Q+OoE+HHLqF8QAAAABJRU5ErkJggg=="
    private val bitmap: Bitmap by lazy {
        val bytes = Base64.decode(DATA, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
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
