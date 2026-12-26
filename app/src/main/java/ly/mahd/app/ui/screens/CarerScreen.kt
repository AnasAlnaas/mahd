package ly.mahd.app.ui.screens

import android.graphics.Bitmap
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.CarerSlip
import ly.mahd.app.logic.ChildAge
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.NotebookPage
import ly.mahd.app.ui.components.NotebookScreen
import ly.mahd.app.ui.components.WideButton
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.components.wholeLines
import ly.mahd.app.ui.components.writingSpace
import ly.mahd.app.util.Format
import ly.mahd.app.util.ShareCard

/** The slip for whoever looks after the child: shown as the picture that will be sent, with one button to send it. */
@Composable
fun CarerScreen(app: MahdApp, profile: Profile, onBack: () -> Unit) {
    val context = LocalContext.current
    val today = LocalToday.current
    val res = context.resources
    val scope = rememberCoroutineScope()
    val birth = profile.birthDate ?: return
    var failed by remember { mutableStateOf(false) }
    val content = remember(profile, today) {
        val slip = CarerSlip.forAge(app.content.childFoods, app.content.childDangerSigns, ChildAge.months(birth, today))
        ShareCard.Care(
            title = profile.name.ifBlank { res.getString(R.string.default_child_name) },
            subtitle = res.getString(R.string.carer_age, Format.age(res, ChildAge.period(birth, today)), Format.date(today)),
            eatsTitle = res.getString(R.string.carer_eats),
            eats = slip.eats,
            avoidTitle = res.getString(R.string.carer_avoid),
            avoid = slip.avoid,
            emergencyTitle = res.getString(R.string.carer_emergency),
            emergency = slip.emergency,
            // The food content waits for a doctor: the slip says so too, wherever it is sent.
            note = if (app.content.childFoods.reviewed) null else res.getString(R.string.carer_draft),
            footer = res.getString(R.string.carer_footer),
        )
    }
    val picture by produceState<Bitmap?>(null, content) { value = withContext(Dispatchers.Default) { ShareCard.renderCare(context, content) } }

    NotebookScreen(stringResource(R.string.carer_title), onBack) {
        NotebookPage {
            Written(stringResource(R.string.carer_hint))
            WideButton(
                stringResource(R.string.carer_send),
                onClick = {
                    val ready = picture ?: return@WideButton
                    scope.launch {
                        failed = false
                        try {
                            ShareCard.share(context, ready, res.getString(R.string.carer_send), "atwar-carer.png")
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.e("Mahd", "The slip could not be sent", e)
                            failed = true
                        }
                    }
                },
                enabled = picture != null,
            )
            if (failed) Written(stringResource(R.string.share_failed))
            BlankLine()
            picture?.let {
                Image(
                    it.asImageBitmap(),
                    contentDescription = content.spoken,
                    Modifier.wholeLines().writingSpace().padding(end = 4.dp).fillMaxWidth().shadow(4.dp),
                    contentScale = ContentScale.FillWidth,
                )
            }
        }
    }
}
