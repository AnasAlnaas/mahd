package ly.mahd.app

import ly.mahd.app.content.ContentRepository
import ly.mahd.app.data.Profile
import ly.mahd.app.data.ProfileKind
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.logic.Moment
import ly.mahd.app.logic.MomentKind
import ly.mahd.app.logic.MomentRules
import ly.mahd.app.logic.MoonSky
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class MomentRulesTest {
    private val content = ContentRepository { path -> File("src/main/assets/$path").inputStream() }
    private val skillAges = content.milestones.groups.map { it.months }
    private val birth = LocalDate.of(2026, 1, 10)

    private fun child(weeks: Int? = null, id: Long = 1) = Profile(id, ProfileKind.CHILD, "", null, birth, null, weeks)

    private fun moments(day: LocalDate, profile: Profile = child(), measured: LocalDate? = day, photo: LocalDate? = day) =
        MomentRules.forChild(profile, day, skillAges, measured, photo)

    /** Every notification of a child's first [days] days, one check a day, never on a busy day. */
    private fun life(days: Long, profile: Profile = child(), busy: (LocalDate) -> Boolean = { false }): List<Pair<LocalDate, Moment>> {
        val sent = mutableSetOf<String>()
        return (0..days).mapNotNull { n ->
            val day = birth.plusDays(n)
            MomentRules.pick(moments(day, profile), busy(day), sent::contains)?.let { sent += it.key; day to it }
        }
    }

    @Test
    fun everyMonthAndEverySkillListIsToldOnceAndNeverTwoOnOneDay() {
        val told = life(4 * 366L)
        assertEquals(told.size, told.map { it.first }.toSet().size)
        assertEquals(told.size, told.map { it.second.key }.toSet().size)
        assertEquals(skillAges, told.filter { it.second.kind == MomentKind.SKILLS }.map { it.second.value })
        // The months in between; a month with a new list of skills has no message of its own.
        assertEquals(listOf(3, 5, 7, 8, 10, 11, 13, 14, 16, 17, 19, 20, 21, 22, 23, 42), told.filter { it.second.kind == MomentKind.AGE }.map { it.second.value })
        assertEquals(1, told.count { it.second.kind == MomentKind.FORTY_DAYS })
        assertEquals(1, told.count { it.second.kind == MomentKind.FIRST_FOODS })
        // Gentle: about one a week at most, all kinds together (measurements and photos were kept up here).
        assertTrue("${told.size}", told.size <= 32)
    }

    @Test
    fun nothingIsLostWhenItsDayIsBusy() {
        val quiet = life(800).map { it.second.key }.toSet()
        val busy = life(800) { it.toEpochDay() % 3 != 0L }.map { it.second.key }.toSet()
        assertEquals(quiet, busy)
    }

    @Test
    fun aPrematureBabysSkillsFollowTheCorrectedAgeAndFoodsAreLeftToTheDoctor() {
        val early = child(weeks = 32)
        val told = life(500, early)
        val twoMonths = told.first { it.second.kind == MomentKind.SKILLS && it.second.value == 2 }.first
        assertTrue(ChildAge.referenceMonths(birth, 32, twoMonths) + 0.01 >= 2)
        assertTrue(twoMonths.isAfter(birth.plusMonths(3)))
        assertTrue(told.none { it.second.kind == MomentKind.FIRST_FOODS })
    }

    @Test
    fun fullMoonAsksForAPhotoOnlyWhenThereIsNoRecentOne() {
        val night = MoonSky.fullMoons(birth.plusDays(40), birth.plusDays(80)).first()
        fun asks(photo: LocalDate?, day: LocalDate = night) = moments(day, photo = photo).any { it.kind == MomentKind.FULL_MOON }
        assertTrue(asks(null))
        assertTrue(asks(night.minusDays(25)))
        assertFalse(asks(night.minusDays(3)))
        assertFalse(asks(null, night.plusDays(1)))
        // The moon does not wait: it is told even on a busy day, once for all the children.
        val two = moments(night, photo = null) + moments(night, child(id = 2), photo = null)
        val told = MomentRules.pick(two, busy = true) { false }
        assertEquals(MomentKind.FULL_MOON, told?.kind)
        assertEquals(1, two.filter { it.kind == MomentKind.FULL_MOON }.map { it.key }.toSet().size)
    }

    @Test
    fun aMeasurementIsAskedForOnceAfterAWhileAndAgainAfterTheNextOne() {
        fun due(day: LocalDate, last: LocalDate?) = moments(day, measured = last).firstOrNull { it.kind == MomentKind.MEASURE }
        val last = birth.plusDays(70)
        assertNull(due(last.plusDays(59), last))
        val first = due(last.plusDays(60), last)!!
        assertEquals(first.key, due(last.plusDays(75), last)!!.key)
        assertFalse(first.key == due(last.plusDays(200), last.plusDays(80))!!.key)
        // A two-year-old is measured less often, and a six-year-old is not asked for.
        assertNull(due(birth.plusYears(2).plusDays(170), birth.plusYears(2)))
        assertNull(due(birth.plusYears(6), null))
    }

    @Test
    fun theHospitalBagIsRememberedTwiceUntilItIsReady() {
        val due = LocalDate.of(2026, 12, 1)
        val pregnancy = Profile(3, ProfileKind.PREGNANCY, "", null, null, due, null)
        fun keys(ready: Boolean) = (0L..300L).flatMap { MomentRules.forPregnancy(pregnancy, due.minusDays(280).plusDays(it), ready) }.map { it.key }.distinct()
        assertEquals(listOf("bag:3:32", "bag:3:36"), keys(ready = false))
        assertEquals(emptyList<String>(), keys(ready = true))
    }
}
