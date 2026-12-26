package ly.mahd.app.logic

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The day of the next visit to the doctor, kept apart from Android code so it can be unit tested. */
object DoctorVisit {
    /** Days until the visit: 0 = today. Null when none is planned, or it has passed. */
    fun daysUntil(visit: LocalDate?, today: LocalDate): Int? =
        visit?.takeIf { !it.isBefore(today) }?.let { ChronoUnit.DAYS.between(today, it).toInt() }

    /** Today or tomorrow: Home, the slip and a reminder speak of it. */
    fun isNear(visit: LocalDate?, today: LocalDate): Boolean = daysUntil(visit, today).let { it != null && it <= 1 }

    /** Within [URGENT_DAYS]: Home puts it first. */
    fun isUrgent(visit: LocalDate?, today: LocalDate): Boolean = daysUntil(visit, today).let { it != null && it <= URGENT_DAYS }

    /** What is this many days away or less comes first on Home, before the moon. */
    const val URGENT_DAYS = 3

    /** Names one visit of one profile, so its page opens by itself only once. */
    fun key(profileId: Long, visit: LocalDate): String = "$profileId:$visit"
}
