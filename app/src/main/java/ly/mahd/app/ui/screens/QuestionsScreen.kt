package ly.mahd.app.ui.screens

import android.content.res.Resources
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.data.DoctorPage
import ly.mahd.app.data.Profile
import ly.mahd.app.data.Question
import ly.mahd.app.logic.DoctorVisit
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.ui.Navigator
import ly.mahd.app.ui.Routes
import ly.mahd.app.ui.components.BAR_ART
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.ButtonRow
import ly.mahd.app.ui.components.ConfirmSlip
import ly.mahd.app.ui.components.DateEntry
import ly.mahd.app.ui.components.FramedEntry
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.NotebookList
import ly.mahd.app.ui.components.NotebookScreen
import ly.mahd.app.ui.components.PenButton
import ly.mahd.app.ui.components.PenField
import ly.mahd.app.ui.components.PenIconButton
import ly.mahd.app.ui.components.ProgressArt
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.SmallMoon
import ly.mahd.app.ui.components.TickEntry
import ly.mahd.app.ui.components.WaitInMoons
import ly.mahd.app.ui.components.WideButton
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.components.rememberFirstTime
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.util.Format

/** "أسئلتي للطبيبة": a mother's own doctor is a woman, a child's is "الطبيب". */
fun questionsTitle(profile: Profile): Int = if (profile.isPregnancy) R.string.questions_title else R.string.questions_title_child

/** "غدًا زيارة الطبيبة", "اليوم موعد سلمى عند الطبيب": for a visit [days] (0 or 1) away. */
fun visitTitle(res: Resources, profile: Profile, days: Int): String =
    if (profile.isPregnancy) {
        res.getString(if (days == 0) R.string.visit_today_title else R.string.visit_tomorrow_title)
    } else {
        val name = profile.name.ifBlank { res.getString(R.string.default_child_name) }
        res.getString(if (days == 0) R.string.visit_today_title_child else R.string.visit_tomorrow_title_child, name)
    }

/**
 * The questions for the doctor: written when they come to mind, asked on the day of the visit, each struck through once
 * it is answered. The page is opened by itself on the day of the visit (see MahdRoot).
 */
