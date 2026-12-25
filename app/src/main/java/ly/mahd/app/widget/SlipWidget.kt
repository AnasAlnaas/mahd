package ly.mahd.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.RemoteViews
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ly.mahd.app.MainActivity
import ly.mahd.app.R
import ly.mahd.app.app
import ly.mahd.app.data.ThemeMode
import ly.mahd.app.reminders.Notifications
import ly.mahd.app.ui.Routes
import ly.mahd.app.util.AppLocale
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * "قصاصة أطوار": a piece of the notebook on the phone's home screen, about the profile she is following. Built with
 * Android's own widgets, without a library. The home screen has none of the app's fonts, so the slip is a picture
 * ([SlipPainter]); its layout has a day and a night version, and the home screen itself shows the right one.
 */
class SlipWidget : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            // Midnight passed, or the clock was changed: the age and the days left are new.
            ACTION_NEW_DAY, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> redraw(context)
            else -> super.onReceive(context, intent)
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = redraw(context)

    /** She made it larger or smaller. */
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle?) = redraw(context)

    override fun onDisabled(context: Context) {
        context.getSystemService(AlarmManager::class.java)?.cancel(newDayIntent(context))
    }

    private fun redraw(context: Context) {
        val pending = goAsync()
        refresh(context) { pending.finish() }
    }

    companion object {
        private const val ACTION_NEW_DAY = "ly.mahd.app.SLIP_NEW_DAY"
        private const val TAG = "Mahd"
        private val oneAtATime = Mutex()

        /** True when a slip is on the home screen already. */
        fun isPlaced(context: Context): Boolean = ids(context).isNotEmpty()

        /** Whether this phone's home screen lets the app offer the slip itself. */
        fun canOffer(context: Context): Boolean =
            context.getSystemService(AppWidgetManager::class.java)?.isRequestPinAppWidgetSupported == true

        /** The phone asks her where to put the slip. */
        fun offer(context: Context) {
            context.getSystemService(AppWidgetManager::class.java)?.requestPinAppWidget(component(context), null, null)
        }

        /** Draws every slip again, off the main thread. Does nothing when there is none. */
        fun refresh(context: Context, onDone: () -> Unit = {}) {
            val app = context.app
            app.scope.launch(Dispatchers.IO) {
                try {
                    oneAtATime.withLock {
                        val ids = ids(app)
                        if (ids.isNotEmpty()) {
                            drawAll(app, ids)
                            scheduleNewDay(app)
                        }
                    }
                } catch (e: Exception) {
                    // A slip that could not be drawn keeps its last picture.
                    Log.e(TAG, "Slip could not be drawn", e)
                } finally {
                    onDone()
                }
            }
        }

        private fun drawAll(context: Context, ids: IntArray) {
            val app = context.app
            val manager = AppWidgetManager.getInstance(context)
            val texts = AppLocale.wrap(context)
            val profiles = app.repository.profilesNow()
            val profile = profiles.firstOrNull { it.id == app.prefs.selectedProfileId.value } ?: profiles.firstOrNull()
            val words = slipWords(app, texts.resources, profile, LocalDate.now())
            val open = openIntent(context, profile?.id)
            for (id in ids) {
                val o = manager.getAppWidgetOptions(id)
                fun size(key: String, usual: Int) = o.getInt(key).takeIf { it > 0 } ?: usual
                fun views(width: Int, height: Int) = RemoteViews(context.packageName, R.layout.slip).apply {
                    val mode = app.prefs.themeMode.value
                    fun picture(dark: Boolean) = SlipPainter(context, dark, width.toFloat(), height.toFloat()).draw(words)
                    val day = picture(dark = mode == ThemeMode.DARK)
                    setImageViewBitmap(R.id.slip_day, day)
                    setImageViewBitmap(R.id.slip_night, if (mode == ThemeMode.SYSTEM) picture(dark = true) else day)
                    setContentDescription(R.id.slip, words.spoken)
                    setOnClickPendingIntent(R.id.slip, open)
                }
                // Android gives the narrowest and lowest, the widest and tallest: upright and on its side.
                val upright = views(size(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 300), size(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 130))
                val onItsSide = views(size(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 300), size(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 130))
                manager.updateAppWidget(id, RemoteViews(onItsSide, upright))
            }
        }

        /** Opens Home for the profile on the slip. */
        private fun openIntent(context: Context, profileId: Long?): PendingIntent {
            val intent = Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (profileId != null) intent.putExtra(Notifications.EXTRA_PROFILE_ID, profileId).putExtra(Notifications.EXTRA_ROUTE, Routes.HOME)
            return PendingIntent.getActivity(context, "slip".hashCode(), intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }

        /** Just after midnight, without waking a sleeping phone: the slip is drawn when it is next used. */
        private fun scheduleNewDay(context: Context) {
            val at = LocalDate.now().plusDays(1).atTime(LocalTime.of(0, 1)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            context.getSystemService(AlarmManager::class.java)?.set(AlarmManager.RTC, at, newDayIntent(context))
        }

        private fun newDayIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, SlipWidget::class.java).setAction(ACTION_NEW_DAY),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        private fun component(context: Context) = ComponentName(context, SlipWidget::class.java)

        private fun ids(context: Context): IntArray =
            context.getSystemService(AppWidgetManager::class.java)?.getAppWidgetIds(component(context)) ?: IntArray(0)
    }
}
