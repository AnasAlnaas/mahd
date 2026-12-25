package ly.mahd.app.util

import android.content.Context
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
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
import ly.mahd.app.ui.theme.notebookColors
import kotlin.math.roundToInt

/** True when the app's own setting, or the phone, asks for dark colours. */
fun isNight(context: Context): Boolean = when (context.app.prefs.themeMode.value) {
    ThemeMode.SYSTEM -> context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/**
 * Writes on paper outside the app's own window (a notification, the slip on the home screen), where Android offers none
 * of the app's fonts: what it draws becomes a picture. The colours are those of the notebook, by day or [dark].
 */
abstract class PaperPainter(protected val context: Context, protected val dark: Boolean = isNight(context)) {
    val book = notebookColors(dark, father = context.app.prefs.parent.value == Parent.FATHER)

    /** Pixels per dp. */
    protected abstract val unit: Float

    protected val hand: Typeface = context.resources.getFont(R.font.aref_ruqaa)
    protected val naskh: Typeface = context.resources.getFont(R.font.noto_naskh_arabic)

    protected fun paint(sizeDp: Float, color: Int, typeface: Typeface, weight: Int? = null) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = sizeDp * unit
        this.color = color
        this.typeface = typeface
        if (weight != null) fontVariationSettings = "'wght' $weight"
    }

    /** Text for the ruled lines: every line of it is exactly [line] pixels tall, standing just above its rule. */
    protected fun layout(text: CharSequence, paint: TextPaint, line: Int, width: Float, maxLines: Int): StaticLayout {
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
    protected fun title(text: String, sizeDp: Float, line: Int, width: Float, maxLines: Int): StaticLayout {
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

    /** Writes [text] on the ruled lines, starting on line [row]. */
    protected fun Canvas.write(text: StaticLayout, left: Float, top: Float, line: Int, row: Int) {
        save()
        translate(left, top + line * row)
        text.draw(this)
        restore()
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

    protected companion object {
        /** How much of a line lies above its rule, as on the app's pages. */
        const val RULE_AT = 26f / 34f
    }
}
