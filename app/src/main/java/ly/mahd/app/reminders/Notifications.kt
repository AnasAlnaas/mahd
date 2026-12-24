package ly.mahd.app.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ly.mahd.app.MainActivity
import ly.mahd.app.R
import ly.mahd.app.util.AppLocale

/** The kinds of notifications, each with a switch of its own in the phone's settings too. */
enum class NotificationKind(val channel: String) {
    /** Vaccines, the mother's check-ups, a new week of pregnancy. */
    REMINDER("reminders"),
    /** A child's or a pregnancy's gentle moments. */
    MOMENT("moments"),
    /** Verses, hadith and science facts. */
    ADVICE("advice"),
}

object Notifications {

    /** Extras of the "open the app" intent: which profile and which tab the reminder is about. */
    const val EXTRA_PROFILE_ID = "ly.mahd.app.extra.PROFILE_ID"
    const val EXTRA_ROUTE = "ly.mahd.app.extra.ROUTE"

    fun createChannels(context: Context) {
        val res = AppLocale.wrap(context).resources
        fun channel(kind: NotificationKind, name: Int, about: Int) =
            NotificationChannel(kind.channel, res.getString(name), NotificationManager.IMPORTANCE_DEFAULT).apply { description = res.getString(about) }
        context.getSystemService(NotificationManager::class.java).createNotificationChannels(
            listOf(
                channel(NotificationKind.REMINDER, R.string.notification_channel_name, R.string.notification_channel_description),
                channel(NotificationKind.MOMENT, R.string.moments_switch, R.string.moments_channel_about),
                channel(NotificationKind.ADVICE, R.string.advice_channel_name, R.string.advice_channel_about),
            ),
        )
    }

    /** Opens this app's notification settings, where the mother can turn reminders on herself. */
    fun openSettings(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName),
        )
    }

    fun canPost(context: Context): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    /**
     * Shows [note] as a page of the notebook (see [NotebookNotePainter]); tapping it opens [route] for the profile [profileId].
     * Returns true if the notification was shown (false when notifications are blocked).
     */
    fun post(context: Context, kind: NotificationKind, key: String, note: NotebookNote, profileId: Long, route: String): Boolean {
        if (!canPost(context)) return false
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_PROFILE_ID, profileId)
            .putExtra(EXTRA_ROUTE, route)
        // One request code per reminder, so each notification keeps its own profile and tab.
        val open = PendingIntent.getActivity(
            context,
            key.hashCode(),
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // What a locked phone shows when it is set to hide sensitive notifications: no child's name and
        // no pregnancy week, which could reveal a pregnancy to anyone glancing at the phone.
        val lockScreenVersion = NotificationCompat.Builder(context, kind.channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(AppLocale.wrap(context).resources.getString(R.string.notify_private_title))
            .build()
        val notification = NotificationCompat.Builder(context, kind.channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(note.title)
            .setContentText(note.plainText)
            .drawn(context, note)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(lockScreenVersion)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(key.hashCode(), notification)
            true
        } catch (_: SecurityException) {
            // Permission was revoked between the check and the call; nothing to do.
            false
        }
    }

    /** Puts the drawn page inside the notification; if it cannot be drawn, the plain text is shown instead. */
    private fun NotificationCompat.Builder.drawn(context: Context, note: NotebookNote): NotificationCompat.Builder = try {
        val painter = NotebookNotePainter(context)
        val spoken = "${note.title}\n${note.plainText}"
        val closed = RemoteViews(context.packageName, R.layout.notification_closed).apply {
            setImageViewBitmap(R.id.note_strip, painter.strip(note))
            setInt(R.id.note_strip, "setBackgroundResource", painter.paper)
            setContentDescription(R.id.note_strip, spoken)
        }
        val open = RemoteViews(context.packageName, R.layout.notification_open).apply {
            setImageViewBitmap(R.id.note_page, painter.page(note))
            setContentDescription(R.id.note_page, spoken)
        }
        setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomContentView(closed)
            .setCustomBigContentView(open)
            .setColor(note.pencil(painter.book).stroke.toArgb())
    } catch (e: Exception) {
        Log.e("Mahd", "Notification could not be drawn", e)
        setStyle(NotificationCompat.BigTextStyle().bigText(note.plainText))
    }
}
