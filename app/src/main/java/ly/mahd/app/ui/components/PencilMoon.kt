package ly.mahd.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import ly.mahd.app.R
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.ui.theme.Pencil

/** How the moon leans in Libya's evening sky; moons that show progress stand upright. */
private const val SKY_TILT = 24f

/** One pencil's part of a drawn moon, from the edge [from] to the edge [to] (1 = right rim, 0 = middle, −1 = left rim). */
private class Part(val image: ImageBitmap, val from: Float, val to: Float)

/**
 * The notebook's large moon, drawn with a pencil: [phase] as in [MoonSky] (0 new … 180 full … 360). When the phase
 * changes, or the first time it is shown with [startPhase] (after [startDelay] ms), a pencil colours it from the old phase to the new one and
 * is put away. [sky] = the real moon: it leans and its dark side is shaded.
 */
@Composable
fun DrawnMoon(
    phase: Float,
    pencil: Pencil,
    size: Dp,
    description: String,
    modifier: Modifier = Modifier,
    sky: Boolean = false,
    startPhase: Float? = null,
    startDelay: Int = 250,
) {
    val book = LocalNotebook.current
    val lit = bitmap(pencil.large)
    val shade = bitmap(R.drawable.moon_large_shade)
    val ring = bitmap(book.ringLarge)
    val shadeAlpha = if (sky) book.shadeAlpha else book.shadeAlpha * 0.22f

    val shown = remember { mutableFloatStateOf(startPhase ?: phase) }
    val stroke = remember { mutableFloatStateOf(1f) } // how far the pencil has got, 1 = put away
    val duration = remember { mutableFloatStateOf(1f) }
    LaunchedEffect(phase) {
        val from = shown.floatValue
        val way = (phase - from + 180f).mod(360f) - 180f // the shorter way round
        if (abs(way) >= 0.5f) {
            val ms = 700 + min(900f, abs(way) * 12).toInt()
            duration.floatValue = ms.toFloat()
            animate(0f, 1f, animationSpec = tween(ms, delayMillis = if (from == startPhase) startDelay else 0, easing = LinearEasing)) { p, _ ->
                stroke.floatValue = p
                shown.floatValue = (from + way * p * p * (3 - 2 * p)).mod(360f)
            }
        }
        shown.floatValue = phase
        stroke.floatValue = 1f
    }

    Canvas(modifier.size(size).semantics { contentDescription = description; role = Role.Image }) {
        val e = shown.floatValue
        val k = cos(e.toRadians())
        rotate(if (sky) SKY_TILT else 0f) {
            if (shadeAlpha > 0f) drawPart(if (e <= 180f) Part(shade, k, -1f) else Part(shade, 1f, -k), 1f, shadeAlpha)
            drawPart(if (e <= 180f) Part(lit, 1f, k) else Part(lit, -k, -1f), 1f)
            drawSquare(ring, 1.192f)
        }
        val p = stroke.floatValue
        if (p > 0f && p < 1f) {
            // The tip runs up and down the edge being coloured.
            val radius = this.size.minDimension / 2
            val up = sin(p * PI.toFloat() * duration.floatValue / 260f) * 0.66f
            val edge = k * (if (e <= 180f) 1 else -1) * sqrt(1 - up * up)
            drawPencil(center + Offset(radius * edge, -radius * up), pencil.stroke, alpha = ((1f - p) / 0.07f).coerceIn(0f, 1f))
        }
    }
}

private val ART_MOON = 184.dp
private val ART_TOP = 12.dp

/** The height of a page's [MoonArt]. */
val MOON_ART = ART_TOP + ART_MOON + 22.dp

/**
 * The drawing at the top of a page that counts something: its moon, lit by [share], and beside it the count as the page's
 * [heading], a handwritten [note] and a printed [hint].
 */
