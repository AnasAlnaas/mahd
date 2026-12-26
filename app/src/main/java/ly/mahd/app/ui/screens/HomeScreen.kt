package ly.mahd.app.ui.screens

import android.content.res.Resources
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.content.MilestoneGroup
import ly.mahd.app.content.fatherStage
import ly.mahd.app.content.tipsFor
import ly.mahd.app.data.Parent
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.logic.DoctorVisit
import ly.mahd.app.logic.MoonMonths
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.logic.PostpartumRules
import ly.mahd.app.logic.PregnancyMath
import ly.mahd.app.logic.VaccinePlanner
import ly.mahd.app.ui.Navigator
import ly.mahd.app.ui.Routes
import ly.mahd.app.ui.components.ArtPatch
import ly.mahd.app.ui.components.BlankLine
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

/**
 * Home's page: tonight's moon first, then the rest. When something cannot wait ([urgent]: a vaccine or a visit that is late
 * or a few days away), it comes before the moon.
 */
@Composable
private fun HomePage(urgent: (@Composable ColumnScope.() -> Unit)?, moon: @Composable BoxScope.() -> Unit, content: @Composable ColumnScope.() -> Unit) {
    if (urgent == null) {
        NotebookPage(artHeight = SKY_MOON, art = moon, content = content)
    } else {
        NotebookPage {
            urgent()
            BlankLine()
            ArtPatch(SKY_MOON, moon)
            content()
        }
    }
}

/** Tonight's moon on Home; its note opens the page of this moon. */
@Composable
private fun BoxScope.TonightsMoon(firstTime: Boolean, nav: Navigator) {
    val today = LocalToday.current
    val phase = MoonSky.evening(today)
    SkyMoon(today, phase, startPhase = if (firstTime) phase - 34f else null, onOpen = { nav.push(Routes.MOON) })
}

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
    val doctor by remember(profile.id) { app.repository.doctorPage(profile.id) }.collectAsState(initial = null)
    val visit = doctor ?: return
    val visitIsUrgent = DoctorVisit.isUrgent(visit.visit, today)
    // A week or more after the due date, the way to turn the pregnancy into a child comes first.
    val overdue = daysLeft < -7

    HomePage(
        urgent = if (!visitIsUrgent && !overdue) null else {
            {
                if (overdue) {
                    SectionTitle(stringResource(R.string.baby_born_question), pencil = book.rose)
                    Written(stringResource(R.string.baby_born_overdue_hint))
                    WideButton(stringResource(R.string.baby_born_button), onClick = { nav.push(Routes.born(profile.id)) }, color = book.rose.text)
                }
                if (visitIsUrgent) VisitEntry(visit, profile, nav)
            }
        },
        moon = { TonightsMoon(firstTime, nav) },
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

    val doctor by remember(profile.id) { app.repository.doctorPage(profile.id) }.collectAsState(initial = null)
    val visit = doctor ?: return
    val visitIsUrgent = DoctorVisit.isUrgent(visit.visit, today)
    val vaccineIsUrgent = VaccinePlanner.isUrgent(VaccinePlanner.next(plans))

    HomePage(
        urgent = if (!visitIsUrgent && !vaccineIsUrgent) null else {
            {
                if (vaccineIsUrgent) NextVaccineEntry(plans, nav)
                if (visitIsUrgent) VisitEntry(visit, profile, nav)
            }
        },
        moon = { TonightsMoon(firstTime, nav) },
    ) {
        PageHeading(Format.age(res, ChildAge.period(birth, today)))
        // The age in days too (the heading already says it in days during the first month).
        if (ChildAge.period(birth, today).toTotalMonths() >= 1) {
            Written(stringResource(R.string.age_in_days, Format.days(res, ChildAge.days(birth, today).toInt())))
        }
        if (ChildAge.usesCorrectedAge(birth, profile.weeksAtBirth, today)) {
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
        // The mother's own forty days, right under the baby's age (shown only until the six-week check-up).
        if (PostpartumRules.isActive(birth, today, app.content.postpartum.lastDay)) {
            SectionTitle(stringResource(R.string.postpartum_title), pencil = LocalNotebook.current.violet)
            PostpartumEntry(app, profile, nav, named = false)
        }
        if (askForReminders) RemindersPrompt(app, profile)
        if (!vaccineIsUrgent) NextVaccineEntry(plans, nav)
        advice?.let { AdviceEntry(it, app.content.advice.factsReviewed) }
        TipEntry(group)
    }
}

/** The next vaccine, and the wait for it in moons. */
@Composable
private fun NextVaccineEntry(plans: List<VaccinePlanner.VisitPlan>, nav: Navigator) {
    val res = LocalContext.current.resources
    val book = LocalNotebook.current
    val next = VaccinePlanner.next(plans)
    val late = next != null && next.daysUntilDue < 0
    // When its day is near, the page of that visit; otherwise the page of all the vaccines.
    val day = VaccinePlanner.visitOfTheDay(plans)
    SectionTitle(stringResource(if (late) R.string.late_vaccine_title else R.string.next_vaccine_title), pencil = book.rose)
    FramedEntry(
        title = next?.visit?.title ?: stringResource(R.string.all_vaccines_done),
        titleColor = if (late) book.red else book.print,
        onClick = { if (day != null) nav.push(Routes.visitDay(day.visit.id)) else nav.selectTab(Routes.VACCINES) },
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

