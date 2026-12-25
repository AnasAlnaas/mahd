package ly.mahd.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.launch
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.data.BirthType
import ly.mahd.app.data.Profile
import ly.mahd.app.data.ProfileKind
import ly.mahd.app.data.Sex
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.logic.MilestoneFocus
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.logic.PregnancyMath
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.ConfirmSlip
import ly.mahd.app.ui.components.DateEntry
import ly.mahd.app.ui.components.DrawnMoon
import ly.mahd.app.ui.components.EntryEnd
import ly.mahd.app.ui.components.FieldLabel
import ly.mahd.app.ui.components.FramedEntry
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.MarginEntry
import ly.mahd.app.ui.components.NotebookPage
import ly.mahd.app.ui.components.NotebookScreen
import ly.mahd.app.ui.components.PageHeading
import ly.mahd.app.ui.components.PenChoice
import ly.mahd.app.ui.components.PenChoices
import ly.mahd.app.ui.components.PenField
import ly.mahd.app.ui.components.Remark
import ly.mahd.app.ui.components.SmallMoon
import ly.mahd.app.ui.components.SwitchEntry
import ly.mahd.app.ui.components.WideButton
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.components.fadeAndResize
import ly.mahd.app.ui.components.fold
import ly.mahd.app.ui.components.rememberFirstTime
import ly.mahd.app.ui.components.sharedAxisX
import ly.mahd.app.ui.components.unfold
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.util.Format

private val dateSaver = Saver<LocalDate?, String>(
    save = { it?.toString() ?: "" },
    restore = { if (it.isEmpty()) null else LocalDate.parse(it) },
)

/** [limit], or [saved] when that is earlier, so a calendar can still show a date saved long ago. */
private fun earliest(limit: LocalDate, saved: LocalDate?): LocalDate =
    if (saved != null && saved.isBefore(limit)) saved else limit

/** The end of a form: save, and for a saved profile the way to delete it, apart from the rest and in red. */
@Composable
private fun FormButtons(canSave: Boolean, onSave: () -> Unit, onDelete: (() -> Unit)? = null, onCancel: (() -> Unit)? = null) {
    BlankLine()
    WideButton(stringResource(R.string.action_save), onSave, enabled = canSave)
    if (onCancel != null) WideButton(stringResource(R.string.action_cancel), onCancel, filled = false)
    if (onDelete != null) {
        BlankLine()
        WideButton(stringResource(R.string.delete_profile), onDelete, filled = false, color = LocalNotebook.current.red)
    }
}

// ---------------------------------------------------------------------------------------------
// Pregnancy
// ---------------------------------------------------------------------------------------------

