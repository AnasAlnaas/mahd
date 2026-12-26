package ly.mahd.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.data.DoctorPage
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.logic.IslamicDay
import ly.mahd.app.logic.LibyaCalendar
import ly.mahd.app.logic.MoonCalendar
import ly.mahd.app.logic.MoonMonth
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.logic.VaccinePlanner
import ly.mahd.app.ui.Navigator
import ly.mahd.app.ui.Routes
import ly.mahd.app.ui.components.AppIcon
import ly.mahd.app.ui.components.ButtonRow
import ly.mahd.app.ui.components.DrawnMoon
import ly.mahd.app.ui.components.FrameBox
import ly.mahd.app.ui.components.FramedEntry
import ly.mahd.app.ui.components.HeaderButton
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.MarginEntry
import ly.mahd.app.ui.components.MoonRows
import ly.mahd.app.ui.components.NotebookPage
import ly.mahd.app.ui.components.NotebookScreen
import ly.mahd.app.ui.components.PageHeading
import ly.mahd.app.ui.components.PenButton
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.SmallMoon
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.components.grown
import ly.mahd.app.ui.components.lineHeight
import ly.mahd.app.ui.components.rememberFirstTime
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.ui.theme.Pencil
import ly.mahd.app.util.Format

private val MOON = 232.dp
private val MOON_TOP = 12.dp

/** The height of a [SkyMoon]. */
internal val SKY_MOON = MOON_TOP + MOON + 26.dp

private const val COLUMNS = 6

private fun percent(phase: Float): String = (MoonSky.litShare(phase) * 100).roundToInt().toString()

/** Something that happens on a day of this moon: its words, its pencil, and the page a tap opens (none: for reading). */
private class DayMark(val date: LocalDate, val text: String, val pencil: Pencil, val route: String? = null)

/**
 * This moon, a page of its own: the moon of the chosen night at the top, its 29 or 30 days as small moons with those that
 * have something waiting in colour, and the same days written under them. For a child, also the full moons since the birth.
 */
@Composable
fun MoonScreen(app: MahdApp, profile: Profile, nav: Navigator, onBack: () -> Unit) {
    val today = LocalToday.current
    val birth = profile.birthDate
    var away by rememberSaveable { mutableIntStateOf(0) } // moons from the present one
    var chosenDay by rememberSaveable(today) { mutableLongStateOf(today.toEpochDay()) }
    val chosen = LocalDate.ofEpochDay(chosenDay)
    val month = remember(today, away) { MoonCalendar.monthFrom(today, away) }
    val doctor by remember(profile.id) { app.repository.doctorPage(profile.id) }.collectAsState(initial = null)
    val records by remember(profile.id) { app.repository.childRecords(profile.id) }.collectAsState(initial = null)
    val fullMoons = remember(birth, today) { if (birth == null || birth.isAfter(today)) emptyList() else MoonSky.fullMoons(birth.plusDays(1), today) }
    val firstTime = rememberFirstTime("moon:${profile.id}")

    NotebookScreen(stringResource(R.string.moon_title), onBack) {
        val visit = doctor ?: return@NotebookScreen
        val data = records ?: return@NotebookScreen
        val plans = birth?.let { VaccinePlanner.plan(app.content.vaccines, it, data.doses, today, data.skipped) }.orEmpty()
        val marks = dayMarks(profile, plans, visit, month.days)
        // The night the moon became full counts as full, whatever the hour.
        fun phaseOf(date: LocalDate) = if (date in fullMoons && date != today) MoonSky.FULL else MoonSky.evening(date)
        val phase = phaseOf(chosen)

        NotebookPage(
            artHeight = SKY_MOON,
            art = { SkyMoon(chosen, phase, startPhase = if (firstTime) phase - 34f else null) },
        ) {
            val hijri = hijriText(chosen)
            PageHeading(hijri ?: Format.date(chosen))
            // Always two lines, so the moons under them stay where the finger is.
            Written(Format.weekday(chosen))
            Written(dayWords(chosen, today, birth, fullMoons, marks), maxLines = 1)

            SectionTitle(monthTitle(month))
            // The numbers under the moons are ordinary dates: say which months they belong to.
            if (month.hijri != null) Written(monthSpan(month), style = NotebookType.small)
            MoonGrid(month.days, chosen, ::phaseOf, marks) { chosenDay = it.toEpochDay() }
            ButtonRow {
                PenButton(stringResource(R.string.moon_previous), { away-- }, Modifier.weight(1f), filled = false, enabled = away > -MOONS_BACK)
                PenButton(stringResource(R.string.moon_next), { away++ }, Modifier.weight(1f), filled = false, enabled = away < MOONS_AHEAD)
            }

            SectionTitle(stringResource(R.string.moon_waiting))
            if (marks.isEmpty()) Written(stringResource(R.string.moon_nothing))
            marks.forEach { DayMarkEntry(it, today, nav) }

            if (birth != null && !birth.isAfter(today)) {
                SectionTitle(stringResource(R.string.moon_since_birth))
                Written(pluralStringResource(R.plurals.full_moons_since_birth, fullMoons.size, fullMoons.size.toString()))
                Written(stringResource(R.string.home_nights_hint), style = NotebookType.small)
                NightsRow(listOf(birth) + fullMoons, chosen, ::phaseOf) { chosenDay = it.toEpochDay() }
            }
        }
    }
}

