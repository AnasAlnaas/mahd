package ly.mahd.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import ly.mahd.app.R
import ly.mahd.app.logic.TrueSize
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.util.Format

/** A pencil drawing of what the baby is compared with (tools/draw_true_sizes.py), by day and by night, and its pencil. */
private class SizePicture(@param:DrawableRes val day: Int, @param:DrawableRes val night: Int, val pencil: Color)

private val PICTURES = mapOf(
    4 to SizePicture(R.drawable.size_fig_seed, R.drawable.size_fig_seedn, Color(0xFFB98A45)),
    5 to SizePicture(R.drawable.size_sesame, R.drawable.size_sesamen, Color(0xFFCDB07A)),
    6 to SizePicture(R.drawable.size_lentil, R.drawable.size_lentiln, Color(0xFFB87040)),
    7 to SizePicture(R.drawable.size_mulberry, R.drawable.size_mulberryn, Color(0xFF7D3466)),
    8 to SizePicture(R.drawable.size_cherry, R.drawable.size_cherryn, Color(0xFFB92F40)),
    9 to SizePicture(R.drawable.size_olive, R.drawable.size_oliven, Color(0xFF7F8C3C)),
    10 to SizePicture(R.drawable.size_date, R.drawable.size_daten, Color(0xFF8A4A28)),
    11 to SizePicture(R.drawable.size_strawberry, R.drawable.size_strawberryn, Color(0xFFC83A3C)),
    12 to SizePicture(R.drawable.size_lemon, R.drawable.size_lemonn, Color(0xFFD9AE34)),
)

/** The bare edge around the drawn thing in each picture, in the picture's own pixels (PAD in the drawing script). */
private const val PAD = 14

/**
 * What the baby is compared with in [week], drawn as long as the baby really is ([lengthCm]) and lying on a pencil ruler,
 * so a real ruler laid on the screen agrees. The first time, a coloured pencil draws it. Nothing for a week without a
 * picture, or on a screen too narrow for it.
 */
@Composable
fun TrueSizeDrawing(week: Int, name: String, lengthCm: Double) {
    val picture = PICTURES[week] ?: return
    val book = LocalNotebook.current
    val metrics = LocalResources.current.displayMetrics
    val cm = TrueSize.dotsPerCm(metrics.xdpi, metrics.densityDpi)
    val image = ImageBitmap.imageResource(if (book.shadeAlpha == 0f) picture.night else picture.day)
    val words = stringResource(R.string.true_size_description, name, Format.decimal(lengthCm))
    val unit = stringResource(R.string.unit_cm)
    val measurer = rememberTextMeasurer()
    val firstTime = rememberFirstTime("size:$week")
    var drawn by remember { mutableFloatStateOf(if (firstTime) 0f else 1f) }
    LaunchedEffect(Unit) {
        if (drawn < 1f) animate(0f, 1f, animationSpec = tween(1300, delayMillis = 500, easing = LinearEasing)) { p, _ -> drawn = p }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val ruler = TrueSize.rulerMm(lengthCm, constraints.maxWidth / cm - 0.4f) ?: return@BoxWithConstraints
        // The drawn thing, without its bare edge, is exactly as long as the baby.
        val scale = (lengthCm * cm / (image.width - 2 * PAD)).toFloat()
        val tall = image.height * scale
        val height = with(density) { tall.toDp() } + 58.dp
        // The ruled lines stop for a drawing.
        Box(Modifier.fillMaxWidth().background(book.paper).wholeLines(), contentAlignment = Alignment.TopCenter) {
            Canvas(Modifier.fillMaxWidth().height(height).semantics { contentDescription = words; role = Role.Image }) {
                val zero = (size.width - ruler * cm / 10) / 2
                val table = 14.dp.toPx() + tall // where the thing lies
                val left = zero - PAD * scale
                clipRect(left = 0f, right = left + image.width * scale * drawn + if (drawn >= 1f) size.width else 0f) {
                    drawImage(
                        image,
                        dstOffset = IntOffset(left.roundToInt(), (table - tall).roundToInt()),
                        dstSize = IntSize((image.width * scale).roundToInt(), tall.roundToInt()),
                        filterQuality = FilterQuality.High,
                    )
                }
                // The ruler: only its marks, in graphite.
                val hair = 1.dp.toPx()
                val top = table + 4.dp.toPx()
                drawLine(book.print, Offset(zero, top), Offset(zero + ruler * cm / 10, top), hair * 1.3f, StrokeCap.Round, alpha = 0.7f)
                for (mm in 0..ruler) {
                    val x = zero + mm * cm / 10
                    val long = when { mm % 10 == 0 -> 12.dp; mm % 5 == 0 -> 9.dp; else -> 5.dp }.toPx()
                    drawLine(book.print, Offset(x, top), Offset(x, top + long), hair, StrokeCap.Round, alpha = 0.7f)
                }
                val lastNumber = ruler / 10
                for (n in 0..lastNumber) {
                    val label = measurer.measure(if (n == lastNumber) "$n $unit" else n.toString(), NotebookType.tab.copy(fontSize = 13.sp, lineHeight = 20.sp, color = book.print))
                    // The last one has its unit beside the number, which stays under its mark.
                    val shift = if (n == lastNumber) measurer.measure(n.toString(), NotebookType.tab.copy(fontSize = 13.sp)).size.width / 2f else label.size.width / 2f
                    drawText(label, topLeft = Offset(zero + n * cm - if (n == lastNumber) label.size.width - shift else shift, top + 13.dp.toPx()))
                }
                if (drawn > 0f && drawn < 1f) {
                    val x = left + image.width * scale * drawn
                    val up = sin(drawn * PI.toFloat() * 9)
                    drawPencil(Offset(x, table - tall / 2 - up * tall * 0.4f * (1 - abs(2 * drawn - 1) * 0.6f)), picture.pencil, alpha = ((1f - drawn) / 0.07f).coerceIn(0f, 1f))
                }
            }
        }
    }
}
