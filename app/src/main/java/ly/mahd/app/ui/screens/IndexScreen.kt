package ly.mahd.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.content.searchEntries
import ly.mahd.app.data.Parent
import ly.mahd.app.data.Photo
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.logic.ChildFoods
import ly.mahd.app.logic.ExerciseRoutine
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.logic.PageKind
import ly.mahd.app.logic.PageSearch
import ly.mahd.app.logic.PostpartumRules
import ly.mahd.app.logic.PregnancyMath
import ly.mahd.app.logic.SearchEntry
import ly.mahd.app.logic.SearchHit
import ly.mahd.app.ui.Navigator
import ly.mahd.app.ui.Routes
import ly.mahd.app.ui.components.AppIcon
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.ButtonRow
import ly.mahd.app.ui.components.FramedEntry
import ly.mahd.app.ui.components.LocalParent
import ly.mahd.app.ui.components.LocalResumeCount
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.MarkedText
import ly.mahd.app.ui.components.NotebookPage
import ly.mahd.app.ui.components.PageHeading
import ly.mahd.app.ui.components.PenButton
import ly.mahd.app.ui.components.PenField
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.SmallMoon
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.components.fadeAndResize
import ly.mahd.app.ui.routeArg
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.util.Format
import ly.mahd.app.widget.SlipWidget

/**
 * الفهرس: the pages of this notebook that have no tab of their own, and a field to search all of it: while there is a
 * word in it, the pages found take the place of the list.
 */
@Composable
fun IndexScreen(app: MahdApp, profile: Profile, nav: Navigator) {
    var query by rememberSaveable { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    NotebookPage {
        PageHeading(stringResource(R.string.tab_index))
        PenField(
            stringResource(R.string.search_label),
            query,
            onValueChange = { query = it.take(40) },
            placeholder = stringResource(R.string.search_example),
            keyboard = KeyboardOptions(imeAction = ImeAction.Search),
            onDone = { keyboard?.hide() },
            icon = R.drawable.ic_search,
            clear = stringResource(R.string.search_clear) to { query = "" },
        )
        BlankLine()
        AnimatedContent(query.isBlank(), transitionSpec = { fadeAndResize() }, label = "index") { all ->
            Column { if (all) IndexPages(app, profile, nav) else FoundPages(app, profile, query, nav) }
        }
        // Room to scroll the last lines out from behind the keyboard.
        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.ime))
    }
}

@Composable
private fun IndexPages(app: MahdApp, profile: Profile, nav: Navigator) {
    val today = LocalToday.current
    Column {
        if (profile.isPregnancy) {
            val weeks = profile.dueDate?.let { PregnancyMath.gestationalAge(it, today).weeks } ?: 0
            ExercisesEntry(app, profile, weeks, nav)
            if (weeks >= HOSPITAL_BAG_FROM_WEEK) HospitalBagEntry(app, profile, nav)
            IndexEntry(stringResource(R.string.baby_born_title), stringResource(R.string.baby_born_hint), onClick = { nav.push(Routes.born(profile.id)) }) {
                SmallMoon(MoonSky.FULL, LocalNotebook.current.sun)
            }
        } else {
            val birth = profile.birthDate ?: today
            PostpartumEntry(app, profile, nav)
            PhotosEntry(app, profile, nav)
            IndexEntry(stringResource(R.string.carer_title), stringResource(R.string.carer_row), onClick = { nav.push(Routes.CARER) }) {
                SmallMoon(MoonSky.FULL, LocalNotebook.current.sun)
            }
            val months = ChildAge.months(birth, today)
            if (ChildFoods.showOnHome(app.content.childFoods, months)) {
                IndexEntry(
                    stringResource(R.string.foods_title),
                    stringResource(if (months < ChildFoods.START_MONTHS) R.string.foods_row_before else R.string.foods_row),
                    onClick = { nav.push(Routes.CHILD_FOODS) },
                ) { SmallMoon(MoonSky.FULL, LocalNotebook.current.teal) }
            }
            if (ChildAge.days(birth, today) < EXERCISES_UNTIL_DAY) {
                IndexEntry(stringResource(R.string.exercises_title), stringResource(R.string.exercises_row_postpartum), onClick = { nav.push(Routes.EXERCISES) }) {
                    SmallMoon(MoonSky.FULL, LocalNotebook.current.violet)
                }
            }
        }
        QuestionsIndexEntry(app, profile, nav)
        SlipIndexEntry()
        IndexEntry(stringResource(R.string.settings_title), stringResource(R.string.index_settings_hint), onClick = { nav.push(Routes.SETTINGS) }) {
            AppIcon(R.drawable.ic_settings, null, Modifier.size(26.dp), tint = LocalNotebook.current.ink)
        }
        SectionTitle(stringResource(R.string.index_add))
        ButtonRow {
            PenButton(stringResource(R.string.add_child), { nav.push(Routes.ADD_CHILD) }, Modifier.weight(1f), filled = false, icon = R.drawable.ic_add)
            PenButton(stringResource(R.string.add_pregnancy), { nav.push(Routes.ADD_PREGNANCY) }, Modifier.weight(1f), filled = false, icon = R.drawable.ic_add)
        }
    }
}

