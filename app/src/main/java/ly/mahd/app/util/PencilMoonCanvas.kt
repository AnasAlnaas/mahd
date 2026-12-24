package ly.mahd.app.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.math.abs

private val picture = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

/**
 * A small pencil moon on an Android canvas (pictures to share, notifications), lit from the right by the share [lit].
 * [moon] and [ring] are the notebook's own drawings (see theme/Notebook.kt).
 */
internal fun Canvas.drawPencilMoon(moon: Bitmap, ring: Bitmap, x: Float, y: Float, size: Float, lit: Float) {
    fun square(side: Float) = RectF(x - side / 2, y - side / 2, x + side / 2, y + side / 2)
    val r = size / 2
    val edge = (1 - 2 * lit) * r // how far right of the middle the light ends
    val shape = Path().apply {
        moveTo(x, y - r * 1.05f)
        arcTo(square(size * 1.05f), -90f, 180f)
        // The ellipse of the light's edge, back up to the top.
        arcTo(RectF(x - abs(edge), y - r * 1.05f, x + abs(edge), y + r * 1.05f), 90f, if (edge >= 0) -180f else 180f)
        close()
    }
    save()
    clipPath(shape)
    drawBitmap(moon, null, square(size), picture)
    restore()
    drawBitmap(ring, null, square(size * 1.166f), picture)
}