@Composable
fun PregnancyFormScreen(app: MahdApp, existing: Profile?, onClose: () -> Unit, onSaved: () -> Unit = onClose) {
    val today = LocalToday.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var useLastPeriod by rememberSaveable { mutableStateOf(existing == null) }
    var lastPeriod by rememberSaveable(stateSaver = dateSaver) {
        mutableStateOf(existing?.dueDate?.let(PregnancyMath::lastPeriodFromDueDate))
    }
    var dueDate by rememberSaveable(stateSaver = dateSaver) { mutableStateOf(existing?.dueDate) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    val computedDue: LocalDate? = if (useLastPeriod) lastPeriod?.let(PregnancyMath::dueDateFromLastPeriod) else dueDate
    val plausible = computedDue != null && PregnancyMath.isPlausibleDueDate(computedDue, today)
    // A saved pregnancy may keep its due date even when it is long past (to rename it, for example);
    // only a newly chosen date has to fit an ongoing pregnancy.
    val keepsPastDate = computedDue != null && computedDue == existing?.dueDate && computedDue.isBefore(today)
    val valid = plausible || keepsPastDate
    val res = LocalContext.current.resources

    NotebookScreen(stringResource(if (existing == null) R.string.add_pregnancy else R.string.edit_pregnancy), onBack = onClose) {
        NotebookPage {
            PenField(
                stringResource(R.string.pregnancy_name_label),
                name,
                onValueChange = { name = it.take(40) },
                placeholder = stringResource(R.string.default_pregnancy_name),
                keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            )
            BlankLine()
            FieldLabel(stringResource(R.string.pregnancy_date_question))
            PenChoice(
                options = listOf(stringResource(R.string.pregnancy_by_last_period), stringResource(R.string.pregnancy_by_due_date)),
                selected = if (useLastPeriod) 0 else 1,
                onSelect = { useLastPeriod = it == 0 },
            )
            BlankLine()

            // The calendars also reach back to the saved date when it is older than the usual limit.
            val savedDue = existing?.dueDate
            // The calendar for the chosen way slides in from the side of its button.
            AnimatedContent(
                targetState = useLastPeriod,
                transitionSpec = { sharedAxisX(forward = !targetState) },
                label = "date-way",
            ) { byLastPeriod ->
                if (byLastPeriod) {
                    DateEntry(
                        label = stringResource(R.string.last_period_label),
                        date = lastPeriod,
                        min = earliest(today.minusWeeks(44), savedDue?.let(PregnancyMath::lastPeriodFromDueDate)),
                        max = today,
                        onDate = { lastPeriod = it },
                    )
                } else {
                    DateEntry(
                        label = stringResource(R.string.due_date_label),
                        date = dueDate,
                        min = earliest(today.minusWeeks(4), savedDue),
                        max = today.plusWeeks(42),
                        onDate = { dueDate = it },
                    )
                }
            }

            // The result of the chosen date; it fades to the new one (and grows or shrinks to fit) when the date changes.
            AnimatedContent(targetState = computedDue, transitionSpec = { fadeAndResize() }, label = "due") { due ->
                if (due != null) {
                    val rose = LocalNotebook.current.rose
                    val ga = PregnancyMath.gestationalAge(due, today)
                    val fits = PregnancyMath.isPlausibleDueDate(due, today)
                    if (fits || (due == existing?.dueDate && due.isBefore(today))) {
                        MarginEntry(mark = { SmallMoon(MoonSky.evening(due), LocalNotebook.current.sun, size = 22.dp, sky = true) }) {
                            Written(stringResource(R.string.computed_due_date, Format.date(due)), style = NotebookType.entry, color = rose.text)
                            Written(
                                if (fits) stringResource(R.string.computed_current_week, Format.gestationalAge(res, ga.weeks, ga.days))
                                else stringResource(R.string.past_due, Format.days(res, -PregnancyMath.daysUntilDue(due, today))),
                            )
                        }
                    } else {
                        Written(stringResource(R.string.due_date_not_plausible), color = LocalNotebook.current.red)
                    }
                }
            }
            Remark(stringResource(R.string.due_date_hint))

            FormButtons(
                canSave = valid,
                onSave = {
                    computedDue?.let { due ->
                        scope.launch {
                            if (existing == null) {
                                val id = app.repository.addProfile(
                                    Profile(0, ProfileKind.PREGNANCY, name.trim(), null, null, due, null),
                                )
                                app.prefs.selectProfile(id)
                            } else {
                                app.repository.updateProfile(existing.copy(name = name.trim(), dueDate = due))
                            }
                            onSaved()
                        }
                    }
                },
                onDelete = if (existing != null) ({ confirmDelete = true }) else null,
            )
        }
    }

    if (confirmDelete && existing != null) {
        ConfirmSlip(
            title = stringResource(R.string.delete_profile_title),
            text = stringResource(R.string.delete_profile_text),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = {
                scope.launch {
                    app.deleteProfile(existing.id)
                    app.prefs.selectProfile(null)
                    onClose()
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Child
// ---------------------------------------------------------------------------------------------

/** Weeks offered for "born early": 24 to 36 completed weeks. */
private val PRETERM_WEEKS = (24..36).toList()

@Composable
fun ChildFormScreen(app: MahdApp, existing: Profile?, onClose: () -> Unit, onSaved: () -> Unit = onClose) {
    val today = LocalToday.current
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var sex by rememberSaveable { mutableStateOf(existing?.sex?.code) }
    var birth by rememberSaveable(stateSaver = dateSaver) { mutableStateOf(existing?.birthDate) }
    var premature by rememberSaveable { mutableStateOf(existing?.isPremature == true) }
    var weeksAtBirth by rememberSaveable { mutableStateOf(existing?.weeksAtBirth?.takeIf { it < 37 } ?: 34) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    val valid = name.isNotBlank() && sex != null && birth != null

    NotebookScreen(stringResource(if (existing == null) R.string.add_child else R.string.edit_child), onBack = onClose) {
        NotebookPage {
            ChildBasicsFields(
                name = name, onName = { name = it },
                sex = sex, onSex = { sex = it },
            )
            BlankLine()
            DateEntry(
                label = stringResource(R.string.birth_date_label),
                date = birth,
                min = today.minusYears(6),
                max = today,
                onDate = { birth = it },
            )
            BlankLine()
            PrematureFields(
                premature = premature, onPremature = { premature = it },
                weeks = weeksAtBirth, onWeeks = { weeksAtBirth = it },
            )

            FormButtons(
                canSave = valid,
                onSave = save@{
                    val b = birth ?: return@save
                    val s = Sex.fromCode(sex) ?: return@save
                    val weeks = if (premature) weeksAtBirth else existing?.weeksAtBirth?.takeIf { it >= 37 }
                    scope.launch {
                        if (existing == null) {
                            // An older child: the skills of the earlier ages count as done, only the newest list is empty.
                            val months = ChildAge.referenceMonths(b, weeks, today)
                            val id = app.repository.addChild(
                                Profile(0, ProfileKind.CHILD, name.trim(), s, b, null, weeks),
                                MilestoneFocus.presumedDone(app.content.milestones, months),
                            )
                            app.prefs.selectProfile(id)
                        } else {
                            app.repository.updateProfile(
                                existing.copy(kind = ProfileKind.CHILD, name = name.trim(), sex = s, birthDate = b, weeksAtBirth = weeks),
                            )
                        }
                        onSaved()
                    }
                },
                onDelete = if (existing != null) ({ confirmDelete = true }) else null,
            )
        }
    }

    if (confirmDelete && existing != null) {
        ConfirmSlip(
            title = stringResource(R.string.delete_profile_title),
            text = stringResource(R.string.delete_profile_text),
            confirmLabel = stringResource(R.string.action_delete),
            destructive = true,
            onConfirm = {
                scope.launch {
                    app.deleteProfile(existing.id)
                    app.prefs.selectProfile(null)
                    onClose()
                }
            },
            onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun ChildBasicsFields(name: String, onName: (String) -> Unit, sex: String?, onSex: (String) -> Unit) {
    PenField(
        stringResource(R.string.child_name_label),
        name,
        onValueChange = { onName(it.take(40)) },
        keyboard = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
    )
    BlankLine()
    FieldLabel(stringResource(R.string.sex_label))
    val sexes = listOf(Sex.BOY.code, Sex.GIRL.code)
    PenChoice(
        options = listOf(stringResource(R.string.sex_boy), stringResource(R.string.sex_girl)),
        selected = sexes.indexOf(sex).takeIf { it >= 0 },
        onSelect = { onSex(sexes[it]) },
    )
    Written(stringResource(R.string.sex_why), style = NotebookType.small)
}

@Composable
private fun PrematureFields(premature: Boolean, onPremature: (Boolean) -> Unit, weeks: Int, onWeeks: (Int) -> Unit) {
    SwitchEntry(stringResource(R.string.premature_question), stringResource(R.string.premature_hint), premature, onPremature)
    // The weeks unfold under the switch.
    AnimatedVisibility(visible = premature, enter = unfold(), exit = fold()) {
        Column {
            FieldLabel(stringResource(R.string.premature_weeks_label))
            PenChoices(PRETERM_WEEKS.map { it.toString() }, PRETERM_WEEKS.indexOf(weeks), onSelect = { onWeeks(PRETERM_WEEKS[it]) })
        }
    }
}

// ---------------------------------------------------------------------------------------------
// "My baby is born" — first how the baby was born (for the mother's الأربعين), then the baby's details;
// turns a pregnancy into a child profile, keeping its id and due date.
// ---------------------------------------------------------------------------------------------

@Composable
fun BabyBornScreen(app: MahdApp, pregnancy: Profile, onDone: () -> Unit, onClose: () -> Unit) {
    val today = LocalToday.current
    val scope = rememberCoroutineScope()
    val due = pregnancy.dueDate ?: today
    var birthTypeCode by rememberSaveable { mutableStateOf<String?>(null) }
    var name by rememberSaveable { mutableStateOf(pregnancy.name) }
    var sex by rememberSaveable { mutableStateOf<String?>(null) }
    var birth by rememberSaveable(stateSaver = dateSaver) { mutableStateOf<LocalDate?>(today) }

    val weeksAtBirth = birth?.let { PregnancyMath.gestationalAge(due, it).weeks }
    val valid = name.isNotBlank() && sex != null && birth != null

    /** The second step: the baby's details, after [birthType] was chosen. */
    @Composable
    fun Details(birthType: BirthType) = NotebookScreen(stringResource(R.string.baby_born_title), onBack = onClose) {
        NotebookPage {
            Written(stringResource(R.string.baby_born_text))
            FramedEntry(
                stringResource(
                    R.string.baby_born_type_line,
                    stringResource(if (birthType == BirthType.NATURAL) R.string.birth_natural else R.string.birth_caesarean),
                ),
                onClick = { birthTypeCode = null },
                end = EntryEnd.Word(stringResource(R.string.action_change)),
            )
            BlankLine()
            ChildBasicsFields(name = name, onName = { name = it }, sex = sex, onSex = { sex = it })
            BlankLine()
            DateEntry(
                label = stringResource(R.string.birth_date_label),
                date = birth,
                min = due.minusWeeks(18),
                max = today,
                onDate = { birth = it },
            )
            AnimatedContent(targetState = weeksAtBirth, transitionSpec = { fadeAndResize() }, label = "weeks") { weeks ->
                if (weeks != null) {
                    Column {
                        Written(stringResource(R.string.baby_born_weeks, weeks.toString()))
                        if (weeks < 37) Remark(stringResource(R.string.baby_born_premature_note))
                    }
                }
            }
            FormButtons(
                canSave = valid,
                onSave = save@{
                    val b = birth ?: return@save
                    val s = Sex.fromCode(sex) ?: return@save
                    scope.launch {
                        app.repository.updateProfile(
                            pregnancy.copy(
                                kind = ProfileKind.CHILD,
                                name = name.trim(),
                                sex = s,
                                birthDate = b,
                                weeksAtBirth = weeksAtBirth,
                                birthType = birthType,
                            ),
                        )
                        onDone()
                    }
                },
                onCancel = onClose,
            )
        }
    }

    // The two steps slide like pages ("change" goes back to the first).
    AnimatedContent(
        targetState = BirthType.fromCode(birthTypeCode),
        transitionSpec = { sharedAxisX(forward = targetState != null) },
        label = "born-step",
    ) { birthType ->
        if (birthType == null) BirthTypeDecision(onPick = { birthTypeCode = it.code }, onClose = onClose) else Details(birthType)
    }
}

/** The first step of "my baby is born": a natural birth or a caesarean (طبيعية أو عملية). */
@Composable
private fun BirthTypeDecision(onPick: (BirthType) -> Unit, onClose: () -> Unit) {
    NotebookScreen(stringResource(R.string.baby_born_title), onBack = onClose) {
        val book = LocalNotebook.current
        val firstTime = rememberFirstTime("born")
        NotebookPage(
            artHeight = 236.dp,
            // The moon of the pregnancy is complete.
            art = {
                DrawnMoon(
                    phase = MoonSky.FULL,
                    pencil = book.rose,
                    size = 200.dp,
                    description = stringResource(R.string.baby_born_congrats),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp),
                    startPhase = if (firstTime) MoonSky.phaseFor(0.9f) else null,
                )
            },
        ) {
            PageHeading(stringResource(R.string.baby_born_congrats))
            Written(stringResource(R.string.baby_born_type_question), style = NotebookType.entry)
            Written(stringResource(R.string.baby_born_type_hint), style = NotebookType.small)
            FramedEntry(stringResource(R.string.birth_natural_long), onClick = { onPick(BirthType.NATURAL) })
            FramedEntry(stringResource(R.string.birth_caesarean_long), onClick = { onPick(BirthType.CAESAREAN) })
            BlankLine()
            WideButton(stringResource(R.string.action_cancel), onClose, filled = false)
        }
    }
}
