package ly.mahd.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import ly.mahd.app.R
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.ui.theme.AppMotion
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.ui.theme.Pencil
import ly.mahd.app.util.Format

// One rule for the whole notebook: what can be tapped has a pen line drawn around it; what has no line is for reading.
// The paper and its lines show through every frame, and the words in it stand on those lines. An arrow in the frame opens a page, a caret unfolds what is under it, a coloured-in frame is the main
// thing to do, and a moon in a frame is an answer: full = chosen.

/** How far a frame is drawn inside its place, so two frames one under the other do not touch. */
private val GAP = 4.dp


private val CORNER = 12.dp

/** Where a finger's ripple shows: inside the pen line. */
private class TouchShape(private val top: Dp, private val bottom: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline = with(density) {
        Outline.Rounded(RoundRect(Rect(0f, top.toPx(), size.width, size.height - bottom.toPx()), CornerRadius(CORNER.toPx())))
    }
}

private val SMALL_TOUCH = TouchShape(2.dp, 2.dp)

/** The pen line: a rounded box whose sides bow a little, as a hand draws it. */
private fun penLine(size: Size, top: Float, bottom: Float, corner: Float, bow: Float): Path = Path().apply {
    val l = 1f
    val t = top
    val r = size.width - 1f
    val b = size.height - bottom
    val c = minOf(corner, (b - t) / 2, (r - l) / 2)
    moveTo(l + c, t + bow * 0.4f)
    cubicTo(l + (r - l) * 0.35f, t - bow, l + (r - l) * 0.7f, t + bow, r - c, t)
    quadraticTo(r - bow * 0.3f, t + bow * 0.3f, r, t + c)
    cubicTo(r - bow * 0.7f, t + (b - t) * 0.4f, r + bow * 0.2f, t + (b - t) * 0.7f, r - bow * 0.3f, b - c)
    quadraticTo(r - bow * 0.2f, b, r - c, b - bow * 0.3f)
    cubicTo(l + (r - l) * 0.65f, b + bow * 0.9f, l + (r - l) * 0.3f, b - bow * 0.8f, l + c, b)
    quadraticTo(l + bow * 0.2f, b - bow * 0.2f, l, b - c)
    cubicTo(l + bow * 0.8f, t + (b - t) * 0.65f, l - bow * 0.1f, t + (b - t) * 0.3f, l + bow * 0.3f, t + c)
    quadraticTo(l + bow * 0.3f, t + bow * 0.5f, l + c, t + bow * 0.4f)
    close()
}

/** A pen [line] around something, coloured in with [fill] (null = the paper shows). [dashed] = cannot be tapped now. */
private fun Modifier.penFrame(line: Color, fill: Color? = null, width: Dp = 1.5.dp, dashed: Boolean = false, top: Dp = GAP, bottom: Dp = GAP): Modifier =
    drawWithCache {
        val path = penLine(size, top.toPx(), bottom.toPx(), CORNER.toPx(), 1.3.dp.toPx())
        val dash = if (dashed) PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())) else null
        val stroke = Stroke(width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round, pathEffect = dash)
        onDrawBehind {
            if (fill != null) drawPath(path, fill)
            drawPath(path, line, style = stroke)
        }
    }

/** A frame whose words are written on the page's lines (end the chain with [wordsOnLines]). [touch] makes it work. */
@Composable
private fun Modifier.framedWords(line: Color, fill: Color? = null, width: Dp = 1.5.dp, dashed: Boolean = false, touch: Modifier): Modifier {
    val (top, bottom) = frameInsets()
    return penFrame(line, fill, width, dashed, top, bottom).clip(TouchShape(top, bottom)).then(touch).wordsOnLines()
}

