package ly.mahd.app.logic

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin

/**
 * The real moon, worked out offline: its phase on any evening and the nights it was full. The angle is how far the
 * moon has gone since the new moon: 0 new, 90 first half, 180 full, 270 last half (main terms of the lunar theory,
 * good to about a degree, i.e. a couple of hours). Drawing only: the Hijri calendar has its own source (LibyaCalendar).
 */
object MoonSky {
    const val FULL = 180f

    /** Libya keeps the same clock all year (UTC+2). */
    private val LIBYA = ZoneOffset.ofHours(2)
    private const val EVENING_HOUR = 20

    fun phase(at: LocalDateTime): Float {
        val days = at.toEpochSecond(LIBYA) / 86_400.0 - 10_957.5 // since noon UTC, 1 January 2000
        val t = days / 36_525
        val d = 297.8501921 + 445267.1114034 * t // the moon's mean distance from the sun
        val m = 357.5291092 + 35999.0502909 * t // the sun's anomaly
        val a = 134.9633964 + 477198.8675055 * t // the moon's anomaly
        val angle = d + 6.289 * sinDeg(a) - 2.1 * sinDeg(m) + 1.274 * sinDeg(2 * d - a) +
            0.658 * sinDeg(2 * d) + 0.214 * sinDeg(2 * a) + 0.11 * sinDeg(d)
        return angle.mod(360.0).toFloat()
    }

    /** The moon on the evening of [date]. */
    fun evening(date: LocalDate): Float = phase(date.atTime(EVENING_HOUR, 0))

    /** The days from [from] to [to] (both included) on which the moon became full, oldest first. */
    fun fullMoons(from: LocalDate, to: LocalDate): List<LocalDate> {
        val found = mutableListOf<LocalDate>()
        var day = from
        var start = phase(day.atStartOfDay())
        while (!day.isAfter(to)) {
            val end = phase(day.plusDays(1).atStartOfDay())
            if (start < FULL && end >= FULL) found += day
            start = end
            day = day.plusDays(1)
        }
        return found
    }

    /** How much of the disc is lit at [phase], 0..1. */
    fun litShare(phase: Float): Float = ((1 - cos(Math.toRadians(phase.toDouble()))) / 2).toFloat()

    /** The waxing phase whose lit part is exactly [share] of the disc: a moon that counts things done, never a wait. */
    fun phaseFor(share: Float): Float = Math.toDegrees(acos(1 - 2.0 * share.coerceIn(0f, 1f))).toFloat()

    private fun sinDeg(x: Double) = sin(Math.toRadians(x))
}
