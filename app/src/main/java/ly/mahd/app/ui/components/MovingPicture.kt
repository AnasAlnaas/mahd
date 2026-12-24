package ly.mahd.app.ui.components

import android.graphics.Paint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import ly.mahd.app.ui.theme.AppMotion

/**
 * A gentle movement for an exercise drawn in one pose only: the picture is bent a little, over and over, the way the
 * exercise's own steps say. [shift] tells how far a point of the picture moves (x and y from 0 to 1, from its top left)
 * at a [turn] of the movement, 0 to 2π in [millis]. The bends are small: they never show a pose the drawing does not.
 */
class PictureMotion(val millis: Long, val shift: (x: Float, y: Float, turn: Float) -> Offset)

private const val BREATH_MS = 6000L

/** Out and back within one turn, from 0 to 1 to 0. */
private fun swing(turn: Float) = (1 - cos(turn)) / 2

/** 0 at [from], 1 at [to] (either way round), easing in between. */
private fun ramp(v: Float, from: Float, to: Float): Float {
    val t = ((v - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}

/** 1 at ([cx], [cy]), fading out over [rx] and [ry]. */
private fun near(x: Float, y: Float, cx: Float, cy: Float, rx: Float, ry: Float): Float =
    exp(-((x - cx) / rx).pow(2) - ((y - cy) / ry).pow(2))

/** The chest and belly around ([cx], [cy]) fill and empty, and the shoulders rise with them. */
private fun breath(cx: Float, cy: Float, rx: Float, ry: Float) = PictureMotion(BREATH_MS) { x, y, turn ->
    val a = swing(turn)
    val w = near(x, y, cx, cy, rx, ry) * a
    val rise = 0.014f * a * ramp(y, 0.8f, 0.4f) * exp(-((x - cx) / 0.3f).pow(2))
    Offset((x - cx) * 0.21f * w, (y - cy) * 0.08f * w - rise)
}

/** The movements, by picture name: every picture that is not one of two poses has one (ExercisesTest checks). */
val PICTURE_MOTIONS: Map<String, PictureMotion> = mapOf(
    "preg_breathing" to breath(0.50f, 0.52f, 0.16f, 0.22f),
    // Held poses: only the breath moves (the knees of the butterfly must not be pushed down).
    "preg_butterfly" to breath(0.505f, 0.55f, 0.16f, 0.22f),
    "preg_side_plank" to breath(0.33f, 0.60f, 0.14f, 0.18f),
    "post_pelvic_floor" to breath(0.42f, 0.42f, 0.15f, 0.20f),
    // From the full bend part of the way up, and down again; the hips and feet stay.
    "preg_side_bend" to PictureMotion(5000) { x, y, turn ->
        val up = ((0.54f - y) / 0.5f).coerceIn(0f, 1f)
        Offset(0.11f * up.pow(1.6f), -0.012f * up) * swing(turn)
    },
    // Slowly up and down behind the chair, which stays, like the feet.
    "preg_deep_squat" to PictureMotion(5000) { x, y, turn ->
        Offset(0f, -0.045f * swing(turn) * ramp(x, 0.46f, 0.54f) * ramp(y, 0.90f, 0.62f))
    },
    // The hips go round, with the ball under them; the head hardly moves and the feet stay.
    "preg_hip_circles" to PictureMotion(4000) { _, y, turn ->
        val w = ramp(y, 0.88f, 0.62f)
        Offset(0.028f * cos(turn) * w * (0.35f + 0.65f * ramp(y, 0.2f, 0.5f)), 0.010f * sin(turn) * w)
    },
    // One knee lifts and comes down.
    "post_seated_march" to PictureMotion(3200) { x, y, turn ->
        Offset(0f, -0.05f * swing(turn) * ramp(x, 0.47f, 0.36f) * ramp(y, 0.40f, 0.56f) * ramp(y, 0.84f, 0.80f))
    },
    // The muscle lifts as the breath goes out (beside the breathing picture the two keep time), then lets go.
    "pelvic_floor_diagram" to PictureMotion(BREATH_MS) { x, y, turn ->
        val lift = ramp(y, 0.28f, 0.55f) * ramp(y, 0.835f, 0.805f) * exp(-((x - 0.5f) / 0.26f).pow(2))
        Offset(0f, -0.055f * (1 - swing(turn)) * lift)
    },
)

private const val COLUMNS = 32
private const val ROWS = 40

/** [bitmap] fitted in its place and moving as [motion] says; it fades in once it has loaded. */
@Composable
fun MovingPicture(bitmap: ImageBitmap?, motion: PictureMotion, description: String, modifier: Modifier = Modifier) {
    val picture = bitmap?.asAndroidBitmap() ?: return
    var turn by remember { mutableFloatStateOf(0f) }
    // On the phone's own clock, so two pictures side by side keep time.
    LaunchedEffect(motion) {
        while (true) withInfiniteAnimationFrameMillis { turn = (it % motion.millis) * 2 * PI.toFloat() / motion.millis }
    }
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) { alpha.animateTo(1f, AppMotion.slowEffects()) }
    val points = remember { FloatArray((COLUMNS + 1) * (ROWS + 1) * 2) }
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG) }
    Canvas(modifier.graphicsLayer { this.alpha = alpha.value }.semantics { contentDescription = description; role = Role.Image }) {
        val scale = minOf(size.width / picture.width, size.height / picture.height)
        val wide = picture.width * scale
        val high = picture.height * scale
        val left = (size.width - wide) / 2
        val top = (size.height - high) / 2
        var i = 0
        for (row in 0..ROWS) for (column in 0..COLUMNS) {
            val x = column / COLUMNS.toFloat()
            val y = row / ROWS.toFloat()
            val by = motion.shift(x, y, turn)
            points[i++] = left + (x + by.x) * wide
            points[i++] = top + (y + by.y) * high
        }
        drawContext.canvas.nativeCanvas.drawBitmapMesh(picture, COLUMNS, ROWS, points, 0, null, 0, paint)
    }
}