/** What stands at the end of a framed entry. */
sealed interface EntryEnd {
    /** It opens another page. */
    data object Arrow : EntryEnd
    /** It unfolds something under it. */
    data class Fold(val open: Boolean) : EntryEnd
    /** What a tap does, in a word ("تسجيل"). */
    data class Word(val text: String) : EntryEnd
    data class Mark(@param:DrawableRes val icon: Int) : EntryEnd
    data object None : EntryEnd
}

/**
 * An entry that can be tapped: a [mark] (a small moon, say), its [title] and [hint], and at the [end] what a tap does.
 * [state] is read out by TalkBack. Without [onClick] it is drawn with a dashed line: not possible now.
 */
@Composable
fun FramedEntry(
    title: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    hint: String? = null,
    hintColor: Color = LocalContentColor.current,
    hintLines: Int = Int.MAX_VALUE,
    titleColor: Color = LocalContentColor.current,
    end: EntryEnd = EntryEnd.Arrow,
    clickLabel: String? = null,
    state: String? = null,
    line: Color = LocalNotebook.current.frame,
    mark: (@Composable () -> Unit)? = null,
    /** Belongs to the entry above it: stands beside the margin with its mark, not over it. */
    setIn: Boolean = false,
    more: @Composable ColumnScope.() -> Unit = {},
) {
    val source = remember { MutableInteractionSource() }
    Row(
        modifier
            .frameSpace(mark != null && !setIn)
            .fillMaxWidth()
            .hungOnLines()
            .pressScale(source, pressedScale = 0.985f)
            .framedWords(
                line,
                dashed = onClick == null,
                touch = Modifier
                    .clickable(source, ripple(), enabled = onClick != null, onClickLabel = clickLabel, role = Role.Button) { onClick?.invoke() }
                    .then(if (state != null) Modifier.semantics { stateDescription = state } else Modifier),
            )
            .padding(start = if (mark != null) 0.dp else 14.dp, end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (mark != null) {
            Box(Modifier.width(FRAME_MARGIN), contentAlignment = Alignment.Center) { mark() }
            Spacer(Modifier.width(if (setIn) 6.dp else FRAME_TEXT))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = titleColor, style = NotebookType.label.grown())
            if (!hint.isNullOrEmpty()) Text(hint, color = hintColor, style = NotebookType.hint.grown(), maxLines = hintLines, overflow = TextOverflow.Ellipsis)
            more()
        }
        EntryEndMark(end)
    }
}

/** A frame around several small things that can each be tapped (the nights, the days of a week). */
@Composable
fun FrameBox(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.frameSpace(mark = true).fillMaxWidth().penFrame(LocalNotebook.current.frame), Alignment.Center, content = content)
}

@Composable
private fun EntryEndMark(end: EntryEnd) {
    val ink = LocalNotebook.current.ink
    if (end == EntryEnd.None) return
    Spacer(Modifier.width(10.dp))
    when (end) {
        EntryEnd.Arrow -> Icon(painterResource(R.drawable.ic_chevron_forward), null, Modifier.size(24.dp), tint = ink)
        is EntryEnd.Fold -> {
            val turn by animateFloatAsState(if (end.open) 180f else 0f, AppMotion.defaultSpatial(), label = "caret")
            Icon(painterResource(R.drawable.ic_expand), null, Modifier.size(26.dp).rotate(turn), tint = ink)
        }
        is EntryEnd.Mark -> Icon(painterResource(end.icon), null, Modifier.size(22.dp), tint = ink)
        is EntryEnd.Word -> Text(end.text, color = ink, style = NotebookType.hint.copy(fontWeight = NotebookType.label.fontWeight).grown())
        EntryEnd.None -> {}
    }
}

