package ly.mahd.app.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import java.time.LocalDate
import kotlinx.coroutines.launch
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.content.PostpartumContent
import ly.mahd.app.data.BirthType
import ly.mahd.app.data.Parent
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.logic.PostpartumRules
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.FieldLabel
import ly.mahd.app.ui.components.LocalParent
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.BAR_ART
import ly.mahd.app.ui.components.MOON_ART
import ly.mahd.app.ui.components.MarginEntry
import ly.mahd.app.ui.components.MoonArt
import ly.mahd.app.ui.components.MoonRows
import ly.mahd.app.ui.components.NotebookPage
import ly.mahd.app.ui.components.NotebookScreen
import ly.mahd.app.ui.components.PenChoice
import ly.mahd.app.ui.components.PencilDot
import ly.mahd.app.ui.components.Points
import ly.mahd.app.ui.components.Remark
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.SmallMoon
import ly.mahd.app.ui.components.Smile
import ly.mahd.app.ui.components.ProgressArt
import ly.mahd.app.ui.components.TickEntry
import ly.mahd.app.ui.components.Warning
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.components.lineHeight
import ly.mahd.app.ui.components.rememberFirstTime
import ly.mahd.app.ui.components.writingSpace
import ly.mahd.app.ui.theme.AppMotion
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.ui.theme.Pencil
import ly.mahd.app.util.Format

/** The two choices, in the order shown. */
private val BIRTH_TYPES = listOf(BirthType.NATURAL, BirthType.CAESAREAN)

// ---------------------------------------------------------------------------------------------
// The الأربعين screen
// ---------------------------------------------------------------------------------------------

@Composable
fun PostpartumScreen(app: MahdApp, child: Profile, onBack: () -> Unit) {
    val content = app.content.postpartum
    val today = LocalToday.current
    val father = LocalParent.current == Parent.FATHER
    val scope = rememberCoroutineScope()
    val birth = child.birthDate ?: return
    val day = PostpartumRules.day(birth, today).coerceIn(1, content.lastDay)
    val stage = content.stage(day)
    val type = child.birthType

    val violet = LocalNotebook.current.violet
    val red = LocalNotebook.current.red
    val firstTime = rememberFirstTime("postpartum:${child.id}")

    NotebookScreen(stringResource(R.string.postpartum_title), onBack) {
        NotebookPage(
            artHeight = MOON_ART,
            // The day, beside tonight's real moon.
            art = {
                val words = if (day <= PostpartumRules.DAYS) stringResource(R.string.postpartum_day, day.toString())
                else stringResource(R.string.postpartum_done)
                MoonArt(
                    sky = MoonSky.evening(today),
                    pencil = violet,
                    description = words,
                    heading = words,
                    firstTime = firstTime,
                    note = stage.title,
                )
            },
        ) {
            FortyNights(birth, day)
            // How the baby was born decides part of what follows.
            FieldLabel(stringResource(R.string.postpartum_birth_type))
            if (type == null) Written(stringResource(R.string.postpartum_birth_type_hint), style = NotebookType.small)
            BirthTypeChoice(type, violet) { scope.launch { app.repository.updateProfile(child.copy(birthType = it)) } }

            SectionTitle(stringResource(R.string.postpartum_normal_title), pencil = violet)
            val normal = stage.normal + when (type) {
                BirthType.NATURAL -> stage.natural
                BirthType.CAESAREAN -> stage.caesarean
                null -> stage.natural + stage.caesarean
            }
            // Choosing the kind of birth grows or shrinks this list smoothly.
            Column(Modifier.animateContentSize(AppMotion.defaultSpatial())) { Points(normal, violet.text) }

            SectionTitle(stringResource(R.string.postpartum_tips_title), pencil = violet)
            Points(if (father) stage.tipsFather else stage.tips, violet.text)
            (if (father) stage.smileFather else stage.smile)?.let { Smile(it.of(child.sex), violet.text) }

            BlankLine()
            Warning(stringResource(R.string.postpartum_emergency_title), Modifier.animateContentSize(AppMotion.defaultSpatial())) {
                Points(content.emergencySigns + if (type != BirthType.NATURAL) content.emergencySignsCaesarean else emptyList(), red)
            }
            SectionTitle(stringResource(R.string.postpartum_soon_title), pencil = violet)
            Points(content.soonSigns, red)

            SectionTitle(stringResource(R.string.postpartum_checkups_title), pencil = violet)
            Checkups(content, birth, day)

            SectionTitle(stringResource(R.string.postpartum_mood_title), pencil = violet)
            // Information only: the app asks the mother no questions (the owner's choice).
            Points(if (father) content.moodFather else content.moodMother, violet.text)

            SectionTitle(stringResource(R.string.postpartum_customs_title), pencil = violet)
            content.customs.forEachIndexed { i, c ->
                if (i > 0) BlankLine()
                Written(c.title, style = NotebookType.entry)
                Written(c.verdict, style = NotebookType.hand, color = violet.text)
                Written(c.text)
                Written(c.source, style = NotebookType.small)
            }
            if (!content.reviewed) Remark(stringResource(R.string.draft_notice))
        }
    }
}

