package ly.mahd.app.ui.screens

import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ly.mahd.app.BuildConfig
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.data.BackupFile
import ly.mahd.app.data.Parent
import ly.mahd.app.data.Profile
import ly.mahd.app.data.Repository
import ly.mahd.app.data.ThemeMode
import ly.mahd.app.logic.LibyaCalendar
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.reminders.Notifications
import ly.mahd.app.ui.Navigator
import ly.mahd.app.ui.ProfileMark
import ly.mahd.app.ui.Routes
import ly.mahd.app.ui.components.AppIcon
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.ButtonRow
import ly.mahd.app.ui.components.ConfirmSlip
import ly.mahd.app.ui.components.EntryEnd
import ly.mahd.app.ui.components.FramedEntry
import ly.mahd.app.ui.components.LocalParent
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.MarginEntry
import ly.mahd.app.ui.components.NotebookPage
import ly.mahd.app.ui.components.NotebookScreen
import ly.mahd.app.ui.components.PageHeading
import ly.mahd.app.ui.components.PenButton
import ly.mahd.app.ui.components.PenChoice
import ly.mahd.app.ui.components.Remark
import ly.mahd.app.ui.components.SectionTitle
import ly.mahd.app.ui.components.SmallMoon
import ly.mahd.app.ui.components.StageMoons
import ly.mahd.app.ui.components.SwitchEntry
import ly.mahd.app.ui.components.WideButton
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.components.fold
import ly.mahd.app.ui.components.rememberCanPostNotifications
import ly.mahd.app.ui.components.unfold
import ly.mahd.app.ui.profileName
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.util.Format

@Composable
fun SettingsScreen(app: MahdApp, nav: Navigator, profiles: List<Profile>) {
    val context = LocalContext.current
    val today = LocalToday.current
    val scope = rememberCoroutineScope()
    val reminders by app.prefs.remindersEnabled.collectAsState()
    val advice by app.prefs.adviceNotifications.collectAsState()
    val moments by app.prefs.momentNotifications.collectAsState()
    val facts by app.prefs.factNotifications.collectAsState()
    val themeMode by app.prefs.themeMode.collectAsState()
    val hijriOffset by app.prefs.hijriOffset.collectAsState()
    val canPost = rememberCanPostNotifications()
    var pendingRestore by remember { mutableStateOf<Repository.Snapshot?>(null) }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val ok = runCatching {
                val text = BackupFile.encode(app.repository.snapshot(), today)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                        ?: error("no stream")
                }
            }.isSuccess
            toast(context, if (ok) R.string.backup_saved else R.string.backup_failed)
        }
    }

    val pickBackup = rememberBackupPicker { snapshot -> pendingRestore = snapshot }

    NotebookScreen(stringResource(R.string.settings_title), onBack = nav::back) {
        NotebookPage {
            val ink = LocalNotebook.current.ink

            // ----- Profiles -----
            SectionTitle(stringResource(R.string.settings_profiles), blankBefore = false)
            profiles.forEach { p ->
                FramedEntry(
                    profileName(p),
                    onClick = { nav.push(Routes.edit(p.id)) },
                    hint = when {
                        p.isPregnancy && p.dueDate != null -> stringResource(R.string.due_on, Format.date(p.dueDate))
                        p.birthDate != null -> stringResource(R.string.born_on, Format.date(p.birthDate))
                        else -> null
                    },
                    end = EntryEnd.Word(stringResource(R.string.action_edit)),
                    mark = { ProfileMark(p) },
                )
            }
            ButtonRow {
                PenButton(stringResource(R.string.add_child), { nav.push(Routes.ADD_CHILD) }, Modifier.weight(1f), filled = false, icon = R.drawable.ic_add)
                PenButton(stringResource(R.string.add_pregnancy), { nav.push(Routes.ADD_PREGNANCY) }, Modifier.weight(1f), filled = false, icon = R.drawable.ic_add)
            }

            // ----- Reminders -----
            SectionTitle(stringResource(R.string.settings_reminders))
            SwitchEntry(stringResource(R.string.reminders_switch), null, reminders, app.prefs::setRemindersEnabled)
            AnimatedVisibility(visible = reminders && !canPost, enter = unfold(), exit = fold()) {
                Column {
                    Written(stringResource(R.string.notifications_blocked), color = LocalNotebook.current.red)
                    WideButton(stringResource(R.string.open_notification_settings), onClick = { Notifications.openSettings(context) })
                }
            }
            // These ride on the reminders' daily check, so they are off (and cannot be tapped) while it is off.
            SwitchEntry(
                stringResource(R.string.moments_switch),
                stringResource(R.string.moments_switch_hint),
                reminders && moments,
                app.prefs::setMomentNotifications,
                enabled = reminders,
            )
            SwitchEntry(
                stringResource(R.string.advice_switch),
                stringResource(R.string.advice_switch_hint),
                reminders && advice,
                app.prefs::setAdviceNotifications,
                enabled = reminders,
            )
            SwitchEntry(
                stringResource(R.string.facts_switch),
                stringResource(R.string.facts_switch_hint),
                reminders && facts,
                app.prefs::setFactNotifications,
                enabled = reminders,
            )
            Remark(stringResource(R.string.reminders_battery_hint))

            // ----- Appearance -----
            SectionTitle(stringResource(R.string.settings_appearance))
            val modes = ThemeMode.entries
            PenChoice(
                options = listOf(stringResource(R.string.theme_system), stringResource(R.string.theme_light), stringResource(R.string.theme_dark)),
                selected = modes.indexOf(themeMode),
                onSelect = { app.prefs.setThemeMode(modes[it]) },
            )
            Written(stringResource(R.string.theme_hint), style = NotebookType.small)

            // ----- Hijri date (Ramadan, the Eids) -----
            SectionTitle(stringResource(R.string.settings_hijri))
            val offsets = listOf(-1, 0, 1)
            val months = stringArrayResource(R.array.hijri_months)
            // Read with the current setting (the key makes it follow a change at once).
            val hijri = remember(today, hijriOffset) { LibyaCalendar.hijri(today) }
            hijri?.let {
                Written(
                    stringResource(
                        R.string.hijri_today,
                        stringResource(R.string.hijri_date, it.day.toString(), months[it.month - 1], it.year.toString()),
                    ),
                )
            }
            PenChoice(
                options = listOf(stringResource(R.string.hijri_minus), stringResource(R.string.hijri_none), stringResource(R.string.hijri_plus)),
                selected = offsets.indexOf(hijriOffset),
                onSelect = { app.prefs.setHijriOffset(offsets[it]) },
            )
            Written(stringResource(R.string.hijri_hint), style = NotebookType.small)

            // ----- Who uses the app -----
            SectionTitle(stringResource(R.string.settings_parent))
            val parents = listOf(Parent.MOTHER, Parent.FATHER)
            PenChoice(
                options = listOf(stringResource(R.string.role_mother_short), stringResource(R.string.role_father_short)),
                selected = parents.indexOf(LocalParent.current),
                // The screen restarts in the new voice and colours (MainActivity).
                onSelect = { app.prefs.setParent(parents[it]) },
            )
            Written(stringResource(R.string.settings_parent_hint), style = NotebookType.small)

            // ----- Backup -----
            SectionTitle(stringResource(R.string.settings_backup))
            Written(stringResource(R.string.backup_explain))
            WideButton(stringResource(R.string.backup_save), onClick = { saveLauncher.launch(backupFileName(today)) }, color = ink)
            WideButton(
                stringResource(R.string.backup_share),
                filled = false,
                onClick = { scope.launch { runOrToast(context, R.string.share_failed) { shareBackup(context, app, today) } } },
            )
            WideButton(stringResource(R.string.backup_restore), onClick = pickBackup, filled = false)
            Remark(stringResource(R.string.backup_photos_note))
            Remark(stringResource(R.string.backup_privacy))

            // ----- About -----
            SectionTitle(stringResource(R.string.settings_about))
            FramedEntry(
                stringResource(R.string.about_title),
                onClick = { nav.push(Routes.ABOUT) },
                hint = stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
                mark = { SmallMoon(MoonSky.FULL, LocalNotebook.current.sun) },
            )
            BlankLine()
            Disclaimer()
        }
    }

    pendingRestore?.let { snapshot ->
        ConfirmSlip(
            title = stringResource(R.string.restore_confirm_title),
            text = stringResource(R.string.restore_confirm_text, snapshot.profiles.size.toString()),
            confirmLabel = stringResource(R.string.restore_confirm_button),
            destructive = true,
            onConfirm = {
                scope.launch {
                    val ok = applyRestore(app, snapshot)
                    if (ok) nav.selectTab(Routes.HOME)
                    toast(context, if (ok) R.string.restore_done else R.string.restore_failed)
                }
            },
            onDismiss = { pendingRestore = null },
        )
    }
}

