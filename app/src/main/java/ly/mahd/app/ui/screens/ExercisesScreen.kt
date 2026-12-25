package ly.mahd.app.ui.screens

import android.graphics.BitmapFactory
import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.TextStyle as DateTextStyle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.content.Exercise
import ly.mahd.app.content.ExercisesContent
import ly.mahd.app.data.BirthType
import ly.mahd.app.data.Parent
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.ExerciseRoutine
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.logic.PregnancyMath
import ly.mahd.app.ui.components.AnswerMoon
import ly.mahd.app.ui.components.AppIcon
import ly.mahd.app.ui.components.ArtPatch
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.EmptyMoon
import ly.mahd.app.ui.components.EntryEnd
import ly.mahd.app.ui.components.FadeInImage
import ly.mahd.app.ui.components.FrameBox
import ly.mahd.app.ui.components.FramedEntry
import ly.mahd.app.ui.components.LocalParent
import ly.mahd.app.ui.components.LightMoon
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.MarginEntry
import ly.mahd.app.ui.components.MovingPicture
import ly.mahd.app.ui.components.NotebookPage
import ly.mahd.app.ui.components.NotebookScreen
import ly.mahd.app.ui.components.PICTURE_MOTIONS
import ly.mahd.app.ui.components.PenChoice
import ly.mahd.app.ui.components.Points
import ly.mahd.app.ui.components.Remark
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.SmallMoon
import ly.mahd.app.ui.components.Smile
import ly.mahd.app.ui.components.SparkBurst
import ly.mahd.app.ui.components.Steps
import ly.mahd.app.ui.components.ProgressArt
import ly.mahd.app.ui.components.Warning
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.components.fadeAndResize
import ly.mahd.app.ui.components.fold
import ly.mahd.app.ui.components.grown
import ly.mahd.app.ui.components.rememberFirstTime
import ly.mahd.app.ui.components.sharedAxisX
import ly.mahd.app.ui.components.unfold
import ly.mahd.app.ui.components.wholeLines
import ly.mahd.app.ui.theme.AppMotion
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.util.Format

/** Home shows the exercises row to the mother of a child younger than this (days). */
const val EXERCISES_UNTIL_DAY = 183

/** Exercise pictures: assets/exercises/<name>.webp (see tools/prepare_exercise_pictures.ps1). */
private const val PICTURE_DIR = "exercises"

/** Pictures are glued to the page as white cards by day and by night: they are drawn on white. */
private val PICTURE_PANEL = Color.White

private val PICTURE_SHAPE = RoundedCornerShape(4.dp)

/** How long each pose holds before the next one (ms), and how long the fade between them takes. */
private const val POSE_HOLD_MS = 1100L
private const val POSE_FADE_MS = 450

/**
 * Exercises for the mother: by trimester in pregnancy (her current one first), and for healing after the birth
 * (natural or caesarean). Opens on the part that fits the selected profile; the other part is one tap away.
 */
@Composable
fun ExercisesScreen(app: MahdApp, profile: Profile, onBack: () -> Unit) {
    val content = app.content.exercises
    val today = LocalToday.current
    val father = LocalParent.current == Parent.FATHER
    val assets = LocalContext.current.assets
    // The pictures added so far; the others are simply not shown yet.
    val pictures = remember {
        assets.list(PICTURE_DIR).orEmpty().filter { it.endsWith(".webp") }.map { it.removeSuffix(".webp") }.toSet()
    }
    var partIndex by rememberSaveable { mutableIntStateOf(if (profile.isPregnancy) 0 else 1) }
    val type = if (profile.isChild) profile.birthType else null
    val week = profile.dueDate?.takeIf { profile.isPregnancy }?.let { PregnancyMath.gestationalAge(it, today).weeks }
    // The daily program of the current stage (the third trimester), for the mother to tick (she does the exercises).
    val routine = remember(week) { week?.let(content::routineFor).orEmpty() }
    val log by remember(profile.id) { app.repository.exerciseLog(profile.id) }.collectAsState(initial = null)
    val program: (@Composable () -> Unit)? = log?.takeIf { routine.isNotEmpty() && !father }?.let { ticks ->
        { DailyProgram(app, profile, routine, ticks, pictures) }
    }

    val violet = LocalNotebook.current.violet
    NotebookScreen(stringResource(R.string.exercises_title), onBack) {
        NotebookPage {
            PenChoice(
                options = listOf(stringResource(R.string.exercises_part_pregnancy), stringResource(R.string.exercises_part_postpartum)),
                selected = partIndex,
                onSelect = { partIndex = it },
                pencil = violet,
            )
            // The two parts slide like neighbours: after the birth lies after the pregnancy.
            AnimatedContent(
                targetState = partIndex,
                transitionSpec = { sharedAxisX(forward = targetState > initialState) },
                label = "exercises-part",
            ) { shownIndex ->
                Column {
                    ExercisesPart(content, afterBirth = shownIndex == 1, type, week, father, pictures, program.takeIf { shownIndex == 0 })
                }
            }
        }
    }
}

