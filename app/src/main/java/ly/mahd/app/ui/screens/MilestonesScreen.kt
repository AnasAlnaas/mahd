package ly.mahd.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.content.MilestoneDomain
import ly.mahd.app.content.MilestoneGroup
import ly.mahd.app.content.tipsFor
import ly.mahd.app.data.MilestoneAnswer
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.logic.MilestoneFocus
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.ui.components.BAR_ART
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.EntryEnd
import ly.mahd.app.ui.components.FramedEntry
import ly.mahd.app.ui.components.LocalParent
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.MOON_ART
import ly.mahd.app.ui.components.MarginEntry
import ly.mahd.app.ui.components.MoonArt
import ly.mahd.app.ui.components.NotebookList
import ly.mahd.app.ui.components.NotebookPage
import ly.mahd.app.ui.components.ON_ITS_WAY
import ly.mahd.app.ui.components.PenChoice
import ly.mahd.app.ui.components.Points
import ly.mahd.app.ui.components.ProgressArt
import ly.mahd.app.ui.components.Remark
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.SmallBar
import ly.mahd.app.ui.components.SmallMoon
import ly.mahd.app.ui.components.SparkBurst
import ly.mahd.app.ui.components.WaitInMoons
import ly.mahd.app.ui.components.Warning
import ly.mahd.app.ui.components.WideButton
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.components.fold
import ly.mahd.app.ui.components.grown
import ly.mahd.app.ui.components.rememberFirstTime
import ly.mahd.app.ui.components.unfold
import ly.mahd.app.ui.components.wholeLines
import ly.mahd.app.ui.profileName
import ly.mahd.app.ui.theme.AppMotion
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.ui.theme.domainPencil
import ly.mahd.app.util.Format
import ly.mahd.app.util.ShareCard

/** How long a skill answered "yes" stays where it was, for its little firework, before gliding down. */
private const val CELEBRATION_MS = 1000L

/**
 * Milestones (1 month to 4 years). Only the skills of the ages the child has reached are shown; the mother answers
 * "yes", "not yet" or "making progress". What the child does sinks to the end with a small firework, so the top
 * always shows what to watch now. If a skill is "not yet", we gently suggest telling the doctor — the app never
 * diagnoses.
 */
