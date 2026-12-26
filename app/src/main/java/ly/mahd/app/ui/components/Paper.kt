package ly.mahd.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.AbsoluteRoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import ly.mahd.app.R
import ly.mahd.app.ui.theme.AppMotion
import ly.mahd.app.ui.theme.LINE
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookColors
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.ui.theme.Pencil
import kotlin.math.roundToInt

/** Where the red margin line runs, and where writing starts and ends beside it. */
private val MARGIN = 47.dp
private val TEXT_START = 58.dp
private val TEXT_END = 16.dp

/** How much of a line lies above the ruled line it is written on. */
private const val RULE_AT = 26f / 34f

private val PAGE_SHAPE = AbsoluteRoundedCornerShape(bottomLeft = 9.dp)

/** How far this page's left edge lies inside the pages under it. */
val PAGE_EDGE = 8.dp

/** The edges of the pages lying under the open one. */
@Composable
fun PagesUnder() {
    val book = LocalNotebook.current
    book.pagesUnder.forEachIndexed { i, color ->
        Box(Modifier.fillMaxSize().absolutePadding(left = 3.dp * (i + 1), bottom = 3.dp - 2.dp * i).background(color, PAGE_SHAPE))
    }
}

/** The paper's grain, laid over a surface of it. */
@Composable
internal fun rememberFibres(): ShaderBrush {
    val grain = ImageBitmap.imageResource(LocalNotebook.current.grain)
    return remember(grain) { ShaderBrush(ImageShader(grain, TileMode.Repeated, TileMode.Repeated)) }
}

/** One leaf of the notebook, filling its place, with [header] written across the top (null = none). */
@Composable
fun NotebookSheet(
    header: (@Composable RowScope.() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val book = LocalNotebook.current
    val fibres = rememberFibres()
    Column(
        modifier
            .fillMaxSize()
            .absolutePadding(left = PAGE_EDGE)
            .shadow(6.dp, PAGE_SHAPE)
            .background(book.paper, PAGE_SHAPE)
            .clip(PAGE_SHAPE)
            .drawWithContent {
                drawRect(fibres)
                drawContent()
                // The spine's shade falls over whatever is on the page.
                val shade = 30.dp.toPx()
                drawRect(
                    Brush.horizontalGradient(listOf(Color.Transparent, book.gutter), startX = size.width - shade, endX = size.width),
                    topLeft = Offset(size.width - shade, 0f),
                    size = Size(shade, size.height),
                )
            },
    ) {
        CompositionLocalProvider(LocalContentColor provides book.print) {
            if (header == null) {
                Spacer(Modifier.statusBarsPadding())
            } else {
                Row(
                    Modifier.statusBarsPadding().fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    content = header,
                )
            }
            Box(Modifier.weight(1f).fillMaxWidth(), content = content)
        }
    }
}

/**
 * A page opened from another one: the same notebook with no tabs at its foot, and the way back beside its [title].
 * [content] is a [NotebookPage] or a [NotebookList].
 */
@Composable
fun NotebookScreen(title: String, onBack: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    OpenNotebook(
        header = {
            PenIconButton(R.drawable.ic_back, stringResource(R.string.action_back), onBack)
            Text(
                title,
                Modifier.weight(1f).semantics { heading() },
                color = LocalNotebook.current.ink,
                style = NotebookType.name,
                maxLines = 1,
                autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 26.sp, stepSize = 1.sp),
            )
        },
        content = content,
    )
}

/** The notebook lying open at one page, filling the window: its cover shows at the foot. The keyboard pushes it up. */
@Composable
fun OpenNotebook(header: (@Composable RowScope.() -> Unit)?, content: @Composable BoxScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(LocalNotebook.current.cover)
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .padding(bottom = 10.dp),
    ) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            PagesUnder()
            NotebookSheet(header, content = content)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Writing on the lines
// ---------------------------------------------------------------------------------------------

/**
 * How a page is written: the phone's text size, one line's height, and where the words start and end.
 *
 * Android 14 and later grow small text more than large text, so the lines and the writing would drift apart. A page
 * therefore switches Android's own scaling off and grows the writing and the lines by this one [scale]: every text on it
 * must take its style through [grown]. A line is a whole number of pixels ([linePx]), so no rounding adds up down a
 * long page.
 */
