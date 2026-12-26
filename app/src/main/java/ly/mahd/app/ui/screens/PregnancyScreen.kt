package ly.mahd.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.content.FatherStage
import ly.mahd.app.content.PregnancyWeek
import ly.mahd.app.content.fatherStage
import ly.mahd.app.data.Parent
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.logic.PregnancyMath
import ly.mahd.app.logic.TrueSize
import ly.mahd.app.ui.Navigator
import ly.mahd.app.ui.Routes
import ly.mahd.app.ui.components.ButtonRow
import ly.mahd.app.ui.components.AppIcon
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.FramedEntry
import ly.mahd.app.ui.components.LocalParent
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.MOON_ART
import ly.mahd.app.ui.components.MoonArt
import ly.mahd.app.ui.components.NotebookPage
import ly.mahd.app.ui.components.NotebookScreen
import ly.mahd.app.ui.components.PenButton
import ly.mahd.app.ui.components.Remark
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.Smile
import ly.mahd.app.ui.components.TrueSizeDrawing
import ly.mahd.app.ui.components.WideButton
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.components.fold
import ly.mahd.app.ui.components.rememberFirstTime
import ly.mahd.app.ui.components.unfold
import ly.mahd.app.ui.theme.AppMotion
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.util.Format

/**
 * Week-by-week pregnancy guide. Opens on the current week. The weeks are pages that follow the finger (the next week
 * lies to the left in Arabic, like the next page of a book); the arrows move one week too.
 */
@Composable
fun PregnancyScreen(app: MahdApp, profile: Profile, nav: Navigator, initialWeek: Int?, standalone: Boolean) {
    val today = LocalToday.current
    val content = app.content.pregnancy
    val currentWeek = profile.dueDate?.let { PregnancyMath.gestationalAge(it, today).weeks }
        ?.coerceIn(1, content.lastWeek) ?: 1
    val pager = rememberPagerState(initialPage = (initialWeek ?: currentWeek).coerceIn(1, content.lastWeek) - 1) { content.lastWeek }
    // The week mostly on screen: the number and the moons follow it during a swipe.
    val week = pager.currentPage + 1
    val due = profile.dueDate
    val night = due?.let { if (week == currentWeek) today else PregnancyMath.weekStart(it, week) }
    val scope = rememberCoroutineScope()
    fun goTo(w: Int) {
        scope.launch { pager.animateScrollToPage(w.coerceIn(1, content.lastWeek) - 1, animationSpec = AppMotion.defaultSpatial()) }
    }

    val body: @Composable () -> Unit = {
        val book = LocalNotebook.current
        val firstTime = rememberFirstTime("pregnancy:${profile.id}")
        NotebookPage(
            artHeight = MOON_ART,
            art = {
                val number = stringResource(R.string.pregnancy_week_number, week.toString())
                // The real moon: tonight's, or that of the night on which another week begins.
                MoonArt(
                    sky = MoonSky.evening(night ?: today),
                    pencil = book.sun,
                    description = number,
                    heading = number,
                    firstTime = firstTime,
                    note = when (night) {
                        null -> null
                        today -> stringResource(R.string.home_moon_label)
                        else -> stringResource(R.string.moon_of_night, Format.dayMonth(night))
                    },
                    noteColor = book.ink,
                    hint = if (week == currentWeek) stringResource(R.string.this_is_your_week) else null,
                )
            },
        ) {
            if (due != null && night != null) PregnancyMoons(due, night, PregnancyMath.trimester(week))
            ButtonRow {
                PenButton(
                    stringResource(R.string.previous_week),
                    onClick = { goTo(week - 1) },
                    Modifier.weight(1f),
                    filled = false,
                    enabled = week > 1,
                )
                PenButton(
                    stringResource(R.string.next_week),
                    onClick = { goTo(week + 1) },
                    Modifier.weight(1f),
                    filled = false,
                    enabled = week < content.lastWeek,
                )
            }
            AnimatedVisibility(week != currentWeek, enter = unfold(), exit = fold()) {
                WideButton(stringResource(R.string.back_to_current_week), onClick = { goTo(currentWeek) }, color = book.rose.text)
            }
            HorizontalPager(
                state = pager,
                // Weeks are not all as long: the space eases to the new week's length.
                modifier = Modifier.fillMaxWidth().animateContentSize(AppMotion.defaultSpatial()),
                verticalAlignment = Alignment.Top,
                key = { it },
            ) { page -> WeekDetail(content.week(page + 1), content.fatherStage(page + 1)) }
            BlankLine()
            val red = book.red
            FramedEntry(
                stringResource(R.string.danger_signs_title),
                onClick = { nav.push(Routes.DANGER_SIGNS) },
                hint = stringResource(R.string.danger_signs_teaser),
                titleColor = red,
                line = red,
                mark = { AppIcon(R.drawable.ic_warning, null, Modifier.size(26.dp), tint = red) },
            )
            if (!content.reviewed) Remark(stringResource(R.string.draft_notice))
        }
    }

    if (standalone) {
        NotebookScreen(stringResource(R.string.tab_pregnancy), onBack = nav::back) { body() }
    } else {
        body()
    }
}

@Composable
private fun WeekDetail(w: PregnancyWeek, fatherStage: FatherStage?) {
    val rose = LocalNotebook.current.rose
    Column {
        SectionTitle(stringResource(R.string.section_baby), pencil = rose)
        Written(stringResource(R.string.baby_size_now, w.size), style = NotebookType.entry)
        val parts = buildList {
            w.lengthCm?.let { add(stringResource(R.string.approx_length, Format.decimal(it))) }
            w.weightG?.let { g ->
                add(
                    if (g >= 1000) stringResource(R.string.approx_weight_kg, Format.decimal(g / 1000.0, 1))
                    else stringResource(R.string.approx_weight_g, Format.decimal(g, 0)),
                )
            }
        }
        parts.forEach { Written(it, style = NotebookType.small) }
        if (w.week in TrueSize.WEEKS && w.lengthCm != null) {
            TrueSizeDrawing(w.week, w.size, w.lengthCm)
            Written(stringResource(R.string.true_size), style = NotebookType.small)
        }
        Written(w.baby)
        if (LocalParent.current == Parent.FATHER && fatherStage != null) {
            // The father: what his wife may be going through, and how he can help (instead of "your body" and the tip).
            WeekSection(stringResource(R.string.section_wife), fatherStage.wife)
            WeekSection(stringResource(R.string.section_support), fatherStage.support)
            fatherStage.smile?.let { Smile(it, rose.text) }
        } else {
            WeekSection(stringResource(R.string.section_mother), w.mother)
            WeekSection(stringResource(R.string.section_tip), w.tip)
            w.smile?.let { Smile(it, rose.text) }
        }
    }
}

@Composable
private fun WeekSection(title: String, text: String) {
    SectionTitle(title, pencil = LocalNotebook.current.rose)
    Written(text)
}
