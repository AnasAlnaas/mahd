package ly.mahd.app.logic

import ly.mahd.app.content.ChildDangerSigns
import ly.mahd.app.content.ChildFoodsContent

/** What the slip for whoever looks after the child says at one age: what it eats, what it must not have, when to go to the hospital. */
data class CarerSlip(val eats: List<String>, val avoid: List<String>, val emergency: List<String>) {
    companion object {
        fun forAge(foods: ChildFoodsContent, danger: ChildDangerSigns, months: Double): CarerSlip {
            val stage = ChildFoods.stageFor(foods, months)
            val whole = ChildFoods.wholeMonths(months)
            return CarerSlip(
                // Before six months there is only one thing to say, and it says what not to give too.
                eats = if (stage == null) foods.beforeSix.take(1) else stage.carer + foods.carerAlways,
                avoid = if (stage == null) emptyList() else foods.carerAvoid.filter { whole < it.untilMonths }.map { it.text },
                emergency = danger.forAge(months).first.filter { it.carer }.map { it.text },
            )
        }
    }
}
