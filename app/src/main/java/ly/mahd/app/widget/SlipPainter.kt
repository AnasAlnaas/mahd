package ly.mahd.app.widget

import android.content.Context
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.logic.DoctorVisit
import ly.mahd.app.logic.MoonMonths
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.logic.PregnancyMath
import ly.mahd.app.logic.VaccinePlanner
import ly.mahd.app.ui.components.SKY_TILT
import ly.mahd.app.ui.screens.visitTitle
import ly.mahd.app.util.Format
import ly.mahd.app.util.PaperPainter
import ly.mahd.app.util.drawMoonPart
import ly.mahd.app.util.drawPencilMoon
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * What the slip says: a handwritten [title], then [lines], the most important first (a small slip has room for only one).
 * [phase] is tonight's real moon beside them. A pregnancy has its [moons] too, a row of small ones among the lines.
 */
class SlipWords(val title: String, val lines: List<String>, val phase: Float, val moons: Moons? = null) {
    /** The pregnancy's moons that have [passed] (see MoonMonths), drawn before line number [at]; [words] say the same. */
    class Moons(val passed: Float, val at: Int, val words: String)

    /** For screen readers: the slip itself is a picture. */
    val spoken: String get() = (listOf(title) + lines + listOfNotNull(moons?.words)).joinToString("، ")
}

/** Reads what the slip says today about [profile] (null: nothing is written in the notebook yet). Not on the main thread. */
fun slipWords(app: MahdApp, res: Resources, profile: Profile?, today: LocalDate): SlipWords {
    val tonight = MoonSky.evening(today)
    val visit = profile?.let { p ->
        DoctorVisit.daysUntil(app.repository.doctorPageNow(p.id).visit, today)?.takeIf { it <= 1 }?.let { visitTitle(res, p, it) }
    }
    val due = profile?.dueDate
    val birth = profile?.birthDate
    return when {
        profile != null && profile.isPregnancy && due != null -> {
            val age = PregnancyMath.gestationalAge(due, today)
            val left = PregnancyMath.daysUntilDue(due, today)
            val dueLine = when {
                left > 0 -> res.getString(R.string.slip_due, Format.days(res, left))
                left == 0 -> res.getString(R.string.due_today)
                else -> res.getString(R.string.past_due, Format.days(res, -left))
            }
            val size = app.content.pregnancy.week(age.weeks.coerceAtLeast(1)).size
            val before = listOfNotNull(visit, dueLine)
            val passed = MoonMonths.ofPregnancy(due, today)
            val words = res.getQuantityString(R.plurals.pregnancy_moons, passed.toInt(), passed.toInt().toString())
            SlipWords(
                res.getString(R.string.pregnancy_week_number, age.weeks.toString()),
                before + res.getString(R.string.baby_size_now, size),
                tonight,
                SlipWords.Moons(passed, at = before.size, words),
            )
        }
        profile != null && birth != null -> {
            val plans = VaccinePlanner.plan(
                app.content.vaccines, birth, app.repository.dosesNow(profile.id), today, app.repository.skippedDosesNow(profile.id),
            )
            val vaccine = VaccinePlanner.next(plans)?.let { next ->
                val days = next.daysUntilDue
                when {
                    days > 0 -> res.getString(R.string.slip_vaccine, Format.days(res, days))
                    days == 0 -> res.getString(R.string.slip_vaccine_today)
                    else -> res.getString(R.string.slip_vaccine_late)
                }
            }
            SlipWords(
                profile.name.ifBlank { res.getString(R.string.default_child_name) },
                listOfNotNull(visit, Format.age(res, ChildAge.period(birth, today)), vaccine),
                tonight,
            )
        }
        else -> SlipWords(res.getString(R.string.app_name), listOf(res.getString(R.string.slip_empty)), tonight)
    }
}

/** Draws the slip: a piece torn off a page of the notebook, [widthDp] by [heightDp], by day or by night. */
class SlipPainter(context: Context, dark: Boolean, private val widthDp: Float, private val heightDp: Float) : PaperPainter(context, dark) {
    // The picture is sent to the home screen, which takes only so much: a sharper screen gets a slightly softer one.
    override val unit = minOf(context.resources.displayMetrics.density, MAX_PIXELS / maxOf(widthDp, heightDp))

