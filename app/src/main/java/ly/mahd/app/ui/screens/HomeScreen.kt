package ly.mahd.app.ui.screens

import android.content.res.Resources
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import kotlin.math.roundToInt
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.content.MilestoneGroup
import ly.mahd.app.content.fatherStage
import ly.mahd.app.content.tipsFor
import ly.mahd.app.data.Parent
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.logic.MoonMonths
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.logic.PostpartumRules
import ly.mahd.app.logic.PregnancyMath
import ly.mahd.app.logic.VaccinePlanner
import ly.mahd.app.ui.Navigator
import ly.mahd.app.ui.Routes
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.DrawnMoon
import ly.mahd.app.ui.components.FrameBox
import ly.mahd.app.ui.components.FramedEntry
import ly.mahd.app.ui.components.LocalParent
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.MoonRows
import ly.mahd.app.ui.components.NotebookPage
import ly.mahd.app.ui.components.PageHeading
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.SmallMoon
import ly.mahd.app.ui.components.Smile
import ly.mahd.app.ui.components.WaitInMoons
import ly.mahd.app.ui.components.WideButton
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.components.grown
import ly.mahd.app.ui.components.lineHeight
import ly.mahd.app.ui.components.rememberFirstTime
import ly.mahd.app.ui.components.writingSpace
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.util.Format

/** Today's page of the notebook: a moon drawn at the top, and what matters today written on the lines under it. */
@Composable
fun HomeScreen(app: MahdApp, profile: Profile, family: List<Profile>, nav: Navigator) {
    if (profile.isPregnancy) PregnancyHome(app, profile, family, nav) else ChildHome(app, profile, family, nav)
}

private val MOON = 232.dp
private val MOON_TOP = 12.dp
private val UNDER_MOON = 26.dp

private fun percent(phase: Float): String = (MoonSky.litShare(phase) * 100).roundToInt().toString()

// ----- Pregnancy -----

/** Tonight's real moon, and the pregnancy under it as a row of nine moons, one for each real month. */
@Composable
private fun PregnancyHome(app: MahdApp, profile: Profile, family: List<Profile>, nav: Navigator) {
    val askForReminders = shouldAskForReminders(app)
    val advice = rememberTodaysAdvice(app, profile, family)
    val today = LocalToday.current
    val res = LocalContext.current.resources
    val book = LocalNotebook.current
    val due = profile.dueDate ?: return
    val ga = PregnancyMath.gestationalAge(due, today)
    val week = app.content.pregnancy.week(ga.weeks.coerceAtLeast(1))
    val daysLeft = PregnancyMath.daysUntilDue(due, today)
    val firstTime = rememberFirstTime("home:${profile.id}")

    NotebookPage(
        artHeight = MOON_TOP + MOON + UNDER_MOON,
        art = {
            val phase = MoonSky.evening(today)
            SkyMoon(today, phase, startPhase = if (firstTime) phase - 34f else null)
        },
    ) {
        PageHeading(stringResource(R.string.pregnancy_week_number, ga.weeks.toString()))
        Written(
            when {
                daysLeft > 0 -> stringResource(R.string.days_until_due, Format.days(res, daysLeft), Format.date(due))
                daysLeft == 0 -> stringResource(R.string.due_today)
                else -> stringResource(R.string.past_due, Format.days(res, -daysLeft))
            },
        )
        Written(stringResource(R.string.pregnancy_exact_age, Format.gestationalAge(res, ga.weeks, ga.days)), style = NotebookType.small)
        PregnancyMoons(due, today, PregnancyMath.trimester(ga.weeks))
        VisitEntry(app, profile, nav)
        // A week or more after the due date, the way to turn the pregnancy into a child comes first.
        if (daysLeft < -7) {
            SectionTitle(stringResource(R.string.baby_born_question), pencil = book.rose)
            Written(stringResource(R.string.baby_born_overdue_hint))
            WideButton(stringResource(R.string.baby_born_button), onClick = { nav.push(Routes.born(profile.id)) }, color = book.rose.text)
        }
        if (askForReminders) RemindersPrompt(app, profile)
        SectionTitle(stringResource(R.string.section_baby), pencil = book.rose)
        FramedEntry(
            stringResource(R.string.baby_size_now, week.size),
            onClick = { nav.selectTab(Routes.PREGNANCY) },
            hint = stringResource(R.string.read_this_week),
            hintColor = book.rose.text,
            mark = { SmallMoon(MoonSky.FULL, book.rose) },
        )
        // The father sees how he can help at this stage, right on Home.
        val stage = app.content.pregnancy.fatherStage(ga.weeks.coerceAtLeast(1))
        if (LocalParent.current == Parent.FATHER && stage != null) {
            SectionTitle(stringResource(R.string.section_support), pencil = book.rose)
            Written(stage.support)
            stage.smile?.let { Smile(it, book.rose.text) }
        }
        advice?.let { AdviceEntry(it, app.content.advice.factsReviewed) }
    }
}