/** One part of the exercises: in pregnancy (by trimester, the current one first) or after the birth. */
@Composable
private fun ExercisesPart(
    content: ExercisesContent,
    afterBirth: Boolean,
    type: BirthType?,
    week: Int?,
    father: Boolean,
    pictures: Set<String>,
    /** The daily program, shown first (null when there is none). */
    program: (@Composable () -> Unit)?,
) {
    val part = if (afterBirth) content.postpartum else content.pregnancy
    val violet = LocalNotebook.current.violet
    program?.invoke()

    SectionTitle(stringResource(R.string.exercises_intro_title), pencil = violet)
    Points(part.intro, violet.text)

    if (afterBirth) {
        SectionTitle(stringResource(R.string.exercises_birth_title), pencil = violet)
        // Both kinds of birth when the mother has not said which.
        if (type != BirthType.CAESAREAN) {
            Written(stringResource(R.string.birth_natural_long), style = NotebookType.entry)
            Points(part.natural, violet.text)
        }
        if (type != BirthType.NATURAL) {
            Written(stringResource(R.string.birth_caesarean_long), style = NotebookType.entry)
            Points(part.caesarean, violet.text)
        }
    }

    part.stagesFor(if (afterBirth) null else week).forEach { stage ->
        val now = !afterBirth && week != null && stage.covers(week)
        SectionTitle(if (now) "${stage.title} · ${stringResource(R.string.exercises_stage_now)}" else stage.title, pencil = violet)
        Written(stage.about)
        stage.exercises.forEach { ExerciseEntry(it, pictures, showCaesarean = afterBirth && type != BirthType.NATURAL) }
    }

    if (father && part.father.isNotEmpty()) {
        SectionTitle(stringResource(R.string.exercises_father_title), pencil = violet)
        Points(part.father, violet.text)
        part.fatherSmile?.let { Smile(it, violet.text) }
    }

    SectionTitle(stringResource(R.string.exercises_avoid_title), pencil = violet)
    Points(part.avoid, violet.text)

    BlankLine()
    Warning(stringResource(R.string.exercises_stop_title)) { Points(part.stopSigns, LocalNotebook.current.red) }
    BlankLine()
    if (!content.reviewed) Remark(stringResource(R.string.draft_notice))
    Remark(stringResource(R.string.exercises_source, part.source))
    content.pictureCredit?.let { Remark(stringResource(R.string.exercises_picture_credit, it)) }
}

/**
 * The daily program: a bar that is coloured in as the day's exercises are ticked (with the small firework when all are done),
 * the pregnancy week as seven small moons (an earlier day of the week can be opened to tick a forgotten exercise),
 * and the exercises in order, each a row to tick.
 */
