package ly.mahd.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ly.mahd.app.R
import java.io.File
import java.io.FileOutputStream

/**
 * A picture the mother can send on WhatsApp: the child's name, age and the skills they have reached.
 * Drawn with Android's own Canvas (no library). Text goes through [StaticLayout], which shapes Arabic
 * correctly and lays right-to-left text out from the right.
 */
object ShareCard {
    private const val WIDTH = 1080
    private const val HEIGHT = 1350
    private const val MARGIN = 72

    // The notebook's day colours (see Notebook.kt): a card is always a daytime page.
    private const val COVER = 0xFF8797A1.toInt()
    private const val PAPER = 0xFFFAF9F5.toInt()
    private const val RULE = 0xFFCBD9E4.toInt()
    private const val INK = 0xFF2A3D70.toInt()
    private const val PRINT = 0xFF2C2D31.toInt()
    private const val GOLD = 0xFF7C5600.toInt()
    private const val TEAL = 0xFF23635F.toInt()
    private const val RED = 0xFFB3262E.toInt()

    class Content(
        val appName: String,
        val tagline: String,
        /** e.g. "إنجازات Omar" */
        val title: String,
        /** e.g. "10 أشهر · مهارات عمر 9 أشهر" */
        val subtitle: String,
        val achievements: List<String>,
        /** e.g. "ظهرت 5 من أصل 13" */
        val countLine: String,
        val footer: String,
    )

    fun render(context: Context, content: Content): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pen = Pen(context, canvas)
        val inner = WIDTH - MARGIN * 2
        pen.page()
        pen.stageMoons(centerY = 140f)

        // Lay everything out first, so the whole block can be centred between the moons and the footer.
        val textWidth = inner - MOON_COLUMN
        val layouts = content.achievements.take(5).map { pen.layout(it, 40f, PRINT, hand = false, textWidth, Layout.Alignment.ALIGN_NORMAL, 2) }
        val name = pen.layout(content.appName, 92f, INK, hand = true, inner, maxLines = 1)
        val tagline = pen.layout(content.tagline, 34f, PRINT, hand = false, inner, maxLines = 2)
        val title = pen.layout(content.title, 76f, INK, hand = true, inner, maxLines = 1)
        val subtitle = pen.layout(content.subtitle, 40f, GOLD, hand = false, inner, maxLines = 2)
        val count = pen.layout(content.countLine, 46f, GOLD, hand = true, inner, maxLines = 1)
        val gap = 14f
        val block = name.height + tagline.height + 30f + title.height + subtitle.height + 30f +
            layouts.sumOf { it.height } + gap * layouts.size + 16f + count.height
        val areaTop = 200f
        val areaBottom = HEIGHT - 140f
        var y = areaTop + ((areaBottom - areaTop - block) / 2f).coerceAtLeast(0f)

        y += pen.draw(name, y)
        y += pen.draw(tagline, y) + 30f
        y += pen.draw(title, y)
        y += pen.draw(subtitle, y) + 30f

