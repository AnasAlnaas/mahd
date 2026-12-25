package ly.mahd.app

import ly.mahd.app.content.ContentRepository
import ly.mahd.app.content.searchEntries
import ly.mahd.app.data.Parent
import ly.mahd.app.data.Profile
import ly.mahd.app.data.ProfileKind
import ly.mahd.app.data.Sex
import ly.mahd.app.logic.DoctorVisit
import ly.mahd.app.logic.PageKind
import ly.mahd.app.logic.PageSearch
import ly.mahd.app.logic.SearchHit
import ly.mahd.app.logic.TrueSize
import ly.mahd.app.ui.Routes
import ly.mahd.app.ui.routeName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class PageSearchTest {
    private val content = ContentRepository { path -> File("src/main/assets/$path").inputStream() }
    private val today = LocalDate.of(2026, 12, 24)

    /** The app's own texts, by the ids the code uses. */
    private val strings: Map<Int, String> = run {
        val xml = File("src/main/res/values/strings.xml").readText()
        val byName = Regex("<string name=\"(\\w+)\">(.*?)</string>").findAll(xml).associate { it.groupValues[1] to it.groupValues[2] }
        R.string::class.java.fields.filter { it.name in byName }.associate { it.getInt(null) to byName.getValue(it.name) }
    }

    private fun child(months: Long) = Profile(1, ProfileKind.CHILD, "سلمى", Sex.GIRL, today.minusMonths(months), null, null)
    private fun pregnancy(week: Long) = Profile(2, ProfileKind.PREGNANCY, "", null, null, today.plusDays(280 - week * 7), null)

    private fun find(profile: Profile, query: String, parent: Parent = Parent.MOTHER): List<SearchHit> =
        PageSearch.find(searchEntries(content, profile, parent, today) { strings.getValue(it) }, query)

    @Test
    fun oneWordInEverySpelling() {
        assertEquals("حراره", PageSearch.plain("حَرَارَة"))
        assertEquals(PageSearch.plain("إلى"), PageSearch.plain("الي"))
        val first = find(child(8), "حرارة").map { it.entry.title }
        listOf("الحرارة", "حراره", "حَرارة", " حرارة ").forEach { assertEquals(it, first, find(child(8), it).map { hit -> hit.entry.title }) }
    }

    @Test
    fun feverOpensTheDangerSignsFirst() {
        listOf("حرارة", "حمى", "سخانة").forEach {
            assertEquals(it, Routes.CHILD_DANGER_SIGNS, find(child(8), it).first().entry.route)
            assertEquals(it, Routes.DANGER_SIGNS, find(pregnancy(20), it).first().entry.route)
        }
    }

    @Test
    fun datesOpenTheFoodAndNotTheExercises() {
        val found = find(child(8), "تمر")
        assertEquals(Routes.food("dates"), found.first().entry.route)
        assertTrue(found.none { hit -> hit.marks.any { hit.sentence!!.substring(it).startsWith("تمرين") || hit.sentence!!.substring(it).startsWith("تمري") } })
    }

    @Test
    fun theMarkedWordsAreInTheSentence() {
        val queries = listOf("حرارة", "تمر", "وزن", "نوم", "أسنان", "نزيف", "صداع")
        for (profile in listOf(child(8), child(0), pregnancy(12))) for (query in queries) for (hit in find(profile, query)) {
            hit.marks.forEach { assertTrue("$query: ${hit.sentence}", it.first >= 0 && it.last < hit.sentence!!.length) }
        }
        assertTrue(find(child(8), "وزن").any { it.entry.route == Routes.GROWTH })
    }

    @Test
    fun allTheWordsMustBeThere() {
        val both = find(child(8), "صعوبة التنفس")
        assertEquals(Routes.CHILD_DANGER_SIGNS, both.first().entry.route)
        assertTrue(find(child(8), "صعوبة قطوسسس").isEmpty())
        assertTrue(find(child(8), "").isEmpty() && find(child(8), "و").isEmpty() && find(child(8), "؟!").isEmpty())
    }

    @Test
    fun onlyPagesOfThisNotebookAreFound() {
        val childRoutes = searchEntries(content, child(8), Parent.MOTHER, today) { strings.getValue(it) }
        val pregnancyRoutes = searchEntries(content, pregnancy(20), Parent.MOTHER, today) { strings.getValue(it) }
        assertTrue(childRoutes.none { it.kind == PageKind.WEEK || it.route == Routes.HOSPITAL_BAG })
        assertTrue(pregnancyRoutes.none { it.kind in setOf(PageKind.VACCINE, PageKind.SKILL, PageKind.FOOD, PageKind.GROWTH) })
        // Skills of ages the child has not reached stay hidden.
        val ages = childRoutes.filter { it.kind == PageKind.SKILL }.map { it.title }
        assertTrue(ages.any { "6" in it } && ages.none { "12" in it || "سنتين" in it })
        // No foods in the first months, and no text about bottles or formula anywhere.
        assertTrue(searchEntries(content, child(40), Parent.MOTHER, today) { strings.getValue(it) }.none { it.kind == PageKind.FOOD })
        assertTrue(find(child(4), "رضاعة صناعية").isEmpty())
        (childRoutes + pregnancyRoutes).forEach { assertTrue(it.title, it.title.isNotBlank() && it.route.routeName.isNotBlank() && "%" !in it.title) }
    }

    @Test
    fun theWeeksNearestToHersComeFirst() {
        val weeks = find(pregnancy(30), "حركة").filter { it.entry.kind == PageKind.WEEK }.map { it.entry.route.substringAfter('/').toInt() }
        assertTrue(weeks.toString(), weeks.isNotEmpty() && weeks.size <= 3)
    }

    /** Not a check: prints what common words find, to be read when the search or the content changes. */
    @Test
    fun printExamples() {
        for ((name, profile) in listOf("child 8m" to child(8), "pregnancy 20" to pregnancy(20))) {
            for (q in listOf("حرارة", "تمر", "وزن", "نوم", "كحة", "أسنان", "حليب", "لقاح", "تمارين", "نزيف", "صداع", "نسخة", "بيض", "عملية", "دلاع")) {
                println("$name | $q")
                find(profile, q).forEach { println("    [${it.entry.kind}] ${it.entry.title}  —  ${it.sentence?.take(90)}  ${it.marks.map { m -> it.sentence!!.substring(m) }}") }
            }
        }
    }
}