@Composable
fun MilestonesScreen(app: MahdApp, profile: Profile) {
    val today = LocalToday.current
    val res = LocalContext.current.resources
    val birth = profile.birthDate ?: return
    val content = app.content.milestones
    val loaded by remember(profile.id) { app.repository.milestoneAnswers(profile.id) }.collectAsState(initial = null)
    val scope = rememberCoroutineScope()

    val months = ChildAge.referenceMonths(birth, profile.weeksAtBirth, today)
    val currentGroup = content.reachedGroups(months).lastOrNull()
    val nextGroup = content.nextGroup(months)
    val corrected = ChildAge.usesCorrectedAge(birth, profile.weeksAtBirth, today)
    val parent = LocalParent.current

    // Skills just answered "yes": they stay in place until their firework has played.
    var held by remember(profile.id) { mutableStateOf(setOf<String>()) }

    val context = LocalContext.current
    val appName = stringResource(R.string.app_name)
    val tagline = stringResource(R.string.share_card_tagline)
    val shareTitle = stringResource(R.string.share_card_title, profileName(profile))
    val chooserTitle = stringResource(R.string.share_chooser)
    val footer = stringResource(R.string.share_card_footer)

    // Null until the database answers, so the checklist does not show as empty for a moment.
    val answers = loaded ?: return

    if (currentGroup == null) {
        // Younger than the first list: a countdown (the moon fills as the day comes), and ways to help meanwhile.
        val first = nextGroup ?: return
        FirstListCountdown(first, months, corrected, content.reviewed)
        return
    }

    val entries = MilestoneFocus.revealed(content, months)
    val lists = MilestoneFocus.split(entries, answers, held)
    // A skill just answered "yes" shows as yes at once, before the database confirms it, so the firework plays on green.
    val shown = if (held.isEmpty()) answers else answers + held.associateWith { MilestoneAnswer.YES }
    val anyNotYet = entries.any { answers[it.item.id] == MilestoneAnswer.NOT_YET }
    val yesNow = currentGroup.items.filter { answers[it.id] == MilestoneAnswer.YES }

    fun answer(id: String, a: MilestoneAnswer?) {
        scope.launch { app.repository.setMilestoneAnswer(profile.id, id, a) }
        if (a == MilestoneAnswer.YES) {
            held = held + id
            scope.launch {
                delay(CELEBRATION_MS)
                held = held - id
            }
        }
    }

    // A list follows a moved item by its key, so when a skill moves between "watch now" and "mastered" the page
    // would jump after it. Instead the page stays where the mother is reading and only the skill glides away.
    val listState = rememberLazyListState()
    val lastPosition = remember { intArrayOf(0, 0) }
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collect { (index, offset) -> lastPosition[0] = index; lastPosition[1] = offset }
    }
    val doneIds = lists.done.map { it.item.id }.toSet()
    val lastDoneIds = remember { arrayOfNulls<Set<String>>(1) }
    SideEffect {
        val before = lastDoneIds[0]
        if (before != null && before != doneIds) listState.requestScrollToItem(lastPosition[0], lastPosition[1])
        lastDoneIds[0] = doneIds
    }

    val book = LocalNotebook.current
    val done = entries.count { shown[it.item.id] == MilestoneAnswer.YES }
    val firstTime = rememberFirstTime("skills:${profile.id}")
    NotebookList(
        state = listState,
        artHeight = BAR_ART,
        art = {
            val count = stringResource(R.string.count_of_total, done.toString(), entries.size.toString())
            ProgressArt(
                done = done,
                total = entries.size,
                pencil = book.gold,
                description = "${stringResource(R.string.tab_milestones)}: $count",
                heading = count,
                firstTime = firstTime,
                note = stringResource(R.string.milestones_up_to, currentGroup.title),
            )
        },
    ) {
        item(key = "header") {
            Column {
                Written(stringResource(R.string.milestones_intro))
                if (corrected) Written(stringResource(R.string.milestones_corrected_note), style = NotebookType.small)
                nextGroup?.let { next ->
                    Written(
                        stringResource(R.string.milestones_next_list, next.title, Format.days(res, MilestoneFocus.daysUntil(next, months))),
                        style = NotebookType.small,
                    )
                }
                if (!content.reviewed) Remark(stringResource(R.string.draft_notice))
                BlankLine()
                DomainBars(content.domains, entries, shown)
            }
        }

        item(key = "focus-title") { CountedTitle(stringResource(R.string.milestones_focus_title), lists.focus.size, Modifier.animateItem()) }
        if (lists.focus.isEmpty()) {
            item(key = "all-done") { Written(stringResource(R.string.milestones_all_done), Modifier.animateItem(), style = NotebookType.entry) }
        }
        items(lists.focus, key = { it.item.id }) { e ->
            SkillQuestion(e, showAge = e.group.id != currentGroup.id, answer = shown[e.item.id], gliding()) { answer(e.item.id, it) }
        }

        if (lists.done.isNotEmpty()) {
            item(key = "done-title") { CountedTitle(stringResource(R.string.milestones_done_title), lists.done.size, Modifier.animateItem()) }
            // Earlier ages may have been counted as done when the child was added: say they can be changed.
            if (lists.done.any { it.group.id != currentGroup.id }) {
                item(key = "done-hint") {
                    Written(stringResource(R.string.milestones_done_hint), Modifier.animateItem(), style = NotebookType.small)
                }
            }
            items(lists.done, key = { it.item.id }) { e ->
                MasteredSkill(e, showAge = e.group.id != currentGroup.id, answer = shown[e.item.id], gliding()) { answer(e.item.id, it) }
            }
        }

        if (yesNow.isNotEmpty()) {
            item(key = "share") {
                Column(Modifier.animateItem()) {
                    BlankLine()
                    WideButton(
                        stringResource(R.string.share_achievements),
                        color = book.gold.text,
                        onClick = {
                            scope.launch {
                                runOrToast(context, R.string.share_failed) {
                                    val card = ShareCard.Content(
                                        appName = appName,
                                        tagline = tagline,
                                        title = shareTitle,
                                        subtitle = "${Format.age(res, ChildAge.period(birth, today))} · ${currentGroup.title}",
                                        achievements = yesNow.map { it.text },
                                        countLine = res.getString(
                                            R.string.milestones_progress,
                                            yesNow.size.toString(),
                                            currentGroup.items.size.toString(),
                                        ),
                                        footer = footer,
                                    )
                                    val bitmap = withContext(Dispatchers.Default) { ShareCard.render(context, card) }
                                    ShareCard.share(context, bitmap, chooserTitle)
                                }
                            }
                        },
                    )
                }
            }
        }
        if (anyNotYet) {
            item(key = "doctor") {
                Column(Modifier.animateItem()) {
                    BlankLine()
                    Warning(stringResource(R.string.milestones_talk_to_doctor_title)) { Written(stringResource(R.string.milestones_talk_to_doctor)) }
                }
            }
        }
        val tips = currentGroup.tipsFor(parent)
        if (tips.isNotEmpty()) item(key = "tips") { Tips(tips, Modifier.animateItem()) }
        item(key = "warnings") {
            Column(Modifier.animateItem()) {
                BlankLine()
                Warning(stringResource(R.string.milestones_warnings_title)) { Points(content.warnings, book.red) }
            }
        }
        item(key = "source") {
            Column(Modifier.animateItem()) {
                BlankLine()
                Remark(stringResource(R.string.milestones_source))
            }
        }
    }
}