/** How far the page can be turned: a year ahead for the vaccines, and a little back. */
private const val MOONS_AHEAD = 13
private const val MOONS_BACK = 13

@Composable
private fun hijriText(date: LocalDate): String? = LibyaCalendar.hijri(date)?.let {
    stringResource(R.string.hijri_date, it.day.toString(), stringArrayResource(R.array.hijri_months)[it.month - 1], it.year.toString())
}

@Composable
private fun monthTitle(month: MoonMonth): String = month.hijri?.let { (number, year) ->
    stringResource(R.string.moon_month, stringArrayResource(R.array.hijri_months)[number - 1], year.toString())
} ?: monthSpan(month)

private fun monthSpan(month: MoonMonth): String = "${Format.dayMonth(month.first)} – ${Format.dayMonth(month.last)}"

/** What is waiting on [days], in their order: vaccines still to be given, the visit to the doctor, the due date, the Islamic days. */
@Composable
private fun dayMarks(profile: Profile, plans: List<VaccinePlanner.VisitPlan>, doctor: DoctorPage, days: List<LocalDate>): List<DayMark> {
    val book = LocalNotebook.current
    val vaccineRoute = { plan: VaccinePlanner.VisitPlan -> if (VaccinePlanner.visitOfTheDay(plans) == plan) Routes.visitDay(plan.visit.id) else Routes.VACCINES }
    return buildList {
        plans.filter { !it.isComplete }.forEach { add(DayMark(it.dueDate, it.visit.title, book.rose, vaccineRoute(it))) }
        doctor.visit?.let { add(DayMark(it, stringResource(if (profile.isPregnancy) R.string.moon_visit else R.string.moon_visit_child), book.violet, Routes.QUESTIONS)) }
        if (profile.isPregnancy) profile.dueDate?.let { add(DayMark(it, stringResource(R.string.moon_due), book.rose, Routes.PREGNANCY)) }
        days.forEach { day -> MoonCalendar.islamicDay(day)?.let { add(DayMark(day, stringResource(islamicName(it)), book.gold)) } }
    }.filter { it.date in days }.sortedBy { it.date }
}

private fun islamicName(day: IslamicDay): Int = when (day) {
    IslamicDay.NEW_YEAR -> R.string.holiday_hijri_new_year
    IslamicDay.MAWLID -> R.string.holiday_mawlid
    IslamicDay.RAMADAN -> R.string.first_of_ramadan
    IslamicDay.EID_FITR -> R.string.holiday_eid_fitr
    IslamicDay.ARAFAH -> R.string.holiday_arafah
    IslamicDay.EID_ADHA -> R.string.holiday_eid_adha
}

