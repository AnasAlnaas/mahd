package ly.mahd.app.logic

import ly.mahd.app.data.Profile
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** The small events of a child's or a pregnancy's life that get a message of their own (unlike vaccines, none is urgent). */
enum class MomentKind {
    /** The mother's forty days are over. */
    FORTY_DAYS,
    /** The list of skills of a new age has opened. */
    SKILLS,
    /** Six months old: the first foods. */
    FIRST_FOODS,
    /** Another month (after two years, another half year) of the child's life. */
    AGE,
    /** The hospital bag is not ready yet. */
    HOSPITAL_BAG,
    /** The moon is full tonight: a new photo for the album. */
    FULL_MOON,
    /** A long time without a measurement. */
    MEASURE,
}

/**
 * Something to tell about [profile]. [key] = sent only once. [value]: the skills' age or the age in months, otherwise 0.
 * [lastChance]: tomorrow it would be too late to tell it.
 */
data class Moment(val kind: MomentKind, val profile: Profile, val key: String, val value: Int = 0, val lastChance: Boolean = false)

/**
 * When the gentle notifications are sent, kept apart from Android code so it can be unit tested. The parents should not
 * be called to the phone many times a day (the owner's wish), so [pick] sends one moment a day at most.
 */
object MomentRules {
    /** A moment waits up to this many days for a quiet day. */
    private const val WINDOW_DAYS = 5L

    /** The skills page already tells the age, so a month this close to a new list of skills has no message of its own. */
    private const val NEAR_DAYS = 7L

    /** Every month until two years, then every half year until four (where the skills end). */
    private val AGES = (1..24) + listOf(30, 36, 42, 48)
    private const val FOODS_MONTHS = 6

    /** The album's reminder skips a child photographed this recently, or born this recently. */
    private const val PHOTO_DAYS = 10L
    private const val LAST_MONTH = 60

    /** First and second reminder of a hospital bag that is not ready. */
    private val BAG_WEEKS = listOf(32, 36)

    /** Days without a measurement before a reminder: babies change faster. Null = too old for the growth page. */
    fun measureAfterDays(months: Double): Long? = when {
        months < 12 -> 60
        months < 24 -> 91
        months < LAST_MONTH -> 182
        else -> null
    }

    /** True when the skills of [age] months are shown on [day] (corrected age for a premature baby), as on the skills page. */
    private fun skillsShown(profile: Profile, birth: LocalDate, age: Int, day: LocalDate): Boolean =
        !day.isBefore(birth) && ChildAge.referenceMonths(birth, profile.weeksAtBirth, day) + 0.01 >= age

    /** What can be told about a child today, the most important first. [skillAges]: the ages of the skill lists. */
    fun forChild(profile: Profile, today: LocalDate, skillAges: List<Int>, lastMeasured: LocalDate?, lastPhoto: LocalDate?): List<Moment> {
        val birth = profile.birthDate ?: return emptyList()
        if (today.isBefore(birth)) return emptyList()
        val months = ChildAge.months(birth, today)
        return buildList {
            fun add(kind: MomentKind, from: LocalDate, key: String, value: Int = 0) {
                val to = from.plusDays(WINDOW_DAYS - 1)
                if (today in from..to) add(Moment(kind, profile, key, value, lastChance = today == to))
            }
            // Keyed by the birth date, so twins share it.
            add(MomentKind.FORTY_DAYS, birth.plusDays(PostpartumRules.DAYS.toLong()), "forty:$birth")
            fun shown(age: Int, day: LocalDate) = skillsShown(profile, birth, age, day)
            skillAges.forEach { age ->
                if (shown(age, today) && !shown(age, today.minusDays(WINDOW_DAYS))) {
                    val last = shown(age, today.minusDays(WINDOW_DAYS - 1))
                    add(Moment(MomentKind.SKILLS, profile, "skills:${profile.id}:$age", age, lastChance = last))
                }
            }
            // A premature baby starts when the doctor says so.
            if (!profile.isPremature) add(MomentKind.FIRST_FOODS, birth.plusMonths(FOODS_MONTHS.toLong()), "foods:${profile.id}")
            AGES.forEach { age ->
                val day = birth.plusMonths(age.toLong())
                val near = skillAges.any { shown(it, day.plusDays(NEAR_DAYS)) && !shown(it, day.minusDays(NEAR_DAYS + 1)) }
                if (!near) add(MomentKind.AGE, day, "age:${profile.id}:$age", age)
            }
            // One message for all the children: it is the same moon.
            if (months < LAST_MONTH && !birth.isAfter(today.minusDays(PHOTO_DAYS)) &&
                (lastPhoto == null || !lastPhoto.isAfter(today.minusDays(PHOTO_DAYS))) &&
                MoonSky.fullMoons(today, today).isNotEmpty()
            ) {
                add(Moment(MomentKind.FULL_MOON, profile, "full_moon:$today", lastChance = true))
            }
            val since = lastMeasured ?: birth
            val after = measureAfterDays(months)
            if (after != null && ChronoUnit.DAYS.between(since, today) >= after) add(Moment(MomentKind.MEASURE, profile, "measure:${profile.id}:$since"))
        }
    }

    /** What can be told about a pregnancy today. */
    fun forPregnancy(profile: Profile, today: LocalDate, bagReady: Boolean): List<Moment> {
        val due = profile.dueDate ?: return emptyList()
        val weeks = PregnancyMath.gestationalAge(due, today).weeks
        val stage = BAG_WEEKS.lastOrNull { weeks >= it } ?: return emptyList()
        return if (bagReady || weeks >= PregnancyMath.TERM_WEEKS) emptyList() else listOf(Moment(MomentKind.HOSPITAL_BAG, profile, "bag:${profile.id}:$stage"))
    }

    /**
     * The one moment to tell today, out of all the profiles' [moments]; null for none. On a [busy] day (a vaccine, a
     * new week, a verse…) only one that cannot wait is told. [alreadySent] = its key was used before.
     */
    fun pick(moments: List<Moment>, busy: Boolean, alreadySent: (String) -> Boolean): Moment? =
        moments.filter { (!busy || it.lastChance) && !alreadySent(it.key) }
            .minWithOrNull(compareBy<Moment> { !it.lastChance }.thenBy { it.kind })
}