/** A skill glides to its new place when an answer moves it. */
private fun LazyItemScope.gliding(): Modifier = Modifier.animateItem(
    fadeInSpec = AppMotion.defaultEffects(),
    placementSpec = AppMotion.slowSpatial(),
    fadeOutSpec = AppMotion.defaultEffects(),
)

/** A section's name and how many skills it holds. */
@Composable
private fun CountedTitle(title: String, count: Int, modifier: Modifier) =
    Column(modifier) { SectionTitle("$title · $count", pencil = LocalNotebook.current.gold) }

/** The answers in the order shown, from "does it" to "not yet". */
private val ANSWERS = listOf(MilestoneAnswer.YES, MilestoneAnswer.PROGRESS, MilestoneAnswer.NOT_YET)

/** A skill's moon: coloured in when the child does it, lightly when on the way, empty before. */
@Composable
private fun SkillMoon(answer: MilestoneAnswer?) {
    val known = answer == MilestoneAnswer.YES || answer == MilestoneAnswer.PROGRESS
    val phase by animateFloatAsState(if (known) MoonSky.FULL else 0f, tween(600), label = "skill")
    val strength by animateFloatAsState(if (answer == MilestoneAnswer.PROGRESS) ON_ITS_WAY else 1f, tween(600), label = "pressed")
    SmallMoon(phase, LocalNotebook.current.gold, strength = strength)
}

/** "Yes / trying / not yet" as framed answers. Tapping the chosen one clears it. */
@Composable
private fun SkillAnswers(answer: MilestoneAnswer?, onYesPlaced: (LayoutCoordinates) -> Unit = {}, onAnswer: (MilestoneAnswer?) -> Unit) {
    val book = LocalNotebook.current
    PenChoice(
        options = listOf(
            stringResource(R.string.answer_yes),
            stringResource(R.string.answer_progress),
            stringResource(R.string.answer_not_yet),
        ),
        selected = answer?.let { ANSWERS.indexOf(it) },
        onSelect = { i -> onAnswer(ANSWERS[i].takeIf { it != answer }) },
        pencilOf = { i -> if (ANSWERS[i] == MilestoneAnswer.NOT_YET) book.sun else book.gold },
        optionModifier = { i -> if (i == 0) Modifier.onGloballyPositioned(onYesPlaced) else Modifier },
    )
}