/** A few words with a pen line around them, coloured in ([filled]) for the main thing to do on the page. */
@Composable
fun PenButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    color: Color = LocalNotebook.current.ink,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
) {
    val book = LocalNotebook.current
    val source = remember { MutableInteractionSource() }
    val words = if (filled && enabled) book.paper else color
    Row(
        modifier
            .hungOnLines()
            .pressScale(source)
            .framedWords(
                color,
                fill = if (filled && enabled) color else null,
                width = 1.7.dp,
                dashed = !enabled,
                touch = Modifier.clickable(source, ripple(), enabled = enabled, role = Role.Button, onClick = onClick),
            )
            .alpha(if (enabled) 1f else 0.6f)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(painterResource(icon), null, Modifier.size(22.dp), tint = words)
        Text(text, Modifier.weight(1f, fill = false), color = words, style = NotebookType.label.grown(), textAlign = TextAlign.Center)
    }
}

/** The page's main action, as wide as the page. */
@Composable
fun WideButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    color: Color = LocalNotebook.current.ink,
    enabled: Boolean = true,
    @DrawableRes icon: Int? = null,
) = PenButton(text, onClick, modifier.frameSpace().fillMaxWidth(), filled, color, enabled, icon)

/** Buttons beside each other; those that do not fit go under the others. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ButtonRow(modifier: Modifier = Modifier, content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(modifier.fillMaxWidth().frameSpace(), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

/** An icon with a pen line around it. */
@Composable
fun PenIconButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = LocalNotebook.current.ink) {
    Box(
        modifier
            .size(48.dp)
            .penFrame(LocalNotebook.current.frame, dashed = !enabled, top = 2.dp, bottom = 2.dp)
            .clip(SMALL_TOUCH)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(painterResource(icon), description, Modifier.size(24.dp).alpha(if (enabled) 1f else 0.4f), tint = color) }
}

/** A framed word at the top of the page, free of the lines. */
@Composable
fun HeaderButton(onClick: () -> Unit, modifier: Modifier = Modifier, line: Color = LocalNotebook.current.frame, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier
            .penFrame(line, top = 2.dp, bottom = 2.dp)
            .clip(SMALL_TOUCH)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) { content() }
}

// ---------------------------------------------------------------------------------------------
// Answers
// ---------------------------------------------------------------------------------------------

/**
 * One of a few answers: framed boxes side by side, each with a small moon that is full in the chosen one, which is also
 * coloured in with the [pencil]. [selected] may be null (nothing chosen yet).
 */
@Composable
fun PenChoice(
    options: List<String>,
    selected: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    pencil: Pencil = LocalNotebook.current.rose,
    /** The pencil of answer i, when each has its own. */
    pencilOf: (Int) -> Pencil = { pencil },
    /** Extra modifier for answer i, e.g. to know where it is on screen. */
    optionModifier: (Int) -> Modifier = { Modifier },
) {
    Row(modifier.fillMaxWidth().frameSpace().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, label ->
            PenOption(label, i == selected, { onSelect(i) }, Modifier.weight(1f).then(optionModifier(i)), pencilOf(i))
        }
    }
}

/** Many short answers ("24" … "36", the kinds of food), on as many rows as they need. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PenChoices(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, pencil: Pencil = LocalNotebook.current.rose) {
    FlowRow(modifier.fillMaxWidth().frameSpace().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, label -> PenOption(label, i == selected, { onSelect(i) }, Modifier, pencil) }
    }
}

@Composable
private fun PenOption(label: String, chosen: Boolean, onClick: () -> Unit, modifier: Modifier, pencil: Pencil) {
    val book = LocalNotebook.current
    val fill by animateColorAsState(pencil.stroke.copy(alpha = if (chosen) 0.20f else 0f), AppMotion.defaultEffects(), label = "fill")
    val source = remember { MutableInteractionSource() }
    Row(
        modifier
            .hungOnLines()
            .pressScale(source)
            .framedWords(
                if (chosen) pencil.stroke else book.frame,
                fill,
                width = if (chosen) 2.3.dp else 1.5.dp,
                touch = Modifier.selectable(chosen, source, ripple(), role = Role.RadioButton, onClick = onClick),
            )
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AnswerMoon(chosen, pencil, 17.dp)
        val style = NotebookType.label.grown(max = 1.3f).copy(lineHeight = lineHeight().value.sp)
        Text(
            label,
            Modifier.weight(1f, fill = false),
            color = if (chosen) pencil.text else book.print,
            style = style,
            // Two words may stand under each other; one word shrinks rather than breaking in the middle.
            maxLines = if (' ' in label) 2 else 1,
            softWrap = ' ' in label,
            autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
        )
    }
}

/** A small moon that the pencil fills when its answer is chosen. */
@Composable
fun AnswerMoon(chosen: Boolean, pencil: Pencil, size: Dp = 28.dp) {
    val phase by animateFloatAsState(if (chosen) MoonSky.FULL else 0f, AppMotion.slowEffects(), label = "answer")
    SmallMoon(phase, pencil, size = size)
}