private class Writing(val scale: Float, val linePx: Int, val start: Dp, val end: Dp)

private val LocalWriting = staticCompositionLocalOf<Writing?> { null }

/** Text and lines inside [content] grow together with the phone's text size (see [Writing]). */
@Composable
private fun WritingPaper(start: Dp = TEXT_START, end: Dp = TEXT_END, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val writing = remember(density, start, end) {
        Writing(density.fontScale, (LINE.value * density.fontScale * density.density).roundToInt(), start, end)
    }
    CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1f), LocalWriting provides writing, content = content)
}

/** This style at the page's text size, growing no further than [max]. */
@Composable
fun TextStyle.grown(max: Float = Float.MAX_VALUE): TextStyle {
    val writing = LocalWriting.current ?: return this
    val density = LocalDensity.current.density
    val lines = lineHeight.value / LINE.value
    // Text rounds a line's height up to whole pixels: ask for a hair less than the ruled line, to get exactly it.
    return if (writing.scale <= max && lines == lines.roundToInt().toFloat()) {
        copy(fontSize = fontSize * writing.scale, lineHeight = ((writing.linePx * lines - 0.05f) / density).sp)
    } else {
        val scale = writing.scale.coerceAtMost(max)
        copy(fontSize = fontSize * scale, lineHeight = lineHeight * scale)
    }
}

/** The height of [lines] ruled lines at the page's text size. */
@Composable
fun lineHeight(lines: Int = 1): Dp {
    val writing = LocalWriting.current
    return if (writing == null) (LINE.value * lines).dp else (writing.linePx * lines / LocalDensity.current.density).dp
}

/** Rounds the height up to a whole number of lines, with the content in the middle, so what follows stays on the lines. */
@Composable
fun Modifier.wholeLines(atLeast: Int = 1): Modifier {
    val pitch = lineHeight()
    return layout { measurable, constraints ->
        val line = pitch.roundToPx()
        val placeable = measurable.measure(constraints.copy(minHeight = 0))
        val lines = ((placeable.height + line - 1) / line).coerceAtLeast(atLeast)
        layout(placeable.width, lines * line) { placeable.place(0, (lines * line - placeable.height) / 2) }
    }
}

/** The ruled lines from [top] down, and the red line of the margin. */
private fun DrawScope.drawLines(book: NotebookColors, top: Float, line: Float) {
    val hair = 1.dp.toPx()
    var y = top + line * RULE_AT
    while (y < size.height) {
        if (y >= 0f) drawLine(book.rule, Offset(0f, y), Offset(size.width, y), hair)
        y += line
    }
    val x = size.width - MARGIN.toPx()
    drawLine(book.margin, Offset(x, top.coerceAtLeast(0f)), Offset(x, size.height), hair)
}

/** What scrolls away fades into the paper under the page's header. */
private fun DrawScope.drawTopFade(book: NotebookColors) {
    val fade = 14.dp.toPx()
    drawRect(Brush.verticalGradient(listOf(book.paper, book.paper.copy(alpha = 0f)), endY = fade), size = Size(size.width, fade))
}

/**
 * A ruled page that scrolls: [art] is a drawing on the plain top of the page, [art height][artHeight] tall, and
 * [content] is written on the lines under it. Everything in [content] must be a whole number of lines tall
 * (the first [NotebookType] styles are; [wholeLines] makes anything else so), so the writing stays on the lines at any
 * text size.
 */
@Composable
fun NotebookPage(
    artHeight: Dp = 0.dp,
    scroll: ScrollState = rememberScrollState(),
    art: @Composable BoxScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val book = LocalNotebook.current
    WritingPaper {
        val pitch = lineHeight()
        BoxWithConstraints(Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        drawContent()
                        if (scroll.value > 0) drawTopFade(book)
                    }
                    .verticalScroll(scroll)
                    .heightIn(min = maxHeight)
                    .drawBehind { drawLines(book, artHeight.roundToPx().toFloat(), pitch.toPx()) },
            ) {
                Box(Modifier.fillMaxWidth().height(artHeight), content = art)
                content()
                BlankLine()
            }
        }
    }
}