/** One skill to watch now, with its moon in the margin and the answers under it. "Yes" sets off a small firework. */
@Composable
private fun SkillQuestion(
    entry: MilestoneFocus.Entry,
    showAge: Boolean,
    answer: MilestoneAnswer?,
    modifier: Modifier,
    onAnswer: (MilestoneAnswer?) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    var bursts by remember { mutableIntStateOf(0) }
    // Where the row and its "yes" button are, so the sparks start from the button (plain holders, not state).
    val rowAt = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val yesAt = remember { arrayOfNulls<LayoutCoordinates>(1) }

    Box(modifier.onGloballyPositioned { rowAt[0] = it }) {
        Column {
            // No empty moon before an answer: it would look like something to tick.
            MarginEntry(mark = { if (answer != null) SkillMoon(answer) }) {
                Written(entry.item.text, style = NotebookType.entry)
                if (showAge) Written(stringResource(R.string.milestones_from_age, entry.group.title), style = NotebookType.small)
            }
            SkillAnswers(answer, onYesPlaced = { yesAt[0] = it }) { picked ->
                if (picked == MilestoneAnswer.YES) {
                    bursts++
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                onAnswer(picked)
            }
            BlankLine()
        }
        SparkBurst(
            trigger = bursts,
            origin = {
                val row = rowAt[0]
                val yes = yesAt[0]
                if (row != null && yes != null && row.isAttached && yes.isAttached) {
                    row.localPositionOf(yes, Offset(yes.size.width / 2f, yes.size.height / 2f))
                } else {
                    null
                }
            },
            modifier = Modifier.matchParentSize(),
        )
    }
}

/** A skill the child has: one frame with its full moon; tapping it unfolds the answers, to change them. */
@Composable
private fun MasteredSkill(
    entry: MilestoneFocus.Entry,
    showAge: Boolean,
    answer: MilestoneAnswer?,
    modifier: Modifier,
    onAnswer: (MilestoneAnswer?) -> Unit,
) {
    var open by rememberSaveable(entry.item.id) { mutableStateOf(false) }
    Column(modifier) {
        FramedEntry(
            entry.item.text,
            onClick = { open = !open },
            hint = if (showAge) stringResource(R.string.milestones_from_age, entry.group.title) else null,
            end = EntryEnd.Fold(open),
            clickLabel = stringResource(R.string.action_change),
            state = stringResource(R.string.answer_yes),
            mark = { SkillMoon(answer) },
        )
        AnimatedVisibility(open, enter = unfold(), exit = fold()) {
            Column {
                SkillAnswers(answer, onAnswer = onAnswer)
                BlankLine()
            }
        }
    }
}

/** A bar for each area of development (social, language, thinking, movement), over every skill shown, each in its pencil. */
@Composable
private fun DomainBars(domains: List<MilestoneDomain>, entries: List<MilestoneFocus.Entry>, answers: Map<String, MilestoneAnswer>) {
    val shown = domains.mapNotNull { d -> entries.filter { it.item.domain == d.id }.takeIf { it.isNotEmpty() }?.let { d to it } }
    // Plain paper behind, so the words do not cross the ruled lines.
    Row(Modifier.fillMaxWidth().background(LocalNotebook.current.paper).wholeLines().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        shown.forEach { (domain, items) ->
            val yes = items.count { answers[it.item.id] == MilestoneAnswer.YES }
            val pencil = domainPencil(domain.id)
            Column(
                Modifier.weight(1f).padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SmallBar(yes, items.size, pencil, Modifier.width(56.dp).padding(top = 2.dp))
                Text(
                    stringResource(R.string.count_of_total, yes.toString(), items.size.toString()),
                    Modifier.padding(top = 4.dp),
                    color = pencil.text,
                    style = NotebookType.label.grown(max = 1f),
                    maxLines = 1,
                )
                Text(
                    domain.title,
                    style = NotebookType.hint.copy(fontSize = 15.sp, lineHeight = 22.sp).grown(max = 1.15f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun Tips(tips: List<String>, modifier: Modifier = Modifier) {
    val gold = LocalNotebook.current.gold
    Column(modifier) {
        SectionTitle(stringResource(R.string.milestones_tips_title), pencil = gold)
        Points(tips, gold.text)
    }
}

/** Before the first list: tonight's moon and the moon of the night it opens, with ways to help the baby until then. */
@Composable
private fun FirstListCountdown(first: MilestoneGroup, months: Double, corrected: Boolean, reviewed: Boolean) {
    val res = LocalContext.current.resources
    val gold = LocalNotebook.current.gold
    val firstTime = rememberFirstTime("first-list")
    val title = stringResource(R.string.milestones_first_list_title, first.title)
    val left = MilestoneFocus.daysUntil(first, months)
    val today = LocalToday.current
    val days = Format.days(res, left)
    NotebookPage(
        artHeight = MOON_ART,
        art = {
            MoonArt(
                sky = MoonSky.evening(today),
                pencil = LocalNotebook.current.sun,
                description = title,
                heading = days,
                firstTime = firstTime,
                note = title,
            )
        },
    ) {
        Written(stringResource(R.string.milestones_first_list_in, days), style = NotebookType.entry)
        WaitInMoons(today.plusDays(left.toLong()))
        if (corrected) Written(stringResource(R.string.milestones_corrected_note), style = NotebookType.small)
        Tips(first.tipsFor(LocalParent.current).ifEmpty { return@NotebookPage })
        if (!reviewed) Remark(stringResource(R.string.draft_notice))
    }
}
