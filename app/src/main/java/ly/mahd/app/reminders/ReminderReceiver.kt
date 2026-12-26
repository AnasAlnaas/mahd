package ly.mahd.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.util.Log
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.app
import ly.mahd.app.content.AdviceKind
import ly.mahd.app.content.fatherStage
import ly.mahd.app.data.Parent
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.AdviceRules
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.logic.Holiday
import ly.mahd.app.logic.LibyaCalendar
import ly.mahd.app.logic.Moment
import ly.mahd.app.logic.DoctorVisit
import ly.mahd.app.logic.MomentKind
import ly.mahd.app.logic.MomentRules
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.logic.Occasion
import ly.mahd.app.logic.PostpartumRules
import ly.mahd.app.logic.PregnancyMath
import ly.mahd.app.logic.ReminderRules
import ly.mahd.app.logic.VaccinePlanner
import ly.mahd.app.ui.Routes
import ly.mahd.app.ui.screens.visitTitle
import ly.mahd.app.util.AppLocale
import ly.mahd.app.util.Format
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import kotlin.concurrent.thread

/**
 * Runs once a day: vaccine reminders, the mother's postnatal check-ups, "a new pregnancy week has started", at most one
 * of the gentle moments (see [MomentRules]), twice a week a verse or hadith and once a week a science fact.
 */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        thread(name = "daily-reminders") {
            try {
                runChecksSafely(context)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "Mahd"
        private val lock = Any()

        /**
         * Called when the app is opened: runs the daily check in the background if it has not run today.
         * The alarm can come hours late, or not at all when the phone's battery saver stops it.
         */
        fun runIfDue(context: Context) {
            val prefs = context.app.prefs
            if (!prefs.remindersEnabled.value || !ReminderRules.isCheckDue(prefs.lastCheckDate, LocalDateTime.now())) return
            thread(name = "reminders-catch-up") { runChecksSafely(context) }
        }

        /** A failing check must not crash the app in the background; it simply runs again next time. */
        private fun runChecksSafely(context: Context) {
            try {
                runChecks(context)
            } catch (e: Exception) {
                Log.e(TAG, "Daily reminder check failed", e)
            }
        }

        fun runChecks(context: Context, today: LocalDate = LocalDate.now()) {
            // The alarm and the app may both start a check; one at a time, so no reminder is sent twice.
            synchronized(lock) {
                val app = context.app
                if (!app.prefs.remindersEnabled.value) return
                val res = AppLocale.wrap(context).resources
                val profiles = app.repository.profilesNow()
                var sent = false
                for (profile in profiles) {
                    // One profile with bad data must not stop the reminders of the others.
                    try {
                        if (checkProfile(context, res, profile, today)) sent = true
                    } catch (e: Exception) {
                        Log.e(TAG, "Reminder check failed for profile ${profile.id}", e)
                    }
                }
                try {
                    if (sendAdvice(context, res, profiles, today)) sent = true
                } catch (e: Exception) {
                    Log.e(TAG, "Advice notification failed", e)
                }
                try {
                    sendMoment(context, res, profiles, today, busy = sent)
                } catch (e: Exception) {
                    Log.e(TAG, "Moment notification failed", e)
                }
                app.prefs.lastCheckDate = today
            }
        }

        /**
         * Twice a week, and on the first day of Ramadan and of each Eid (with a greeting as the title), a verse or
         * hadith for the profile she is following, from the same rotation as Home (season, occasion, family).
         * On [AdviceRules.FACT_DAY] a science fact, with a switch of its own.
         * Missed days are not caught up: unlike a vaccine reminder, nothing is lost if one is skipped.
         * Returns true if one was sent today.
         */
        private fun sendAdvice(context: Context, res: Resources, profiles: List<Profile>, today: LocalDate): Boolean {
            val app = context.app
            val islamic = app.prefs.adviceNotifications.value && AdviceRules.isNotificationDay(today)
            val fact = !islamic && app.prefs.factNotifications.value && today.dayOfWeek == AdviceRules.FACT_DAY && app.content.advice.factsReviewed
            if (!islamic && !fact) return false
            val key = "advice:$today"
            if (app.prefs.wasNotified(key)) return true
            val profile = profiles.firstOrNull { it.id == app.prefs.selectedProfileId.value } ?: profiles.firstOrNull() ?: return false
            // Each switch promises one kind only: a verse or hadith, or a fact.
            val items = app.content.advice.items.filter { (it.kind == AdviceKind.FACT) == fact }
            val item = AdviceRules.forDay(items, profile, today, app.prefs.parent.value ?: Parent.MOTHER, profiles) ?: return false
            val title = if (fact) res.getString(R.string.advice_title_fact) else when (LibyaCalendar.greeting(today)) {
                Occasion.RAMADAN -> res.getString(R.string.advice_reason_ramadan)
                Occasion.EID_FITR -> res.getString(R.string.advice_reason_eid_fitr)
                Occasion.EID_ADHA -> res.getString(R.string.advice_reason_eid_adha)
                else -> res.getString(if (item.kind == AdviceKind.QURAN) R.string.advice_title_quran else R.string.advice_title_hadith)
            }
            // Beside the verses and hadith, the real moon of tonight.
            val note = NotebookNote(title, item.displayText, item.source, sky = if (fact) null else MoonSky.evening(today)) { if (fact) it.teal else it.gold }
            return send(context, NotificationKind.ADVICE, key, note, profile.id, Routes.HOME)
        }

        /** Shows a notification and remembers it; one that could not be shown (blocked) is tried again another day. */
        private fun send(context: Context, kind: NotificationKind, key: String, note: NotebookNote, profileId: Long, route: String): Boolean {
            val shown = Notifications.post(context, kind, key, note, profileId, route)
            if (shown) context.app.prefs.markNotified(key)
            return shown
        }

        /** At most one gentle moment a day, from all the profiles; on a [busy] day only one that cannot wait. */
        private fun sendMoment(context: Context, res: Resources, profiles: List<Profile>, today: LocalDate, busy: Boolean) {
            val app = context.app
            if (!app.prefs.momentNotifications.value) return
            val skillAges = app.content.milestones.groups.map { it.months }
            val moments = profiles.flatMap { p ->
                if (p.isPregnancy) {
                    val packed = app.prefs.hospitalBag.value[p.id].orEmpty()
                    MomentRules.forPregnancy(p, today, bagReady = app.content.hospitalBag.allIds.all { it in packed })
                } else {
                    MomentRules.forChild(p, today, skillAges, app.repository.growthNow(p.id).lastOrNull()?.date, app.repository.photosNow(p.id).lastOrNull()?.date)
                }
            }
            val moment = MomentRules.pick(moments, busy, app.prefs::wasNotified) ?: return
            val (note, route) = describe(app, res, moment, today)
            send(context, NotificationKind.MOMENT, moment.key, note, moment.profile.id, route)
        }

        /** The words and the moon of a moment, and the page it opens. */
        private fun describe(app: MahdApp, res: Resources, moment: Moment, today: LocalDate): Pair<NotebookNote, String> {
            val profile = moment.profile
            val name = profile.name.ifBlank { res.getString(R.string.default_child_name) }
            val birth = profile.birthDate ?: today
            fun moonsSinceBirth(): String {
                val count = MoonSky.fullMoons(birth.plusDays(1), today).size
                return res.getQuantityString(R.plurals.full_moons_since_birth, count, count.toString())
            }
            return when (moment.kind) {
                MomentKind.FORTY_DAYS ->
                    NotebookNote(res.getString(R.string.moment_forty_title), res.getString(R.string.moment_forty_text)) { it.violet } to Routes.POSTPARTUM
                MomentKind.SKILLS -> {
                    val group = app.content.milestones.groups.first { it.months == moment.value }
                    val text = res.getString(R.string.moment_skills_text, group.title)
                    NotebookNote(res.getString(R.string.moment_skills_title, name), text) { it.gold } to Routes.MILESTONES
                }
                MomentKind.FIRST_FOODS ->
                    NotebookNote(res.getString(R.string.moment_foods_title), res.getString(R.string.moment_foods_text, name)) { it.teal } to Routes.CHILD_FOODS
                MomentKind.AGE -> {
                    val age = Format.age(res, Period.ofMonths(moment.value).normalized())
                    val text = res.getString(R.string.moment_age_text, age, moonsSinceBirth())
                    // A whole moon: another whole month.
                    NotebookNote(res.getString(R.string.moment_age_title, name), text) { it.gold } to Routes.HOME
                }
                MomentKind.HOSPITAL_BAG -> {
                    val all = app.content.hospitalBag.allIds
                    val packed = all.count { it in app.prefs.hospitalBag.value[profile.id].orEmpty() }
                    val left = Format.days(res, PregnancyMath.daysUntilDue(profile.dueDate ?: today, today))
                    val text = res.getString(R.string.moment_bag_text, left, res.getString(R.string.bag_progress, packed.toString(), all.size.toString()))
                    NotebookNote(res.getString(R.string.bag_title), text) { it.violet } to Routes.HOSPITAL_BAG
                }
                MomentKind.FULL_MOON ->
                    NotebookNote(res.getString(R.string.moment_moon_title), res.getString(R.string.moment_moon_text, name)) { it.sun } to Routes.PHOTOS
                MomentKind.MEASURE -> {
                    val last = app.repository.growthNow(profile.id).lastOrNull()?.date
                    val text = if (last == null) res.getString(R.string.moment_measure_first)
                    else res.getString(R.string.moment_measure_text, Format.months(res, ChildAge.period(last, today).toTotalMonths().toInt().coerceAtLeast(1)))
                    NotebookNote(res.getString(R.string.moment_measure_title, name), text) { it.teal } to Routes.GROWTH
                }
            }
        }

        /**
         * A word on the day she would go: the due date if it is still ahead, otherwise today. A public holiday
         * (the centre may be closed) or Ramadan (opening hours often change). Empty on an ordinary day.
         */
        private fun vaccineDayNote(res: Resources, today: LocalDate, daysUntilDue: Int): String {
            val day = if (daysUntilDue > 0) today.plusDays(daysUntilDue.toLong()) else today
            val holiday = LibyaCalendar.holiday(day)
            return when {
                holiday != null -> " " + res.getString(
                    if (daysUntilDue > 0) R.string.notify_vaccine_holiday_due else R.string.notify_vaccine_holiday_today,
                    res.getString(holidayName(holiday)),
                )
                LibyaCalendar.isRamadan(day) -> " " + res.getString(R.string.notify_vaccine_ramadan)
                else -> ""
            }
        }

        private fun holidayName(holiday: Holiday): Int = when (holiday) {
            Holiday.EID_FITR -> R.string.holiday_eid_fitr
            Holiday.ARAFAH -> R.string.holiday_arafah
            Holiday.EID_ADHA -> R.string.holiday_eid_adha
            Holiday.MAWLID -> R.string.holiday_mawlid
            Holiday.HIJRI_NEW_YEAR -> R.string.holiday_hijri_new_year
            Holiday.REVOLUTION -> R.string.holiday_revolution
            Holiday.LABOUR -> R.string.holiday_labour
            Holiday.MARTYRS -> R.string.holiday_martyrs
            Holiday.LIBERATION -> R.string.holiday_liberation
            Holiday.INDEPENDENCE -> R.string.holiday_independence
        }

        /** A new week of pregnancy: how big the baby is now; for the father, how to help when a new stage begins. */
        private fun weekNote(app: MahdApp, res: Resources, week: Int, today: LocalDate): NotebookNote {
            val size = res.getString(R.string.baby_size_now, app.content.pregnancy.week(week).size)
            val stage = app.content.pregnancy.fatherStage(week)?.takeIf { it.fromWeek == week && app.prefs.parent.value == Parent.FATHER }
            val third = PregnancyMath.trimester(week)
            val title = if (third > PregnancyMath.trimester(week - 1)) {
                res.getString(R.string.notify_new_third_title, week.toString(), res.getString(if (third == 2) R.string.trimester_short_2 else R.string.trimester_last))
            } else {
                res.getString(R.string.notify_new_week_title, week.toString())
            }
            val text = "$size. ${stage?.support ?: res.getString(R.string.notify_new_week_text)}"
            return NotebookNote(title, text, sky = MoonSky.evening(today)) { it.sun }
        }

        /** Everything about [profile] that has its own day. Returns true if something was sent today. */
        private fun checkProfile(context: Context, res: Resources, profile: Profile, today: LocalDate): Boolean {
            val app = context.app
            val prefs = app.prefs
            var sent = false

            // A visit to the doctor: the day before, and on its day.
            val page = app.repository.doctorPageNow(profile.id)
            val visitIn = DoctorVisit.daysUntil(page.visit, today)
            if (visitIn != null && visitIn <= 1) {
                val key = "visit:${DoctorVisit.key(profile.id, today.plusDays(visitIn.toLong()))}:$visitIn"
                val open = page.open.size
                val text = if (open == 0) res.getString(R.string.notify_visit_none)
                else res.getString(R.string.notify_visit_questions, res.getQuantityString(R.plurals.questions, open, open.toString()))
                if (!prefs.wasNotified(key)) {
                    val note = NotebookNote(visitTitle(res, profile, visitIn), text) { it.violet }
                    if (send(context, NotificationKind.REMINDER, key, note, profile.id, Routes.QUESTIONS)) sent = true
                }
            }

            if (profile.isPregnancy && profile.dueDate != null) {
                val week = PregnancyMath.gestationalAge(profile.dueDate, today).weeks
                val last = prefs.lastNotifiedWeek(profile.id)
                if (last in 0 until week && week in 4..42) {
                    val note = weekNote(app, res, week, today)
                    if (Notifications.post(context, NotificationKind.REMINDER, "week:${profile.id}:$week", note, profile.id, Routes.PREGNANCY)) sent = true
                }
                if (last != week) prefs.setLastNotifiedWeek(profile.id, week)
            }

            val birth = profile.birthDate
            if (profile.isChild && birth != null) {
                val given = app.repository.dosesNow(profile.id)
                val skipped = app.repository.skippedDosesNow(profile.id)
                val plans = VaccinePlanner.plan(app.content.vaccines, birth, given, today, skipped)
                for (plan in plans) {
                    if (plan.isComplete) continue
                    val d = plan.daysUntilDue
                    // One reminder per threshold, even if the check ran a day or two late.
                    val threshold = ReminderRules.vaccineThreshold(d) ?: continue
                    val key = "vaccine:${profile.id}:${plan.visit.id}:$threshold"
                    if (prefs.wasNotified(key)) continue
                    val title = res.getString(R.string.notify_vaccine_title, profile.name)
                    val text = when {
                        d > 0 -> res.getString(R.string.notify_vaccine_soon, plan.visit.title, Format.days(res, d))
                        d == 0 -> res.getString(R.string.notify_vaccine_today, plan.visit.title)
                        else -> res.getString(R.string.notify_vaccine_late, plan.visit.title, Format.days(res, -d))
                    } + vaccineDayNote(res, today, d)
                    // Only mark as sent if it was really shown, so a reminder is not lost
                    // when notifications are blocked and later allowed.
                    val note = NotebookNote(title, text) { it.rose }
                    // On the day itself, the page of that visit.
                    val route = if (d <= 0 && VaccinePlanner.visitOfTheDay(plans) == plan) Routes.visitDay(plan.visit.id) else Routes.VACCINES
                    if (send(context, NotificationKind.REMINDER, key, note, profile.id, route)) sent = true
                }

                // The mother's postnatal check-ups (WHO): one reminder each, keyed by the birth date so twins share it.
                val checkup = PostpartumRules.checkupDue(app.content.postpartum.checkups, PostpartumRules.day(birth, today))
                if (checkup != null) {
                    val key = "postnatal:$birth:${checkup.id}"
                    if (!prefs.wasNotified(key)) {
                        val text = res.getString(R.string.notify_checkup_text, checkup.text)
                        val note = NotebookNote(checkup.title, text, sky = MoonSky.evening(today)) { it.violet }
                        if (send(context, NotificationKind.REMINDER, key, note, profile.id, Routes.POSTPARTUM)) sent = true
                    }
                }
            }
            return sent
        }
    }
}

/** Sets the daily alarm again after the phone restarts or the app is updated. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        ReminderScheduler.schedule(context)
    }
}
