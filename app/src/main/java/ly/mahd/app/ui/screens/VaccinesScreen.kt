package ly.mahd.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.launch
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.content.VaccineDose
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.logic.VaccinePlanner
import ly.mahd.app.logic.VaccinePlanner.Status
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.ButtonRow
import ly.mahd.app.ui.components.ConfirmSlip
import ly.mahd.app.ui.components.DatePickerPopup
import ly.mahd.app.ui.components.EmptyMoon
import ly.mahd.app.ui.components.EntryEnd
import ly.mahd.app.ui.components.FramedEntry
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.MOON_ART
import ly.mahd.app.ui.components.MoonArt
import ly.mahd.app.ui.components.NotebookPage
import ly.mahd.app.ui.components.PaperCalendar
import ly.mahd.app.ui.components.PaperSlip
import ly.mahd.app.ui.components.PenButton
import ly.mahd.app.ui.components.Remark
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.SmallMoon
import ly.mahd.app.ui.components.WideButton
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.components.fold
import ly.mahd.app.ui.components.grown
import ly.mahd.app.ui.components.rememberFirstTime
import ly.mahd.app.ui.components.unfold
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.util.Format

/**
 * The national schedule for one child, in the rose pencil: one large moon that is full with the last dose, and under
 * it a line for each visit with its own small moon in the margin. A tap opens a visit's doses under its line; the first
 * visit that needs something now is already open.
 */