@Composable
private fun DailyProgram(
    app: MahdApp,
    profile: Profile,
    routine: List<Pair<Exercise, String>>,
    log: Map<LocalDate, Set<String>>,
    pictures: Set<String>,
) {
    val today = LocalToday.current
    val due = profile.dueDate ?: return
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val violet = LocalNotebook.current.violet
    val days = remember(due, today) { ExerciseRoutine.weekDays(due, today) }
    // The day being ticked: today, unless the mother opened an earlier day of the week.
    var chosen by rememberSaveable(today) { mutableStateOf(today.toString()) }
    val day = LocalDate.parse(chosen).takeIf { it in days && ExerciseRoutine.canTick(it, today) } ?: today
    val ids = routine.map { it.first.id }
    val done = log[day].orEmpty()
    val count = ExerciseRoutine.doneCount(done, ids)
    // The exercise to do now: the first one not yet done (the program is done in order).
    val current = ExerciseRoutine.current(done, ids)
    var bursts by remember { mutableIntStateOf(0) }
    // Goes up with each tick, so the next exercise's pictures are scrolled into view (not when the page just opens).
    var advances by remember { mutableIntStateOf(0) }
    val firstTime = rememberFirstTime("routine:${profile.id}")

    ArtPatch {
        val words = stringResource(R.string.count_of_total, count.toString(), ids.size.toString())
        val title = if (day == today) stringResource(R.string.routine_title) else stringResource(R.string.routine_day_title, Format.dayMonth(day))
        ProgressArt(
            done = count,
            total = ids.size,
            pencil = violet,
            description = "$title: $words",
            heading = words,
            firstTime = firstTime,
            note = title,
            over = { SparkBurst(bursts, origin = { center }, Modifier.matchParentSize()) },
        )
    }
    WeekStrip(days, today, day, log, ids) { chosen = it.toString() }
    AnimatedContent(targetState = count == ids.size, transitionSpec = { fadeAndResize() }, label = "program-note") { all ->
        Written(
            stringResource(if (all) R.string.routine_all_done else R.string.routine_hint),
            style = if (all) NotebookType.entry else NotebookType.small,
            color = if (all) violet.text else LocalNotebook.current.print,
        )
    }
    routine.forEachIndexed { i, (exercise, dose) ->
        ProgramStep(
            number = i + 1,
            exercise = exercise,
            dose = dose,
            done = exercise.id in done,
            current = i == current,
            pictures = pictures,
            advances = advances,
            // In order: the current exercise is ticked, the one just before it can be opened again.
            onClick = when (i) {
                current -> ({
                    scope.launch { app.repository.setExerciseDone(profile.id, day, exercise.id, true) }
                    advances++
                    // The last exercise of the day: a small celebration.
                    if (count + 1 == ids.size) {
                        bursts++
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                })
                current - 1 -> ({ scope.launch { app.repository.setExerciseDone(profile.id, day, exercise.id, false) } })
                else -> null
            },
        )
    }
    Remark(stringResource(R.string.routine_missed))
}

/**
 * One exercise of the daily program. The [current] one is framed, with a word saying what a tap does, and shows its
 * pictures (two poses take turns, like in the full list) and steps under it; ticked, they shrink away and the next
 * exercise's rise into place. The one just before can be un-ticked. The others are only written: [onClick] is null.
 */
@Composable
private fun ProgramStep(
    number: Int,
    exercise: Exercise,
    dose: String,
    done: Boolean,
    current: Boolean,
    pictures: Set<String>,
    advances: Int,
    onClick: (() -> Unit)?,
) {
    val violet = LocalNotebook.current.violet
    val title = "$number. ${exercise.title}"
    val state = stringResource(if (done) R.string.status_done else R.string.status_upcoming)
    if (onClick != null) {
        FramedEntry(
            title,
            onClick,
            hint = dose,
            end = EntryEnd.Word(stringResource(if (done) R.string.routine_undo else R.string.routine_step_done)),
            line = if (current) violet.stroke else LocalNotebook.current.frame,
            state = state,
            mark = { AnswerMoon(done, violet) },
        )
    } else {
        val words = LocalNotebook.current.print.copy(alpha = 0.7f)
        MarginEntry(
            Modifier.semantics(mergeDescendants = true) { stateDescription = state },
            mark = { if (done) SmallMoon(MoonSky.FULL, violet) else EmptyMoon() },
        ) {
            Written(title, style = NotebookType.entry, color = words)
            Written(dose, style = NotebookType.small, color = words)
        }
    }
    AnimatedVisibility(
        visible = current,
        enter = expandVertically(AppMotion.slowSpatial(), expandFrom = Alignment.Top) +
            fadeIn(tween(420, delayMillis = 120)) +
            scaleIn(AppMotion.slowSpatial(), initialScale = 0.85f) +
            slideInVertically(AppMotion.slowSpatial()) { it / 4 },
        exit = shrinkVertically(AppMotion.defaultSpatial(), shrinkTowards = Alignment.Top) +
            fadeOut(AppMotion.defaultEffects()) +
            scaleOut(AppMotion.defaultSpatial(), targetScale = 0.6f),
    ) {
        val requester = remember { BringIntoViewRequester() }
        // After a tick, scroll so the new exercise's pictures are on screen once they have opened.
        LaunchedEffect(Unit) {
            if (advances > 0) {
                delay(STEP_OPEN_MS)
                requester.bringIntoView()
            }
        }
        Column(Modifier.bringIntoViewRequester(requester)) {
            ExercisePictures(exercise, pictures)
            Steps(exercise.steps, violet.text)
            BlankLine()
        }
    }
}

/** About how long the next exercise's pictures take to open, before the page scrolls to show them. */
private const val STEP_OPEN_MS = 450L

/**
 * The pregnancy week as seven days, each a moon: empty, coloured lightly once some of the exercises are done, and fully with all of them. A day that has come can be
 * opened (to tick a forgotten exercise); days still ahead are quiet.
 */
@Composable
private fun WeekStrip(
    days: List<LocalDate>,
    today: LocalDate,
    selected: LocalDate,
    log: Map<LocalDate, Set<String>>,
    ids: List<String>,
    onSelect: (LocalDate) -> Unit,
) {
    val violet = LocalNotebook.current.violet
    val arabic = remember { Locale.forLanguageTag("ar") }
    FrameBox(Modifier.wholeLines()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            days.forEach { d ->
                val open = ExerciseRoutine.canTick(d, today)
                val background by animateColorAsState(
                    if (d == selected) violet.stroke.copy(alpha = 0.18f) else Color.Transparent,
                    AppMotion.defaultEffects(),
                    label = "day",
                )
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(background)
                        .selectable(d == selected, enabled = open, role = Role.RadioButton) { onSelect(d) }
                        .alpha(if (open) 1f else 0.5f)
                        .semantics(mergeDescendants = true) { contentDescription = Format.dayMonth(d) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val style = NotebookType.hint.grown(max = 1.2f)
                    Text(d.dayOfWeek.getDisplayName(DateTextStyle.NARROW, arabic), Modifier.clearAndSetSemantics {}, style = style)
                    when (ExerciseRoutine.doneCount(log[d], ids)) {
                        0 -> EmptyMoon()
                        ids.size -> SmallMoon(MoonSky.FULL, violet)
                        else -> LightMoon(violet)
                    }
                    Text(d.dayOfMonth.toString(), Modifier.clearAndSetSemantics {}, style = style)
                }
            }
        }
    }
}

