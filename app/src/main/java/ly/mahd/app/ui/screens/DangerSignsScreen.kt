package ly.mahd.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.content.DangerSignSection
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.NotebookPage
import ly.mahd.app.ui.components.NotebookScreen
import ly.mahd.app.ui.components.Points
import ly.mahd.app.ui.components.Remark
import ly.mahd.app.ui.components.Warning
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.components.wash
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType

/** "Go to the hospital now if…" during the pregnancy — always one tap away. */
@Composable
fun DangerSignsScreen(app: MahdApp, onBack: () -> Unit) {
    val content = app.content.pregnancy
    DangerSignsList(
        title = stringResource(R.string.danger_signs_title),
        intro = stringResource(R.string.danger_signs_intro),
        sections = listOf(DangerSignSection(title = null, signs = content.dangerSigns)),
        reviewed = content.reviewed,
        onBack = onBack,
    )
}

/** "Take your child to the emergency room now if…". The section for the child's age comes first. */
@Composable
fun ChildDangerSignsScreen(app: MahdApp, child: Profile, onBack: () -> Unit) {
    val today = LocalToday.current
    val content = app.content.childDangerSigns
    val months = child.birthDate?.let { ChildAge.months(it, today) }
    // A newborn's mother sees "under 3 months" first; for an older child the file's order is kept ("any age" first).
    val sections = content.sections.sortedBy { s ->
        if (months != null && s.maxAgeMonths != null && months < s.maxAgeMonths) 0 else 1
    }
    DangerSignsList(
        title = stringResource(R.string.child_danger_signs_title),
        intro = stringResource(R.string.child_danger_signs_intro),
        sections = sections,
        reviewed = content.reviewed,
        onBack = onBack,
    )
}

@Composable
private fun DangerSignsList(
    title: String,
    intro: String,
    sections: List<DangerSignSection>,
    reviewed: Boolean,
    onBack: () -> Unit,
) {
    val red = LocalNotebook.current.red
    NotebookScreen(title, onBack) {
        NotebookPage {
            Written(stringResource(R.string.danger_signs_intro_title), style = NotebookType.hand, color = red)
            Written(intro)
            sections.forEach { section ->
                BlankLine()
                val title = section.title
                if (title != null) {
                    Warning(title) { Points(section.signs, red) }
                } else {
                    Column(Modifier.fillMaxWidth().wash(red)) { Points(section.signs, red) }
                }
            }
            BlankLine()
            Written(stringResource(R.string.danger_signs_footer), style = NotebookType.entry)
            if (!reviewed) Remark(stringResource(R.string.draft_notice))
        }
    }
}