/** A [NotebookPage] for a long list: only the lines on screen are made. Every item must be whole lines tall. */
@Composable
fun NotebookList(
    state: LazyListState = rememberLazyListState(),
    artHeight: Dp = 0.dp,
    art: (@Composable BoxScope.() -> Unit)? = null,
    content: LazyListScope.() -> Unit,
) {
    val book = LocalNotebook.current
    WritingPaper {
        val pitch = lineHeight()
        LazyColumn(
            Modifier
                .fillMaxSize()
                .drawWithContent {
                    val line = pitch.roundToPx()
                    val first = state.layoutInfo.visibleItemsInfo.firstOrNull()
                    val offset = first?.offset ?: 0
                    // Under the drawing while it is on screen, else in step with the first item (all are whole lines).
                    val top = if (art != null && first?.index == 0) offset + first.size else offset.mod(line) - line
                    drawLines(book, top.toFloat(), line.toFloat())
                    drawContent()
                    if (first != null && (first.index > 0 || offset < 0)) drawTopFade(book)
                },
            state = state,
        ) {
            if (art != null) item(key = "art") { Box(Modifier.fillMaxWidth().height(artHeight), content = art) }
            content()
            item(key = "end") { BlankLine() }
        }
    }
}

@Composable
fun BlankLine(modifier: Modifier = Modifier) = Spacer(modifier.height(lineHeight()))

/** Words written on the lines, beside the margin. */
@Composable
fun Written(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = NotebookType.body,
    color: Color = LocalContentColor.current,
    maxLines: Int = Int.MAX_VALUE,
) {
    Written(AnnotatedString(text), modifier, style, color, maxLines)
}

@Composable
fun Written(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    style: TextStyle = NotebookType.body,
    color: Color = LocalContentColor.current,
    maxLines: Int = Int.MAX_VALUE,
) {
    Text(text, modifier.fillMaxWidth().writingSpace(), color = color, style = style.grown(), maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

/**
 * Where a frame starts and ends. On a ruled page it stands beside the margin line, so the line does not run through its
 * words; one with a [mark] reaches over the line, to hold its mark in the margin. On a slip: from edge to edge.
 */
@Composable
internal fun Modifier.frameSpace(mark: Boolean = false): Modifier =
    if (onRuledPage()) padding(start = if (mark) FRAME_SIDE else MARGIN + 6.dp, end = FRAME_SIDE) else this

/** On a ruled page, and not on a slip or in a dialog, whose paper is plain. */
@Composable
private fun onRuledPage(): Boolean = LocalWriting.current?.start == TEXT_START

private val FRAME_SIDE = 10.dp

/** Inside a frame: how wide the margin is there, and the room from the margin line to the words. */
internal val FRAME_MARGIN = MARGIN - FRAME_SIDE
internal val FRAME_TEXT = TEXT_START - MARGIN

/** How far a frame hangs below its own lines, and where its pen line starts from its top: parts of a ruled line. */
private const val FRAME_DROP = 0.15f
private const val FRAME_TOP = 0.56f

/** How far the pen line starts from the top of a frame's place, and ends from its bottom. */
@Composable
internal fun frameInsets(): Pair<Dp, Dp> = if (onRuledPage()) lineHeight() * FRAME_TOP to 1.dp else 4.dp to 4.dp

/** Goes before the pen line: hangs the frame a little low, so the last line of its words has room under it. */
@Composable
internal fun Modifier.hungOnLines(): Modifier {
    if (!onRuledPage()) return this
    val pitch = lineHeight()
    return layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, placeable.height) { placeable.place(0, (pitch.toPx() * FRAME_DROP).roundToInt()) }
    }
}

/**
 * Goes after the pen line: the paper shows through a frame, so the words in it are written on the page's own lines. Off
 * the ruled lines they stand in the middle of the frame.
 */