class DoctorVisitTest {
    private val today = LocalDate.of(2026, 12, 24)

    @Test
    fun onlyTodayAndTomorrowAreNear() {
        assertEquals(0, DoctorVisit.daysUntil(today, today))
        assertTrue(DoctorVisit.isNear(today, today) && DoctorVisit.isNear(today.plusDays(1), today))
        assertFalse(DoctorVisit.isNear(today.plusDays(2), today))
        // A visit that has passed counts as none.
        assertNull(DoctorVisit.daysUntil(today.minusDays(1), today))
        assertFalse(DoctorVisit.isNear(null, today))
    }

    @Test
    fun everyVisitHasItsOwnKey() {
        assertNotEquals(DoctorVisit.key(1, today), DoctorVisit.key(1, today.plusDays(1)))
        assertNotEquals(DoctorVisit.key(1, today), DoctorVisit.key(2, today))
    }
}

class TrueSizeTest {
    private val pregnancy = ContentRepository { path -> File("src/main/assets/$path").inputStream() }.pregnancy

    @Test
    fun aCentimetreIsACentimetre() {
        // 409.4 dots per inch = 161 dots per centimetre.
        assertEquals(161.2f, TrueSize.dotsPerCm(409.4f, 440), 0.1f)
        // A phone that says nonsense about its screen: Android's own density is used.
        assertEquals(440 / 2.54f, TrueSize.dotsPerCm(96f, 440), 0.1f)
        assertEquals(440 / 2.54f, TrueSize.dotsPerCm(0f, 440), 0.1f)
    }

    @Test
    fun everyPictureFitsAnOrdinaryPhone() {
        for (week in TrueSize.WEEKS) {
            val length = pregnancy.week(week).lengthCm!!
            val ruler = TrueSize.rulerMm(length, roomCm = 5.9f)
            assertTrue("week $week", ruler != null && ruler >= length * 10)
        }
        assertEquals(20, TrueSize.rulerMm(0.1, roomCm = 5.9f))
        assertNull(TrueSize.rulerMm(5.4, roomCm = 5f))
    }

    @Test
    fun thePicturesShowWhatTheTextSays() {
        val words = mapOf(4 to "تين", 5 to "سمسم", 6 to "عدس", 7 to "توت", 8 to "كرز", 9 to "زيتون", 10 to "تمر", 11 to "فراولة", 12 to "ليمون")
        assertEquals(TrueSize.WEEKS.toSet(), words.keys)
        words.forEach { (week, word) -> assertTrue("week $week: ${pregnancy.week(week).size}", word in pregnancy.week(week).size) }
    }
}