@Composable
fun BoxScope.MoonArt(
    share: Float,
    pencil: Pencil,
    description: String,
    heading: String,
    /** Coloured in from nothing the first time the page is opened. */
    firstTime: Boolean,
    note: String? = null,
    noteColor: Color = pencil.text,
    hint: String? = null,
    over: @Composable BoxScope.() -> Unit = {},
) {
    val book = LocalNotebook.current
    BoxWithConstraints(Modifier.matchParentSize()) {
        val notes = 158.dp
        // Left of the notes; smaller on a narrow phone, so the notes keep their place.
        val side = minOf(ART_MOON, maxWidth - notes - 28.dp)
        val left = ((maxWidth - notes - 16.dp - side) / 2).coerceIn(8.dp, 28.dp)
        Box(Modifier.align(Alignment.TopEnd).absoluteOffset(x = left, y = ART_TOP + (ART_MOON - side) / 2).size(side)) {
            DrawnMoon(
                phase = MoonSky.phaseFor(share),
                pencil = pencil,
                size = side,
                description = description,
                startPhase = if (firstTime) 2f else null,
                startDelay = 600, // once the page has turned
            )
            over()
        }
        Column(
            Modifier.align(Alignment.TopStart).padding(start = 18.dp, top = ART_TOP).width(notes).height(ART_MOON),
            verticalArrangement = Arrangement.Center,
        ) {
            // Beside a drawing, not on the lines, so these grow with the phone's text size only a little.
            val size = NotebookType.heading.copy(lineHeight = 54.sp).grown(max = 1.1f)
            Text(
                heading,
                Modifier.semantics { heading() },
                color = book.ink,
                style = size,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 22.sp, maxFontSize = size.fontSize, stepSize = 1.sp),
            )
            if (note != null) Text(note, color = noteColor, style = NotebookType.note.grown(max = 1.1f))
            if (hint != null) {
                Text(hint, color = book.print, style = NotebookType.hint.copy(lineHeight = 26.sp, lineBreak = LineBreak.Heading).grown(max = 1.1f))
            }
        }
    }
}

/** [MoonArt] further down a page: the ruled lines stop for it. */
@Composable
fun MoonPatch(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxWidth().background(LocalNotebook.current.paper).wholeLines().height(MOON_ART), content = content)
}

/** A small pencil moon: a mark in the margin, on a tab or in a row. [sky] = a real moon, with its dark side shaded. */
@Composable
fun SmallMoon(phase: Float, pencil: Pencil, modifier: Modifier = Modifier, size: Dp = 28.dp, sky: Boolean = false, shaded: Boolean = sky) {
    val book = LocalNotebook.current
    val lit = bitmap(pencil.small)
    val shade = bitmap(R.drawable.moon_small_shade)
    val ring = bitmap(book.ringSmall)
    Canvas(modifier.size(size)) {
        val k = cos(phase.toRadians())
        rotate(if (sky) SKY_TILT else 0f) {
            if (shaded && book.shadeAlpha > 0f) {
                drawPart(if (phase <= 180f) Part(shade, k, -1f) else Part(shade, 1f, -k), 0.8f, book.shadeAlpha * 0.87f)
            }
            drawPart(if (phase <= 180f) Part(lit, 1f, k) else Part(lit, -k, -1f), 0.8f)
            drawSquare(ring, 1.166f)
        }
    }
}

/** The launcher icon's three moons, from crescent to full: the stages أطوار is named after. */
@Composable
fun StageMoons(size: Dp, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(size * 0.3f), verticalAlignment = Alignment.CenterVertically) {
        listOf(0.25f, 0.5f, 1f).forEach { SmallMoon(MoonSky.phaseFor(it), LocalNotebook.current.sun, size = size, shaded = true) }
    }
}

