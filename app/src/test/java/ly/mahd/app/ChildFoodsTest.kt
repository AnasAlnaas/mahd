package ly.mahd.app

import ly.mahd.app.content.ContentRepository
import ly.mahd.app.logic.ChildFoods
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ChildFoodsTest {
    private val content = ContentRepository { path -> File("src/main/assets/$path").inputStream() }.childFoods

    private val allText: List<String>
        get() = content.beforeSix + content.readiness + content.stages.flatMap { it.points + it.title } + content.safety +
            content.avoid + content.allergens + content.allergySigns + content.groups.map { it.title } +
            content.foods.flatMap { f -> f.serve.map { it.text } + listOfNotNull(f.name, f.note) }

    @Test
    fun staysADraftUntilAPaediatricianReadsIt() {
        assertFalse("new medical content starts as a draft", content.reviewed)
    }

    @Test
    fun foodsAreWellFormed() {
        val groups = content.groups.map { it.id }.toSet()
        assertEquals("ids are unique", content.foods.size, content.foods.map { it.id }.toSet().size)
        content.foods.forEach { f ->
            assertTrue(f.id, f.id.matches(Regex("[a-z0-9_]+")))
            assertTrue("${f.id}: unknown group", f.group in groups)
            assertTrue("${f.id}: age", f.fromMonths in setOf(6, 9, 12))
            assertTrue("${f.id}: tags", f.tags.all { it in setOf("allergen", "choking", "iron") })
            assertTrue("${f.id}: serve", f.serve.isNotEmpty() && f.serve.all { it.fromMonths in setOf(6, 9, 12) && it.text.isNotBlank() })
            assertEquals("${f.id}: first step at the food's own age", f.fromMonths, f.serve.first().fromMonths)
            assertEquals("${f.id}: steps in order", f.serve.map { it.fromMonths }.sorted().distinct(), f.serve.map { it.fromMonths })
        }
        assertTrue("every group has foods", groups.all { g -> content.foods.any { it.group == g } })
    }

    @Test
    fun stagesCoverSixMonthsToTheEnd() {
        assertEquals(ChildFoods.START_MONTHS, content.stages.first().fromMonths)
        content.stages.zipWithNext().forEach { (a, b) -> assertEquals(a.toMonths + 1, b.fromMonths) }
        assertTrue(content.stages.last().toMonths >= content.showUntilMonths)
    }

    @Test
    fun honeyNeverBeforeOneYear() {
        val honey = content.foods.single { it.id == "honey" }
        assertEquals(12, honey.fromMonths)
        // No other food suggests honey before a year.
        content.foods.filter { it.id != "honey" }.forEach { f ->
            f.serve.filter { it.fromMonths < 12 }.forEach { s ->
                assertTrue("${f.id}: ${s.text}", "عسل" !in s.text.replace("بلا عسل", ""))
            }
        }
    }

    @Test
    fun breastfeedingOnly() {
        allText.forEach { t -> assertTrue(t, listOf("رضّاعة", "رضاعة صناعية", "زجاجة", "صناعي", "ببرونة", "حليب صناعي").none { it in t }) }
    }

    @Test
    fun speaksToNeitherParent() {
        // "كِ" / "تِ" or a 2nd-person feminine verb would read wrong to the father.
        val feminineVerb = Regex("""(^|\s)ت\S+ين(ه|ها)?(\s|$|[،.])""")
        allText.forEach { assertTrue("'$it' speaks to the mother", "كِ" !in it && "تِ" !in it && !feminineVerb.containsMatchIn(it)) }
    }

    @Test
    fun stageAndServingFollowTheAge() {
        assertNull(ChildFoods.stageFor(content, 5.5))
        assertEquals("m6", ChildFoods.stageFor(content, 6.2)?.id)
        assertEquals("m9", ChildFoods.stageFor(content, 10.9)?.id)
        assertEquals("m12", ChildFoods.stageFor(content, 30.0)?.id)
        assertEquals("m12", ChildFoods.stageFor(content, 40.0)?.id)
        assertEquals("m9", ChildFoods.stagesInOrder(content, 9.0).first().id)

        val grapes = content.foods.single { it.id == "grapes" }
        assertEquals(6, ChildFoods.serveFor(grapes, 4.0)?.fromMonths)
        assertEquals(9, ChildFoods.serveFor(grapes, 11.0)?.fromMonths)
        assertEquals(12, ChildFoods.serveFor(grapes, 20.0)?.fromMonths)

        val honey = content.foods.single { it.id == "honey" }
        assertFalse(ChildFoods.allowed(honey, 11.9))
        assertTrue(ChildFoods.allowed(honey, 12.0))

        assertFalse(ChildFoods.showOnHome(content, 4.9))
        assertTrue(ChildFoods.showOnHome(content, 5.0))
        assertTrue(ChildFoods.showOnHome(content, 36.5))
        assertFalse(ChildFoods.showOnHome(content, 37.0))
    }

    @Test
    fun everyFoodThatCanChokeIsDrawnAndEveryDrawingIsUsed() {
        val files = File("src/main/assets/foods").list().orEmpty().toSet()
        val used = content.foods.flatMap { f -> f.serve.mapNotNull { it.picture } }.toSet()
        assertEquals("by day and by night", used.flatMap { listOf("$it.webp", "${it}n.webp") }.toSet(), files)
        content.foods.filter { "choking" in it.tags }.forEach { assertTrue("${it.id} has no drawing", it.serve.first().picture != null) }
        // Soft peas may be given whole from one year: a crossed-out pea would say the opposite.
        assertNull(content.foods.single { it.id == "peas" }.serve.single { it.fromMonths == 12 }.picture)
    }

    @Test
    fun aDrawingForSeveralAgesIsShownOnceAtTheChildsOwnAge() {
        val grapes = content.foods.single { it.id == "grapes" }
        fun shown(months: Double) = ChildFoods.serveFor(grapes, months).let { now -> grapes.serve.filter { ChildFoods.pictureAt(grapes, it, now) != null }.map { it.fromMonths } }
        assertEquals(listOf(6, 9), shown(7.0))
        assertEquals(listOf(6, 9), shown(10.0))
        assertEquals(listOf(6, 12), shown(14.0))
        val olives = content.foods.single { it.id == "olives" }
        assertEquals("not allowed yet", listOf(9), olives.serve.filter { ChildFoods.pictureAt(olives, it, null) != null }.map { it.fromMonths })
    }
}