/**
 * The pregnancy on day [on] as nine moons of a real month each: those that have passed are coloured, the present one in
 * part. Three stand over the name of each third; the [current] one is in the moons' pencil and underlined.
 */
@Composable
fun PregnancyMoons(due: LocalDate, on: LocalDate, current: Int) {
    val book = LocalNotebook.current
    val passed = MoonMonths.ofPregnancy(due, on)
    val count = passed.toInt()
    val words = pluralStringResource(R.plurals.pregnancy_moons, count, count.toString())
    val labels = listOf(R.string.trimester_short_1, R.string.trimester_short_2, R.string.trimester_short_3)
    val hand = NotebookType.hand.grown(max = 1.1f)
    MoonRows(
        phases = List(MoonMonths.PREGNANCY) { MoonSky.phaseFor(MoonMonths.share(passed, it)) },
        columns = MoonMonths.PREGNANCY,
        pencil = book.rose,
        rowHeight = lineHeight(),
        description = words,
        modifier = Modifier.writingSpace(),
    )
    Row(Modifier.fillMaxWidth().writingSpace().height(lineHeight()), verticalAlignment = Alignment.Bottom) {
        labels.forEachIndexed { i, label ->
            val now = i + 1 == current
            Box(Modifier.weight(1f).padding(horizontal = 5.dp), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(label),
                    Modifier.drawBehind {
                        if (now) {
                            val y = size.height * 0.86f
                            drawLine(book.rose.stroke, Offset(0f, y), Offset(size.width, y), 2.dp.toPx(), StrokeCap.Round)
                        }
                    },
                    color = if (now) book.rose.text else book.print.copy(alpha = 0.7f),
                    style = hand,
                    maxLines = 1,
                    // Three names share this line: smaller on a narrow phone, never cut.
                    autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = hand.fontSize, stepSize = 0.5.sp),
                )
            }
        }
    }
    Written(stringResource(R.string.pregnancy_moons_line, words), style = NotebookType.small)
}

// ----- Child -----