@Composable
internal fun Modifier.wordsOnLines(): Modifier {
    val ruled = onRuledPage()
    val pitch = lineHeight()
    return layout { measurable, constraints ->
        val line = pitch.roundToPx()
        val placeable = measurable.measure(constraints.copy(minHeight = 0))
        // A few pixels over are rounding (in a dialog, off the ruled lines), not another line.
        val lines = ((placeable.height + line * 9 / 10) / line).coerceAtLeast(1)
        layout(placeable.width, (lines + 1) * line) {
            val top = if (ruled) line - (pitch.toPx() * FRAME_DROP).roundToInt() else line / 2
            placeable.place(0, top + (lines * line - placeable.height) / 2)
        }
    }
}

/** From where the writing starts to where it ends. */
@Composable
fun Modifier.writingSpace(): Modifier = LocalWriting.current.let { padding(start = it?.start ?: 0.dp, end = it?.end ?: 0.dp) }

/** The one thing the page says, two lines tall. It is large already, so it grows only a little with the phone's text size. */
@Composable
fun PageHeading(text: String) {
    val scale = LocalWriting.current?.scale ?: 1f
    val style = NotebookType.heading
    Written(
        text,
        Modifier.semantics { heading() },
        // Smaller letters, in the same two lines.
        style = if (scale > MAX_HEADING_SCALE) style.copy(fontSize = style.fontSize * (MAX_HEADING_SCALE / scale)) else style,
        color = LocalNotebook.current.ink,
    )
}

private const val MAX_HEADING_SCALE = 1.2f

/**
 * The title of a section, after a blank line: handwritten, with a highlighter drawn under the words in the colour of its
 * [pencil], so the eye finds the parts of a long page.
 */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, pencil: Pencil? = null, blankBefore: Boolean = true) =
    SectionTitle(AnnotatedString(text), modifier, pencil, blankBefore)

/** One swipe of a marker behind words that stand from [left] to [right] on a line [tall] pixels high. */
private fun DrawScope.drawSwipe(left: Float, right: Float, top: Float, tall: Float, color: Color) = drawPath(
    Path().apply {
        moveTo(right, top + tall * 0.46f)
        lineTo(left + 3.dp.toPx(), top + tall * 0.52f)
        lineTo(left, top + tall * 0.90f)
        lineTo(right - 4.dp.toPx(), top + tall * 0.86f)
        close()
    },
    color,
)

/** [text] in small print, with a marker of [color] swiped over the words at [marks] (none of them is cut between two lines). */
@Composable
fun MarkedText(text: String, marks: List<IntRange>, color: Color, maxLines: Int) {
    var lines by remember { mutableStateOf<TextLayoutResult?>(null) }
    val swipe = color.copy(alpha = 0.34f)
    Text(
        text,
        Modifier.drawBehind {
            val shown = lines ?: return@drawBehind
            for (mark in marks) {
                if (mark.last >= shown.layoutInput.text.length) continue
                val line = shown.getLineForOffset(mark.first)
                if (line >= shown.lineCount) continue
                val ends = listOf(shown.getHorizontalPosition(mark.first, true), shown.getHorizontalPosition(mark.last + 1, true))
                val top = shown.getLineTop(line)
                drawSwipe(ends.min() - 3.dp.toPx(), ends.max() + 4.dp.toPx(), top, shown.getLineBottom(line) - top, swipe)
            }
        },
        style = NotebookType.hint.grown(),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { lines = it },
    )
}

@Composable
fun SectionTitle(text: AnnotatedString, modifier: Modifier = Modifier, pencil: Pencil? = null, blankBefore: Boolean = true) {
    val book = LocalNotebook.current
    if (blankBefore) BlankLine()
    val color = pencil?.text ?: book.ink
    val swipe = (pencil?.stroke ?: book.ink).copy(alpha = if (pencil == null) 0.12f else 0.20f)
    var lines by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        text,
        modifier.fillMaxWidth().writingSpace().semantics { heading() }.drawBehind {
            val shown = lines ?: return@drawBehind
            for (i in 0 until shown.lineCount) {
                val top = shown.getLineTop(i)
                val tall = shown.getLineBottom(i) - top
                drawSwipe(shown.getLineLeft(i) - 5.dp.toPx(), shown.getLineRight(i) + 6.dp.toPx(), top, tall, swipe)
            }
        },
        color = color,
        style = NotebookType.hand.grown(),
        onTextLayout = { lines = it },
    )
}