/** Something to tick off a list: its moon is empty until it is done. [struck] = a pen line goes through the words too. */
@Composable
fun TickEntry(text: String, done: Boolean, onChange: (Boolean) -> Unit, pencil: Pencil, modifier: Modifier = Modifier, struck: Boolean = false) {
    val book = LocalNotebook.current
    val source = remember { MutableInteractionSource() }
    val words by animateColorAsState(if (done) book.print.copy(alpha = 0.62f) else book.print, AppMotion.slowEffects(), label = "done")
    Row(
        modifier
            .frameSpace(mark = true)
            .fillMaxWidth()
            .hungOnLines()
            .pressScale(source, pressedScale = 0.985f)
            .framedWords(book.frame, touch = Modifier.toggleable(done, source, ripple(), role = Role.Checkbox, onValueChange = onChange))
            .padding(end = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(FRAME_MARGIN), contentAlignment = Alignment.Center) { AnswerMoon(done, pencil) }
        Spacer(Modifier.width(FRAME_TEXT))
        val line by animateFloatAsState(if (done && struck) 1f else 0f, tween(420, easing = FastOutSlowInEasing), label = "struck")
        var lines by remember { mutableStateOf<TextLayoutResult?>(null) }
        Text(
            text,
            Modifier.weight(1f).drawWithContent {
                drawContent()
                lines?.let { strike(it, line, pencil.stroke) }
            },
            color = words,
            style = NotebookType.hint.grown(),
            onTextLayout = { lines = it },
        )
    }
}

/** A line drawn by hand through [text], from its first word on: [share] of it (0..1). */
private fun DrawScope.strike(text: TextLayoutResult, share: Float, color: Color) {
    if (share <= 0f) return
    val widths = List(text.lineCount) { text.getLineRight(it) - text.getLineLeft(it) }
    var pen = widths.sum() * share // how far the pen still goes
    for (i in widths.indices) {
        val length = minOf(pen, widths[i])
        if (length <= 0f) return
        val right = text.getLineRight(i)
        val y = text.getLineTop(i) + (text.getLineBottom(i) - text.getLineTop(i)) * 0.60f
        val path = Path().apply {
            moveTo(right, y)
            quadraticTo(right - length / 2, y - 3.dp.toPx(), right - length, y + 1.dp.toPx())
        }
        drawPath(path, color, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
        pen -= length
    }
}

/** A switch: a moon that slides across and fills when it is on. */
@Composable
fun SwitchEntry(title: String, hint: String?, on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val book = LocalNotebook.current
    val source = remember { MutableInteractionSource() }
    Row(
        modifier
            .frameSpace()
            .fillMaxWidth()
            .hungOnLines()
            .framedWords(
                book.frame,
                dashed = !enabled,
                touch = Modifier.toggleable(on, source, ripple(), enabled = enabled, role = Role.Switch, onValueChange = onChange),
            )
            .alpha(if (enabled) 1f else 0.6f)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = NotebookType.label.grown())
            hint?.let { Text(it, style = NotebookType.hint.grown()) }
        }
        Spacer(Modifier.width(12.dp))
        val way by animateFloatAsState(if (on) 1f else 0f, AppMotion.defaultSpatial(), label = "switch")
        val track = book.rose.stroke.copy(alpha = 0.22f * way.coerceIn(0f, 1f)).compositeOver(book.paper)
        Box(
            Modifier.size(56.dp, 34.dp).penFrame(if (on) book.rose.stroke else book.frame, track, top = 1.dp, bottom = 1.dp),
            contentAlignment = Alignment.CenterStart,
        ) { Box(Modifier.padding(start = 5.dp + 22.dp * way.coerceIn(0f, 1f))) { AnswerMoon(on, book.rose, 24.dp) } }
    }
}

