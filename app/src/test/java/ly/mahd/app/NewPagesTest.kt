package ly.mahd.app

import ly.mahd.app.content.ContentRepository
import ly.mahd.app.logic.CarerSlip
import ly.mahd.app.logic.DoctorVisit
import ly.mahd.app.logic.IslamicDay
import ly.mahd.app.logic.LibyaCalendar
import ly.mahd.app.logic.MoonCalendar
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.logic.VaccinePlanner
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/** The emergency page, the page of this moon, the vaccine day and the slip for whoever looks after the child. */
class NewPagesTest {
    private val content = ContentRepository { path -> File("src/main/assets/$path").inputStream() }

    @After
    fun resetHijri() {
        LibyaCalendar.hijriOffsetDays = 0
    }

    // ----- danger signs -----

    @Test
    fun everyDangerSignIsUnderAHeadingAndEveryHeadingHasSigns() {
        val child = content.childDangerSigns
        val childSigns = child.sections.flatMap { it.signs }
        assertEquals(child.groups.map { it.id }.toSet(), childSigns.map { it.group }.toSet())
        val pregnancy = content.pregnancy
        assertEquals(pregnancy.dangerGroups.map { it.id }.toSet(), pregnancy.dangerSigns.map { it.group }.toSet())
        assertTrue((child.groups + pregnancy.dangerGroups).all { it.title.isNotBlank() })
    }

    @Test
    fun aYoungBabySeesItsOwnSignsFirstAndNoSignIsEverLost() {
        val child = content.childDangerSigns
        val all = child.sections.flatMap { it.signs }
        for (months in listOf(0.0, 1.0, 2.9, 3.0, 7.0, 40.0)) {
            val (own, younger) = child.forAge(months)
            assertEquals("at $months months", all.toSet(), (own + younger.flatMap { it.signs }).toSet())
            assertEquals(all.size, own.size + younger.sumOf { it.signs.size })
        }
        val infant = child.sections.single { it.maxAgeMonths != null }
        assertEquals(infant.signs, child.forAge(1.0).first.take(infant.signs.size))
        assertTrue(child.forAge(1.0).second.isEmpty())
        assertEquals(listOf(infant), child.forAge(3.0).second)
    }

    // ----- the slip -----

    @Test
    fun theSlipFollowsTheAge() {
        fun slip(months: Double) = CarerSlip.forAge(content.childFoods, content.childDangerSigns, months)
        // Milk only: nothing else to say about food.
        assertEquals(1, slip(4.0).eats.size)
        assertTrue(slip(4.0).avoid.isEmpty())
        // The fever rule is for babies under three months only.
        assertTrue(slip(1.0).emergency.any { "38" in it })
        assertFalse(slip(7.0).emergency.any { "38" in it })
        // Honey until the first birthday; whole nuts until the fifth.
        assertTrue(slip(11.9).avoid.any { "العسل" in it })
        assertFalse(slip(12.0).avoid.any { "العسل" in it })
        assertTrue(slip(30.0).avoid.any { "المكسرات" in it })
        for (m in 0..60) {
            val s = slip(m.toDouble())
            assertTrue("at $m months", s.eats.isNotEmpty() && s.emergency.size >= 5)
        }
    }

    @Test
    fun theSlipSpeaksToNeitherParentAndNamesNoBottle() {
        val foods = content.childFoods
        val lines = foods.stages.flatMap { it.carer } + foods.carerAlways + foods.carerAvoid.map { it.text }
        assertTrue(foods.stages.all { it.carer.isNotEmpty() })
        val banned = listOf("رضّاعة", "رضاعة صناعية", "زجاجة", "حليب صناعي", "أعطي", "أعطِ", "طفلكِ", "طفلك", "قدّمي", "قدّم ")
        lines.forEach { line -> banned.forEach { assertFalse("«$line» says «$it»", it in line) } }
    }

    // ----- this moon -----

    @Test
    fun aMoonHasTwentyNineOrThirtyDaysAndNoDayIsLost() {
        for (offset in -1..1) {
            LibyaCalendar.hijriOffsetDays = offset
            var month = MoonCalendar.monthOf(LocalDate.of(2026, 1, 1))
            repeat(40) {
                assertTrue("${month.days.size} days", month.days.size in 29..30)
                assertEquals(1, LibyaCalendar.hijri(month.first)?.day)
                assertEquals(month.hijri, MoonCalendar.monthOf(month.last).hijri)
                val next = MoonCalendar.monthFrom(month.first, 1)
                assertEquals(month.last.plusDays(1), next.first)
                assertEquals(month.days, MoonCalendar.monthFrom(next.last, -1).days)
                month = next
            }
        }
    }

    @Test
    fun aMoonBeginsThinAndIsFullInItsMiddle() {
        var month = MoonCalendar.monthOf(LocalDate.of(2026, 12, 25))
        repeat(14) {
            assertTrue("${month.first}", MoonSky.litShare(MoonSky.evening(month.first)) < 0.12)
            val fullest = month.days.maxBy { MoonSky.litShare(MoonSky.evening(it)) }
            assertTrue("$fullest", month.days.indexOf(fullest) in 11..17)
            month = MoonCalendar.monthFrom(month.first, 1)
        }
    }

    @Test
    fun theIslamicDaysOfAYear() {
        val days = generateSequence(LocalDate.of(2026, 6, 20)) { it.plusDays(1) }.take(354)
        val found = days.mapNotNull { MoonCalendar.islamicDay(it) }.toList()
        assertEquals(IslamicDay.entries.toSet(), found.toSet())
        assertEquals(found.size, found.toSet().size)
        assertNull(MoonCalendar.islamicDay(LocalDate.of(2026, 12, 25)))
    }

    // ----- what comes first on Home -----

    @Test
    fun urgentMeansLateOrThreeDaysAway() {
        val today = LocalDate.of(2026, 12, 25)
        assertTrue(DoctorVisit.isUrgent(today, today))
        assertTrue(DoctorVisit.isUrgent(today.plusDays(3), today))
        assertFalse(DoctorVisit.isUrgent(today.plusDays(4), today))
        assertFalse("a visit that has passed is not urgent", DoctorVisit.isUrgent(today.minusDays(1), today))
        assertFalse(DoctorVisit.isUrgent(null, today))
    }

    @Test
    fun aVisitHasItsOwnPageWhenItIsNearUnlessSeveralAreLate() {
        val schedule = content.vaccines
        val birth = LocalDate.of(2026, 1, 15)
        val firstDoses = schedule.visits.first { it.months == 0 }.doses.associate { it.id to birth }
        val second = schedule.visits.filter { it.months > 0 }.minBy { it.months }
        val due = VaccinePlanner.dueDate(birth, second)
        fun day(today: LocalDate, given: Map<String, LocalDate> = firstDoses) =
            VaccinePlanner.visitOfTheDay(VaccinePlanner.plan(schedule, birth, given, today))?.visit?.id
        assertNull("still far", day(due.minusDays(4)))
        assertEquals(second.id, day(due.minusDays(3)))
        assertEquals(second.id, day(due))
        assertEquals(second.id, day(due.plusDays(5)))
        assertNull("a child added late", day(birth.plusMonths(13), emptyMap()))
    }
}