        // The skills, written on ruled lines, each with its full moon in the margin.
        layouts.forEach { l ->
            for (i in 0 until l.lineCount) pen.rule(y + l.getLineBaseline(i) + 16f)
            pen.fullMoon(WIDTH - MARGIN - 32f, y + l.getLineBottom(0) / 2f, 56f)
            y += pen.draw(l, y) + gap
        }
        pen.draw(count, y + 16f)
        pen.footer(content.footer)
        return bitmap
    }

    /** Room for a moon at the start of a line. */
    private const val MOON_COLUMN = 90

    /** Saves the picture (off the main thread, so the screen does not stutter) and opens Android's share sheet. */
    suspend fun share(context: Context, bitmap: Bitmap, chooserTitle: String, fileName: String = "atwar-achievements.png") {
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "share").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            File(dir, fileName).also { file ->
                FileOutputStream(file).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            }
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val send = Intent(Intent.ACTION_SEND)
            .setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, chooserTitle))
    }

    /** The notebook's paper, pencil moons and pens, on an Android canvas. */
    private class Pen(private val context: Context, private val canvas: Canvas) {
        private val hand = context.resources.getFont(R.font.aref_ruqaa)
        private val naskh = context.resources.getFont(R.font.noto_naskh_arabic)
        private val moon = BitmapFactory.decodeResource(context.resources, R.drawable.moon_small_gold)
        private val ring = BitmapFactory.decodeResource(context.resources, R.drawable.moon_small_ring)

        /** A page of paper, [height] tall, with the cover showing round it. */
        fun page(height: Float = HEIGHT.toFloat()) {
            canvas.drawColor(COVER)
            val paper = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = PAPER
                setShadowLayer(14f, 0f, 6f, 0x40000000)
            }
            canvas.drawRoundRect(RectF(24f, 24f, WIDTH - 24f, height - 24f), 16f, 16f, paper)
        }

        fun rule(y: Float) = canvas.drawLine(MARGIN.toFloat(), y, (WIDTH - MARGIN).toFloat(), y, Paint().apply { color = RULE; strokeWidth = 3f })

        fun fullMoon(x: Float, y: Float, size: Float) = moonAt(x, y, size, 1f)

        /** The launcher icon's three moons, crescent to full (the stages أطوار is named after). */
        fun stageMoons(centerY: Float) = listOf(0.25f, 0.5f, 1f).forEachIndexed { i, lit ->
            moonAt(WIDTH / 2f + (1 - i) * 124f, centerY, 92f, lit)
        }

        private fun moonAt(x: Float, y: Float, size: Float, lit: Float) = canvas.drawPencilMoon(moon, ring, x, y, size, lit)

        fun layout(
            text: String,
            size: Float,
            color: Int,
            hand: Boolean,
            width: Int,
            alignment: Layout.Alignment = Layout.Alignment.ALIGN_CENTER,
            maxLines: Int = Int.MAX_VALUE,
        ): StaticLayout {
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size
                this.color = color
                typeface = if (hand) this@Pen.hand else naskh
                if (!hand) fontVariationSettings = "'wght' 600"
            }
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(alignment)
                .setMaxLines(maxLines)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
        }

        /** Draws the text with its top at [top], starting at [left]; returns its height. */
        fun draw(text: StaticLayout, top: Float, left: Float = MARGIN.toFloat()): Float {
            canvas.save()
            canvas.translate(left, top)
            text.draw(canvas)
            canvas.restore()
            return text.height.toFloat()
        }

        fun footer(text: String) {
            val line = layout(text, 34f, PRINT, hand = false, WIDTH - MARGIN * 2, maxLines = 1)
            draw(line, HEIGHT - 48f - line.height)
        }
    }

    /** What someone who looks after the child for a few hours needs to know, on one picture. */
    class Care(
        val title: String,
        val subtitle: String,
        val eatsTitle: String,
        val eats: List<String>,
        val avoidTitle: String,
        val avoid: List<String>,
        val emergencyTitle: String,
        val emergency: List<String>,
        val note: String?,
        val footer: String,
    ) {
        val spoken: String
            get() = (listOf(title, subtitle, eatsTitle) + eats + (if (avoid.isEmpty()) emptyList() else listOf(avoidTitle) + avoid) + emergencyTitle + emergency + listOfNotNull(note))
                .joinToString("\n")
    }

    /** As tall as its words need. */
    fun renderCare(context: Context, content: Care): Bitmap {
        val inner = WIDTH - MARGIN * 2
        val dots = 46 // room for a dot before each line
        val measure = Pen(context, Canvas())
        class Part(val text: StaticLayout, val before: Float, val dot: Int?, val ruled: Boolean)
        val parts = buildList {
            fun add(text: String, size: Float, color: Int, hand: Boolean, before: Float) =
                add(Part(measure.layout(text, size, color, hand, inner), before, dot = null, ruled = false))
            fun section(title: String, lines: List<String>, color: Int) {
                if (lines.isEmpty()) return
                add(Part(measure.layout(title, 62f, color, hand = true, inner, Layout.Alignment.ALIGN_NORMAL), 26f, dot = null, ruled = false))
                lines.forEach { add(Part(measure.layout(it, 41f, PRINT, hand = false, inner - dots, Layout.Alignment.ALIGN_NORMAL), 4f, color, ruled = true)) }
            }
            add(content.title, 100f, INK, hand = true, before = 0f)
            add(content.subtitle, 38f, PRINT, hand = false, before = 0f)
            section(content.eatsTitle, content.eats, TEAL)
            section(content.avoidTitle, content.avoid, GOLD)
            section(content.emergencyTitle, content.emergency, RED)
            content.note?.let { add(it, 32f, PRINT, hand = false, before = 30f) }
            add(content.footer, 32f, PRINT, hand = false, before = if (content.note == null) 30f else 0f)
        }
        val top = 60f
        val height = top + parts.sumOf { (it.before + it.text.height).toDouble() }.toFloat() + 64f
        val bitmap = Bitmap.createBitmap(WIDTH, height.toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pen = Pen(context, canvas)
        pen.page(height)
        var y = top
        for (part in parts) {
            y += part.before
            if (part.ruled) for (i in 0 until part.text.lineCount) pen.rule(y + part.text.getLineBaseline(i) + 14f)
            part.dot?.let { color ->
                canvas.drawCircle(WIDTH - MARGIN - 14f, y + part.text.getLineBottom(0) / 2f + 2f, 9f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
            }
            y += pen.draw(part.text, y)
        }
        return bitmap
    }

    /** Two photos of a child side by side, each with its age (and date, weight) underneath. */
    class Comparison(
        /** e.g. "سارة: من 4 أشهر إلى سنة" */
        val title: String,
        val older: Bitmap,
        /** e.g. "4 أشهر\n1 أكتوبر 2025\n6.4 كغ" */
        val olderLabel: String,
        val newer: Bitmap,
        val newerLabel: String,
        val footer: String,
    )

    fun renderComparison(context: Context, content: Comparison): Bitmap {
        val bitmap = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val pen = Pen(context, canvas)
        pen.page()
        pen.stageMoons(centerY = 120f)

        var y = 190f
        y += pen.draw(pen.layout(content.title, 62f, INK, hand = true, WIDTH - MARGIN * 2, maxLines = 2), y) + 30f

        // Arabic reads from the right, so the older photo is on the right and the newer one on the left.
        val gap = 36f
        val panelWidth = (WIDTH - MARGIN * 2 - gap) / 2f
        val panelHeight = panelWidth * 4f / 3f
        listOf(
            Triple(content.older, content.olderLabel, WIDTH - MARGIN - panelWidth),
            Triple(content.newer, content.newerLabel, MARGIN.toFloat()),
        ).forEach { (photo, label, left) ->
            // A print glued to the page: the photo with a white border.
            val print = RectF(left, y, left + panelWidth, y + panelHeight)
            canvas.drawRect(print, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); setShadowLayer(8f, 0f, 3f, 0x45000000) })
            drawPhoto(canvas, photo, RectF(print).apply { inset(14f, 14f) })
            pen.draw(pen.layout(label, 38f, INK, hand = false, panelWidth.toInt(), maxLines = 3), y + panelHeight + 18f, left)
        }
        pen.footer(content.footer)
        return bitmap
    }

    /** Draws [photo] filling [dst], cropped from the middle like the album does. */
    private fun drawPhoto(canvas: Canvas, photo: Bitmap, dst: RectF) {
        val dstRatio = dst.width() / dst.height()
        val srcRatio = photo.width.toFloat() / photo.height
        val src = if (srcRatio > dstRatio) {
            val w = (photo.height * dstRatio).toInt()
            val x = (photo.width - w) / 2
            Rect(x, 0, x + w, photo.height)
        } else {
            val h = (photo.width / dstRatio).toInt()
            val top = (photo.height - h) / 2
            Rect(0, top, photo.width, top + h)
        }
        canvas.drawBitmap(photo, src, dst, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
    }
}