/**
 * الأربعين night by night, each with the moon it has in the sky: coloured up to tonight, sketched after it. The moon comes
 * back to what it was on the night of the birth in the last row, about the thirtieth night.
 */
@Composable
private fun FortyNights(birth: LocalDate, day: Int) {
    val phases = remember(birth) { List(PostpartumRules.DAYS) { MoonSky.evening(birth.plusDays(it.toLong())) } }
    val words = stringResource(R.string.postpartum_nights)
    MoonRows(
        phases,
        columns = 10,
        pencil = LocalNotebook.current.violet,
        rowHeight = lineHeight(),
        description = words,
        modifier = Modifier.writingSpace(),
        sky = true,
        faintFrom = day,
        marked = (day - 1).takeIf { day <= PostpartumRules.DAYS },
    )
    Written(words, style = NotebookType.small)
    BlankLine()
}

/** How the baby was born: natural or caesarean. [selected] = null while the mother has not said. */
@Composable
fun BirthTypeChoice(selected: BirthType?, pencil: Pencil, onSelect: (BirthType) -> Unit) = PenChoice(
    options = listOf(stringResource(R.string.birth_natural), stringResource(R.string.birth_caesarean)),
    selected = BIRTH_TYPES.indexOf(selected).takeIf { it >= 0 },
    onSelect = { onSelect(BIRTH_TYPES[it]) },
    pencil = pencil,
)

/** The WHO's postnatal check-ups, with their dates; the one whose time has come has a full moon. */
@Composable
private fun Checkups(content: PostpartumContent, birth: LocalDate, day: Int) {
    val violet = LocalNotebook.current.violet
    content.checkups.forEach { c ->
        val (from, to) = PostpartumRules.window(c, birth)
        val now = day in c.fromDay..c.toDay
        val status = when {
            day < c.fromDay -> R.string.checkup_upcoming
            now -> R.string.checkup_now
            else -> R.string.checkup_past
        }
        MarginEntry(mark = { if (now) SmallMoon(MoonSky.FULL, violet) else PencilDot(LocalNotebook.current.frame) }) {
            Written(c.title, style = NotebookType.entry)
            Written(stringResource(status), style = NotebookType.small, color = if (now) violet.text else LocalNotebook.current.print)
            Written(stringResource(R.string.checkup_dates, Format.date(from), Format.date(to)), style = NotebookType.small)
            Written(c.text)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Hospital bag (pregnancy, from week 28)
// ---------------------------------------------------------------------------------------------

/** From this week of pregnancy, the index shows the hospital bag. */
const val HOSPITAL_BAG_FROM_WEEK = 28

@Composable
fun HospitalBagScreen(app: MahdApp, pregnancy: Profile, onBack: () -> Unit) {
    val packedByProfile by app.prefs.hospitalBag.collectAsState()
    val packed = packedByProfile[pregnancy.id].orEmpty()
    val bag = app.content.hospitalBag
    val violet = LocalNotebook.current.violet
    val done = bag.allIds.count { it in packed }
    val firstTime = rememberFirstTime("bag:${pregnancy.id}")
    NotebookScreen(stringResource(R.string.bag_title), onBack) {
        NotebookPage(
            artHeight = BAR_ART,
            art = {
                val words = stringResource(R.string.bag_progress, done.toString(), bag.allIds.size.toString())
                ProgressArt(done, bag.allIds.size, violet, description = words, heading = words, firstTime = firstTime)
            },
        ) {
            Written(stringResource(R.string.bag_hint))
            if (LocalParent.current != Parent.FATHER) bag.smile?.let { Smile(it, violet.text) }
            bag.groups.forEach { group ->
                SectionTitle(group.title, pencil = violet)
                group.items.forEach { item ->
                    TickEntry(item.text, item.id in packed, { app.prefs.setBagItem(pregnancy.id, item.id, it) }, violet)
                }
            }
        }
    }
}
