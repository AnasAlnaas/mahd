package ly.mahd.app.ui.components

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Rect
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withTranslation
import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.ui.theme.Pencil

/** The height of a page's [ProgressArt]. */
val BAR_ART = 146.dp

/**
 * The top of a page that counts things done: how many ([heading]), a handwritten [note], and a bar across the page that a
 * pencil colours in, from the right, as far as [done] of [total]. (Moons are only for time.)
 */
@Composable
fun BoxScope.ProgressArt(
    done: Int,
    total: Int,
    pencil: Pencil,
    description: String,
    heading: String,
    /** Coloured in from nothing the first time the page is opened. */
    firstTime: Boolean,
    note: String? = null,
    noteColor: Color = pencil.text,
    over: @Composable BoxScope.() -> Unit = {},
) {
    Column(Modifier.matchParentSize().padding(start = 18.dp, end = 12.dp, bottom = 20.dp), verticalArrangement = Arrangement.Bottom) {
        // Beside a drawing, not on the lines, so these grow with the phone's text size only a little.
        val size = NotebookType.heading.copy(lineHeight = 52.sp).grown(max = 1.1f)
        Text(
            heading,
            Modifier.semantics { heading() },
            color = LocalNotebook.current.ink,
            style = size,
            maxLines = 1,
            autoSize = TextAutoSize.StepBased(minFontSize = 22.sp, maxFontSize = size.fontSize, stepSize = 1.sp),
        )
        if (note != null) Text(note, color = noteColor, style = NotebookType.note.grown(max = 1.1f), maxLines = 1)
        DrawnBar(if (total == 0) 0f else done / total.toFloat(), pencil, description, firstTime)
    }
    over()
}

@Composable
private fun DrawnBar(share: Float, pencil: Pencil, description: String, firstTime: Boolean) {
    val line = LocalNotebook.current.sun.stroke
    val grain = pencilGrain(pencil)
    val shown = remember { mutableFloatStateOf(if (firstTime) 0f else share) }
    val away = remember { mutableFloatStateOf(1f) } // 1 = the pencil is put away
    LaunchedEffect(share) {
        val from = shown.floatValue
        if (from != share) {
            away.floatValue = 0f
            val ms = (500 + 900 * abs(share - from)).toInt()
            animate(from, share, animationSpec = tween(ms, delayMillis = if (firstTime && from == 0f) 600 else 0, easing = FastOutSlowInEasing)) { v, _ ->
                shown.floatValue = v
            }
            animate(0f, 1f, animationSpec = tween(200)) { v, _ -> away.floatValue = v }
        }
        shown.floatValue = share
        away.floatValue = 1f
    }
    Canvas(
        Modifier.padding(top = 6.dp).fillMaxWidth().height(23.dp).semantics { contentDescription = description; role = Role.Image },
    ) {
        val tip = drawBar(shown.floatValue, pencil.stroke, grain, line)
        if (away.floatValue < 1f && tip != null) drawPencil(tip, pencil.stroke, 1f - away.floatValue)
    }
}

/** A small bar for [done] of [total], beside words that say the same. */
@Composable
fun SmallBar(done: Int, total: Int, pencil: Pencil, modifier: Modifier = Modifier) {
    val line = LocalNotebook.current.sun.stroke
    val grain = pencilGrain(pencil)
    val share by animateFloatAsState(if (total == 0) 0f else done / total.toFloat(), tween(600), label = "bar")
    Canvas(modifier.height(14.dp).clearAndSetSemantics {}) { drawBar(share, pencil.stroke, grain, line) }
}

/** The paper showing through the pencil: a well coloured piece of this pencil's own moon. */
@Composable
private fun pencilGrain(pencil: Pencil): ShaderBrush {
    val moon = ImageBitmap.imageResource(pencil.large)
    val side = with(LocalDensity.current) { 68.dp.roundToPx() }
    return remember(moon, side) {
        val from = moon.asAndroidBitmap()
        val piece = Bitmap.createBitmap(from, (from.width * 0.30f).toInt(), (from.height * 0.15f).toInt(), from.width / 6, from.height / 6)
        // Beside itself turned half round, so that it does not repeat too plainly and every stroke still leans the same way.
        val tile = createBitmap(side * 2, side * 2)
        val canvas = android.graphics.Canvas(tile)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG)
        for (row in 0..1) for (column in 0..1) {
            canvas.withTranslation((side * column).toFloat(), (side * row).toFloat()) {
                if (row != column) rotate(180f, side / 2f, side / 2f)
                drawBitmap(piece, null, Rect(0, 0, side, side), paint)
            }
        }
        ShaderBrush(ImageShader(tile.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
    }
}

/**
 * A pencil frame over the whole drawing, coloured in from the right as far as [share] by a hand going up and down.
 * Returns where the pencil has got to, or null if nothing is coloured.
 */
private fun DrawScope.drawBar(share: Float, color: Color, grain: Brush, line: Color): Offset? {
    val inside = min(4.dp.toPx(), size.height * 0.2f)
    val high = size.height - inside * 2
    val pencil = high * 0.24f
    val from = size.width - inside - pencil / 2
    val to = from - (size.width - inside * 2 - pencil) * share.coerceIn(0f, 1f)
    var tip: Offset? = null
    if (share > 0f) {
        val top = inside + pencil / 2
        val low = size.height - inside - pencil / 2
        val lean = high * 0.22f
        val path = Path().apply { moveTo(from, low) }
        var x = from
        var i = 0
        while (true) {
            path.lineTo(x.coerceIn(to, from), top + SHAKE[i % SHAKE.size] * pencil * 0.3f)
            val end = Offset((x - lean).coerceIn(to, from), low + SHAKE[(i + 23) % SHAKE.size] * pencil * 0.3f)
            path.lineTo(end.x, end.y)
            tip = end
            if (x <= to) break
            x -= pencil * 0.72f
            i++
        }
        val stroke = Stroke(pencil, cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(path, SolidColor(color), alpha = 0.4f, style = stroke)
        drawPath(path, grain, style = stroke)
    }
    drawPath(frame(), SolidColor(line), alpha = 0.7f, style = Stroke(1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    return tip
}

/** The frame, its long sides not quite straight. */
private fun DrawScope.frame() = Path().apply {
    val edge = 0.5.dp.toPx()
    val round = min(6.dp.toPx(), size.height / 2 - edge)
    val right = size.width - edge
    val low = size.height - edge
    val bend = min(1.2.dp.toPx(), size.height * 0.05f)
    moveTo(edge + round, edge)
    cubicTo(size.width * 0.35f, edge + bend, size.width * 0.65f, edge - bend * 0.4f, right - round, edge)
    quadraticTo(right, edge, right, edge + round)
    lineTo(right, low - round)
    quadraticTo(right, low, right - round, low)
    cubicTo(size.width * 0.6f, low - bend, size.width * 0.3f, low + bend * 0.4f, edge + round, low)
    quadraticTo(edge, low, edge, low - round)
    lineTo(edge, edge + round)
    quadraticTo(edge, edge, edge + round, edge)
}

/** The hand is never quite steady: −1..1, the same each time for the same stroke. */
private val SHAKE = Random(7).let { r -> FloatArray(61) { r.nextFloat() * 2 - 1 } }
