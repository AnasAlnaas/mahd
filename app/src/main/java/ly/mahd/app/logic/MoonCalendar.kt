package ly.mahd.app.logic

import java.time.LocalDate

/** The days Muslims wait for, by the first day of each. */
enum class IslamicDay { NEW_YEAR, MAWLID, RAMADAN, EID_FITR, ARAFAH, EID_ADHA }

/**
 * One moon as a month of 29 or 30 days, from crescent to crescent: the Hijri month as the app counts it (with the
 * correction from Settings), or the real moon's own when the phone cannot tell Hijri dates.
 */
class MoonMonth(val days: List<LocalDate>, /** The Hijri month's number and year. */ val hijri: Pair<Int, Int>?) {
    val first: LocalDate get() = days.first()
    val last: LocalDate get() = days.last()
}

object MoonCalendar {
    fun monthOf(date: LocalDate): MoonMonth {
        val h = LibyaCalendar.hijri(date)
        val first = if (h != null) date.minusDays(h.day - 1L) else newMoon(date, -1)
        val after = first.plusDays(29)
        val long = if (h != null) LibyaCalendar.hijri(after)?.day == 30 else newMoon(first.plusDays(1), 1).isAfter(after)
        return MoonMonth(List(if (long) 30 else 29) { first.plusDays(it.toLong()) }, h?.let { it.month to it.year })
    }

    /** The month [moons] after (or before) the one [date] is in. */
    fun monthFrom(date: LocalDate, moons: Int): MoonMonth {
        var month = monthOf(date)
        repeat(moons.coerceAtLeast(0)) { month = monthOf(month.last.plusDays(1)) }
        repeat((-moons).coerceAtLeast(0)) { month = monthOf(month.first.minusDays(1)) }
        return month
    }

    /** The nearest evening from [date] on, going by [step] days, on which a new moon has begun. */
    private fun newMoon(date: LocalDate, step: Long): LocalDate {
        var day = date
        while (MoonSky.evening(day) >= MoonSky.evening(day.minusDays(1))) day = day.plusDays(step)
        return day
    }

    fun islamicDay(date: LocalDate): IslamicDay? {
        val h = LibyaCalendar.hijri(date) ?: return null
        return when (h.month to h.day) {
            1 to 1 -> IslamicDay.NEW_YEAR
            3 to 12 -> IslamicDay.MAWLID
            9 to 1 -> IslamicDay.RAMADAN
            10 to 1 -> IslamicDay.EID_FITR
            12 to 9 -> IslamicDay.ARAFAH
            12 to 10 -> IslamicDay.EID_ADHA
            else -> null
        }
    }
}