@Composable
fun QuestionsScreen(app: MahdApp, profile: Profile, onBack: () -> Unit) {
    val today = LocalToday.current
    val res = LocalContext.current.resources
    val scope = rememberCoroutineScope()
    val violet = LocalNotebook.current.violet
    val firstTime = rememberFirstTime("questions:${profile.id}")
    val loaded by remember(profile.id) { app.repository.doctorPage(profile.id) }.collectAsState(initial = null)
    var toDelete by remember { mutableStateOf<Question?>(null) }

    val page = loaded
    val days = page?.let { DoctorVisit.daysUntil(it.visit, today) }
    if (days == 0) LaunchedEffect(page.visit) { app.prefs.visitPageShown = DoctorVisit.key(profile.id, page.visit ?: today) }

    NotebookScreen(stringResource(questionsTitle(profile)), onBack) {
        if (page == null) return@NotebookScreen
        NotebookList(
            artHeight = BAR_ART,
            art = {
                val left = page.open.size
                val count = if (page.questions.isNotEmpty() && left == 0) stringResource(R.string.questions_done)
                else res.getQuantityString(R.plurals.questions, left, left.toString())
                ProgressArt(
                    done = page.questions.size - left,
                    total = page.questions.size,
                    pencil = violet,
                    description = count,
                    heading = count,
                    firstTime = firstTime,
                    note = when (days) {
                        null -> null
                        0 -> stringResource(R.string.visit_today)
                        1 -> stringResource(R.string.visit_tomorrow)
                        else -> stringResource(R.string.visit_in, Format.days(res, days))
                    },
                )
            },
        ) {
            item(key = "hint") {
                Written(stringResource(if (page.questions.isEmpty()) R.string.questions_empty else R.string.questions_hint), style = NotebookType.small)
            }
            items(page.questions, key = { it.id }) { question ->
                Row(Modifier.animateItem(), verticalAlignment = Alignment.CenterVertically) {
                    QuestionTick(app, question, Modifier.weight(1f))
                    PenIconButton(
                        R.drawable.ic_delete,
                        stringResource(R.string.questions_delete, question.text),
                        // An answered question has done its work; only one still waiting is asked about.
                        onClick = { if (question.answered) scope.launch { app.repository.deleteQuestion(question.id) } else toDelete = question },
                        // Level with the frame beside it, which hangs a little low (see Pen.kt).
                        modifier = Modifier.padding(top = 26.dp, end = 10.dp),
                    )
                }
            }
            item(key = "new") {
                Column(Modifier.animateItem()) {
                    BlankLine()
                    NewQuestion(profile) { scope.launch { app.repository.addQuestion(profile.id, it) } }
                    BlankLine()
                    DateEntry(
                        stringResource(R.string.visit_label),
                        date = page.visit.takeIf { days != null },
                        min = today,
                        max = today.plusYears(1),
                        onDate = { scope.launch { app.repository.setVisit(profile.id, it) } },
                    )
                    page.visit?.takeIf { days != null }?.let { WaitInMoons(it) }
                    Written(stringResource(R.string.visit_hint), style = NotebookType.small)
                    if (days != null) {
                        ButtonRow {
                            PenButton(stringResource(R.string.visit_remove), { scope.launch { app.repository.setVisit(profile.id, null) } }, filled = false)
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { question ->
        ConfirmSlip(
            title = stringResource(R.string.questions_delete_title),
            text = question.text,
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = { scope.launch { app.repository.deleteQuestion(question.id) } },
            onDismiss = { toDelete = null },
            destructive = true,
        )
    }
}

/** One question, struck through once it is answered. */
@Composable
internal fun QuestionTick(app: MahdApp, question: Question, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    TickEntry(
        question.text,
        question.answered,
        onChange = { scope.launch { app.repository.setQuestionAnswered(question.id, it) } },
        pencil = LocalNotebook.current.violet,
        modifier = modifier,
        struck = true,
    )
}

/** The field for a new question: added by its button, or by the keyboard's own. */
@Composable
internal fun NewQuestion(profile: Profile, onAdd: (String) -> Unit) {
    var text by rememberSaveable(profile.id) { mutableStateOf("") }
    fun add() {
        val written = text.trim()
        if (written.isEmpty()) return
        text = ""
        onAdd(written)
    }
    PenField(
        stringResource(R.string.questions_new),
        text,
        onValueChange = {
            // Enter on a keyboard of its own (not the phone's) comes as a new line: it adds the question too.
            if ('\n' in it && it.length == text.length + 1) add() else text = it.replace('\n', ' ').take(Question.MAX_LENGTH)
        },
        placeholder = stringResource(if (profile.isPregnancy) R.string.questions_example else R.string.questions_example_child),
        keyboard = KeyboardOptions(imeAction = ImeAction.Done),
        onDone = ::add,
        long = true,
    )
    WideButton(stringResource(R.string.questions_add), onClick = ::add, color = LocalNotebook.current.violet.text, enabled = text.isNotBlank(), icon = R.drawable.ic_add)
}

/** On Home, in the last days before a visit and on its day: the way to the questions. */
@Composable
fun VisitEntry(page: DoctorPage, profile: Profile, nav: Navigator) {
    val res = LocalContext.current.resources
    val days = DoctorVisit.daysUntil(page.visit, LocalToday.current) ?: return
    SectionTitle(
        if (days <= 1) visitTitle(res, profile, days) else stringResource(R.string.visit_in, Format.days(res, days)),
        pencil = LocalNotebook.current.violet,
    )
    QuestionsEntry(page, profile, nav, sayWhen = false)
}

/** The way to the page of questions, with how many are waiting. */
@Composable
private fun QuestionsEntry(page: DoctorPage?, profile: Profile, nav: Navigator, sayWhen: Boolean = true) {
    val res = LocalContext.current.resources
    val today = LocalToday.current
    val open = page?.open?.size ?: 0
    val days = DoctorVisit.daysUntil(page?.visit, today)
    FramedEntry(
        stringResource(questionsTitle(profile)),
        onClick = { nav.push(Routes.QUESTIONS) },
        hint = when {
            open == 0 -> stringResource(R.string.questions_row)
            !sayWhen || days == null || days <= 1 -> res.getQuantityString(R.plurals.questions, open, open.toString())
            else -> "${res.getQuantityString(R.plurals.questions, open, open.toString())} · ${stringResource(R.string.visit_in, Format.days(res, days))}"
        },
        mark = { SmallMoon(MoonSky.FULL, LocalNotebook.current.violet) },
    )
}

/** The page of questions, in the index. */
@Composable
fun QuestionsIndexEntry(app: MahdApp, profile: Profile, nav: Navigator) {
    val page by remember(profile.id) { app.repository.doctorPage(profile.id) }.collectAsState(initial = null)
    QuestionsEntry(page, profile, nav)
}