/** Something written on the lines with a [mark] beside it in the margin. For reading only: what can be tapped is framed. */
@Composable
fun MarginEntry(modifier: Modifier = Modifier, mark: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.fillMaxWidth()) {
        Box(Modifier.width(MARGIN).height(lineHeight()), contentAlignment = Alignment.Center) { mark() }
        Column(Modifier.fillMaxWidth(), content = content)
    }
}

/** Points to read, each with a pencil dot in the margin. */
@Composable
fun Points(items: List<String>, color: Color = LocalNotebook.current.ink) {
    items.forEach { item -> MarginEntry(mark = { PencilDot(color) }) { Written(item) } }
}

/** A dot pressed with a pencil: not quite round. */
@Composable
fun PencilDot(color: Color) {
    Canvas(Modifier.size(10.dp)) {
        drawOval(color, Offset(size.width * 0.08f, size.height * 0.2f), Size(size.width * 0.8f, size.height * 0.68f), alpha = 0.85f)
        drawOval(color, Offset(size.width * 0.25f, size.height * 0.1f), Size(size.width * 0.6f, size.height * 0.75f), alpha = 0.6f)
    }
}

/** A light word under the advice (the owner approves each one), written by hand in [color] with a smile in the margin. */
@Composable
fun Smile(text: String, color: Color) {
    MarginEntry(mark = { PenSmile(color) }) { Written(text, style = NotebookType.hand, color = color) }
}

/** Two dots and a curve, drawn with one pen. */
@Composable
private fun PenSmile(color: Color) {
    Canvas(Modifier.size(22.dp)) {
        val u = size.width / 22
        drawCircle(color, 1.7f * u, Offset(7f * u, 6.5f * u))
        drawCircle(color, 1.7f * u, Offset(15f * u, 6f * u))
        val mouth = Path().apply {
            moveTo(2.5f * u, 11.5f * u)
            cubicTo(6f * u, 19.5f * u, 15.5f * u, 20f * u, 19.5f * u, 11f * u)
        }
        drawPath(mouth, color, style = Stroke(2f * u, cap = StrokeCap.Round))
    }
}

/** Steps to follow, numbered in the margin. */
@Composable
fun Steps(items: List<String>, color: Color) {
    items.forEachIndexed { i, item ->
        MarginEntry(mark = { Text((i + 1).toString(), color = color, style = NotebookType.entry.grown(max = 1.3f)) }) { Written(item) }
    }
}

/** A part of the page washed over with a coloured pencil, from edge to edge: warnings, in red. */
fun Modifier.wash(color: Color): Modifier = drawBehind { drawRect(color, alpha = 0.10f) }

/** "Go to the hospital now" words: a red title and red dots on a red wash. Not framed: nothing in it can be tapped. */
@Composable
fun Warning(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val red = LocalNotebook.current.red
    Column(modifier.fillMaxWidth().wash(red)) {
        MarginEntry(mark = { Icon(painterResource(R.drawable.ic_warning), null, Modifier.size(24.dp), tint = red) }) {
            Text(title, Modifier.fillMaxWidth().writingSpace().semantics { heading() }, color = red, style = NotebookType.entry.grown())
        }
        content()
    }
}

/** A quiet remark in the page: medical content a doctor has not reviewed yet, a source, a hint. */
@Composable
fun Remark(text: String, modifier: Modifier = Modifier) {
    MarginEntry(modifier, mark = { Icon(painterResource(R.drawable.ic_info), null, Modifier.size(20.dp), tint = LocalNotebook.current.frame) }) {
        Written(text, style = NotebookType.small)
    }
}

// ---------------------------------------------------------------------------------------------
// Slips and the calendar
// ---------------------------------------------------------------------------------------------

