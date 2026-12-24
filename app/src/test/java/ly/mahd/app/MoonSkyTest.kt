package ly.mahd.app

import ly.mahd.app.logic.MoonSky
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class MoonSkyTest {
    /** Eclipses fix the moon's phase exactly: a lunar one happens at full moon, a solar one at new moon (Libya's time). */
    @Test
    fun eclipsesFallOnTheRightPhase() {
        val lunar = listOf(
            LocalDateTime.of(2022, 11, 8, 12, 59),
            LocalDateTime.of(2025, 3, 14, 8, 59),
            LocalDateTime.of(2025, 9, 7, 20, 12),
            LocalDateTime.of(2026, 3, 3, 13, 34),
        )
        lunar.forEach { assertEquals("full moon at $it", 180f, MoonSky.phase(it), 2f) }
        val solar = listOf(LocalDateTime.of(2024, 4, 8, 20, 17), LocalDateTime.of(2026, 8, 12, 19, 46))
        solar.forEach {
            val p = MoonSky.phase(it)
            assertTrue("new moon at $it, was $p", p < 2f || p > 358f)
        }
    }

    @Test
    fun fullMoonsAreFoundOnTheirDays() {
        val found = MoonSky.fullMoons(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31))
        assertEquals(listOf(LocalDate.of(2026, 3, 3)), found)
        // The first and last day count.
        val day = LocalDate.of(2025, 9, 7)
        assertEquals(listOf(day), MoonSky.fullMoons(day, day))
        // Nothing to look through (a birth date after today, when the phone's clock was wrong).
        assertTrue(MoonSky.fullMoons(day, day.minusDays(3)).isEmpty())
    }

    @Test
    fun fullMoonsComeAboutEvery29And30Days() {
        val found = MoonSky.fullMoons(LocalDate.of(2021, 1, 1), LocalDate.of(2027, 1, 1))
        assertEquals(74, found.size) // six years of 29.53 days
        found.zipWithNext().forEach { (a, b) ->
            val gap = b.toEpochDay() - a.toEpochDay()
            assertTrue("$a to $b is $gap days", gap in 29..30)
        }
    }

    @Test
    fun aProgressMoonIsLitByItsShare() {
        listOf(0f, 0.1f, 0.35f, 0.5f, 0.8f, 1f).forEach {
            assertEquals(it, MoonSky.litShare(MoonSky.phaseFor(it)), 0.001f)
        }
        assertEquals(180f, MoonSky.phaseFor(3f), 0.01f)
    }
}