private fun toast(context: Context, message: Int) = showToast(context, message)

/** The name the mother sees for her backup file. (Inside, the file still says "app": "mahd" — see BackupFile.) */
private fun backupFileName(today: LocalDate) = "atwar-backup-$today.json"

/** Writes the backup to the app's cache and opens Android's share sheet (WhatsApp, Drive, email…). */
private suspend fun shareBackup(context: Context, app: MahdApp, today: LocalDate) {
    val file = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "backups").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        File(dir, backupFileName(today)).apply {
            writeText(BackupFile.encode(app.repository.snapshot(), today), Charsets.UTF_8)
        }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND)
        .setType("application/json")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, context.getString(R.string.backup_share)))
}

/** "This app does not replace the doctor": on the first page, and at the end of Settings and About. */
@Composable
fun Disclaimer() {
    MarginEntry(mark = { AppIcon(R.drawable.ic_info, null, Modifier.size(24.dp), tint = LocalNotebook.current.ink) }) {
        Written(stringResource(R.string.disclaimer_title), style = NotebookType.entry, color = LocalNotebook.current.ink)
        Written(stringResource(R.string.disclaimer_text))
    }
}

@Composable
fun AboutScreen(app: MahdApp, onBack: () -> Unit) {
    val content = app.content
    val reviewed = content.pregnancy.reviewed && content.milestones.reviewed && content.vaccines.reviewed
    NotebookScreen(stringResource(R.string.about_title), onBack) {
        NotebookPage(
            artHeight = 120.dp,
            art = { StageMoons(56.dp, Modifier.align(Alignment.Center)) },
        ) {
            PageHeading(stringResource(R.string.app_name))
            Written(stringResource(R.string.about_mission))
            Written(stringResource(R.string.about_name_meaning))
            Written(stringResource(R.string.version_label, BuildConfig.VERSION_NAME), style = NotebookType.small)
            AboutSection(stringResource(R.string.privacy_title), stringResource(R.string.privacy_text))
            AboutSection(stringResource(R.string.sources_title), stringResource(R.string.sources_text))
            AboutSection(
                stringResource(R.string.review_title),
                stringResource(if (reviewed) R.string.review_done else R.string.review_pending),
            )
            BlankLine()
            Disclaimer()
        }
    }
}

@Composable
private fun AboutSection(title: String, text: String) {
    SectionTitle(title)
    Written(text)
}