@Composable
private fun ChildHome(app: MahdApp, profile: Profile, family: List<Profile>, nav: Navigator) {
    val today = LocalToday.current
    val res = LocalContext.current.resources
    val birth = profile.birthDate ?: return
    // Everything recorded for this child in one read. Null until the database answers, so the page never
    // shows a moment of "every vaccine is late" before the real data arrives.
    val records by remember(profile.id) { app.repository.childRecords(profile.id) }.collectAsState(initial = null)
    val data = records ?: return
    val plans = VaccinePlanner.plan(app.content.vaccines, birth, data.doses, today, data.skipped)
    val group = app.content.milestones.groupForAge(ChildAge.referenceMonths(birth, profile.weeksAtBirth, today))
    val askForReminders = shouldAskForReminders(app)
    val advice = rememberTodaysAdvice(app, profile, family)
    val firstTime = rememberFirstTime("home:${profile.id}")

    // The nights in the row of moons: the birth, every full moon since, and tonight.
    val fullMoons = remember(birth, today) { MoonSky.fullMoons(birth.plusDays(1), today) }
    val nights = remember(fullMoons) { (listOf(birth) + fullMoons + today).distinct() }
    var chosen by rememberSaveable(birth, today) { mutableIntStateOf(nights.lastIndex) }
    val night = nights[chosen.coerceIn(nights.indices)]
    fun phaseOf(date: LocalDate) = if (date != today && date != birth) MoonSky.FULL else MoonSky.evening(date)
    val phase = phaseOf(night)

    NotebookPage(
        artHeight = MOON_TOP + MOON + UNDER_MOON,
        art = { SkyMoon(night, phase, startPhase = if (firstTime) phase - 34f else null) },
    ) {
        PageHeading(if (night == birth && night != today) stringResource(R.string.home_birth_night) else Format.age(res, ChildAge.period(birth, night)))
        // The age in days too (the heading already says it in days during the first month).
        val inDays = ChildAge.period(birth, today).toTotalMonths() >= 1
        val corrected = ChildAge.usesCorrectedAge(birth, profile.weeksAtBirth, today)
        when {
            night == today -> {
                if (inDays) {
                    Written(stringResource(R.string.age_in_days, Format.days(res, ChildAge.days(birth, today).toInt())))
                }
                if (corrected) {
                    val correctedBirth = ChildAge.correctedBirthDate(birth, profile.weeksAtBirth)
                    Written(
                        if (today.isBefore(correctedBirth)) {
                            // Not yet at the original due date: "corrected age" would be negative.
                            stringResource(R.string.corrected_age_before_term, Format.age(res, ChildAge.period(today, correctedBirth)))
                        } else {
                            stringResource(R.string.corrected_age_line, Format.age(res, ChildAge.period(correctedBirth, today)))
                        },
                    )
                }
                Written(res.getQuantityString(R.plurals.full_moons_since_birth, fullMoons.size, fullMoons.size.toString()))
            }
            night == birth -> Written(stringResource(R.string.home_birth_moon))
            else -> Written(stringResource(R.string.home_full_moon_number, (fullMoons.indexOf(night) + 1).toString()))
        }
        // Another night has less to say: blank lines keep the row of moons where the finger is.
        if (night != today) repeat(listOf(inDays, corrected).count { it }) { BlankLine() }
        NightsRow(nights, chosen, ::phaseOf, onChoose = { chosen = it })
        VisitEntry(app, profile, nav)
        // The mother's own forty days, right under the baby's age (shown only until the six-week check-up).
        if (PostpartumRules.isActive(birth, today, app.content.postpartum.lastDay)) {
            SectionTitle(stringResource(R.string.postpartum_title), pencil = LocalNotebook.current.violet)
            PostpartumEntry(app, profile, nav, named = false)
        }
        if (askForReminders) RemindersPrompt(app, profile)
        NextVaccineEntry(plans, nav)
        advice?.let { AdviceEntry(it, app.content.advice.factsReviewed) }
        TipEntry(group)
    }
}