@Composable
fun VaccinesScreen(app: MahdApp, profile: Profile) {
    val today = LocalToday.current
    val book = LocalNotebook.current
    val birth = profile.birthDate ?: return
    val schedule = app.content.vaccines
    // Null until the database answers, so the page never flashes "everything is late" first.
    val records by remember(profile.id) { app.repository.childRecords(profile.id) }.collectAsState(initial = null)
    val data = records ?: return
    val plans = VaccinePlanner.plan(schedule, birth, data.doses, today, data.skipped)
    val summary = VaccinePlanner.summary(plans)
    val nextId = VaccinePlanner.next(plans)?.visit?.id
    val late = plans.filter { !it.isComplete && it.daysUntilDue < 0 }
    val scope = rememberCoroutineScope()

    // The visits opened or closed by hand; the others follow [opensByItself].
    var opened by remember(profile.id) { mutableStateOf(mapOf<String, Boolean>()) }
    fun opensByItself(plan: VaccinePlanner.VisitPlan) = plan.visit.id == nextId && plan.needsAnswer

    // Which doses the date picker is for (one dose, or all remaining doses of a visit).
    var pickFor by remember { mutableStateOf<Pair<List<String>, LocalDate>?>(null) }
    var editDose by remember { mutableStateOf<Pair<VaccineDose, LocalDate>?>(null) }
    var skippedDose by remember { mutableStateOf<VaccineDose?>(null) }
    var confirmSkip by remember { mutableStateOf<List<String>?>(null) }
    var confirmUpTo by remember { mutableStateOf<Pair<String, Map<String, LocalDate>>?>(null) }

    /** Asks about everything not yet recorded up to and including [last], dated on each visit's due date. */
    fun askUpTo(last: VaccinePlanner.VisitPlan) {
        val upTo = plans.take(plans.indexOf(last) + 1).flatMap { p ->
            val date = defaultGivenDate(p.dueDate, today)
            p.remainingDoses.map { it.id to date }
        }.toMap()
        confirmUpTo = last.visit.title to upTo
    }

    val firstTime = rememberFirstTime("vaccines:${profile.id}")
    NotebookPage(artHeight = MOON_ART, art = { VaccineMoon(summary, firstTime) }) {
        if (!schedule.reviewed) Remark(stringResource(R.string.vaccines_draft_notice))
        // A child added late has many visits to record: one button does it.
        if (late.size > 1) {
            SectionTitle(stringResource(R.string.vaccines_late_question), pencil = book.rose)
            WideButton(stringResource(R.string.vaccines_record_past), onClick = { askUpTo(late.last()) }, color = book.rose.text)
        }
        SectionTitle(stringResource(R.string.vaccines_visits_title), pencil = book.rose)
        Written(stringResource(R.string.vaccine_summary_hint), style = NotebookType.small)
        plans.forEachIndexed { index, plan ->
            val id = plan.visit.id
            val open = opened[id] ?: opensByItself(plan)
            VisitEntry(plan, isNext = id == nextId, open = open, onClick = { opened = opened + (id to !open) })
            AnimatedVisibility(open, enter = unfold(), exit = fold()) {
                Column(Modifier.fillMaxWidth()) {
                    plan.visit.doses.forEach { dose ->
                        DoseEntry(plan, dose) {
                            val given = plan.given[dose.id]
                            when {
                                given != null -> editDose = dose to given
                                dose.id in plan.skipped -> skippedDose = dose
                                else -> pickFor = listOf(dose.id) to defaultGivenDate(plan.dueDate, today)
                            }
                        }
                    }
                    if (plan.needsAnswer) {
                        val remaining = plan.remainingDoses.map { it.id }
                        ButtonRow {
                            PenButton(
                                stringResource(R.string.mark_all_given),
                                onClick = { pickFor = remaining to defaultGivenDate(plan.dueDate, today) },
                                color = book.rose.text,
                            )
                            PenButton(stringResource(R.string.skip_remaining), onClick = { confirmSkip = remaining }, filled = false)
                            if (plan.daysUntilDue <= 0 && plans.take(index).any { !it.isComplete }) {
                                PenButton(stringResource(R.string.mark_upto_given), onClick = { askUpTo(plan) }, filled = false)
                            }
                        }
                    }
                    BlankLine()
                }
            }
        }
        BlankLine()
        Remark(stringResource(R.string.vaccines_source, schedule.source))
    }

    pickFor?.let { (ids, initial) ->
        PaperCalendar(book.rose) {
            DatePickerPopup(
                initial = initial,
                min = birth,
                max = today,
                onDismiss = { pickFor = null },
                onPick = { date -> scope.launch { app.repository.setDosesGiven(profile.id, ids, date) } },
            )
        }
    }

    editDose?.let { (dose, given) ->
        var changeDate by remember { mutableStateOf(false) }
        if (changeDate) {
            PaperCalendar(book.rose) {
                DatePickerPopup(
                    initial = given,
                    min = birth,
                    max = today,
                    onDismiss = { editDose = null },
                    onPick = { date -> scope.launch { app.repository.setDosesGiven(profile.id, listOf(dose.id), date) } },
                )
            }
        } else {
            PaperSlip(
                dose.name,
                onDismiss = { editDose = null },
                buttons = {
                    PenButton(stringResource(R.string.change_date), onClick = { changeDate = true })
                    PenButton(
                        stringResource(R.string.mark_not_given),
                        onClick = {
                            scope.launch { app.repository.clearDose(profile.id, dose.id) }
                            editDose = null
                        },
                        filled = false,
                    )
                },
            ) { Written(stringResource(R.string.dose_given_on, Format.date(given))) }
        }
    }

    skippedDose?.let { dose ->
        PaperSlip(
            dose.name,
            onDismiss = { skippedDose = null },
            buttons = {
                PenButton(
                    stringResource(R.string.record_as_given),
                    onClick = {
                        pickFor = listOf(dose.id) to today
                        skippedDose = null
                    },
                )
                PenButton(
                    stringResource(R.string.undo_skip),
                    onClick = {
                        scope.launch { app.repository.clearSkip(profile.id, dose.id) }
                        skippedDose = null
                    },
                    filled = false,
                )
            },
        ) { Written(stringResource(R.string.dose_skipped_dialog_text)) }
    }

    confirmSkip?.let { ids ->
        ConfirmSlip(
            stringResource(R.string.skip_confirm_title),
            stringResource(R.string.skip_confirm_text),
            stringResource(R.string.skip_confirm_button),
            onConfirm = { scope.launch { app.repository.setDosesSkipped(profile.id, ids) } },
            onDismiss = { confirmSkip = null },
        )
    }

    confirmUpTo?.let { (visitTitle, upTo) ->
        ConfirmSlip(
            stringResource(R.string.upto_confirm_title),
            stringResource(R.string.upto_confirm_text, visitTitle),
            stringResource(R.string.upto_confirm_button),
            onConfirm = { scope.launch { app.repository.setDosesGivenOn(profile.id, upTo) } },
            onDismiss = { confirmUpTo = null },
        )
    }
}

/** True when it is time to say what happened at this visit: its day is near, today or past, and doses are left. */
private val VaccinePlanner.VisitPlan.needsAnswer: Boolean get() = !isComplete && status != Status.UPCOMING

/** A sensible default for "when was it given?": the due date if it has passed, otherwise today. */
private fun defaultGivenDate(due: LocalDate, today: LocalDate): LocalDate = if (due.isAfter(today)) today else due

// ---------------------------------------------------------------------------------------------
// The drawing
// ---------------------------------------------------------------------------------------------