/** One line about the chosen day: what is waiting on it, or else what that night was, or how far it is. */
@Composable
private fun dayWords(day: LocalDate, today: LocalDate, birth: LocalDate?, fullMoons: List<LocalDate>, marks: List<DayMark>): String {
    val res = LocalContext.current.resources
    val waiting = marks.filter { it.date == day }
    return when {
        waiting.isNotEmpty() -> waiting.joinToString("، ") { it.text }
        day == birth -> stringResource(R.string.home_birth_night)
        day in fullMoons -> stringResource(R.string.home_full_moon_number, (fullMoons.indexOf(day) + 1).toString())
        day == today -> stringResource(R.string.home_moon_label)
        day.isAfter(today) -> stringResource(R.string.vaccine_in_days, Format.days(res, ChronoUnit.DAYS.between(today, day).toInt()))
        birth != null && !day.isBefore(birth) -> stringResource(R.string.moon_age_then, Format.age(res, ChildAge.period(birth, day)))
        else -> stringResource(R.string.moon_days_ago, Format.days(res, ChronoUnit.DAYS.between(day, today).toInt()))
    }
}

/**
 * The days of one moon in rows of [COLUMNS], each with its moon and its date, all in one frame. A day with something waiting
 * has its moon in that pencil, and its date under the marker: the moon alone may be too thin to show a colour.
 */
