package ly.mahd.app.util

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import ly.mahd.app.data.Prefs
import java.time.LocalDate

/**
 * Google Play's in-app update prompt (flexible: the download runs while the app is used). Only for copies installed
 * from Play; Aptoide and other copies are left alone. Play's own sheet is shown at most every [DAYS_BETWEEN_PROMPTS]
 * days; once the update is downloaded, [ready] turns true and the app offers to restart (which installs it).
 * Everything goes through the Play Store app, so the app itself needs no internet permission.
 */
class AppUpdates(private val activity: ComponentActivity, private val prefs: Prefs) {
    val ready = mutableStateOf(false)

    private val enabled = installedFromPlay()
    private val manager by lazy { AppUpdateManagerFactory.create(activity) }
    private val listener = InstallStateUpdatedListener { state ->
        if (state.installStatus() == InstallStatus.DOWNLOADED) ready.value = true
    }

    /** On a fresh start: ask about a new version (at most every few days). */
    fun checkForUpdate() {
        if (!enabled) return
        runCatching {
            manager.registerListener(listener)
            manager.appUpdateInfo.addOnSuccessListener { info ->
                val today = LocalDate.now()
                val last = prefs.updatePromptDate
                val due = last == null || !last.plusDays(DAYS_BETWEEN_PROMPTS).isAfter(today)
                when {
                    info.installStatus() == InstallStatus.DOWNLOADED -> ready.value = true
                    due && info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
                        info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> {
                        prefs.updatePromptDate = today
                        manager.startUpdateFlow(info, activity, AppUpdateOptions.defaultOptions(AppUpdateType.FLEXIBLE))
                    }
                }
            }
        }
    }

    /** Back on screen: an update downloaded meanwhile is offered again. */
    fun onResume() {
        if (!enabled) return
        runCatching {
            manager.appUpdateInfo.addOnSuccessListener { info ->
                if (info.installStatus() == InstallStatus.DOWNLOADED) ready.value = true
            }
        }
    }

    /** Installs the downloaded update (Play restarts the app). */
    fun restart() {
        ready.value = false
        runCatching { manager.completeUpdate() }
    }

    fun later() {
        ready.value = false
    }

    fun onDestroy() {
        if (enabled) runCatching { manager.unregisterListener(listener) }
    }

    private fun installedFromPlay(): Boolean = runCatching {
        val pm = activity.packageManager
        val installer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pm.getInstallSourceInfo(activity.packageName).installingPackageName
        } else {
            @Suppress("DEPRECATION")
            pm.getInstallerPackageName(activity.packageName)
        }
        installer == PLAY_STORE
    }.getOrDefault(false)

    private companion object {
        const val PLAY_STORE = "com.android.vending"
        const val DAYS_BETWEEN_PROMPTS = 3L
    }
}
