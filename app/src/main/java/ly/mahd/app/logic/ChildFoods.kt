package ly.mahd.app.logic

import ly.mahd.app.content.ChildFoodsContent
import ly.mahd.app.content.Food
import ly.mahd.app.content.FoodStage
import ly.mahd.app.content.ServeStep

/** What the child eats: which stage and which way of serving fits the child's age. */
object ChildFoods {
    /** Solid food starts at about this age (WHO, NHS). */
    const val START_MONTHS = 6

    /** Whole months of age (6.9 -> 6). */
    fun wholeMonths(months: Double): Int = months.toInt().coerceAtLeast(0)

    /** Whether Home shows the row for a child of [months]. */
    fun showOnHome(content: ChildFoodsContent, months: Double): Boolean =
        months >= content.showFromMonths && months < content.showUntilMonths + 1

    /** The stage of a child of [months], or null before solid food starts. Older children keep the last stage. */
    fun stageFor(content: ChildFoodsContent, months: Double): FoodStage? {
        val m = wholeMonths(months)
        if (m < START_MONTHS) return null
        return content.stages.firstOrNull { m in it.fromMonths..it.toMonths } ?: content.stages.lastOrNull()
    }

    /** The stages in the order shown: the child's own first, then the later ones, then the earlier ones. */
    fun stagesInOrder(content: ChildFoodsContent, months: Double): List<FoodStage> {
        val now = stageFor(content, months) ?: return content.stages
        val i = content.stages.indexOf(now)
        return content.stages.drop(i) + content.stages.take(i)
    }

    /** How to serve [food] at [months]: the last step already reached (the first one for a younger child). */
    fun serveFor(food: Food, months: Double): ServeStep? {
        val m = wholeMonths(months)
        return food.serve.lastOrNull { it.fromMonths <= m } ?: food.serve.firstOrNull()
    }

    /** Whether [food] can be given at [months] (false before 6 months, and before the food's own age). */
    fun allowed(food: Food, months: Double): Boolean {
        val m = wholeMonths(months)
        return m >= START_MONTHS && m >= food.fromMonths
    }

    /**
     * The drawing to show under [step], or null. One that serves several ages is shown once: at the child's own age
     * ([now], null when the food is not allowed yet) if it is among them, otherwise at the first.
     */
    fun pictureAt(food: Food, step: ServeStep, now: ServeStep?): String? {
        val picture = step.picture ?: return null
        val place = now?.takeIf { it.picture == picture } ?: food.serve.first { it.picture == picture }
        return picture.takeIf { step == place }
    }
}
