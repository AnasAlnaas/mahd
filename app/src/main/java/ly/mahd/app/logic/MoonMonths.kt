package ly.mahd.app.logic

import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Longer waits, counted in moons. One moon is always one real month of 29 or 30 days (owner, 2026-12-25): a wait that is
 * longer is a row of moons, never one moon filled more slowly.
 */
object MoonMonths {
    /** From one new moon to the next, in days. */
    const val DAYS = 29.530588

    /** From conception (two weeks after the last period) to the due date there are 266 days: nine moons. */
    const val PREGNANCY = 9
    private const val BEFORE_CONCEPTION = 14

    /** How many of the pregnancy's [PREGNANCY] moons have passed on day [on], the present one in part: 6.4 = six, and 0.4 of the seventh. */
    fun ofPregnancy(dueDate: LocalDate, on: LocalDate): Float {
        val days = PregnancyMath.gestationalAge(dueDate, on).totalDays - BEFORE_CONCEPTION
        return (days / DAYS).toFloat().coerceIn(0f, PREGNANCY.toFloat())
    }

    /** How much of moon number [index] (from 0) has passed when [passed] moons have. */
    fun share(passed: Float, index: Int): Float = (passed - index).coerceIn(0f, 1f)

    /** A wait short enough to show the moon of its last night: before the moon looks the same again. */
    fun isWithinOne(days: Int): Boolean = days in 2..29

    /** About how many moons a longer wait of [days] is. */
    fun about(days: Int): Int = (days / DAYS).roundToInt()
}
