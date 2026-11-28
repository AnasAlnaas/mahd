package ly.mahd.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.content.ChildFoodsContent
import ly.mahd.app.content.Food
import ly.mahd.app.content.FoodStage
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.logic.ChildFoods
import ly.mahd.app.ui.Navigator
import ly.mahd.app.ui.Routes
import ly.mahd.app.ui.components.AppFilterChip
import ly.mahd.app.ui.components.BulletList
import ly.mahd.app.ui.components.ConnectedChoice
import ly.mahd.app.ui.components.DraftNotice
import ly.mahd.app.ui.components.GroupItem
import ly.mahd.app.ui.components.GroupRow
import ly.mahd.app.ui.components.ListGroup
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.Pill
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.SubScreen
import ly.mahd.app.ui.components.WarningCard
import ly.mahd.app.ui.components.fold
import ly.mahd.app.ui.components.sharedAxisX
import ly.mahd.app.ui.components.unfold

/** Home's row: what the child eats now (shown from shortly before 6 months to 3 years). */
@Composable
fun ChildFoodsRow(months: Double, nav: Navigator) {
    GroupItem(
        headline = stringResource(R.string.foods_title),
        supporting = stringResource(if (months < ChildFoods.START_MONTHS) R.string.foods_row_before else R.string.foods_row),
        onClick = { nav.push(Routes.CHILD_FOODS) },
    )
}

/**
 * What the child eats: a guide (the child's stage first, then safety, what to avoid and allergens) and a list of
 * foods, general and Libyan, each with the way to serve it at the child's age.
 */
@Composable
fun ChildFoodsScreen(app: MahdApp, profile: Profile, onBack: () -> Unit) {
    val content = app.content.childFoods
    val today = LocalToday.current
    val birth = profile.birthDate ?: return
    val months = ChildAge.months(birth, today)
    var partIndex by rememberSaveable { mutableIntStateOf(0) }

    SubScreen(title = stringResource(R.string.foods_title), onBack = onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            ConnectedChoice(
                options = listOf(stringResource(R.string.foods_part_guide), stringResource(R.string.foods_part_list)),
                selected = partIndex,
                onSelect = { partIndex = it },
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
            )
            AnimatedContent(
                targetState = partIndex,
                modifier = Modifier.weight(1f),
                transitionSpec = { sharedAxisX(forward = targetState > initialState) },
                label = "foods-part",
            ) { shown ->
                if (shown == 0) FoodGuide(content, months) else FoodList(content, months)
            }
        }
    }
}

@Composable
private fun FoodGuide(content: ChildFoodsContent, months: Double) {
    val now = ChildFoods.stageFor(content, months)
    val stages = ChildFoods.stagesInOrder(content, months)
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (!content.reviewed) item { DraftNotice() }

        if (now == null) {
            item { SectionTitle(stringResource(R.string.foods_before_title)) }
            item { ListGroup { GroupRow { BulletList(content.beforeSix) } } }
        }
        // The signs of being ready matter until the child eats well (the first months of food).
        if (ChildFoods.wholeMonths(months) < 9) {
            item { SectionTitle(stringResource(R.string.foods_ready_title)) }
            item { ListGroup { GroupRow { BulletList(content.readiness) } } }
        }

        item { SectionTitle(stringResource(R.string.foods_stages_title)) }
        item {
            ListGroup { stages.forEach { StageRow(it, isNow = it == now, startOpen = it == now) } }
        }

        item { SectionTitle(stringResource(R.string.foods_safety_title)) }
        item { ListGroup { GroupRow { BulletList(content.safety) } } }

        item { SectionTitle(stringResource(R.string.foods_avoid_title)) }
        item { ListGroup { GroupRow { BulletList(content.avoid, bullet = MaterialTheme.colorScheme.error) } } }

        item { SectionTitle(stringResource(R.string.foods_allergens_title)) }
        item { ListGroup { GroupRow { BulletList(content.allergens) } } }

        item {
            WarningCard(title = stringResource(R.string.foods_allergy_signs_title)) {
                BulletList(content.allergySigns, bullet = MaterialTheme.colorScheme.error)
            }
        }
        item { SourceLine(content.source) }
    }
}

/** One stage; tapping it opens or closes its points. The child's stage opens by itself. */
@Composable
private fun StageRow(stage: FoodStage, isNow: Boolean, startOpen: Boolean) {
    var open by rememberSaveable(stage.id) { mutableStateOf(startOpen) }
    GroupRow(onClick = { open = !open }) {
        Text(stage.title, style = MaterialTheme.typography.titleMedium)
        if (isNow) {
            Pill(
                stringResource(R.string.foods_now),
                MaterialTheme.colorScheme.secondaryContainer,
                MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        AnimatedVisibility(open, enter = unfold(), exit = fold()) { BulletList(stage.points) }
    }
}

@Composable
private fun FoodList(content: ChildFoodsContent, months: Double) {
    // null = every group.
    var group by rememberSaveable { mutableStateOf<String?>(null) }
    val foods = remember(group) { content.foods.filter { group == null || it.group == group } }
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (!content.reviewed) item { DraftNotice(modifier = Modifier.padding(horizontal = 16.dp)) }
        item {
            LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { AppFilterChip(group == null, { group = null }, stringResource(R.string.foods_all)) }
                items(content.groups, key = { it.id }) { g -> AppFilterChip(group == g.id, { group = g.id }, g.title) }
            }
        }
        if (months < ChildFoods.START_MONTHS) {
            item {
                Text(
                    stringResource(R.string.foods_list_before),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        }
        item(key = "foods_$group") {
            ListGroup(Modifier.padding(horizontal = 16.dp)) { foods.forEach { FoodRow(it, months) } }
        }
        item { SourceLine(content.source, Modifier.padding(horizontal = 16.dp)) }
    }
}

/** One food: its tags and the way to serve it now; tapping shows every age and the food's note. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FoodRow(food: Food, months: Double) {
    var open by rememberSaveable(food.id) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val allowed = ChildFoods.allowed(food, months)
    val now = ChildFoods.serveFor(food, months)
    GroupRow(onClick = { open = !open }) {
        Text(food.name, style = MaterialTheme.typography.titleMedium)
        val tags = tagLabels(food, allowed)
        if (tags.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                tags.forEach { (text, warn) ->
                    Pill(
                        text,
                        if (warn) colors.errorContainer else colors.surfaceVariant,
                        if (warn) colors.onErrorContainer else colors.onSurfaceVariant,
                    )
                }
            }
        }
        AnimatedContent(targetState = open, label = "food-${food.id}") { shownOpen ->
            if (!shownOpen) {
                // Before the food's age, the row says when it starts instead of how to serve it.
                Text(
                    if (allowed || food.fromMonths <= ChildFoods.START_MONTHS) now?.text.orEmpty() else stringResource(R.string.foods_not_yet),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    maxLines = 2,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    food.serve.forEach { step ->
                        val current = step == now && allowed
                        Column {
                            Text(
                                stringResource(bandLabel(step.fromMonths)),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (current) colors.primary else colors.onSurfaceVariant,
                            )
                            Text(step.text, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    food.note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant) }
                }
            }
        }
    }
}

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

@Composable
private fun SourceLine(source: String, modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.foods_source, source),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(horizontal = 8.dp),
    )
}
