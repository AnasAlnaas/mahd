package ly.mahd.app.reminders

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.Spannable
import android.text.SpannableString
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.LineHeightSpan
import android.text.style.MetricAffectingSpan
import androidx.compose.ui.graphics.toArgb
import ly.mahd.app.R
import ly.mahd.app.app
import ly.mahd.app.data.Parent
import ly.mahd.app.data.ThemeMode
import ly.mahd.app.ui.theme.NotebookColors
import ly.mahd.app.ui.theme.Pencil
import ly.mahd.app.ui.theme.notebookColors
import ly.mahd.app.util.drawPencilMoon
import kotlin.math.roundToInt

/**
 * What a notification says, and the moon in its margin: drawn with [pencil], lit by the share [lit] (0..1).
 * [source] is written last, in the pen's colour (where a verse or a fact comes from).
 */
class NotebookNote(
    val title: String,
    val text: String,
    val source: String? = null,
    val lit: Float = 1f,
    val pencil: (NotebookColors) -> Pencil,
) {
    /** The same in plain text, for screen readers, watches, and phones that do not show the picture. */
    val plainText: String get() = if (source == null) text else "$text\n$source"
}

/**
 * Draws a notification as a small page of the notebook: ruled paper, the red margin line with a pencil moon in it, a
 * handwritten title and printed text standing on the lines. Android lets an app fill only the inside of a notification
 * and gives it no fonts of the app, so the page is a picture.
 */
class NotebookNotePainter(private val context: Context) {
    private val dark = when (context.app.prefs.themeMode.value) {
        ThemeMode.SYSTEM -> context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val book = notebookColors(dark, father = context.app.prefs.parent.value == Parent.FATHER)

    /** The plain paper that goes on beside [strip] in a wide notification. */
    val paper: Int get() = if (dark) R.drawable.note_paper_night else R.drawable.note_paper

    private val config = context.resources.configuration
    private val widthDp = (minOf(config.smallestScreenWidthDp, MAX_SCREEN) - AROUND).toFloat()

    /** Pixels per dp; a very sharp screen gets a slightly smaller picture, so that it stays light. */
    private val unit = minOf(context.resources.displayMetrics.density, MAX_PIXELS / widthDp)
    private val textScale = config.fontScale.coerceIn(0.9f, 1.3f)

    private val hand = context.resources.getFont(R.font.aref_ruqaa)
    private val naskh = context.resources.getFont(R.font.noto_naskh_arabic)

    private fun paint(sizeDp: Float, color: Int, typeface: Typeface, weight: Int? = null) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = sizeDp * unit
        this.color = color
        this.typeface = typeface
        if (weight != null) fontVariationSettings = "'wght' $weight"
    }

