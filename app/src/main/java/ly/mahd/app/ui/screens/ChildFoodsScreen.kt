package ly.mahd.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.content.ChildFoodsContent
import ly.mahd.app.content.Food
import ly.mahd.app.content.FoodStage
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.logic.ChildFoods
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.EntryEnd
import ly.mahd.app.ui.components.FadeInImage
import ly.mahd.app.ui.components.FramedEntry
import ly.mahd.app.ui.components.LightMoon
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.MarginEntry
import ly.mahd.app.ui.components.NotebookList
import ly.mahd.app.ui.components.NotebookScreen
import ly.mahd.app.ui.components.PenChoice
import ly.mahd.app.ui.components.PenChoices
import ly.mahd.app.ui.components.Points
import ly.mahd.app.ui.components.Remark
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.SmallMoon
import ly.mahd.app.ui.components.Warning
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.components.fold
import ly.mahd.app.ui.components.grown
import ly.mahd.app.ui.components.rememberAssetPicture
import ly.mahd.app.ui.components.unfold
import ly.mahd.app.ui.components.wholeLines
import ly.mahd.app.ui.components.writingSpace
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType

/**
 * What the child eats: a guide (the child's stage first, then safety, what to avoid and allergens) and a list of
 * foods, general and Libyan, each with the way to serve it at the child's age.
 */
@Composable
fun ChildFoodsScreen(app: MahdApp, profile: Profile, onBack: () -> Unit, openFood: String? = null) {
    val content = app.content.childFoods
    val today = LocalToday.current
    val birth = profile.birthDate ?: return
    val months = ChildAge.months(birth, today)
    // Opened at one food (from the search): the list, open at it. Its two items before the foods are the choices.
    val firstFood = remember(openFood) { content.foods.indexOfFirst { it.id == openFood } }
    var partIndex by rememberSaveable { mutableIntStateOf(if (firstFood >= 0) 1 else 0) }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = if (firstFood >= 0) firstFood + 2 else 0)

    // null = every group.
    var group by rememberSaveable { mutableStateOf<String?>(null) }
    val foods = remember(group) { content.foods.filter { group == null || it.group == group } }

    NotebookScreen(stringResource(R.string.foods_title), onBack) {
        NotebookList(list) {
            item(key = "parts") {
                PenChoice(
                    options = listOf(stringResource(R.string.foods_part_guide), stringResource(R.string.foods_part_list)),
                    selected = partIndex,
                    onSelect = { partIndex = it },
                    pencil = LocalNotebook.current.teal,
                )
            }
            if (partIndex == 0) {
                item(key = "guide") { Column(Modifier.animateItem()) { FoodGuide(content, months) } }
            } else {
                item(key = "groups") {
                    Column(Modifier.animateItem()) {
                        if (months < ChildFoods.START_MONTHS) Written(stringResource(R.string.foods_list_before))
                        BlankLine()
                        PenChoices(
                            options = listOf(stringResource(R.string.foods_all)) + content.groups.map { it.title },
                            selected = content.groups.indexOfFirst { it.id == group } + 1,
                            onSelect = { group = content.groups.getOrNull(it - 1)?.id },
                            pencil = LocalNotebook.current.teal,
                        )
                        BlankLine()
                    }
                }
                items(foods, key = { it.id }) { Column(Modifier.animateItem()) { FoodEntry(it, months, startOpen = it.id == openFood) } }
            }
            item(key = "source") {
                Column(Modifier.animateItem()) {
                    BlankLine()
                    if (!content.reviewed) Remark(stringResource(R.string.draft_notice))
                    Remark(stringResource(R.string.foods_source, content.source))
                }
            }
        }
    }
}

@Composable
private fun FoodGuide(content: ChildFoodsContent, months: Double) {
    val book = LocalNotebook.current
    val teal = book.teal
    val now = ChildFoods.stageFor(content, months)

    if (now == null) {
        SectionTitle(stringResource(R.string.foods_before_title), pencil = teal)
        Points(content.beforeSix, teal.text)
    }
    // The signs of being ready matter until the child eats well (the first months of food).
    if (ChildFoods.wholeMonths(months) < 9) {
        SectionTitle(stringResource(R.string.foods_ready_title), pencil = teal)
        Points(content.readiness, teal.text)
    }

    SectionTitle(stringResource(R.string.foods_stages_title), pencil = teal)
    ChildFoods.stagesInOrder(content, months).forEach { stage ->
        StageEntry(stage, isNow = stage == now)
    }

    SectionTitle(stringResource(R.string.foods_safety_title), pencil = teal)
    Points(content.safety, teal.text)

    SectionTitle(stringResource(R.string.foods_avoid_title), pencil = teal)
    Points(content.avoid, book.red)

    SectionTitle(stringResource(R.string.foods_allergens_title), pencil = teal)
    Points(content.allergens, teal.text)

    BlankLine()
    Warning(stringResource(R.string.foods_allergy_signs_title)) { Points(content.allergySigns, book.red) }
}