    fun draw(words: SlipWords): Bitmap {
        val width = widthDp * unit
        val height = heightDp * unit
        val bitmap = Bitmap.createBitmap(width.roundToInt().coerceAtLeast(1), height.roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val low = heightDp < LOW
        val narrow = widthDp < NARROW
        val scale = context.resources.configuration.fontScale.coerceIn(0.9f, 1.25f)
        val free = heightDp - TEAR - 2 * EDGE
        // The writing grows with the slip, as if written with more room.
        val lineDp = if (low) (free / 2).coerceIn(17f, 25f) else (free / (words.lines.size + (if (words.moons != null) 2 else 1))).coerceIn(26f, 33f) * scale
        val large = lineDp / if (low) 23f else 27f
        val line = (lineDp * unit).roundToInt()
        val rows = (free * unit / line).toInt().coerceAtLeast(1)
        val margin = width - (if (narrow) 18f else 26f) * unit

        // Beside the words on a wide slip; under them on a narrow one that is tall enough; in the corner of a small one.
        val under = narrow && rows >= 4
        val beside = when {
            under -> 0f // Known once the words are written.
            low -> minOf(height * 0.52f, 34 * unit)
            else -> minOf(height * 0.58f, width * 0.28f)
        }
        val left = 14 * unit + if (under) 0f else beside + 14 * unit
        val textWidth = margin - 10 * unit - left
        val written = mutableListOf(title(words.title, (if (low) 19f else 24f) * large, line, textWidth, 1))
        val print = paint((if (low) 14f else 15.5f) * large, book.print.toArgb(), naskh, 500)
        // The row of moons takes one line; it is left out where there is no line for it.
        val allowed = if (under) minOf(3, rows - 2) else rows
        var moonsRow: Int? = null
        fun used() = written.sumOf { it.lineCount } + if (moonsRow != null) 1 else 0
        for ((i, text) in words.lines.withIndex()) {
            if (i == words.moons?.at && used() < allowed) moonsRow = used()
            val room = allowed - used()
            if (room <= 0) break
            // A line may take a second row where there is one; the last row is cut only when nothing else fits.
            written += layout(text, print, line, textWidth, room.coerceAtMost(2))
        }
        val used = used()
        // The words stand in the middle of the slip; above a moon they start at its top.
        val top = if (under) 2.4f * EDGE * unit else ((heightDp - TEAR) * unit - used * line) / 2
        canvas.drawSlip(width, height, top, line, margin)
        var row = 0
        for (part in written) {
            if (row == moonsRow) row++
            canvas.write(part, left, top, line, row)
            row += part.lineCount
        }
        if (words.moons != null) moonsRow?.let { canvas.moons(words.moons.passed, margin - 10 * unit, top + (it + 0.5f) * line, textWidth, line) }
        val below = (heightDp - TEAR) * unit - top - line * used
        val moonSize = if (under) minOf(width * 0.44f, below * 0.84f) else beside
        val x = if (under) (margin - 6 * unit) / 2 + 6 * unit else 14 * unit + moonSize / 2
        val y = if (under) top + line * used + below / 2 else (height - TEAR * unit) / 2
        canvas.moon(words, x, y, moonSize)
        return bitmap
    }

    /** The paper: straight where it was cut, torn along its foot, with its ruled lines and the red line of the margin. */
    private fun Canvas.drawSlip(width: Float, height: Float, top: Float, line: Int, margin: Float) {
        val edge = 1.5f * unit
        val round = 10 * unit
        val foot = height - TEAR * unit
        val sheet = Path().apply {
            moveTo(edge, foot)
            lineTo(edge, edge + round)
            quadTo(edge, edge, edge + round, edge)
            lineTo(width - edge - round, edge)
            quadTo(width - edge, edge, width - edge, edge + round)
            lineTo(width - edge, foot)
            // The same tear every time, so the slip does not change its shape when its words do.
            val random = Random(71)
            var x = width - edge
            while (x > edge) {
                x = (x - (3f + random.nextFloat() * 5f) * unit).coerceAtLeast(edge)
                lineTo(x, foot + (random.nextFloat() - 0.35f) * 4.2f * unit)
            }
            close()
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        fill.color = if (dark) 0x66000000 else 0x33343846
        save()
        translate(0f, 1.6f * unit)
        drawPath(sheet, fill)
        restore()
        fill.color = book.paper.toArgb()
        drawPath(sheet, fill)
        fill.shader = BitmapShader(BitmapFactory.decodeResource(context.resources, book.grain), Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        fill.color = 0xFF000000.toInt()
        drawPath(sheet, fill)

        save()
        clipPath(sheet)
        val hair = Paint().apply { strokeWidth = unit }
        hair.color = book.rule.toArgb()
        var y = top + line * RULE_AT
        while (y - line > 6 * unit) y -= line
        while (y < foot - 2 * unit) {
            drawLine(0f, y, width, y, hair)
            y += line
        }
        hair.color = book.margin.toArgb()
        drawLine(margin, 0f, margin, height, hair)
        restore()
    }

    private fun Canvas.moon(words: SlipWords, x: Float, y: Float, size: Float) {
        val large = size > 60 * unit
        val half = BitmapFactory.Options().apply { if (large) inSampleSize = 2 }
        fun drawing(id: Int) = BitmapFactory.decodeResource(context.resources, id, half)
        val lit = MoonSky.litShare(words.phase)
        val waning = words.phase > MoonSky.FULL
        save()
        // Android turns clockwise, as Compose does.
        rotate(SKY_TILT, x, y)
        if (book.shadeAlpha > 0f) drawMoonPart(drawing(R.drawable.moon_large_shade), x, y, size, 1 - lit, !waning, book.shadeAlpha)
        drawPencilMoon(
            drawing(if (large) book.sun.large else book.sun.small),
            drawing(if (large) book.ringLarge else book.ringSmall),
            x, y, size, lit, waning, reach = if (large) 1.192f else 1.166f,
        )
        restore()
    }

    /** The pregnancy's nine moons on one line, the first at [right], as on Home. */
    private fun Canvas.moons(passed: Float, right: Float, y: Float, width: Float, line: Int) {
        val moon = BitmapFactory.decodeResource(context.resources, book.rose.small)
        val ring = BitmapFactory.decodeResource(context.resources, book.ringSmall)
        val step = minOf(width / MoonMonths.PREGNANCY, line * 0.86f)
        repeat(MoonMonths.PREGNANCY) { i ->
            drawPencilMoon(moon, ring, right - (i + 0.5f) * step, y, minOf(step * 0.8f, line * 0.62f), MoonMonths.share(passed, i))
        }
    }

    private companion object {
        // All in dp.
        /** Lower than this, the slip is a strip with two lines; narrower than [NARROW], its moon goes under the words. */
        const val LOW = 88f
        const val NARROW = 200f
        /** Room for the torn edge and the shadow under it. */
        const val TEAR = 6f
        /** Bare paper above the first words and under the last. */
        const val EDGE = 7f
        const val MAX_PIXELS = 1000f
    }
}
