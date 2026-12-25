package ly.mahd.app

import ly.mahd.app.logic.MoonMonths
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.logic.PostpartumRules
import ly.mahd.app.logic.PregnancyMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs

/** One moon is one real month: a longer wait is counted in moons (owner, 2026-12-25). */
class MoonMonthsTest {
    private val due = LocalDate.of(2027, 2, 22)

    @Test
    fun aPregnancyIsNineMoons() {
        assertEquals(9f, MoonMonths.ofPregnancy(due, due), 0f)
        assertEquals(9f, MoonMonths.ofPregnancy(due, due.plusDays(12)), 0f) // a late baby
        // The last moon is not finished a few days before.
        assertEquals(8, MoonMonths.ofPregnancy(due, due.minusDays(3)).toInt())
        // Counted from conception, two weeks after the last period.
        val conception = PregnancyMath.lastPeriodFromDueDate(due).plusDays(14)
        assertEquals(0f, MoonMonths.ofPregnancy(due, conception.minusDays(10)), 0f)
        assertEquals(0f, MoonMonths.ofPregnancy(due, conception), 0f)
    }

    @Test
    fun everyMoonOfAPregnancyLasts29Or30Days() {
        val start = PregnancyMath.lastPeriodFromDueDate(due)
        val firstDays = (0L..280L).map { start.plusDays(it) }.groupBy { MoonMonths.ofPregnancy(due, it).toInt() }
        assertEquals((0..9).toSet(), firstDays.keys)
        (1..8).forEach { assertTrue("moon $it: ${firstDays.getValue(it).size} days", firstDays.getValue(it).size in 29..30) }
    }

    @Test
    fun onlyThePresentMoonIsPartlyColoured() {
        assertEquals(listOf(1f, 1f, 0.5f, 0f), (0..3).map { MoonMonths.share(2.5f, it) })
        assertEquals(1f, MoonMonths.share(9f, 8), 0f)
    }

    @Test
    fun aWaitIsShownAsOneNightOrCountedInMoons() {
        assertFalse(MoonMonths.isWithinOne(1)) // tomorrow's moon is tonight's
        assertTrue(MoonMonths.isWithinOne(2))
        assertTrue(MoonMonths.isWithinOne(29))
        assertFalse(MoonMonths.isWithinOne(30))
        assertEquals(listOf(1, 1, 2, 2, 5), listOf(30, 40, 50, 59, 147).map(MoonMonths::about))
    }

    /** What the page of الأربعين says: about the thirtieth night the moon is again as it was on the night of the birth. */
    @Test
    fun theBirthMoonReturnsAboutTheThirtiethNight() {
        (0L..364L step 13).forEach { offset ->
            val birth = LocalDate.of(2026, 1, 1).plusDays(offset)
            fun away(night: Int): Float = abs((MoonSky.evening(birth.plusDays(night - 1L)) - MoonSky.evening(birth) + 180f).mod(360f) - 180f)
            val back = (15..PostpartumRules.DAYS).minBy(::away)
            assertTrue("$birth: night $back", back in 29..32)
            assertTrue(away(back) < 12f)
        }
    }
}