/** What the search found, the best first: the page, and the sentence with the word marked. */
@Composable
private fun FoundPages(app: MahdApp, profile: Profile, query: String, nav: Navigator) {
    val today = LocalToday.current
    val parent = LocalParent.current
    val res = LocalContext.current.resources
    val keyboard = LocalSoftwareKeyboardController.current
    // Read once in the background (some of the content may not be loaded yet); null until then.
    val entries by produceState<List<SearchEntry>?>(null, profile, parent, today) {
        value = withContext(Dispatchers.Default) { searchEntries(app.content, profile, parent, today) { res.getString(it) } }
    }
    // Looked for in the background too, so typing stays light; the last pages found stay until the new ones are ready.
    val found by produceState<List<SearchHit>?>(null, entries, query) {
        entries?.let { all -> value = withContext(Dispatchers.Default) { PageSearch.find(all, query) } }
    }
    val hits = found ?: return
    val book = LocalNotebook.current
    if (hits.isEmpty()) {
        if (query.trim().length >= 2) Written(stringResource(R.string.search_none))
        return
    }
    Column {
        hits.forEach { hit ->
            val urgent = hit.entry.kind == PageKind.EMERGENCY
            FramedEntry(
                hit.entry.title,
                onClick = {
                    keyboard?.hide()
                    if (hit.entry.route in Routes.TABS) nav.selectTab(hit.entry.route) else nav.push(hit.entry.route)
                },
                titleColor = if (urgent) book.red else book.print,
                line = if (urgent) book.red else book.frame,
                mark = { FoundMark(hit.entry, profile.dueDate) },
            ) {
                hit.sentence?.let { FoundSentence(it, hit.marks) }
            }
        }
    }
}

/** [sentence] with the words found in it marked, cut so that the first of them is on the first lines. */
@Composable
private fun FoundSentence(sentence: String, marks: List<IntRange>) {
    val first = marks.firstOrNull()?.first ?: 0
    // Start a few words before the first one found, at the beginning of a word.
    val from = if (first > 70) sentence.lastIndexOf(' ', first - 30) + 1 else 0
    val lead = if (from > 0) "… " else ""
    val shift = lead.length - from
    MarkedText(lead + sentence.substring(from), marks.filter { it.first >= from }.map { it.first + shift..it.last + shift }, LocalNotebook.current.gold.stroke, maxLines = 3)
}

/** The pencil of the page that was found. */
@Composable
private fun FoundMark(entry: SearchEntry, due: LocalDate?) {
    val book = LocalNotebook.current
    when (entry.kind) {
        PageKind.EMERGENCY -> AppIcon(R.drawable.ic_warning, null, Modifier.size(26.dp), tint = book.red)
        PageKind.WEEK -> {
            // The moon of the night on which that week begins.
            val night = due?.let { PregnancyMath.weekStart(it, entry.route.routeArg?.toIntOrNull() ?: 0) }
            if (night == null) SmallMoon(MoonSky.FULL, book.rose) else SmallMoon(MoonSky.evening(night), book.sun, sky = true)
        }
        PageKind.VACCINE -> SmallMoon(MoonSky.FULL, book.rose)
        PageKind.SKILL -> SmallMoon(MoonSky.FULL, book.gold)
        PageKind.GROWTH, PageKind.FOOD -> SmallMoon(MoonSky.FULL, book.teal)
        PageKind.MOTHER -> SmallMoon(MoonSky.FULL, book.violet)
        PageKind.PAGE -> SmallMoon(MoonSky.FULL, book.sun)
    }
}

/** Offers the slip for the phone's home screen, until one is there. */
@Composable
private fun SlipIndexEntry() {
    val context = LocalContext.current
    // Looked at again each time she returns from the home screen.
    val shown = remember(LocalResumeCount.current) { SlipWidget.canOffer(context) && !SlipWidget.isPlaced(context) }
    if (!shown) return
    IndexEntry(stringResource(R.string.slip_add), stringResource(R.string.slip_add_hint), { SlipWidget.offer(context) }) {
        SmallMoon(MoonSky.evening(LocalToday.current), LocalNotebook.current.sun, sky = true)
    }
}