/** The moon of one night, large, with its date pencilled beside it and an arrow from one to the other. */
@Composable
private fun BoxScope.SkyMoon(night: LocalDate, phase: Float, startPhase: Float?) {
    val today = LocalToday.current
    val book = LocalNotebook.current
    BoxWithConstraints(Modifier.matchParentSize()) {
        // Left of the note; smaller on a narrow phone, so the note keeps its place.
        val side = minOf(MOON, maxWidth - 150.dp)
        val left = ((maxWidth - 114.dp - side) / 2).coerceIn(8.dp, 36.dp)
        val middle = MOON_TOP + MOON / 2
        DrawnMoon(
            phase = phase,
            pencil = book.sun,
            size = side,
            description = if (night == today) stringResource(R.string.home_moon_tonight, percent(phase))
            else stringResource(R.string.home_moon_on, Format.date(night), percent(phase)),
            modifier = Modifier.align(Alignment.TopEnd).absoluteOffset(x = left, y = middle - side / 2),
            sky = true,
            startPhase = startPhase,
        )
        // A note stays beside its drawing, so it grows with the phone's text size only a little.
        Column(Modifier.align(Alignment.TopStart).padding(start = 10.dp, top = 20.dp).width(96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (night == today) NoteText(stringResource(R.string.home_tonight))
            NoteText(Format.dayMonth(night))
            if (night != today) NoteText(night.year.toString())
        }
        Canvas(Modifier.matchParentSize()) {
            val u = density // one dp
            val tip = Offset((left + side).toPx() + 16 * u, middle.toPx() + 24 * u)
            val path = Path().apply {
                moveTo(tip.x + 44 * u, tip.y - 56 * u)
                cubicTo(tip.x + 48 * u, tip.y - 28 * u, tip.x + 32 * u, tip.y - 5 * u, tip.x, tip.y)
                moveTo(tip.x + 10 * u, tip.y - 8 * u)
                lineTo(tip.x - 1 * u, tip.y)
                lineTo(tip.x + 11 * u, tip.y + 6 * u)
            }
            drawPath(path, book.ink, style = Stroke(1.6f * u, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

@Composable
private fun NoteText(text: String) = Text(text, color = LocalNotebook.current.ink, style = NotebookType.note.grown(max = 1.15f), textAlign = TextAlign.Center)

/**
 * The birth night, each full moon since, and tonight, oldest first; tapping one draws that night's moon above. All in
 * one frame, with a line of words saying so, and the chosen night in a frame of its own.
 */
@Composable
private fun NightsRow(nights: List<LocalDate>, chosen: Int, phaseOf: (LocalDate) -> Float, onChoose: (Int) -> Unit) {
    val today = LocalToday.current
    val sun = LocalNotebook.current.sun
    if (nights.size < 2) return
    Written(stringResource(R.string.home_nights_hint), style = NotebookType.small)
    FrameBox(Modifier.height(lineHeight(2))) {
        LazyRow(
            Modifier.fillMaxSize().padding(horizontal = 6.dp),
            state = rememberLazyListState(initialFirstVisibleItemIndex = nights.lastIndex), // opens at tonight, the last one
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(nights) { i, night ->
                val phase = phaseOf(night)
                val label = if (night == today) stringResource(R.string.home_moon_tonight, percent(phase))
                else stringResource(R.string.home_moon_on, Format.date(night), percent(phase))
                Box(
                    Modifier
                        .size(46.dp, 48.dp)
                        .then(if (i == chosen) Modifier.background(sun.stroke.copy(alpha = 0.13f), RoundedCornerShape(10.dp)) else Modifier)
                        .clip(RoundedCornerShape(10.dp))
                        .selectable(i == chosen, role = Role.RadioButton, onClick = { onChoose(i) })
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) { SmallMoon(phase, sun, size = if (i == chosen) 34.dp else 26.dp, sky = true) }
            }
        }
    }
}

/** The next vaccine, and the wait for it in moons. */
@Composable
private fun NextVaccineEntry(plans: List<VaccinePlanner.VisitPlan>, nav: Navigator) {
    val res = LocalContext.current.resources
    val book = LocalNotebook.current
    val next = VaccinePlanner.next(plans)
    val late = next != null && next.daysUntilDue < 0
    SectionTitle(stringResource(if (late) R.string.late_vaccine_title else R.string.next_vaccine_title), pencil = book.rose)
    FramedEntry(
        title = next?.visit?.title ?: stringResource(R.string.all_vaccines_done),
        titleColor = if (late) book.red else book.print,
        onClick = { nav.selectTab(Routes.VACCINES) },
        hint = next?.let { "${vaccineWhenText(res, it.daysUntilDue)} · ${Format.date(it.dueDate)}" },
        hintColor = if (late) book.red else book.print,
        line = if (late) book.red else book.frame,
        mark = { SmallMoon(MoonSky.FULL, book.rose) },
    ) {
        if (next != null) Text(next.remainingDoses.joinToString("، ") { it.name }, style = NotebookType.hint.grown())
    }
    if (next != null) WaitInMoons(next.dueDate)
}

fun vaccineWhenText(res: Resources, daysUntilDue: Int): String = when {
    daysUntilDue > 0 -> res.getString(R.string.vaccine_in_days, Format.days(res, daysUntilDue))
    daysUntilDue == 0 -> res.getString(R.string.vaccine_today)
    else -> res.getString(R.string.vaccine_late_days, Format.days(res, -daysUntilDue))
}

/** One idea for today. */
@Composable
private fun TipEntry(group: MilestoneGroup) {
    val today = LocalToday.current
    val tips = group.tipsFor(LocalParent.current)
    val tip = tips.getOrNull(today.dayOfYear % tips.size.coerceAtLeast(1)) ?: return
    SectionTitle(stringResource(R.string.tip_of_the_day), pencil = LocalNotebook.current.gold)
    Written(tip)
}

