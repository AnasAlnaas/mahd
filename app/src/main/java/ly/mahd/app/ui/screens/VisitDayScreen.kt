package ly.mahd.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import java.time.LocalDate
import kotlinx.coroutines.launch
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.content.VaccineVisit
import ly.mahd.app.data.GrowthEntry
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.VaccinePlanner
import ly.mahd.app.ui.components.DateEntry
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.NotebookPage
import ly.mahd.app.ui.components.NotebookScreen
import ly.mahd.app.ui.components.Remark
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.TickEntry
import ly.mahd.app.ui.components.WideButton
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType

/**
 * One vaccine visit on one page, for the day itself: the doses to tick, the weight and length measured there, and what to ask
 * the doctor. Everything is saved where it always is (the pages of vaccines, growth and questions show the same).
 */
@Composable
fun VisitDayScreen(app: MahdApp, profile: Profile, visit: VaccineVisit, onBack: () -> Unit) {
    val today = LocalToday.current
    val birth = profile.birthDate ?: return
    val book = LocalNotebook.current
    val scope = rememberCoroutineScope()
    val records by remember(profile.id) { app.repository.childRecords(profile.id) }.collectAsState(initial = null)
    val doctor by remember(profile.id) { app.repository.doctorPage(profile.id) }.collectAsState(initial = null)

    NotebookScreen(visit.title, onBack) {
        val data = records ?: return@NotebookScreen
        val questions = doctor?.questions ?: return@NotebookScreen
        val plan = VaccinePlanner.plan(app.content.vaccines, birth, data.doses, today, data.skipped).first { it.visit.id == visit.id }
        // The day of the visit: today, unless she says otherwise or doses were already recorded on another day.
        var dayText by rememberSaveable { mutableStateOf((plan.given.values.maxOrNull() ?: today).toString()) }
        val day = LocalDate.parse(dayText)
        val doses = visit.doses.filter { it.id !in plan.skipped && it.id !in plan.expired }

        NotebookPage {
            DateEntry(
                stringResource(R.string.visit_day_date),
                day,
                min = birth,
                max = today,
                onDate = { new ->
                    // What was ticked for this day moves with it.
                    val ticked = plan.given.filterValues { it == day }.keys
                    dayText = new.toString()
                    if (ticked.isNotEmpty()) scope.launch { app.repository.setDosesGiven(profile.id, ticked, new) }
                },
            )

            SectionTitle(stringResource(R.string.visit_day_doses), pencil = book.rose)
            if (doses.isEmpty()) Written(stringResource(R.string.dose_skipped)) else Written(stringResource(R.string.visit_day_doses_hint), style = NotebookType.small)
            doses.forEach { dose ->
                TickEntry(
                    dose.name,
                    dose.id in plan.given,
                    onChange = { given ->
                        scope.launch {
                            if (given) app.repository.setDosesGiven(profile.id, listOf(dose.id), day) else app.repository.clearDose(profile.id, dose.id)
                        }
                    },
                    pencil = book.rose,
                )
                dose.note?.let { Written(it, style = NotebookType.small, color = book.rose.text) }
            }

            SectionTitle(stringResource(R.string.visit_day_measures), pencil = book.teal)
            val measured = data.growth.lastOrNull { it.date == day }
            if (measured != null) {
                Written(measuresText(measured), style = NotebookType.entry)
            } else {
                MeasureHere { weight, length ->
                    scope.launch { app.repository.addGrowth(GrowthEntry(0, profile.id, day, weight, length, headCm = null)) }
                }
            }

            SectionTitle(stringResource(questionsTitle(profile)), pencil = book.violet)
            questions.forEach { QuestionTick(app, it) }
            NewQuestion(profile) { scope.launch { app.repository.addQuestion(profile.id, it) } }
            if (!app.content.vaccines.reviewed) Remark(stringResource(R.string.vaccines_draft_notice))
        }
    }
}

/** Weight and length, as read out at the centre; one of them is enough. */
@Composable
private fun MeasureHere(onSave: (Double?, Double?) -> Unit) {
    var weight by rememberSaveable { mutableStateOf("") }
    var length by rememberSaveable { mutableStateOf("") }
    val w = parseNumber(weight)
    val l = parseNumber(length)
    val weightOk = weight.isBlank() || (w != null && w in WEIGHTS)
    val lengthOk = length.isBlank() || (l != null && l in LENGTHS)
    Column {
        NumberField(weight, { weight = it }, stringResource(R.string.weight_label), weightOk)
        NumberField(length, { length = it }, stringResource(R.string.length_label), lengthOk)
        WideButton(
            stringResource(R.string.visit_day_save),
            onClick = { onSave(w, l) },
            color = LocalNotebook.current.teal.text,
            enabled = weightOk && lengthOk && (w != null || l != null),
        )
    }
}
