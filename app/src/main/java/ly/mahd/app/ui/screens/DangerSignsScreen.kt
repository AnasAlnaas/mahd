package ly.mahd.app.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.content.DangerGroup
import ly.mahd.app.content.DangerSign
import ly.mahd.app.content.DangerSignSection
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.logic.PregnancyMath
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.MarginEntry
import ly.mahd.app.ui.components.NotebookPage
import ly.mahd.app.ui.components.NotebookScreen
import ly.mahd.app.ui.components.PencilDot
import ly.mahd.app.ui.components.Points
import ly.mahd.app.ui.components.Remark
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.Warning
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.util.Format

/** "Go to the hospital now if…" during the pregnancy — always one tap away. */
@Composable
fun DangerSignsScreen(app: MahdApp, pregnancy: Profile, onBack: () -> Unit) {
    val content = app.content.pregnancy
    val today = LocalToday.current
    val res = LocalContext.current.resources
    val age = pregnancy.dueDate?.let { PregnancyMath.gestationalAge(it, today) }
    DangerPage(
        title = stringResource(R.string.danger_signs_title),
        facts = listOfNotNull(
            age?.let { stringResource(R.string.fact_pregnancy, Format.gestationalAge(res, it.weeks, it.days)) },
            pregnancy.dueDate?.let { stringResource(R.string.due_on, Format.date(it)) },
        ),
        intro = stringResource(R.string.danger_signs_intro),
        footer = stringResource(R.string.danger_signs_footer),
        groups = content.dangerGroups,
        signs = content.dangerSigns,
        reviewed = content.reviewed,
        onBack = onBack,
    )
}

/** "Take your child to the emergency room now if…", for the child's age. The signs of a younger baby come last. */
@Composable
fun ChildDangerSignsScreen(app: MahdApp, child: Profile, onBack: () -> Unit) {
    val today = LocalToday.current
    val res = LocalContext.current.resources
    val content = app.content.childDangerSigns
    val birth = child.birthDate ?: return
    val growth by remember(child.id) { app.repository.growth(child.id) }.collectAsState(initial = null)
    val measured = growth ?: return
    val (signs, younger) = remember(birth, today) { content.forAge(ChildAge.months(birth, today)) }
    val weighed = measured.lastOrNull { it.weightKg != null }
    DangerPage(
        title = stringResource(R.string.child_danger_signs_title),
        facts = listOfNotNull(
            stringResource(R.string.fact_age, Format.age(res, ChildAge.period(birth, today))),
            // The weight decides how much of a medicine is given; an old one is of use only with its date.
            weighed?.weightKg?.let { stringResource(R.string.fact_weight, Format.decimal(it, 2), Format.date(weighed.date)) },
            child.weeksAtBirth?.takeIf { ChildAge.usesCorrectedAge(birth, it, today) }?.let { stringResource(R.string.fact_early, it.toString()) },
        ),
        intro = stringResource(R.string.child_danger_signs_intro),
        footer = stringResource(R.string.child_danger_signs_footer),
        groups = content.groups,
        signs = signs,
        others = younger,
        reviewed = content.reviewed,
        onBack = onBack,
    )
}

/**
 * The page for a frightened parent: first the [facts] that the hospital asks for, ready to be read out; then the signs, each
 * under the heading of what can be seen. [others]: signs for another age.
 */
@Composable
private fun DangerPage(
    title: String,
    facts: List<String>,
    intro: String,
    footer: String,
    groups: List<DangerGroup>,
    signs: List<DangerSign>,
    reviewed: Boolean,
    onBack: () -> Unit,
    others: List<DangerSignSection> = emptyList(),
) {
    val book = LocalNotebook.current
    val red = book.red
    // The red pen, as a pencil for the marker behind a heading.
    val redPencil = book.sun.copy(stroke = red, text = red)
    NotebookScreen(title, onBack) {
        NotebookPage {
            if (facts.isNotEmpty()) {
                SectionTitle(stringResource(R.string.facts_title), blankBefore = false)
                facts.forEach { Written(it, style = NotebookType.entry) }
                BlankLine()
            }
            Written(stringResource(R.string.danger_signs_intro_title), style = NotebookType.hand, color = red)
            Written(intro)
            groups.forEach { group ->
                val own = signs.filter { it.group == group.id }
                if (own.isNotEmpty()) {
                    SectionTitle(group.title, pencil = redPencil)
                    own.forEach { sign -> MarginEntry(mark = { PencilDot(red) }) { Written(sign.text, style = NotebookType.verse) } }
                }
            }
            others.forEach { section ->
                BlankLine()
                Warning(section.title.orEmpty()) { Points(section.signs.map { it.text }, red) }
            }
            BlankLine()
            Written(footer, style = NotebookType.entry)
            if (!reviewed) Remark(stringResource(R.string.draft_notice))
        }
    }
}