/** An empty pencil ring: a moon still to come. [crossed] = with a stroke through it: one that will not come. */
@Composable
fun EmptyMoon(modifier: Modifier = Modifier, size: Dp = 28.dp, crossed: Boolean = false) {
    val book = LocalNotebook.current
    val ring = bitmap(book.ringSmall)
    Canvas(modifier.size(size)) {
        drawSquare(ring, 1.166f)
        if (crossed) {
            val side = this.size.minDimension
            drawLine(book.sun.stroke, Offset(side * 0.14f, side * 0.80f), Offset(side * 0.88f, side * 0.22f), 1.5.dp.toPx(), StrokeCap.Round, alpha = 0.8f)
        }
    }
}

@Composable
private fun bitmap(@DrawableRes id: Int): ImageBitmap = ImageBitmap.imageResource(id)

private fun Float.toRadians(): Float = (this * PI / 180).toFloat()

/** The whole image centred on the drawing, [scale] times its size (the pencil ring reaches past the disc). */
private fun DrawScope.drawSquare(image: ImageBitmap, scale: Float = 1f, alpha: Float = 1f) {
    val side = size.minDimension * scale
    val at = (size.minDimension - side) / 2
    drawImage(
        image,
        dstOffset = IntOffset(at.roundToInt(), at.roundToInt()),
        dstSize = IntSize(side.roundToInt(), side.roundToInt()),
        alpha = alpha,
        filterQuality = FilterQuality.Medium,
    )
}

private const val EDGE_STEPS = 34

/** The hand shaking a little: up to ±[amount], the same each time for the same place. */
private fun shake(i: Int, amount: Float): Float = ((sin(i * 12.9 + amount * 4.1) * 43758.5453) % 1.0).toFloat() * amount

private fun DrawScope.drawPart(part: Part, shake: Float, alpha: Float = 1f) {
    if (part.from - part.to < 0.002f) return
    val unit = size.minDimension / 100
    fun x(edge: Float, i: Int): Float {
        // The rim itself is in the picture: go past it, so it is not cut twice.
        if (edge > 0.998f) return 112f * unit
        if (edge < -0.998f) return -12f * unit
        val v = 1 - 2f * i / EDGE_STEPS
        return (50 + 49.4f * edge * sqrt((1 - v * v).coerceAtLeast(0f)) + shake(i, shake)) * unit
    }
    fun y(i: Int) = (50 - 50.4f * (1 - 2f * i / EDGE_STEPS)) * unit
    val path = Path().apply {
        moveTo(x(part.from, 0), y(0))
        for (i in 1..EDGE_STEPS) lineTo(x(part.from, i), y(i))
        for (i in EDGE_STEPS downTo 0) lineTo(x(part.to, i), y(i))
        close()
    }
    clipPath(path) { drawSquare(part.image, alpha = alpha) }
}

/** A coloured pencil with its tip at [tip]: a short one, so that it hardly reaches the writing under the drawing. */
private fun DrawScope.drawPencil(tip: Offset, color: Color, alpha: Float) {
    fun shape(vararg p: Float) = Path().apply {
        moveTo(p[0], p[1])
        for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
        close()
    }
    translate(tip.x, tip.y) {
        scale(density, density, pivot = Offset.Zero) {
            rotate(48f, pivot = Offset.Zero) {
                drawPath(shape(10f, 9f, 112f, 17f, 112f, 27f, 30f, 20f), Color.Black, alpha = 0.08f * alpha) // its shadow
                drawRect(color, Offset(26f, -7.5f), Size(94f, 15f), alpha)
                drawRect(Color.White, Offset(27f, -7.5f), Size(93f, 4.7f), 0.22f * alpha)
                drawRect(Color.Black, Offset(27f, 3f), Size(93f, 4.5f), 0.16f * alpha)
                drawPath(shape(7f, -2.2f, 27f, -7.5f, 28.6f, -5f, 28f, -2.6f, 29.6f, 0f, 28f, 3f, 28.8f, 5f, 27f, 7.5f, 7f, 2.2f), Color(0xFFE3C49A), alpha)
                drawPath(shape(0f, 0f, 8f, -2.4f, 8f, 2.4f), color, alpha)
            }
        }
    }
}
