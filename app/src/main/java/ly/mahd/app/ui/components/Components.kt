package ly.mahd.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import ly.mahd.app.R
import ly.mahd.app.data.Parent
import ly.mahd.app.reminders.Notifications

/** Today's date. Provided by MainActivity and refreshed whenever the app comes back to the screen. */
val LocalToday = compositionLocalOf<LocalDate> { LocalDate.now() }

/**
 * Goes up each time the app comes back to the screen (provided by MainActivity), so anything the mother
 * may have changed in the phone's settings meanwhile, such as notifications, is checked again.
 */
val LocalResumeCount = compositionLocalOf { 0 }

/** Who uses the app: the mother or the father. Chosen once; the screen restarts when it changes (MainActivity). */
val LocalParent = staticCompositionLocalOf { Parent.MOTHER }

/** Whether reminders can be shown right now; checked again whenever the app comes back to the screen. */
@Composable
fun rememberCanPostNotifications(): Boolean {
    val context = LocalContext.current
    val resumes = LocalResumeCount.current
    return remember(resumes) { Notifications.canPost(context) }
}

@Composable
fun AppIcon(@DrawableRes id: Int, contentDescription: String?, modifier: Modifier = Modifier, tint: Color = Color.Unspecified) {
    if (tint == Color.Unspecified) {
        Icon(painterResource(id), contentDescription, modifier)
    } else {
        Icon(painterResource(id), contentDescription, modifier, tint = tint)
    }
}

// ---------- Dates ----------

private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toLocalDateUtc(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

/** A calendar popup limited to [min]..[max]. */
@Composable
fun DatePickerPopup(
    initial: LocalDate?,
    min: LocalDate,
    max: LocalDate,
    onDismiss: () -> Unit,
    onPick: (LocalDate) -> Unit,
) {
    // A birth date "in the future" (entered while the phone's clock was wrong) would leave no valid range,
    // and the calendar does not accept an empty one.
    val end = if (max.isBefore(min)) min else max
    val selectable = remember(min, end) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val d = utcTimeMillis.toLocalDateUtc()
                return !d.isBefore(min) && !d.isAfter(end)
            }

            override fun isSelectableYear(year: Int): Boolean = year in min.year..end.year
        }
    }
    val start = initial?.clamp(min, end)
    val state = rememberDatePickerState(
        initialSelectedDateMillis = start?.toUtcMillis(),
        initialDisplayedMonthMillis = (start ?: LocalDate.now().clamp(min, end)).toUtcMillis(),
        yearRange = min.year..end.year,
        selectableDates = selectable,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            PenButton(
                stringResource(R.string.action_ok),
                onClick = {
                    state.selectedDateMillis?.let { onPick(it.toLocalDateUtc()) }
                    onDismiss()
                },
                Modifier.padding(start = 8.dp, end = 10.dp, bottom = 8.dp),
                enabled = state.selectedDateMillis != null,
            )
        },
        dismissButton = { PenButton(stringResource(R.string.action_cancel), onDismiss, Modifier.padding(bottom = 8.dp), filled = false) },
    ) {
        DatePicker(state = state)
    }
}

/** Keeps a date inside [min]..[max]. (Kotlin's coerceIn does not work directly on LocalDate.) */
fun LocalDate.clamp(min: LocalDate, max: LocalDate): LocalDate = when {
    isBefore(min) -> min
    isAfter(max) -> max
    else -> this
}