@Composable
private fun MoonGrid(days: List<LocalDate>, chosen: LocalDate, phaseOf: (LocalDate) -> Float, marks: List<DayMark>, onChoose: (LocalDate) -> Unit) {
    val book = LocalNotebook.current
    val today = LocalToday.current
    val rowHeight = lineHeight(2)
    val markOf = marks.groupBy { it.date }
    val date = NotebookType.hint.copy(fontSize = 14.sp, lineHeight = 20.sp).grown(max = 1.25f)
    val chosenIndex = days.indexOf(chosen).takeIf { it >= 0 }
    FrameBox(Modifier.height(rowHeight * ((days.size + COLUMNS - 1) / COLUMNS) + lineHeight())) {
        Box(Modifier.padding(horizontal = 6.dp)) {
            MoonRows(
                phases = days.map(phaseOf),
                columns = COLUMNS,
                pencil = book.sun,
                rowHeight = rowHeight,
                description = "",
                modifier = Modifier.clearAndSetSemantics {},
                size = 32.dp,
                sky = true,
                pencilOf = { markOf[days[it]]?.first()?.pencil ?: book.sun },
                raise = 10.dp,
            )
            Column(Modifier.selectableGroup()) {
                days.chunked(COLUMNS).forEach { row ->
                    Row(Modifier.fillMaxWidth().height(rowHeight)) {
                        row.forEach { day ->
                            val mark = markOf[day]?.first()
                            val words = listOfNotNull(Format.weekday(day), mark?.text).joinToString("، ")
                            val isChosen = chosenIndex != null && day == chosen
                            Box(
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .padding(1.dp)
                                    .then(if (isChosen) Modifier.background(book.sun.stroke.copy(alpha = 0.13f), DAY_SHAPE) else Modifier)
                                    .clip(DAY_SHAPE)
                                    .selectable(isChosen, role = Role.RadioButton, onClick = { onChoose(day) })
                                    .semantics { contentDescription = words },
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                Text(
                                    if (day == today) stringResource(R.string.home_tonight) else day.dayOfMonth.toString(),
                                    Modifier
                                        .padding(bottom = 3.dp)
                                        .then(if (mark != null) Modifier.background(mark.pencil.stroke.copy(alpha = 0.24f), RoundedCornerShape(5.dp)) else Modifier)
                                        .padding(horizontal = 6.dp)
                                        .clearAndSetSemantics {},
                                    color = mark?.pencil?.text ?: if (day == today) book.ink else book.print,
                                    style = if (mark != null || day == today) date.copy(fontWeight = FontWeight.Bold) else date,
                                    maxLines = 1,
                                )
                            }
                        }
                        repeat(COLUMNS - row.size) { Box(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

private val DAY_SHAPE = RoundedCornerShape(10.dp)

/** A day with something waiting, under the grid: framed when it opens a page. */
@Composable
private fun DayMarkEntry(mark: DayMark, today: LocalDate, nav: Navigator) {
    val res = LocalContext.current.resources
    val days = ChronoUnit.DAYS.between(today, mark.date).toInt()
    val at = Format.weekday(mark.date) + when {
        days > 0 -> " · " + stringResource(R.string.vaccine_in_days, Format.days(res, days))
        days == 0 -> " · " + stringResource(R.string.moon_today)
        else -> ""
    }
    val phase = MoonSky.evening(mark.date)
    if (mark.route != null) {
        FramedEntry(
            mark.text,
            onClick = { if (mark.route in Routes.TABS) nav.selectTab(mark.route) else nav.push(mark.route) },
            hint = at,
            hintColor = mark.pencil.text,
            mark = { SmallMoon(phase, mark.pencil, sky = true) },
        )
    } else {
        MarginEntry(mark = { SmallMoon(phase, mark.pencil, sky = true) }) {
            Written(mark.text, style = NotebookType.entry)
            Written(at, style = NotebookType.small, color = mark.pencil.text)
        }
    }
}

/**
 * The moon of one night, large, with its date pencilled beside it and an arrow from one to the other. With [onOpen] the date
 * is framed, and a tap on it or on the moon opens the page of this moon.
 */
@Composable
internal fun BoxScope.SkyMoon(night: LocalDate, phase: Float, startPhase: Float?, onOpen: (() -> Unit)? = null) {
    val today = LocalToday.current
    val book = LocalNotebook.current
    BoxWithConstraints(Modifier.matchParentSize()) {
        // Left of the note; smaller on a narrow phone, so the note keeps its place.
        val side = minOf(MOON, maxWidth - (if (onOpen != null) 164.dp else 150.dp))
        val left = ((maxWidth - (if (onOpen != null) 146.dp else 114.dp) - side) / 2).coerceIn(8.dp, 36.dp)
        val middle = MOON_TOP + MOON / 2
        val label = stringResource(R.string.moon_open)
        DrawnMoon(
            phase = phase,
            pencil = book.sun,
            size = side,
            description = if (night == today) stringResource(R.string.home_moon_tonight, percent(phase))
            else stringResource(R.string.home_moon_on, Format.date(night), percent(phase)),
            modifier = Modifier.align(Alignment.TopEnd).absoluteOffset(x = left, y = middle - side / 2)
                .then(if (onOpen != null) Modifier.clip(CircleShape).clickable(onClickLabel = label, onClick = onOpen) else Modifier),
            sky = true,
            startPhase = startPhase,
        )
        // A note stays beside its drawing, so it grows with the phone's text size only a little.
        val note: @Composable () -> Unit = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (night == today) NoteText(stringResource(R.string.home_tonight))
                NoteText(Format.dayMonth(night))
                if (night != today) NoteText(night.year.toString())
            }
        }
        val place = Modifier.align(Alignment.TopStart).padding(start = 10.dp, top = 20.dp)
        if (onOpen == null) {
            Box(place.width(96.dp), Alignment.Center) { note() }
        } else {
            HeaderButton(onOpen, place) {
                note()
                AppIcon(R.drawable.ic_chevron_forward, label, Modifier.size(20.dp), tint = book.ink)
            }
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
 * The birth night and each full moon since, oldest first; tapping one draws that night's moon at the top of the page.
 */
@Composable
private fun NightsRow(nights: List<LocalDate>, chosen: LocalDate, phaseOf: (LocalDate) -> Float, onChoose: (LocalDate) -> Unit) {
    val sun = LocalNotebook.current.sun
    FrameBox(Modifier.height(lineHeight(2))) {
        LazyRow(
            Modifier.fillMaxSize().padding(horizontal = 6.dp),
            state = rememberLazyListState(initialFirstVisibleItemIndex = nights.lastIndex),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items(nights) { night ->
                val phase = phaseOf(night)
                val label = stringResource(R.string.home_moon_on, Format.date(night), percent(phase))
                Box(
                    Modifier
                        .size(46.dp, 48.dp)
                        .then(if (night == chosen) Modifier.background(sun.stroke.copy(alpha = 0.13f), RoundedCornerShape(10.dp)) else Modifier)
                        .clip(RoundedCornerShape(10.dp))
                        .selectable(night == chosen, role = Role.RadioButton, onClick = { onChoose(night) })
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) { SmallMoon(phase, sun, size = if (night == chosen) 34.dp else 26.dp, sky = true) }
            }
        }
    }
}
