package ly.mahd.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.data.Parent
import ly.mahd.app.data.Photo
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.logic.ChildFoods
import ly.mahd.app.logic.ExerciseRoutine
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.logic.PostpartumRules
import ly.mahd.app.logic.PregnancyMath
import ly.mahd.app.ui.Navigator
import ly.mahd.app.ui.Routes
import ly.mahd.app.ui.components.AppIcon
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.ButtonRow
import ly.mahd.app.ui.components.EmptyMoon
import ly.mahd.app.ui.components.FramedEntry
import ly.mahd.app.ui.components.LocalParent
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.NotebookPage
import ly.mahd.app.ui.components.PageHeading
import ly.mahd.app.ui.components.PenButton
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.SmallMoon
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.util.Format

/** الفهرس: the pages of this notebook that have no tab of their own. */
@Composable
fun IndexScreen(app: MahdApp, profile: Profile, nav: Navigator) {
    val today = LocalToday.current
    NotebookPage {
        PageHeading(stringResource(R.string.tab_index))
        BlankLine()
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

/** One page in the index: its name, a line about it, and its mark (an empty moon by default). */
@Composable
private fun IndexEntry(title: String, hint: String, onClick: () -> Unit, mark: @Composable () -> Unit = { EmptyMoon() }) =
    FramedEntry(title, onClick, hint = hint, mark = mark)

/** The mother's الأربعين, with a moon filling over its forty days; nothing once it is over. [named] = with its name. */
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
    ) { SmallMoon(MoonSky.phaseFor(day / PostpartumRules.DAYS.toFloat()), LocalNotebook.current.violet) }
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
    ) { SmallMoon(if (done != null) MoonSky.phaseFor(done / ids.size.toFloat()) else MoonSky.FULL, LocalNotebook.current.violet) }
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
    ) { SmallMoon(MoonSky.phaseFor(done / all.size.toFloat()), LocalNotebook.current.violet) }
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
            EmptyMoon()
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
