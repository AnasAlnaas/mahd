package ly.mahd.app.ui.theme

import androidx.annotation.DrawableRes
import androidx.compose.material3.Typography
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import ly.mahd.app.R

// The notebook (see DIRECTION.md): ruled paper, pencil and coloured pens.

/** One coloured pencil: the moon it draws (large, and small for marks in a line of text) and its colour as ink. */
@Immutable
data class Pencil(
    @param:DrawableRes val large: Int,
    @param:DrawableRes val small: Int,
    /** The pencil itself and its strokes. */
    val stroke: Color,
    /** Words written with it: dark (by night, light) enough to read on the paper. */
    val text: Color,
)

@Immutable
data class NotebookColors(
    /** The cover, around the page and behind the tabs. */
    val cover: Color,
    /** The edges of the pages lying under this one, the lowest first. */
    val pagesUnder: List<Color>,
    val paper: Color,
    /** The plain paper inside a pen frame: a little lighter than the page, so what can be tapped stands off it. */
    val slip: Color,
    @param:DrawableRes val grain: Int,
    /** Printed on the paper: the lines, and the red line of the margin. */
    val rule: Color,
    val margin: Color,
    /** The shade where the page meets the spine. */
    val gutter: Color,
    /** Printed text, and the pen the notebook is written with. */
    val print: Color,
    val ink: Color,
    /** The pen line around anything that can be tapped. */
    val frame: Color,
    /** The red pen: emergencies and late doses only. */
    val red: Color,
    /** Tonight's moon; its dark side is shaded in graphite by day and left as dark paper by night. */
    val sun: Pencil,
    val shadeAlpha: Float,
    /** Vaccines (blue in the father's notebook), skills, growth, and the pages about the mother herself. */
    val rose: Pencil,
    val gold: Pencil,
    val teal: Pencil,
    val violet: Pencil,
    @param:DrawableRes val ringLarge: Int,
    @param:DrawableRes val ringSmall: Int,
    /** The paper tabs: today, vaccines, skills, growth, index. */
    val tabs: List<Color>,
)

private val DayPaper = NotebookColors(
    cover = Color(0xFF8797A1),
    pagesUnder = listOf(Color(0xFFD9D8D2), Color(0xFFEBEAE5)),
    paper = Color(0xFFFAF9F5),
    slip = Color(0xFFFFFFFF),
    grain = R.drawable.paper_grain,
    rule = Color(0xFFDDE6EE),
    margin = Color(0xFFF1CDD0),
    gutter = Color(0x2B343846),
    print = Color(0xFF2C2D31),
    ink = Color(0xFF2A3D70),
    frame = Color(0xFF7C88A8),
    red = Color(0xFFB3262E),
    sun = Pencil(R.drawable.moon_large_sun, R.drawable.moon_small_sun, Color(0xFF3E4048), Color(0xFF2C2D31)),
    shadeAlpha = 0.92f,
    rose = Pencil(R.drawable.moon_large_rose, R.drawable.moon_small_rose, Color(0xFFB44266), Color(0xFF9C3556)),
    gold = Pencil(R.drawable.moon_large_gold, R.drawable.moon_small_gold, Color(0xFFD49228), Color(0xFF7C5600)),
    teal = Pencil(R.drawable.moon_large_teal, R.drawable.moon_small_teal, Color(0xFF2C7C78), Color(0xFF23635F)),
    violet = Pencil(R.drawable.moon_large_violet, R.drawable.moon_small_violet, Color(0xFF7A5A9C), Color(0xFF654A87)),
    ringLarge = R.drawable.moon_large_ring,
    ringSmall = R.drawable.moon_small_ring,
    tabs = listOf(Color(0xFFECE7D8), Color(0xFFEEDCE1), Color(0xFFF0E3C9), Color(0xFFD5E4E1), Color(0xFFE4E3DF)),
)

private val NightPaper = NotebookColors(
    cover = Color(0xFF12151B),
    pagesUnder = listOf(Color(0xFF1B2028), Color(0xFF212731)),
    paper = Color(0xFF262D38),
    slip = Color(0xFF303947),
    grain = R.drawable.paper_grainn,
    rule = Color(0xFF313A47),
    margin = Color(0xFF5A3F48),
    gutter = Color(0x6B000000),
    print = Color(0xFFE2DED4),
    ink = Color(0xFFF1E7CF),
    frame = Color(0xFF97A0AF),
    red = Color(0xFFF0A09B),
    sun = Pencil(R.drawable.moon_large_sunn, R.drawable.moon_small_sunn, Color(0xFFEDE3CA), Color(0xFFE2DED4)),
    shadeAlpha = 0f,
    rose = Pencil(R.drawable.moon_large_rosen, R.drawable.moon_small_rosen, Color(0xFFE791A9), Color(0xFFF0A6BA)),
    gold = Pencil(R.drawable.moon_large_goldn, R.drawable.moon_small_goldn, Color(0xFFEDBD5D), Color(0xFFEDBD5D)),
    teal = Pencil(R.drawable.moon_large_tealn, R.drawable.moon_small_tealn, Color(0xFF7DC6BD), Color(0xFF92D2CA)),
    violet = Pencil(R.drawable.moon_large_violetn, R.drawable.moon_small_violetn, Color(0xFFC2A6E2), Color(0xFFCDB6EA)),
    ringLarge = R.drawable.moon_large_ringn,
    ringSmall = R.drawable.moon_small_ringn,
    tabs = listOf(Color(0xFF1F252F), Color(0xFF2B2530), Color(0xFF2B2A2C), Color(0xFF1D2C32), Color(0xFF232932)),
)