/** The moon of all the doses, lit by the share recorded, with the count written beside it. */
@Composable
private fun BoxScope.VaccineMoon(summary: VaccinePlanner.Summary, firstTime: Boolean) {
    val book = LocalNotebook.current
    val res = LocalContext.current.resources
    val given = summary.given.toString()
    val total = summary.total.toString()
    val done = summary.given == summary.total
    MoonArt(
        share = summary.progress,
        pencil = book.rose,
        description = stringResource(R.string.vaccines_moon, given, total),
        heading = stringResource(R.string.count_of_total, given, total),
        firstTime = firstTime,
        note = when {
            done -> stringResource(R.string.all_vaccines_done)
            summary.lateDoses > 0 -> stringResource(R.string.vaccine_summary_late, Format.doses(res, summary.lateDoses))
            else -> stringResource(R.string.vaccine_summary_ok)
        },
        noteColor = if (summary.lateDoses > 0) book.red else book.rose.text,
        hint = if (done) null else stringResource(R.string.vaccines_moon_hint),
    )
}

// ---------------------------------------------------------------------------------------------
// The visits
// ---------------------------------------------------------------------------------------------

private fun statusLabel(status: Status): Int = when (status) {
    Status.DONE -> R.string.status_done
    Status.SKIPPED -> R.string.status_skipped
    Status.OVERDUE -> R.string.status_overdue
    Status.PARTLY_DONE -> R.string.status_partly
    Status.DUE_TODAY -> R.string.status_today
    Status.DUE_SOON -> R.string.status_soon
    Status.UPCOMING -> R.string.status_upcoming
}

/** One visit in its frame, with its date and state; tapping it unfolds the visit's doses under it. */
@Composable
private fun VisitEntry(plan: VaccinePlanner.VisitPlan, isNext: Boolean, open: Boolean, onClick: () -> Unit) {
    val book = LocalNotebook.current
    val res = LocalContext.current.resources
    val state = stringResource(statusLabel(plan.status))
    val now = isNext || plan.needsAnswer
    val late = plan.needsAnswer && plan.daysUntilDue < 0
    val date = Format.date(plan.dueDate)
    FramedEntry(
        plan.visit.title,
        onClick = onClick,
        hint = when {
            now -> "${vaccineWhenText(res, plan.daysUntilDue)} · $date"
            plan.status == Status.UPCOMING -> date
            else -> "$state · $date"
        },
        hintColor = if (late) book.red else if (now) book.rose.text else book.print,
        end = EntryEnd.Fold(open),
        clickLabel = stringResource(if (open) R.string.visit_fold else R.string.visit_expand),
        state = state,
        line = if (late) book.red else if (now) book.rose.stroke else book.frame,
        mark = {
            if (plan.status == Status.SKIPPED) EmptyMoon(crossed = true)
            else FillingMoon(plan.givenCount / (plan.givenCount + plan.remainingDoses.size).toFloat(), 30.dp)
        },
    )
}

/**
 * One dose of an open visit, in a frame set in from the visit's: an empty moon, coloured in once it is recorded. The word
 * at its end says what a tap does.
 */
@Composable
private fun DoseEntry(plan: VaccinePlanner.VisitPlan, dose: VaccineDose, onClick: () -> Unit) {
    val book = LocalNotebook.current
    val res = LocalContext.current.resources
    val given = plan.given[dose.id]
    val skipped = dose.id in plan.skipped
    val expired = dose.id in plan.expired
    FramedEntry(
        dose.name,
        onClick = onClick,
        setIn = true,
        hint = dose.description,
        end = EntryEnd.Word(stringResource(if (given != null || skipped) R.string.action_edit else R.string.dose_record)),
        state = stringResource(
            when {
                given != null -> R.string.status_done
                skipped || expired -> R.string.status_skipped
                else -> R.string.mark_not_given
            },
        ),
        mark = {
            if (given == null && (skipped || expired)) EmptyMoon(size = DOSE_MOON, crossed = true)
            else FillingMoon(if (given != null) 1f else 0f, DOSE_MOON)
        },
    ) {
        val style = NotebookType.hint.grown()
        // The age limit goes without saying once the "too late" line below is there.
        if (!expired) dose.note?.let { Text(it, color = book.rose.text, style = style) }
        when {
            given != null -> Text(stringResource(R.string.dose_given_on, Format.date(given)), color = book.ink, style = style)
            skipped -> Text(stringResource(R.string.dose_skipped), style = style)
            expired -> Text(stringResource(R.string.dose_expired, Format.months(res, dose.maxAgeMonths ?: 0)), style = style)
        }
    }
}

private val DOSE_MOON = 24.dp

/** A small rose moon lit by [share]; when that changes, the pencil fills it in. */
@Composable
private fun FillingMoon(share: Float, size: Dp) {
    val phase by animateFloatAsState(MoonSky.phaseFor(share), tween(600), label = "small moon")
    SmallMoon(phase, LocalNotebook.current.rose, size = size)
}