/** One stage; tapping it opens or closes its points. The child's stage opens by itself. */
@Composable
private fun StageEntry(stage: FoodStage, isNow: Boolean) {
    var open by rememberSaveable(stage.id) { mutableStateOf(isNow) }
    val teal = LocalNotebook.current.teal
    FramedEntry(
        stage.title,
        onClick = { open = !open },
        hint = if (isNow) stringResource(R.string.foods_now) else null,
        hintColor = teal.text,
        end = EntryEnd.Fold(open),
        clickLabel = stringResource(if (open) R.string.visit_fold else R.string.visit_expand),
        line = if (isNow) teal.stroke else LocalNotebook.current.frame,
        mark = { SmallMoon(MoonSky.FULL, teal) },
    )
    AnimatedVisibility(open, enter = unfold(), exit = fold()) { Column { Points(stage.points, teal.text) } }
}

/** One food: its tags and the way to serve it now; tapping shows every age and the food's note. */
@Composable
private fun FoodEntry(food: Food, months: Double, startOpen: Boolean) {
    var open by rememberSaveable(food.id) { mutableStateOf(startOpen) }
    val book = LocalNotebook.current
    val allowed = ChildFoods.allowed(food, months)
    val now = ChildFoods.serveFor(food, months)
    val tags = tagLabels(food, allowed)
    FramedEntry(
        food.name,
        onClick = { open = !open },
        // Before the food's age, the row says when it starts instead of how to serve it.
        hint = when {
            open -> null
            allowed || food.fromMonths <= ChildFoods.START_MONTHS -> now?.text
            else -> stringResource(R.string.foods_not_yet)
        },
        hintLines = 2,
        end = EntryEnd.Fold(open),
        clickLabel = stringResource(if (open) R.string.visit_fold else R.string.visit_expand),
        // Lightly coloured until the child may eat it (an empty moon would look like a box to tick).
        mark = { if (allowed) SmallMoon(MoonSky.FULL, book.teal) else LightMoon(book.teal) },
    ) {
        if (tags.isNotEmpty()) {
            Text(
                buildAnnotatedString {
                    tags.forEachIndexed { i, (text, warn) ->
                        if (i > 0) append(" · ")
                        withStyle(SpanStyle(color = if (warn) book.red else book.teal.text)) { append(text) }
                    }
                },
                style = NotebookType.hint.copy(fontWeight = NotebookType.label.fontWeight).grown(),
            )
        }
    }
    AnimatedVisibility(open, enter = unfold(), exit = fold()) {
        Column {
            food.serve.forEach { step ->
                val current = step == now && allowed
                MarginEntry(mark = { SmallMoon(MoonSky.FULL, book.teal) }) {
                    Written(
                        stringResource(bandLabel(step.fromMonths)),
                        style = NotebookType.entry,
                        color = if (current) book.teal.text else book.print,
                    )
                    Written(step.text)
                    ChildFoods.pictureAt(food, step, now.takeIf { allowed })?.let { FoodPicture(it) }
                }
            }
            food.note?.let { Remark(it) }
            BlankLine()
        }
    }
}

/**
 * How the food is cut or mashed at one age, drawn on the lines under its words: the whole food crossed out, then the way it
 * is served. The words just above say the same, so a screen reader passes over it.
 */
@Composable
private fun FoodPicture(name: String) {
    val night = LocalNotebook.current.shadeAlpha == 0f
    val bitmap = rememberAssetPicture("foods/$name${if (night) "n" else ""}.webp")
    // Its place is kept while it loads.
    Box(Modifier.wholeLines().writingSpace().padding(vertical = 6.dp).fillMaxWidth().aspectRatio(FOOD_PICTURE)) {
        FadeInImage(bitmap, contentDescription = null, Modifier.fillMaxSize(), ContentScale.Fit)
    }
}

/** Width to height of the drawings (tools/draw_foods.py). */
private const val FOOD_PICTURE = 880f / 250f

/** The small labels of a food: (text, whether it is a warning). */
@Composable
private fun tagLabels(food: Food, allowed: Boolean): List<Pair<String, Boolean>> = buildList {
    if (food.fromMonths > ChildFoods.START_MONTHS) add(stringResource(bandFrom(food.fromMonths)) to !allowed)
    if ("choking" in food.tags) add(stringResource(R.string.foods_tag_choking) to true)
    if ("allergen" in food.tags) add(stringResource(R.string.foods_tag_allergen) to false)
    if ("iron" in food.tags) add(stringResource(R.string.foods_tag_iron) to false)
}

private fun bandLabel(fromMonths: Int): Int = when {
    fromMonths >= 12 -> R.string.foods_band_12
    fromMonths >= 9 -> R.string.foods_band_9
    else -> R.string.foods_band_6
}

private fun bandFrom(fromMonths: Int): Int = if (fromMonths >= 12) R.string.foods_from_12 else R.string.foods_from_9
