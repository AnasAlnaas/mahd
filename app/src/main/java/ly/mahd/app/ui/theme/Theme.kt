package ly.mahd.app.ui.theme

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// The notebook's own colours, type and drawing are in Notebook.kt; this file dresses Material's pieces (the calendar,
// menus) in the same paper and ink, and holds the health colours and the motion.

/** The notebook's paper, ink and pencils under Material's names. */
private fun materialColors(book: NotebookColors, dark: Boolean): ColorScheme =
    (if (dark) darkColorScheme() else lightColorScheme()).copy(
        primary = book.rose.text,
        onPrimary = book.paper,
        primaryContainer = book.tabs[1],
        onPrimaryContainer = book.print,
        secondary = book.teal.text,
        onSecondary = book.paper,
        secondaryContainer = book.tabs[3],
        onSecondaryContainer = book.print,
        tertiary = book.gold.text,
        onTertiary = book.paper,
        tertiaryContainer = book.tabs[2],
        onTertiaryContainer = book.print,
        error = book.red,
        onError = book.paper,
        background = book.paper,
        onBackground = book.print,
        surface = book.paper,
        onSurface = book.print,
        surfaceVariant = book.rule,
        onSurfaceVariant = book.print,
        surfaceTint = book.paper,
        outline = book.frame,
        outlineVariant = book.rule,
        surfaceContainerLowest = book.slip,
        surfaceContainerLow = book.slip,
        surfaceContainer = book.slip,
        surfaceContainerHigh = book.slip,
        surfaceContainerHighest = book.slip,
    )

/** Extra colours for health states (normal / attention / warning). */
@Immutable
data class StatusColors(
    val good: Color,
    val attention: Color,
    val chartBand: Color,
    val chartMedian: Color,
)

private val LightStatus = StatusColors(
    good = Color(0xFF2E7D32),
    attention = Color(0xFFB45309),
    chartBand = Color(0x332E7D32),
    chartMedian = Color(0xFF2E7D32),
)

private val DarkStatus = StatusColors(
    good = Color(0xFF8BD18F),
    attention = Color(0xFFFFB870),
    chartBand = Color(0x408BD18F),
    chartMedian = Color(0xFF8BD18F),
)

val LocalStatusColors = staticCompositionLocalOf { LightStatus }

private val PaperShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(6.dp),
)

/**
 * Material 3 Expressive's motion: springs with a little bounce for things that move, no bounce for fades.
 * Same values as Material's own expressive scheme, which material3 1.4 keeps internal; when 1.5 is stable,
 * MahdTheme can switch to MaterialExpressiveTheme(motionScheme = MotionScheme.expressive()) and these can go.
 */
object AppMotion {
    fun <T> fastSpatial(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.6f, stiffness = 800f)
    fun <T> defaultSpatial(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.8f, stiffness = 380f)
    fun <T> slowSpatial(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.8f, stiffness = 200f)
    fun <T> fastEffects(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 3800f)
    fun <T> defaultEffects(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 1600f)
    fun <T> slowEffects(): FiniteAnimationSpec<T> = spring(dampingRatio = 1f, stiffness = 800f)
}

@Composable
fun MahdTheme(dark: Boolean = isSystemInDarkTheme(), father: Boolean = false, content: @Composable () -> Unit) {
    val book = notebookColors(dark, father)
    CompositionLocalProvider(
        LocalStatusColors provides if (dark) DarkStatus else LightStatus,
        LocalNotebook provides book,
    ) {
        MaterialTheme(colorScheme = materialColors(book, dark), shapes = PaperShapes, typography = NotebookTypography, content = content)
    }
}

/** The pencil of a milestone domain (social, language, cognitive, movement). */
@Composable
fun domainPencil(domainId: String): Pencil = LocalNotebook.current.run {
    when (domainId) {
        "social" -> rose
        "language" -> teal
        "cognitive" -> gold
        else -> violet
    }
}