/**
 * One exercise: its name and how often, in a frame; tapping it unfolds its pictures (the poses taking turns), the steps
 * and a warning. The pictures are read only then.
 */
@Composable
private fun ExerciseEntry(exercise: Exercise, pictures: Set<String>, showCaesarean: Boolean) {
    var open by rememberSaveable(exercise.id) { mutableStateOf(false) }
    FramedEntry(
        exercise.title,
        onClick = { open = !open },
        hint = exercise.dose,
        end = EntryEnd.Fold(open),
        clickLabel = stringResource(if (open) R.string.visit_fold else R.string.visit_expand),
    )
    AnimatedVisibility(open, enter = unfold(), exit = fold()) {
        Column {
            ExercisePictures(exercise, pictures)
            Steps(exercise.steps, LocalNotebook.current.violet.text)
            exercise.warning?.let {
                MarginEntry(mark = { AppIcon(R.drawable.ic_warning, null, Modifier.size(22.dp), tint = LocalNotebook.current.red) }) {
                    Written("${stringResource(R.string.exercises_warning_label)}: $it")
                }
            }
            if (showCaesarean) exercise.caesarean?.let { Remark(it) }
            BlankLine()
        }
    }
}

/**
 * The exercise's own poses (`<id>`, `<id>_1`, `<id>_2`) play in one frame, taking turns so they read as one movement;
 * any other picture (the shared pelvic floor diagram) sits beside them. A picture that is alone moves gently itself.
 */
