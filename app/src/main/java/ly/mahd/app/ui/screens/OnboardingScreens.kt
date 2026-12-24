package ly.mahd.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.data.Parent
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.ui.components.AppIcon
import ly.mahd.app.ui.components.BlankLine
import ly.mahd.app.ui.components.EmptyMoon
import ly.mahd.app.ui.components.FramedEntry
import ly.mahd.app.ui.components.MarginEntry
import ly.mahd.app.ui.components.NotebookPage
import ly.mahd.app.ui.components.OpenNotebook
import ly.mahd.app.ui.components.PageHeading
import ly.mahd.app.ui.components.SmallMoon
import ly.mahd.app.ui.components.StageMoons
import ly.mahd.app.ui.components.WideButton
import ly.mahd.app.ui.components.Written
import ly.mahd.app.ui.components.rememberFibres
import ly.mahd.app.ui.components.sharedAxisX
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.ui.theme.Pencil
import ly.mahd.app.ui.theme.notebookColors

/**
 * First run: welcome + disclaimer, then "I'm pregnant" or "I have a child", then the form.
 * Also shown if the mother deletes every profile.
 */
@Composable
fun OnboardingFlow(app: MahdApp) {
    val accepted by app.prefs.disclaimerAccepted.collectAsState()
    var step by rememberSaveable { mutableStateOf(if (accepted) STEP_CHOOSE else STEP_WELCOME) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // A mother on a new phone can bring her data back right away. On success the profiles appear
    // and MahdRoot switches to the main screens by itself.
    val pickBackup = rememberBackupPicker { snapshot ->
        scope.launch {
            val ok = applyRestore(app, snapshot)
            showToast(context, if (ok) R.string.restore_done else R.string.restore_failed)
        }
    }

    // The steps slide like pages, forward and back.
    AnimatedContent(
        targetState = step,
        transitionSpec = { sharedAxisX(forward = stepOrder(targetState) > stepOrder(initialState)) },
        label = "onboarding",
    ) { shown ->
        when (shown) {
            STEP_WELCOME -> WelcomeScreen(onContinue = {
                app.prefs.acceptDisclaimer()
                step = STEP_CHOOSE
            })
            STEP_CHOOSE -> ChooseStartScreen(
                onPregnant = { step = STEP_PREGNANCY },
                onChild = { step = STEP_CHILD },
                onRestore = pickBackup,
            )
            // Once saved, the main screens take over by themselves (MahdRoot), so the step stays as it is.
            STEP_PREGNANCY -> {
                BackHandler(enabled = shown == step) { step = STEP_CHOOSE }
                PregnancyFormScreen(app, existing = null, onClose = { step = STEP_CHOOSE }, onSaved = {})
            }
            STEP_CHILD -> {
                BackHandler(enabled = shown == step) { step = STEP_CHOOSE }
                ChildFormScreen(app, existing = null, onClose = { step = STEP_CHOOSE }, onSaved = {})
            }
        }
    }
}

private const val STEP_WELCOME = "welcome"
private const val STEP_CHOOSE = "choose"
private const val STEP_PREGNANCY = "pregnancy"
private const val STEP_CHILD = "child"

/** Where a step lies in the first run, so moving to a later one slides forward. */
private fun stepOrder(step: String) = when (step) {
    STEP_WELCOME -> 0
    STEP_CHOOSE -> 1
    else -> 2
}

@Composable
private fun WelcomeScreen(onContinue: () -> Unit) {
    OpenNotebook(header = null) {
        NotebookPage(artHeight = 132.dp, art = { StageMoons(64.dp, Modifier.align(Alignment.Center)) }) {
            PageHeading(stringResource(R.string.welcome_title))
            Written(stringResource(R.string.welcome_subtitle), style = NotebookType.entry)
            BlankLine()
            val book = LocalNotebook.current
            Feature(book.rose, 0.5f, stringResource(R.string.welcome_feature_pregnancy))
            Feature(book.rose, 1f, stringResource(R.string.welcome_feature_vaccines))
            Feature(book.teal, 1f, stringResource(R.string.welcome_feature_growth))
            Feature(book.gold, 1f, stringResource(R.string.welcome_feature_milestones))
            MarginEntry(mark = { AppIcon(R.drawable.ic_lock, null, Modifier.size(24.dp), tint = book.ink) }) {
                Written(stringResource(R.string.welcome_feature_privacy))
            }
            BlankLine()
            Disclaimer()
            BlankLine()
            WideButton(stringResource(R.string.welcome_accept), onClick = onContinue)
        }
    }
}

/** Something the notebook keeps, with the moon it is drawn with. */
@Composable
private fun Feature(pencil: Pencil, share: Float, text: String) =
    MarginEntry(mark = { SmallMoon(MoonSky.phaseFor(share), pencil) }) { Written(text) }

@Composable
private fun ChooseStartScreen(onPregnant: () -> Unit, onChild: () -> Unit, onRestore: () -> Unit) {
    OpenNotebook(header = null) {
        NotebookPage(artHeight = 132.dp, art = { StageMoons(64.dp, Modifier.align(Alignment.Center)) }) {
            val book = LocalNotebook.current
            PageHeading(stringResource(R.string.choose_title))
            // A half moon for a pregnancy (on the way), a full one for a child who has arrived.
            FramedEntry(
                stringResource(R.string.choose_pregnant),
                onPregnant,
                hint = stringResource(R.string.choose_pregnant_hint),
                mark = { SmallMoon(MoonSky.phaseFor(0.5f), book.rose, size = 36.dp) },
            )
            FramedEntry(
                stringResource(R.string.choose_child),
                onChild,
                hint = stringResource(R.string.choose_child_hint),
                mark = { SmallMoon(MoonSky.FULL, book.rose, size = 36.dp) },
            )
            BlankLine()
            FramedEntry(
                stringResource(R.string.choose_restore),
                onRestore,
                hint = stringResource(R.string.choose_restore_hint),
                mark = { EmptyMoon(size = 36.dp) },
            )
            BlankLine()
            Written(stringResource(R.string.choose_more_later), style = NotebookType.small)
        }
    }
}

/**
 * Asked once, before anything else: is the mother or the father using the app on this phone?
 * The answer changes the voice of every text, the advice, and the colours (rose or blue). Changeable in Settings.
 *
 * It is the notebook's cover, still closed, with its label in the middle.
 */
@Composable
fun ParentChoiceScreen(app: MahdApp) {
    val book = LocalNotebook.current
    val night = book.shadeAlpha == 0f
    val fibres = rememberFibres()
    BoxWithConstraints(Modifier.fillMaxSize().background(book.cover).drawBehind { drawRect(fibres) }.systemBarsPadding()) {
        Box(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(20.dp),
            contentAlignment = Alignment.Center,
        ) {
            CompositionLocalProvider(LocalContentColor provides book.print) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .shadow(3.dp, LABEL_SHAPE)
                        .background(book.paper, LABEL_SHAPE)
                        .clip(LABEL_SHAPE)
                        .drawBehind { drawRect(fibres) }
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    StageMoons(48.dp)
                    Text(stringResource(R.string.app_name), color = book.ink, style = NotebookType.heading)
                    Text(
                        stringResource(R.string.role_title),
                        Modifier.semantics { heading() },
                        style = NotebookType.label,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(12.dp))
                    // Each choice shows its own pencil: rose for the mother, blue for the father.
                    listOf(
                        Triple(Parent.MOTHER, R.string.role_mother, R.string.role_mother_hint),
                        Triple(Parent.FATHER, R.string.role_father, R.string.role_father_hint),
                    ).forEach { (parent, title, hint) ->
                        val pencil = notebookColors(night, father = parent == Parent.FATHER).rose
                        FramedEntry(
                            stringResource(title),
                            onClick = { app.prefs.setParent(parent) },
                            hint = stringResource(hint),
                            line = pencil.stroke,
                            mark = { SmallMoon(MoonSky.FULL, pencil, size = 36.dp) },
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.role_hint), style = NotebookType.hint, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

private val LABEL_SHAPE = RoundedCornerShape(6.dp)
