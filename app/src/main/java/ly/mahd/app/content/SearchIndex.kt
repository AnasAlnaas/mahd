package ly.mahd.app.content

import ly.mahd.app.R
import ly.mahd.app.data.Parent
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.logic.ChildFoods
import ly.mahd.app.logic.PageKind
import ly.mahd.app.logic.PostpartumRules
import ly.mahd.app.logic.PregnancyMath
import ly.mahd.app.logic.SearchEntry
import ly.mahd.app.ui.Routes
import ly.mahd.app.ui.screens.EXERCISES_UNTIL_DAY
import java.time.LocalDate
import kotlin.math.abs

/**
 * Everything the search can find in the notebook of [profile]: only pages that this notebook has, and only the skills of
 * ages the child has reached. [string] reads a text of the app (a function, so unit tests need no phone).
 */
fun searchEntries(content: ContentRepository, profile: Profile, parent: Parent, today: LocalDate, string: (Int) -> String): List<SearchEntry> = buildList {
    if (profile.isPregnancy) pregnancyEntries(content, profile, parent, today, string) else childEntries(content, profile, parent, today, string)

    add(SearchEntry(string(if (profile.isPregnancy) R.string.questions_title else R.string.questions_title_child), listOf(string(R.string.visit_label)), Routes.QUESTIONS, PageKind.MOTHER))
    add(SearchEntry(string(R.string.moon_title), listOf(string(R.string.search_moon_words)), Routes.MOON, PageKind.PAGE))
    add(
        SearchEntry(
            string(R.string.settings_title),
            listOf(
                R.string.settings_reminders, R.string.settings_appearance, R.string.settings_hijri, R.string.settings_parent,
                R.string.settings_backup, R.string.backup_save, R.string.backup_restore, R.string.settings_profiles,
            ).map(string),
            Routes.SETTINGS,
            PageKind.PAGE,
        ),
    )
    add(SearchEntry(string(R.string.about_title), listOf(string(R.string.settings_about)), Routes.ABOUT, PageKind.PAGE))
}

private fun MutableList<SearchEntry>.pregnancyEntries(content: ContentRepository, profile: Profile, parent: Parent, today: LocalDate, string: (Int) -> String) {
    val pregnancy = content.pregnancy
    add(SearchEntry(string(R.string.danger_signs_title), pregnancy.dangerSigns.map { it.text }, Routes.DANGER_SIGNS, PageKind.EMERGENCY))
    val now = profile.dueDate?.let { PregnancyMath.gestationalAge(it, today).weeks } ?: 1
    pregnancy.weeks.forEach { w ->
        val stage = if (parent == Parent.FATHER) pregnancy.fatherStage(w.week) else null
        val lines = listOf(w.size, w.baby) + if (stage != null) listOf(stage.wife, stage.support) else listOf(w.mother, w.tip)
        // Of the weeks that speak of it, the ones nearest to hers.
        add(SearchEntry(string(R.string.pregnancy_week_number).format(w.week.toString()), lines, Routes.week(w.week), PageKind.WEEK, order = abs(w.week - now)))
    }
    exercises(content.exercises.pregnancy, string(R.string.exercises_title))
    add(SearchEntry(string(R.string.bag_title), content.hospitalBag.groups.flatMap { g -> g.items.map { it.text } }, Routes.HOSPITAL_BAG, PageKind.MOTHER))
    add(SearchEntry(string(R.string.baby_born_title), listOf(string(R.string.baby_born_hint)), Routes.born(profile.id), PageKind.PAGE))
}

private fun MutableList<SearchEntry>.childEntries(content: ContentRepository, profile: Profile, parent: Parent, today: LocalDate, string: (Int) -> String) {
    val birth = profile.birthDate ?: return
    val months = ChildAge.months(birth, today)
    add(SearchEntry(string(R.string.child_danger_signs_title), content.childDangerSigns.sections.flatMap { s -> s.signs.map { it.text } }, Routes.CHILD_DANGER_SIGNS, PageKind.EMERGENCY))
    content.vaccines.visits.forEach { visit ->
        val lines = visit.doses.map { "${it.name}: ${it.description}" } + visit.doses.mapNotNull { it.note }
        add(SearchEntry(visit.title, lines, Routes.VACCINES, PageKind.VACCINE, order = abs(visit.months - months.toInt())))
    }
    // Skills of older ages stay hidden until the child gets there.
    val reached = content.milestones.reachedGroups(ChildAge.referenceMonths(birth, profile.weeksAtBirth, today))
    reached.forEach { group ->
        val lines = group.items.map { it.text } + if (group == reached.last()) group.tipsFor(parent) else emptyList()
        add(SearchEntry(string(R.string.search_skills).format(group.title), lines, Routes.MILESTONES, PageKind.SKILL, order = -group.months))
    }
    add(SearchEntry(string(R.string.milestones_warnings_title), content.milestones.warnings, Routes.MILESTONES, PageKind.SKILL, order = 1))
    add(SearchEntry(string(R.string.carer_title), listOf(string(R.string.carer_row)), Routes.CARER, PageKind.PAGE))
    add(SearchEntry(string(R.string.tab_growth), listOf(string(R.string.search_growth_words)), Routes.GROWTH, PageKind.GROWTH))
    add(SearchEntry(string(R.string.tab_photos), listOf(string(R.string.search_photos_words)), Routes.PHOTOS, PageKind.PAGE))
    if (PostpartumRules.isActive(birth, today, content.postpartum.lastDay)) {
        val p = content.postpartum
        val lines = p.stages.flatMap { it.normal + it.natural + it.caesarean + if (parent == Parent.FATHER) it.tipsFather else it.tips } +
            p.emergencySigns + p.emergencySignsCaesarean + p.soonSigns + p.checkups.map { it.title } + p.customs.map { "${it.title}: ${it.text}" }
        add(SearchEntry(string(R.string.postpartum_title), lines, Routes.POSTPARTUM, PageKind.MOTHER))
    }
    if (ChildAge.days(birth, today) < EXERCISES_UNTIL_DAY) exercises(content.exercises.postpartum, string(R.string.exercises_title))
    if (months < content.childFoods.showUntilMonths) foods(content.childFoods, months, string)
}

private fun MutableList<SearchEntry>.exercises(part: ExercisePart, title: String) {
    val each = part.stages.flatMap { it.exercises }
    add(SearchEntry(title, each.map { "${it.title}: ${it.steps.first()}" } + part.avoid + part.stopSigns, Routes.EXERCISES, PageKind.MOTHER))
}

private fun MutableList<SearchEntry>.foods(foods: ChildFoodsContent, months: Double, string: (Int) -> String) {
    foods.foods.forEach { food ->
        // The way to serve it at the child's age first: it is the sentence shown beside the name.
        val now = ChildFoods.serveFor(food, months)?.text
        add(SearchEntry(food.name, (listOfNotNull(now) + food.serve.map { it.text } + listOfNotNull(food.note)).distinct(), Routes.food(food.id), PageKind.FOOD))
    }
    val guide = foods.beforeSix + foods.readiness + foods.stages.flatMap { it.points } + foods.safety + foods.avoid + foods.allergens + foods.allergySigns
    add(SearchEntry(string(R.string.foods_title), guide, Routes.CHILD_FOODS, PageKind.FOOD))
}