@Composable
private fun ExercisePictures(exercise: Exercise, pictures: Set<String>) {
    val shown = exercise.images.filter { it in pictures }
    if (shown.isEmpty()) return
    val (poses, others) = shown.partition { it == exercise.id || it.startsWith("${exercise.id}_") }
    Row(Modifier.wholeLines().fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (poses.isNotEmpty()) PoseFrame(poses, exercise.title, Modifier.weight(1f))
        others.forEach { PicturePanel(it, rememberPicture(it), exercise.title, Modifier.weight(1f)) }
    }
}

/**
 * Two poses in one frame: each one holds for a moment, then fades into the other, like a tiny flip-book (the owner's
 * request, an exception to "nothing moves on its own"). With the phone's animations turned off they stay still, and a
 * tap shows the next pose; a tap also starts the count again.
 */
@Composable
private fun PoseFrame(poses: List<String>, description: String, modifier: Modifier) {
    val bitmaps = poses.map { rememberPicture(it) }
    var index by remember(poses) { mutableIntStateOf(0) }
    var taps by remember { mutableIntStateOf(0) }
    val moving = poses.size > 1
    val animationsOn = rememberAnimationsOn()
    if (moving && animationsOn) {
        LaunchedEffect(poses, taps) {
            while (true) {
                delay(POSE_HOLD_MS)
                index = (index + 1) % poses.size
            }
        }
    }
    val nextPose = stringResource(R.string.exercises_next_pose)
    val tap = if (moving) {
        Modifier.clickable(onClickLabel = nextPose) {
            index = (index + 1) % poses.size
            taps++
        }
    } else {
        Modifier
    }
    if (!moving) return PicturePanel(poses.first(), bitmaps.first(), description, modifier)
    // The new pose fades in over the last one, which stays until it is covered: the white card itself never fades.
    AnimatedContent(
        targetState = index,
        modifier = modifier.picturePanel().then(tap),
        transitionSpec = { ContentTransform(fadeIn(tween(POSE_FADE_MS)), ExitTransition.KeepUntilTransitionsFinished, sizeTransform = null) },
        label = "pose",
    ) { i -> StillPicture(bitmaps[i], description) }
}

/** False when the phone's animations are turned off: then no picture moves by itself. */
@Composable
private fun rememberAnimationsOn(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember { Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f }
}

/** A picture read from the app's files off the main thread (null while it loads). */
@Composable
private fun rememberPicture(name: String): ImageBitmap? {
    val assets = LocalContext.current.assets
    val bitmap by produceState<ImageBitmap?>(null, name) {
        value = withContext(Dispatchers.IO) {
            runCatching { assets.open("$PICTURE_DIR/$name.webp").use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()
        }
    }
    return bitmap
}

/** The picture called [name] on its panel, moving if it has a movement; the panel keeps its place while the picture loads. */
@Composable
private fun PicturePanel(name: String, bitmap: ImageBitmap?, description: String, modifier: Modifier) {
    val motion = PICTURE_MOTIONS[name].takeIf { rememberAnimationsOn() }
    Box(modifier.picturePanel()) {
        if (motion == null) StillPicture(bitmap, description) else MovingPicture(bitmap, motion, description, Modifier.fillMaxSize())
    }
}

@Composable
private fun StillPicture(bitmap: ImageBitmap?, description: String) =
    FadeInImage(bitmap, contentDescription = description, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())

/** The white card a picture lies on. */
private fun Modifier.picturePanel(): Modifier =
    aspectRatio(4f / 3f).shadow(2.dp, PICTURE_SHAPE).clip(PICTURE_SHAPE).background(PICTURE_PANEL)
