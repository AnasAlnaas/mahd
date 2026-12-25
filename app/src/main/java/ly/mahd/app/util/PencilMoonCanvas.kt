package ly.mahd.app.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.abs

private val picture = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

/**
 * A small pencil moon on an Android canvas (pictures to share, notifications), lit from the right by the share [lit], or
 * from the left when it is [waning]. [moon] and [ring] are the notebook's own drawings (see theme/Notebook.kt), [ring]
 * reaching [reach] times the moon's size.
 */
internal fun Canvas.drawPencilMoon(moon: Bitmap, ring: Bitmap, x: Float, y: Float, size: Float, lit: Float, waning: Boolean = false, reach: Float = 1.166f) {
    drawMoonPart(moon, x, y, size, lit, waning)
    drawBitmap(ring, null, square(x, y, size * reach), picture)
}

private fun square(x: Float, y: Float, side: Float) = RectF(x - side / 2, y - side / 2, x + side / 2, y + side / 2)

/** The part of the drawing [moon] that is lit (see [drawPencilMoon]). The dark part is the same with the other side lit. */
internal fun Canvas.drawMoonPart(moon: Bitmap, x: Float, y: Float, size: Float, lit: Float, waning: Boolean, alpha: Float = 1f) {
    val r = size / 2
    val edge = (1 - 2 * lit) * r // how far right of the middle the light ends
    val shape = Path().apply {
        moveTo(x, y - r * 1.05f)
        arcTo(square(x, y, size * 1.05f), -90f, 180f)
        // The ellipse of the light's edge, back up to the top.
        arcTo(RectF(x - abs(edge), y - r * 1.05f, x + abs(edge), y + r * 1.05f), 90f, if (edge >= 0) -180f else 180f)
        close()
        if (waning) transform(Matrix().apply { setScale(-1f, 1f, x, y) })
    }
    save()
    clipPath(shape)
    drawBitmap(moon, null, square(x, y, size), if (alpha == 1f) picture else Paint(picture).apply { this.alpha = (alpha * 255).toInt() })
    restore()
}