// ---------------------------------------------------------------------------------------------
// Forms
// ---------------------------------------------------------------------------------------------

/** A question written on the page, and under it the frame for its answer. */
@Composable
fun FieldLabel(text: String) = Written(text, style = NotebookType.entry, color = LocalNotebook.current.ink)

@Composable
fun PenField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    /** What is wrong with the answer, written under it in red. */
    problem: String? = null,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    /** What the keyboard's own button does. */
    onDone: (() -> Unit)? = null,
    /** The answer may be longer than one line. */
    long: Boolean = false,
    @DrawableRes icon: Int? = null,
    /** With this, a filled-in field ends in a small cross that empties it: ([description], what it does). */
    clear: Pair<String, () -> Unit>? = null,
) {
    val book = LocalNotebook.current
    var focused by remember { mutableStateOf(false) }
    val style = NotebookType.label.grown()
    val line = when {
        problem != null -> book.red
        focused -> book.ink
        else -> book.frame
    }
    Column(modifier) {
        FieldLabel(label)
        BasicTextField(
            value,
            onValueChange,
            Modifier
                .frameSpace()
                .fillMaxWidth()
                .hungOnLines()
                .onFocusChanged { focused = it.isFocused }
                .semantics {
                    contentDescription = label
                    if (problem != null) error(problem)
                },
            textStyle = style.copy(color = book.print),
            singleLine = !long,
            keyboardOptions = keyboard,
            keyboardActions = KeyboardActions { if (onDone != null) onDone() else defaultKeyboardAction(keyboard.imeAction) },
            cursorBrush = SolidColor(book.ink),
            decorationBox = { field ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .framedWords(line, width = if (focused) 2.2.dp else 1.5.dp, touch = Modifier)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (icon != null) Icon(painterResource(icon), null, Modifier.padding(end = 10.dp).size(22.dp), tint = book.ink)
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty() && placeholder.isNotEmpty()) Text(placeholder, color = book.print.copy(alpha = 0.6f), style = style)
                        field()
                    }
                    if (clear != null && value.isNotEmpty()) {
                        Box(
                            Modifier.size(40.dp, 34.dp).clip(SMALL_TOUCH).clickable(role = Role.Button, onClick = clear.second),
                            contentAlignment = Alignment.Center,
                        ) { Icon(painterResource(R.drawable.ic_close), clear.first, Modifier.size(20.dp), tint = book.ink) }
                    }
                }
            },
        )
        if (problem != null) Written(problem, style = NotebookType.small, color = book.red)
    }
}

/** A date to choose: tapping the frame opens the calendar, limited to [min]..[max]. */
@Composable
fun DateEntry(label: String, date: LocalDate?, min: LocalDate, max: LocalDate, onDate: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    val book = LocalNotebook.current
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        FieldLabel(label)
        FramedEntry(
            title = date?.let(Format::date) ?: stringResource(R.string.choose_date),
            onClick = { open = true },
            end = EntryEnd.Mark(R.drawable.ic_expand),
            mark = { Icon(painterResource(R.drawable.ic_calendar), null, Modifier.size(24.dp), tint = book.ink) },
        )
    }
    if (open) PaperCalendar(book.rose) { DatePickerPopup(initial = date, min = min, max = max, onDismiss = { open = false }, onPick = onDate) }
}