/** One page in the index: its name, a line about it, and its mark: never an empty moon, which looks like a box to tick. */
@Composable
private fun IndexEntry(title: String, hint: String, onClick: () -> Unit, mark: @Composable () -> Unit) =
    FramedEntry(title, onClick, hint = hint, mark = mark)

/** The mother's الأربعين, with tonight's moon in her pencil; nothing once it is over. [named] = with its name. */
@Composable
fun PostpartumEntry(app: MahdApp, child: Profile, nav: Navigator, named: Boolean = true) {
    val birth = child.birthDate ?: return
    val today = LocalToday.current
    if (!PostpartumRules.isActive(birth, today, app.content.postpartum.lastDay)) return
    val day = PostpartumRules.day(birth, today)
    val state = if (day <= PostpartumRules.DAYS) stringResource(R.string.postpartum_day, day.toString()) else stringResource(R.string.postpartum_done)
    IndexEntry(
        if (named) "${stringResource(R.string.postpartum_title)}: $state" else state,
        stringResource(R.string.postpartum_card_hint),
        onClick = { nav.push(Routes.POSTPARTUM) },
    ) { SmallMoon(MoonSky.evening(today), LocalNotebook.current.violet, sky = true) }
}

/** The exercises; in the third trimester, with how much of today's program the mother has done. */
@Composable
private fun ExercisesEntry(app: MahdApp, profile: Profile, weeks: Int, nav: Navigator) {
    val today = LocalToday.current
    // Only the mother ticks the program: she does the exercises.
    val ids = if (LocalParent.current == Parent.MOTHER) app.content.exercises.routineFor(weeks).map { it.first.id } else emptyList()
    val log by remember(profile.id) { app.repository.exerciseLog(profile.id) }.collectAsState(initial = null)
    val done = log?.takeIf { ids.isNotEmpty() }?.let { ExerciseRoutine.doneCount(it[today], ids) }
    IndexEntry(
        stringResource(R.string.exercises_title),
        if (done != null) stringResource(R.string.routine_home, done.toString(), ids.size.toString()) else stringResource(R.string.exercises_row_pregnancy),
        onClick = { nav.push(Routes.EXERCISES) },
    ) { SmallMoon(MoonSky.FULL, LocalNotebook.current.violet) }
}

@Composable
private fun HospitalBagEntry(app: MahdApp, pregnancy: Profile, nav: Navigator) {
    val packed by app.prefs.hospitalBag.collectAsState()
    val all = app.content.hospitalBag.allIds
    val done = all.count { it in packed[pregnancy.id].orEmpty() }
    IndexEntry(
        stringResource(R.string.bag_title),
        stringResource(R.string.bag_progress, done.toString(), all.size.toString()),
        onClick = { nav.push(Routes.HOSPITAL_BAG) },
    ) { SmallMoon(MoonSky.FULL, LocalNotebook.current.violet) }
}

/** The album, with its newest photo stuck in the margin. */
@Composable
private fun PhotosEntry(app: MahdApp, profile: Profile, nav: Navigator) {
    val photos by remember(profile.id) { app.repository.photos(profile.id) }.collectAsState(initial = null)
    val last = photos?.maxByOrNull(Photo::date)
    val side = with(LocalDensity.current) { 32.dp.roundToPx() }
    val picture by produceState<ImageBitmap?>(null, last?.file) {
        value = last?.let { withContext(Dispatchers.IO) { runCatching { app.photos.load(it.file, side)?.asImageBitmap() }.getOrNull() } }
    }
    IndexEntry(
        stringResource(R.string.tab_photos),
        when {
            photos == null -> ""
            last == null -> stringResource(R.string.index_photos_none)
            else -> stringResource(R.string.index_photos_last, Format.date(last.date))
        },
        onClick = { nav.selectTab(Routes.PHOTOS) },
    ) {
        val shown = picture
        if (shown == null) {
            SmallMoon(MoonSky.FULL, LocalNotebook.current.sun)
        } else {
            Image(
                shown,
                contentDescription = null,
                Modifier.rotate(-4f).shadow(2.dp).background(Color(0xFFFDFCF7)).padding(2.dp).size(32.dp),
                contentScale = ContentScale.Crop,
            )
        }
    }
}