/**
 * A slip of the notebook's paper laid over the page, for a question or a small form: a handwritten [title], [content],
 * and [buttons] at its foot ([PenButton]s).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaperSlip(title: String, onDismiss: () -> Unit, buttons: @Composable FlowRowScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val book = LocalNotebook.current
    val fibres = rememberFibres()
    Dialog(onDismissRequest = onDismiss) {
        WritingPaper(start = 4.dp, end = 4.dp) {
            CompositionLocalProvider(LocalContentColor provides book.print) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .shadow(8.dp, SLIP_SHAPE)
                        .background(book.paper, SLIP_SHAPE)
                        .clip(SLIP_SHAPE)
                        .drawBehind { drawRect(fibres) }
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                ) {
                    SectionTitle(title, blankBefore = false)
                    content()
                    FlowRow(
                        Modifier.fillMaxWidth().padding(top = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        content = buttons,
                    )
                }
            }
        }
    }
}

/** A question on a slip: a few words, and what to do ([confirmLabel]) or not. [destructive] = the red pen. */
@Composable
fun ConfirmSlip(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    val book = LocalNotebook.current
    PaperSlip(
        title,
        onDismiss,
        buttons = {
            PenButton(confirmLabel, onClick = { onConfirm(); onDismiss() }, Modifier.weight(1f), color = if (destructive) book.red else book.ink)
            PenButton(stringResource(R.string.action_cancel), onDismiss, Modifier.weight(1f), filled = false)
        },
    ) { Written(text) }
}

private val SLIP_SHAPE = AbsoluteRoundedCornerShape(6.dp)

/** Material's calendar in the page's [pencil] (paper and type come from the theme). */
@Composable
fun PaperCalendar(pencil: Pencil, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = MaterialTheme.colorScheme.copy(primary = pencil.text), content = content)
}

/** Three short written lines: the index's tab. */
@Composable
fun WrittenLines(modifier: Modifier = Modifier) {
    val ink = LocalNotebook.current.ink
    Box(
        modifier.drawBehind {
            val u = size.width / 26
            listOf(4f to 7f, 4f to 13.2f, 9f to 19.4f).forEach { (from, y) ->
                drawLine(ink, Offset(from * u, y * u), Offset(22 * u, (y - 0.4f) * u), 1.9f * u, StrokeCap.Round)
            }
        },
    )
}

// ---------------------------------------------------------------------------------------------
// The paper tabs
// ---------------------------------------------------------------------------------------------

/** A tab at the foot of the notebook, in its own [color] until its page is the open one. */
class PaperTab(val label: String, val selected: Boolean, val color: Color, val onClick: () -> Unit, val icon: @Composable () -> Unit)

private val TAB_HEIGHT = 72.dp
private val TAB_SHAPE = AbsoluteRoundedCornerShape(bottomLeft = 11.dp, bottomRight = 11.dp)

/** The notebook's tabs, hanging from the foot of the page: the open page's tab is of the same [paper], and longer. */
@Composable
fun PaperTabs(tabs: List<PaperTab>, paper: Color, modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    // Five labels share one row, so they grow with the phone's text size only a little.
    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1.2f))) {
        Row(
            modifier.fillMaxWidth().absolutePadding(left = 12.dp, right = 8.dp).height(TAB_HEIGHT + 4.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) { tabs.forEach { OnePaperTab(it, paper) } }
    }
}

@Composable
private fun RowScope.OnePaperTab(tab: PaperTab, paper: Color) {
    val height by animateDpAsState(if (tab.selected) TAB_HEIGHT else TAB_HEIGHT - 6.dp, AppMotion.defaultSpatial(), label = "tab height")
    val color by animateColorAsState(if (tab.selected) paper else tab.color, AppMotion.slowEffects(), label = "tab colour")
    val print = LocalNotebook.current.print
    Column(
        Modifier
            .weight(1f)
            .height(height)
            .shadow(if (tab.selected) 3.dp else 1.dp, TAB_SHAPE)
            .background(color, TAB_SHAPE)
            .clip(TAB_SHAPE)
            .drawBehind {
                // The other tabs come from under the page.
                if (!tab.selected) {
                    val shade = 7.dp.toPx()
                    drawRect(Brush.verticalGradient(listOf(Color(0x38141C28), Color.Transparent), endY = shade), size = Size(size.width, shade))
                }
            }
            .selectable(tab.selected, role = Role.Tab, onClick = tab.onClick)
            .padding(horizontal = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        tab.icon()
        Text(
            tab.label,
            color = print,
            style = NotebookType.tab,
            maxLines = 1,
            softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 16.sp, stepSize = 0.5.sp),
        )
    }
}