// The father's notebook: a blue pencil where the mother's has the rose one, and a bluer cover.
private val FatherDayPaper = DayPaper.copy(
    cover = Color(0xFF7D93AE),
    rose = Pencil(R.drawable.moon_large_blue, R.drawable.moon_small_blue, Color(0xFF345C9E), Color(0xFF28508F)),
    tabs = DayPaper.tabs.mapIndexed { i, c -> if (i == 1) Color(0xFFD9E2F0) else c },
)
private val FatherNightPaper = NightPaper.copy(
    rose = Pencil(R.drawable.moon_large_bluen, R.drawable.moon_small_bluen, Color(0xFF9DB9EE), Color(0xFFB4CBF6)),
    tabs = NightPaper.tabs.mapIndexed { i, c -> if (i == 1) Color(0xFF222C3E) else c },
)

internal fun notebookColors(dark: Boolean, father: Boolean): NotebookColors = when {
    father -> if (dark) FatherNightPaper else FatherDayPaper
    else -> if (dark) NightPaper else DayPaper
}

val LocalNotebook = staticCompositionLocalOf { DayPaper }

// ---------- Type ----------

/** Handwriting: the page's heading, names, the titles of sections and notes beside a drawing. */
private val Hand = FontFamily(Font(R.font.aref_ruqaa))

/** Printed text and everything that can be tapped, one variable file. It also has the Qur'an's brackets and pause marks. */
private val Naskh = FontFamily(
    listOf(400, 500, 600, 700).map { w ->
        Font(
            R.font.noto_naskh_arabic,
            weight = FontWeight(w),
            variationSettings = FontVariation.Settings(FontVariation.weight(w)),
        )
    },
)

/** The height of one ruled line. Everything written on a page takes a whole number of lines. */
val LINE = 34.sp

/**
 * Arabic needs no letter-spacing (it breaks the joins). The line's extra height is kept above the first line and below
 * the last one too (no trimming), because Arabic descenders reach deep below the baseline.
 */
private fun notebookStyle(family: FontFamily, size: Int, weight: FontWeight, line: TextUnit) = TextStyle(
    fontFamily = family,
    fontSize = size.sp,
    lineHeight = line,
    fontWeight = weight,
    letterSpacing = TextUnit.Unspecified,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

private val Regular = FontWeight.Normal
private val Medium = FontWeight.Medium
private val SemiBold = FontWeight.SemiBold

/** Every text style of the notebook. */
object NotebookType {
    // Written on the ruled lines: one line high, except the page's heading (two).
    /** The one thing the page says ("7 أشهر و3 أيام"). */
    val heading = notebookStyle(Hand, 38, Regular, LINE * 2)
    /** The title of a section, or handwritten words inside the text. */
    val hand = notebookStyle(Hand, 25, Regular, LINE)
    val entry = notebookStyle(Naskh, 20, SemiBold, LINE)
    val verse = notebookStyle(Naskh, 20, Medium, LINE)
    val body = notebookStyle(Naskh, 18, Medium, LINE)
    val small = notebookStyle(Naskh, 16, Medium, LINE)

    /** What a framed entry, a button or a choice says. */
    val label = notebookStyle(Naskh, 18, SemiBold, LINE)
    /** The words under a framed entry's label. */
    val hint = small

    // Off the lines: beside a drawing, or around the page.
    /** The name at the top of the page. */
    val name = notebookStyle(Hand, 26, Regular, LINE)
    /** A pencilled note beside a drawing. */
    val note = notebookStyle(Hand, 22, Regular, 30.sp)
    val tab = notebookStyle(Naskh, 16, SemiBold, 26.sp)
}

/** The same type under Material's names, for the few Material pieces left (the calendar, menus). */
internal val NotebookTypography = Typography().run {
    fun print(size: Int, line: Int, weight: FontWeight = Medium) = notebookStyle(Naskh, size, weight, line.sp)
    copy(
        displayLarge = notebookStyle(Hand, 46, Regular, 72.sp),
        displayMedium = notebookStyle(Hand, 40, Regular, 64.sp),
        displaySmall = notebookStyle(Hand, 34, Regular, 56.sp),
        headlineLarge = notebookStyle(Hand, 30, Regular, 48.sp),
        headlineMedium = notebookStyle(Hand, 27, Regular, 44.sp),
        headlineSmall = notebookStyle(Hand, 24, Regular, 38.sp),
        titleLarge = print(20, 32, SemiBold),
        titleMedium = print(18, 28, SemiBold),
        titleSmall = print(16, 26, SemiBold),
        bodyLarge = print(18, 30),
        bodyMedium = print(16, 26),
        bodySmall = print(15, 24),
        labelLarge = print(17, 26, SemiBold),
        labelMedium = print(15, 24, SemiBold),
        labelSmall = print(14, 22, SemiBold),
    )
}