    /** Text for the ruled lines: every line of it is exactly [line] pixels tall, standing just above its rule. */
    private fun layout(text: CharSequence, paint: TextPaint, line: Int, width: Float, maxLines: Int): StaticLayout {
        val words = SpannableString(text).apply { setSpan(OnRules(line), 0, length, Spannable.SPAN_INCLUSIVE_INCLUSIVE) }
        return StaticLayout.Builder.obtain(words, 0, words.length, paint, width.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setTextDirection(TextDirectionHeuristics.RTL)
            .setIncludePad(false)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    }

    /** The title in handwriting, a little smaller when it would not fit on [maxLines]. The hand has no ﷺ: that one is printed. */
    private fun title(text: String, sizeDp: Float, line: Int, width: Float, maxLines: Int): StaticLayout {
        val words = SpannableString(text)
        text.forEachIndexed { i, c -> if (c == 'ﷺ') words.setSpan(Printed(naskh), i, i + 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE) }
        var size = sizeDp
        while (true) {
            val lines = layout(words, paint(size, book.ink.toArgb(), hand), line, width, Int.MAX_VALUE)
            if (lines.lineCount <= maxLines) return lines
            if (size < sizeDp * 0.8f) return layout(words, paint(size, book.ink.toArgb(), hand), line, width, maxLines)
            size -= 1f
        }
    }

    /** The whole page, as tall as its words need (up to [MAX_HEIGHT]; a very long text is then written smaller). */
    fun page(note: NotebookNote): Bitmap {
        val width = widthDp * unit
        val margin = width - MARGIN * unit
        val textWidth = margin - (TEXT_GAP + EDGE + LEFT) * unit
        var textDp = TEXT * textScale
        while (true) {
            val last = textDp <= SMALLEST_TEXT
            val top = TOP * (textDp / TEXT).coerceAtLeast(1f)
            val line = (textDp * LINE * unit).roundToInt()
            val title = title(note.title, TITLE / TEXT * textDp.coerceAtLeast(13f), line, textWidth, 2)
            val source = note.source?.let { layout(it, paint(textDp - 1.5f, book.ink.toArgb(), naskh, 500), line, textWidth, 2) }
            val used = title.lineCount + (source?.lineCount ?: 0)
            val room = ((MAX_HEIGHT * unit - (top + BOTTOM) * unit) / line).toInt() - used
            val body = layout(note.text, paint(textDp, book.print.toArgb(), naskh, 500), line, textWidth, if (last) room else Int.MAX_VALUE)
            if (body.lineCount > room && !last) {
                textDp = (textDp - 0.5f).coerceAtLeast(SMALLEST_TEXT)
                continue
            }
            val lines = body.lineCount + used
            val bitmap = Bitmap.createBitmap(width.roundToInt(), (line * lines + (top + BOTTOM) * unit).roundToInt(), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            canvas.drawPaper(bitmap.width.toFloat(), bitmap.height.toFloat(), top * unit, line, margin, pagesUnder = true)
            val left = (EDGE + LEFT) * unit
            var row = 0
            listOfNotNull(title, body, source).forEach { part ->
                canvas.write(part, left, top * unit, line, row)
                row += part.lineCount
            }
            canvas.moon(note, (width + margin) / 2, top * unit + line * 0.62f, MOON * unit)
            canvas.drawSpine(bitmap.width.toFloat(), bitmap.height.toFloat())
            return bitmap
        }
    }

    /** What a closed notification shows: the title and the first line of the text. */
    fun strip(note: NotebookNote): Bitmap {
        val width = (widthDp - STRIP_NARROWER) * unit
        val height = STRIP * unit
        val margin = width - MARGIN * unit
        val textWidth = margin - (TEXT_GAP + LEFT) * unit
        val top = 9 * unit
        val line = (20 * unit).roundToInt()
        // A closed notification does not grow, so its words hardly do.
        val scale = textScale.coerceAtMost(1.1f)
        val bitmap = Bitmap.createBitmap(width.roundToInt(), height.roundToInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawPaper(bitmap.width.toFloat(), bitmap.height.toFloat(), top, line, margin, pagesUnder = false)
        canvas.write(title(note.title, 16f * scale, line, textWidth, 1), LEFT * unit, top, line, 0)
        val print = paint(14f * scale, book.print.toArgb(), naskh, 500)
        canvas.write(layout(firstLine(note.text, print, line, textWidth), print, line, textWidth, 1), LEFT * unit, top, line, 1)
        canvas.moon(note, (width + margin) / 2, height / 2, 26f * unit)
        canvas.drawSpine(bitmap.width.toFloat(), bitmap.height.toFloat())
        return bitmap
    }

    /** As much of [text] as fits on one line, cut between two words. */
    private fun firstLine(text: String, paint: TextPaint, line: Int, width: Float): String {
        if (layout(text, paint, line, width, Int.MAX_VALUE).lineCount == 1) return text
        val short = layout(text, paint, line, width - paint.measureText("…"), Int.MAX_VALUE)
        return text.substring(0, short.getLineEnd(0)).trimEnd { !it.isLetterOrDigit() && it !in "»)﴾" } + "…"
    }

    /** Ruled paper with its grain and the red line of the margin at [margin]; [pagesUnder] shows the edges of the pages below. */
    private fun Canvas.drawPaper(width: Float, height: Float, top: Float, line: Int, margin: Float, pagesUnder: Boolean) {
        val radius = 8f * unit
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        val sheet = RectF(0f, 0f, width, height)
        if (pagesUnder) {
            book.pagesUnder.forEachIndexed { i, color ->
                fill.color = color.toArgb()
                drawRoundRect(RectF(EDGE / 2 * i * unit, 0f, width, height - i * unit), radius, radius, fill)
            }
            sheet.set(EDGE * unit, 0f, width, height - 2 * unit)
        }
        fill.color = book.paper.toArgb()
        drawRoundRect(sheet, radius, radius, fill)
        val grain = BitmapFactory.decodeResource(context.resources, book.grain)
        fill.shader = BitmapShader(grain, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        fill.color = 0xFF000000.toInt()
        drawRoundRect(sheet, radius, radius, fill)

        val hair = Paint().apply { strokeWidth = unit }
        hair.color = book.rule.toArgb()
        var y = top + line * RULE_AT
        while (y < sheet.bottom - 3 * unit) {
            drawLine(sheet.left, y, sheet.right, y, hair)
            y += line
        }
        hair.color = book.margin.toArgb()
        drawLine(margin, sheet.top, margin, sheet.bottom, hair)
    }

    /** The shade where the page meets the spine. */
    private fun Canvas.drawSpine(width: Float, height: Float) {
        val from = width - 18 * unit
        val shade = Paint(Paint.ANTI_ALIAS_FLAG)
        shade.shader = LinearGradient(from, 0f, width, 0f, 0, book.gutter.toArgb(), Shader.TileMode.CLAMP)
        val radius = 8f * unit
        save()
        clipRect(from, 0f, width, height)
        drawRoundRect(RectF(0f, 0f, width, height - if (height > STRIP * unit + 1) 2 * unit else 0f), radius, radius, shade)
        restore()
    }

    /** Writes [text] on the ruled lines, starting on line [row]. */
    private fun Canvas.write(text: StaticLayout, left: Float, top: Float, line: Int, row: Int) {
        save()
        translate(left, top + line * row)
        text.draw(this)
        restore()
    }

    private fun Canvas.moon(note: NotebookNote, x: Float, y: Float, size: Float) {
        val pencil = note.pencil(book)
        drawPencilMoon(
            BitmapFactory.decodeResource(context.resources, pencil.small),
            BitmapFactory.decodeResource(context.resources, book.ringSmall),
            x, y, size, note.lit.coerceIn(0f, 1f),
        )
    }

    private class OnRules(private val line: Int) : LineHeightSpan {
        override fun chooseHeight(text: CharSequence?, start: Int, end: Int, spanstartv: Int, lineHeight: Int, fm: Paint.FontMetricsInt) {
            fm.descent = (line * (1 - RULE_AT + 0.13f)).roundToInt()
            fm.ascent = fm.descent - line
            fm.top = fm.ascent
            fm.bottom = fm.descent
        }
    }

    private class Printed(private val font: Typeface) : MetricAffectingSpan() {
        override fun updateMeasureState(paint: TextPaint) = apply(paint)
        override fun updateDrawState(paint: TextPaint) = apply(paint)
        private fun apply(paint: TextPaint) {
            paint.typeface = font
            paint.textSize *= 0.75f
        }
    }

    private companion object {
        // All in dp.
        /** What the phone keeps for itself beside the page. */
        const val AROUND = 121
        const val MAX_SCREEN = 440
        const val MAX_PIXELS = 1000f
        /** Android cuts an opened notification that is taller. */
        const val MAX_HEIGHT = 239f
        const val STRIP = 48f
        const val STRIP_NARROWER = 34f

        const val MARGIN = 38f
        const val TEXT_GAP = 9f
        const val LEFT = 12f
        const val EDGE = 5f
        /** Room for the tall letters of the title. */
        const val TOP = 15f
        const val BOTTOM = 8f
        const val MOON = 28f
        const val TITLE = 21f
        /** How much of a line lies above its rule, as on the app's pages. */
        const val RULE_AT = 26f / 34f
        /** The size of the words: the usual one, and the smallest that a very long text may come down to. */
        const val TEXT = 15f
        const val SMALLEST_TEXT = 11.5f
        const val LINE = 1.65f
    }
}
