package ly.mahd.app.ui

import androidx.activity.BackEventCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope.SlideDirection
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import ly.mahd.app.MahdApp
import ly.mahd.app.R
import ly.mahd.app.data.Profile
import ly.mahd.app.logic.DoctorVisit
import ly.mahd.app.logic.MoonSky
import ly.mahd.app.ui.components.AppIcon
import ly.mahd.app.ui.components.CloseScreenProgress
import ly.mahd.app.ui.components.EmptyMoon
import ly.mahd.app.ui.components.HeaderButton
import ly.mahd.app.ui.components.LocalToday
import ly.mahd.app.ui.components.NotebookSheet
import ly.mahd.app.ui.components.PAGE_EDGE
import ly.mahd.app.ui.components.PagesUnder
import ly.mahd.app.ui.components.PaperTab
import ly.mahd.app.ui.components.PaperTabs
import ly.mahd.app.ui.components.SmallMoon
import ly.mahd.app.ui.components.WrittenLines
import ly.mahd.app.ui.components.closeScreen
import ly.mahd.app.ui.components.openScreen
import ly.mahd.app.ui.screens.AboutScreen
import ly.mahd.app.ui.screens.BabyBornScreen
import ly.mahd.app.ui.screens.CarerScreen
import ly.mahd.app.ui.screens.ChildDangerSignsScreen
import ly.mahd.app.ui.screens.ChildFoodsScreen
import ly.mahd.app.ui.screens.ChildFormScreen
import ly.mahd.app.ui.screens.CompareScreen
import ly.mahd.app.ui.screens.DangerSignsScreen
import ly.mahd.app.ui.screens.ExercisesScreen
import ly.mahd.app.ui.screens.GrowthScreen
import ly.mahd.app.ui.screens.HomeScreen
import ly.mahd.app.ui.screens.HospitalBagScreen
import ly.mahd.app.ui.screens.IndexScreen
import ly.mahd.app.ui.screens.MilestonesScreen
import ly.mahd.app.ui.screens.MoonScreen
import ly.mahd.app.ui.screens.OnboardingFlow
import ly.mahd.app.ui.screens.ParentChoiceScreen
import ly.mahd.app.ui.screens.PhotoScreen
import ly.mahd.app.ui.screens.PhotosScreen
import ly.mahd.app.ui.screens.PostpartumScreen
import ly.mahd.app.ui.screens.PregnancyFormScreen
import ly.mahd.app.ui.screens.PregnancyScreen
import ly.mahd.app.ui.screens.QuestionsScreen
import ly.mahd.app.ui.screens.SettingsScreen
import ly.mahd.app.ui.screens.VaccinesScreen
import ly.mahd.app.ui.screens.VisitDayScreen
import ly.mahd.app.ui.theme.AppMotion
import ly.mahd.app.ui.theme.LocalNotebook
import ly.mahd.app.ui.theme.NotebookType
import ly.mahd.app.ui.theme.Pencil

/** The big stages of the app: still loading, who uses it, the first run, and the app itself. */
private enum class Phase { LOADING, PARENT, ONBOARDING, MAIN }

/**
 * Decides what to show: first-run welcome, or the main app for the selected profile. The stages fade into each other.
 * [openRequest] (from a tapped reminder) switches to that profile and tab once, then [onOpenHandled] clears it.
 */
@Composable
fun MahdRoot(app: MahdApp, openRequest: OpenRequest?, onOpenHandled: () -> Unit) {
    val profiles by remember { app.repository.profiles }.collectAsState(initial = null)
    val accepted by app.prefs.disclaimerAccepted.collectAsState()
    val parent by app.prefs.parent.collectAsState()
    val selectedId by app.prefs.selectedProfileId.collectAsState()
    val nav = rememberNavigator()

    val phase = when {
        profiles == null -> Phase.LOADING
        // First of all: who uses the app (also asked once of mothers who installed before the father version).
        parent == null -> Phase.PARENT
        !accepted || profiles.isNullOrEmpty() -> Phase.ONBOARDING
        else -> Phase.MAIN
    }
    Crossfade(targetState = phase, animationSpec = AppMotion.slowEffects(), label = "phase") { shown ->
        val list = profiles.orEmpty()
        when {
            shown == Phase.PARENT -> ParentChoiceScreen(app)
            shown == Phase.ONBOARDING -> OnboardingFlow(app)
            // Loading, or the main screens fading out after the last profile was deleted.
            shown == Phase.LOADING || list.isEmpty() -> Box(Modifier.fillMaxSize().background(LocalNotebook.current.cover))
            else -> {
                val selected = list.firstOrNull { it.id == selectedId } ?: list.first()
                if (openRequest != null && phase == Phase.MAIN) {
                    // Select the profile first; the tab is opened when this runs again with that profile selected
                    // (otherwise the tab could be checked against the previous profile and dropped).
                    LaunchedEffect(openRequest, selected.id) {
                        when {
                            list.none { it.id == openRequest.profileId } -> onOpenHandled() // deleted since the reminder
                            selected.id != openRequest.profileId -> app.prefs.selectProfile(openRequest.profileId)
                            else -> {
                                nav.selectTab(openRequest.route)
                                onOpenHandled()
                            }
                        }
                    }
                }
                MainNav(app, nav, list, selected)
            }
        }
    }
}

/** The pages of a profile's notebook, in order: all have a tab, except the photos (opened from the index). */
private fun pagesFor(profile: Profile): List<String> =
    if (profile.isPregnancy) listOf(Routes.HOME, Routes.PREGNANCY, Routes.INDEX)
    else listOf(Routes.HOME, Routes.VACCINES, Routes.MILESTONES, Routes.GROWTH, Routes.INDEX, Routes.PHOTOS)

/** All the tabs are one screen (its pages turn inside it); every other route is a screen of its own. */
private const val TABS_KEY = "tabs"

private fun screenKey(route: String): String = if (route.routeName in Routes.TABS) TABS_KEY else route

/**
 * What fills the window, and how deep it is in the navigator: a deeper screen slides in, a shallower one is uncovered.
 * Two screens with the same [key] are the same screen (switching tabs is not a change of screen).
 */
private class Screen(val key: String, val depth: Int) {
    override fun equals(other: Any?) = other is Screen && other.key == key
    override fun hashCode() = key.hashCode()
}

private fun isBack(from: Screen, to: Screen) = to.depth < from.depth || (to.depth == from.depth && to.key == TABS_KEY)

/** How round a screen's corners get while it slides in or shrinks away (like Android's own back animation). */
private val MOVING_SCREEN_CORNER = 28.dp

/**
 * The screens: opening one slides it in, going back slides it away and uncovers the one below — following the finger
 * during Android's back swipe (predictive back). The tabs keep their place (scroll, chosen chart) while a screen is
 * open on top of them.
 */
@Composable
private fun MainNav(app: MahdApp, nav: Navigator, profiles: List<Profile>, selected: Profile) {
    val scope = rememberCoroutineScope()
    val current = Screen(screenKey(nav.current), nav.depth)
    val state = remember { SeekableTransitionState(current) }
    val transition = rememberTransition(state, label = "screens")

    // Follow the navigator. Going back runs along a spring (also after a back swipe is let go); opening uses its own.
    LaunchedEffect(current) {
        // The screen being left: the one on top, or the one still sliding in when the navigator changed again.
        // (After a back swipe the transition already points at the new screen, so it leaves the one it started from.)
        val from = if (state.targetState == current) state.currentState else state.targetState
        state.animateTo(current, if (isBack(from, current)) CloseScreenProgress else null)
    }
    // During a back swipe the screen moves the way the finger does (away from the edge it started from).
    var swipeTowards by remember { mutableStateOf<SlideDirection?>(null) }
    PredictiveBackHandler(enabled = nav.canGoBack) { swipe ->
        val previous = nav.previous?.let { Screen(screenKey(it), nav.depth - 1) }?.takeIf { it != current }
        try {
            swipe.collect { event ->
                if (swipeTowards == null) {
                    swipeTowards = if (event.swipeEdge == BackEventCompat.EDGE_RIGHT) SlideDirection.Left else SlideDirection.Right
                }
                if (previous != null) state.seekTo(event.progress, previous)
            }
            nav.back()
        } catch (e: CancellationException) {
            // The swipe was given up: the screen settles back where it was.
            scope.launch { state.animateTo(state.currentState) }
            throw e
        } finally {
            swipeTowards = null
        }
    }
    BackHandler(enabled = !nav.canGoBack && nav.current != Routes.HOME) {
        nav.selectTab(if (nav.current == Routes.PHOTOS) Routes.INDEX else Routes.HOME)
    }

    OpenVisitPage(app, nav, selected)

    // The tab under the open screens (kept while the bottom of the stack is a screen opened on its own).
    var lastTab by rememberSaveable { mutableStateOf(Routes.HOME) }
    val root = nav.root
    val tabRoute = if (root.routeName in Routes.TABS) root else lastTab
    if (tabRoute != lastTab) SideEffect { lastTab = tabRoute }

    // Each open screen keeps what it remembers (its scroll, for one) while another is on top of it; a closed screen
    // forgets it, so it opens fresh the next time.
    val holder = rememberSaveableStateHolder()
    val openKeys = nav.routes.map(::screenKey).toSet()
    val lastOpenKeys = remember { arrayOf(openKeys) }
    LaunchedEffect(openKeys) {
        (lastOpenKeys[0] - openKeys).forEach(holder::removeState)
        lastOpenKeys[0] = openKeys
    }

    transition.AnimatedContent(
        transitionSpec = { if (isBack(initialState, targetState)) closeScreen(swipeTowards ?: SlideDirection.End) else openScreen() },
        contentKey = { it.key },
    ) { screen ->
        val corner by this.transition.animateDp(label = "corner") { if (it == EnterExitState.Visible) 0.dp else MOVING_SCREEN_CORNER }
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                shape = RoundedCornerShape(corner)
                clip = corner > 0.dp
            },
        ) {
            holder.SaveableStateProvider(screen.key) {
                // Only the screen being shown may move the navigator (not one sliding away or peeking during a swipe).
                val active = screen.key == screenKey(nav.current)
                ScreenContent(app, nav, profiles, selected, if (screen.key == TABS_KEY) tabRoute else screen.key, active)
            }
        }
    }
}

/** On the day of a visit to the doctor, the page of questions opens by itself: once, from Home, and only with something to ask. */
@Composable
private fun OpenVisitPage(app: MahdApp, nav: Navigator, selected: Profile) {
    val today = LocalToday.current
    val page by remember(selected.id) { app.repository.doctorPage(selected.id) }.collectAsState(initial = null)
    LaunchedEffect(page, today, selected.id) {
        val visit = page?.visit ?: return@LaunchedEffect
        val key = DoctorVisit.key(selected.id, visit)
        if (visit != today || page?.open.isNullOrEmpty() || nav.current != Routes.HOME || app.prefs.visitPageShown == key) return@LaunchedEffect
        app.prefs.visitPageShown = key
        nav.push(Routes.QUESTIONS)
    }
}

@Composable
private fun ScreenContent(app: MahdApp, nav: Navigator, profiles: List<Profile>, selected: Profile, route: String, active: Boolean) {
    /** For a route that cannot be shown (its profile was deleted, say): move on, if this screen is the one shown. */
    @Composable
    fun redirect(action: () -> Unit) {
        if (active) LaunchedEffect(route) { action() }
    }

    /** Back from a page that a notification may have opened: there is nothing under it then, so Home. */
    fun backOrHome() = if (nav.canGoBack) nav.back() else nav.selectTab(Routes.HOME)

    val arg = route.routeArg
    when (route.routeName) {
        in Routes.TABS -> Notebook(app, nav, profiles, selected, route, active)
        Routes.ADD_PREGNANCY -> PregnancyFormScreen(app, existing = null, onClose = nav::back)
        Routes.ADD_CHILD -> ChildFormScreen(app, existing = null, onClose = nav::back)
        "edit" -> {
            val profile = profiles.firstOrNull { it.id == arg?.toLongOrNull() }
            when {
                profile == null -> redirect { nav.back() }
                profile.isPregnancy -> PregnancyFormScreen(app, existing = profile, onClose = nav::back)
                else -> ChildFormScreen(app, existing = profile, onClose = nav::back)
            }
        }
        "born" -> {
            val profile = profiles.firstOrNull { it.id == arg?.toLongOrNull() }
            if (profile == null) redirect { nav.back() }
            else BabyBornScreen(app, profile, onDone = { nav.selectTab(Routes.HOME) }, onClose = nav::back)
        }
        "week" -> PregnancyScreen(app, selected, nav, initialWeek = arg?.toIntOrNull(), standalone = true)
        Routes.DANGER_SIGNS -> DangerSignsScreen(app, selected, onBack = nav::back)
        Routes.CHILD_DANGER_SIGNS -> ChildDangerSignsScreen(app, selected, onBack = nav::back)
        // Opened from Home or from a notification (like the bag and the foods below).
        Routes.POSTPARTUM ->
            if (selected.isChild) PostpartumScreen(app, selected, onBack = ::backOrHome)
            else redirect { nav.selectTab(Routes.HOME) }
        Routes.HOSPITAL_BAG ->
            if (selected.isPregnancy) HospitalBagScreen(app, selected, onBack = ::backOrHome)
            else redirect { nav.selectTab(Routes.HOME) }
        Routes.QUESTIONS -> QuestionsScreen(app, selected, onBack = ::backOrHome)
        Routes.MOON -> MoonScreen(app, selected, nav, onBack = nav::back)
        Routes.CARER ->
            if (selected.isChild) CarerScreen(app, selected, onBack = nav::back)
            else redirect { nav.selectTab(Routes.HOME) }
        Routes.VISIT_DAY -> {
            val visit = app.content.vaccines.visits.firstOrNull { it.id == arg }
            if (selected.isChild && visit != null) VisitDayScreen(app, selected, visit, onBack = ::backOrHome)
            else redirect { nav.selectTab(Routes.HOME) }
        }
        Routes.EXERCISES -> ExercisesScreen(app, selected, onBack = nav::back)
        Routes.CHILD_FOODS ->
            if (selected.isChild) ChildFoodsScreen(app, selected, onBack = ::backOrHome, openFood = arg)
            else redirect { nav.selectTab(Routes.HOME) }
        "photo" -> {
            val id = arg?.toLongOrNull()
            if (id == null) redirect { nav.back() } else PhotoScreen(app, selected, id, nav)
        }
        "compare" -> CompareScreen(app, selected, firstId = arg?.toLongOrNull()?.takeIf { it > 0 }, onBack = nav::back)
        Routes.SETTINGS -> SettingsScreen(app, nav, profiles)
        Routes.ABOUT -> AboutScreen(app, onBack = nav::back)
        else -> redirect { nav.selectTab(Routes.HOME) }
    }
}

/** One page of the notebook: a tab of one profile. Another profile is another page, so nothing of the last child shows. */
private data class NotebookLeaf(val route: String, val profileId: Long)

private const val PAGE_TURN_MS = 620

/** The profile's notebook: the open page on top of the others, and the paper tabs at its foot. */
@Composable
private fun Notebook(app: MahdApp, nav: Navigator, profiles: List<Profile>, selected: Profile, route: String, active: Boolean) {
    val pages = pagesFor(selected)
    val open = if (route in pages) route else Routes.HOME
    if (open != route && active) LaunchedEffect(route, selected.id) { nav.selectTab(Routes.HOME) }

    Column(Modifier.fillMaxSize().background(LocalNotebook.current.cover)) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            PagesUnder()
            TurningPages(NotebookLeaf(open, selected.id), profiles) { leaf ->
                // The page going away keeps showing its own profile.
                val profile = profiles.firstOrNull { it.id == leaf.profileId } ?: return@TurningPages
                NotebookSheet(header = { PageHeader(app, nav, profiles, profile) }) {
                    when (leaf.route) {
                        Routes.HOME -> HomeScreen(app, profile, profiles, nav)
                        Routes.PREGNANCY -> PregnancyScreen(app, profile, nav, initialWeek = null, standalone = false)
                        Routes.VACCINES -> VaccinesScreen(app, profile)
                        Routes.MILESTONES -> MilestonesScreen(app, profile)
                        Routes.GROWTH -> GrowthScreen(app, profile)
                        Routes.INDEX -> IndexScreen(app, profile, nav)
                        Routes.PHOTOS -> PhotosScreen(app, profile, nav)
                    }
                }
            }
        }
        Tabs(app, selected, open, nav)
    }
}

/**
 * Turns from one page to another like an Arabic notebook, bound on the right: going on, the open page lifts by its left
 * edge and swings over to the spine, uncovering the next; going back, the earlier page swings down over this one.
 */
@Composable
private fun TurningPages(open: NotebookLeaf, profiles: List<Profile>, content: @Composable (NotebookLeaf) -> Unit) {
    /** Where a page lies in the notebook; each profile's pages follow the last one's. */
    fun place(leaf: NotebookLeaf): Int {
        val i = profiles.indexOfFirst { it.id == leaf.profileId }
        return i * 10 + (profiles.getOrNull(i)?.let { pagesFor(it).indexOf(leaf.route) } ?: 0)
    }
    val turning = updateTransition(open, label = "page")
    val firstPlace = remember { place(open) }
    turning.AnimatedContent(
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            // Earlier pages lie on top. Both stay until the page has turned; nothing fades.
            ContentTransform(
                EnterTransition.None,
                ExitTransition.KeepUntilTransitionsFinished,
                targetContentZIndex = (firstPlace - place(targetState)).toFloat(),
                sizeTransform = null,
            )
        },
    ) { leaf ->
        val ends = turning.segment
        val other = if (leaf == ends.targetState) ends.initialState else ends.targetState
        val turnsOver = place(leaf) < place(other)
        val turned by this.transition.animateFloat(
            transitionSpec = { tween(PAGE_TURN_MS, easing = FastOutSlowInEasing) },
            label = "turn",
        ) { if (it != EnterExitState.Visible && turnsOver) 1f else 0f }
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Seen from the foot of the page: the foot stays level, right above the tabs, and the lifted edge only
                    // grows upwards. (Seen from the middle, its lower corner came out under the tabs.)
                    transformOrigin = TransformOrigin(1f, 1f)
                    cameraDistance = 70f * density // from far off, so it hardly grows
                    rotationY = 90f * turned
                }
                .drawWithContent {
                    drawContent()
                    // The page darkens as it turns away from the light.
                    if (turned > 0f) drawRect(Color.Black, topLeft = Offset(PAGE_EDGE.toPx(), 0f), alpha = 0.22f * turned)
                },
        ) { content(leaf) }
    }
}

/** At the top of every page: whose notebook it is, and the way to the danger signs. */
@Composable
private fun RowScope.PageHeader(app: MahdApp, nav: Navigator, profiles: List<Profile>, profile: Profile) {
    Box(Modifier.weight(1f)) { ProfileSwitcher(app, nav, profiles, profile) }
    val red = LocalNotebook.current.red
    HeaderButton(onClick = { nav.push(if (profile.isPregnancy) Routes.DANGER_SIGNS else Routes.CHILD_DANGER_SIGNS) }, line = red) {
        AppIcon(R.drawable.ic_warning, null, Modifier.size(20.dp), tint = red)
        Text(stringResource(R.string.emergency_link), color = red, style = NotebookType.label, maxLines = 1)
    }
}

/** The paper tabs. Each carries its own moon: tonight's, or one as full as that page is (doses given, skills mastered). */
@Composable
private fun Tabs(app: MahdApp, profile: Profile, open: String, nav: Navigator) {
    val today = LocalToday.current
    val book = LocalNotebook.current
    val marked = if (open == Routes.PHOTOS) Routes.INDEX else open

    @Composable
    fun tab(route: String, label: Int, color: Color, icon: @Composable () -> Unit) =
        PaperTab(stringResource(label), route == marked, color, onClick = { nav.selectTab(route) }, icon)

    val tonight = remember(today) { MoonSky.evening(today) }
    val home = tab(Routes.HOME, R.string.tab_home, book.tabs[0]) { SmallMoon(tonight, book.sun, size = TAB_MOON, sky = true) }
    val index = tab(Routes.INDEX, R.string.tab_index, book.tabs[4]) { WrittenLines(Modifier.size(TAB_MOON)) }

    // A tab's moon is only its mark, in its pencil: always whole, for a moon lit in part means time.
    @Composable
    fun mark(pencil: Pencil) = SmallMoon(MoonSky.FULL, pencil, size = TAB_MOON)

    val tabs = if (profile.isPregnancy) {
        listOf(home, tab(Routes.PREGNANCY, R.string.tab_pregnancy, book.tabs[1]) { mark(book.rose) }, index)
    } else {
        listOf(
            home,
            tab(Routes.VACCINES, R.string.tab_vaccines, book.tabs[1]) { mark(book.rose) },
            tab(Routes.MILESTONES, R.string.tab_milestones, book.tabs[2]) { mark(book.gold) },
            tab(Routes.GROWTH, R.string.tab_growth, book.tabs[3]) { mark(book.teal) },
            index,
        )
    }
    PaperTabs(tabs, paper = book.paper, Modifier.navigationBarsPadding())
}

private val TAB_MOON = 26.dp

/** A profile's mark: a moon in the pregnancy's pencil, or a pencil ring with the child's first letter. */
@Composable
fun ProfileMark(profile: Profile, size: Dp = 32.dp) {
    if (profile.isPregnancy) {
        SmallMoon(MoonSky.FULL, LocalNotebook.current.rose, size = size)
    } else {
        Box(contentAlignment = Alignment.Center) {
            EmptyMoon(size = size)
            Text(profileName(profile).trim().take(1), color = LocalNotebook.current.ink, style = NotebookType.hint)
        }
    }
}

@Composable
fun profileName(profile: Profile): String =
    profile.name.ifBlank { stringResource(if (profile.isPregnancy) R.string.default_pregnancy_name else R.string.default_child_name) }

/** The name at the top of the page; tapping it lists all profiles and lets the mother add another one. */
@Composable
private fun ProfileSwitcher(app: MahdApp, nav: Navigator, profiles: List<Profile>, selected: Profile) {
    var open by remember { mutableStateOf(false) }
    Box {
        HeaderButton(onClick = { open = true }) {
            Text(
                profileName(selected),
                Modifier.weight(1f, fill = false),
                color = LocalNotebook.current.ink,
                style = NotebookType.name,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            AppIcon(R.drawable.ic_expand, stringResource(R.string.switch_profile), tint = LocalNotebook.current.ink)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, border = BorderStroke(1.3.dp, LocalNotebook.current.frame)) {
            profiles.forEach { p ->
                DropdownMenuItem(
                    text = { Text(profileName(p), style = NotebookType.label) },
                    leadingIcon = { ProfileMark(p) },
                    trailingIcon = if (p.id == selected.id) ({ AppIcon(R.drawable.ic_check, null) }) else null,
                    onClick = {
                        open = false
                        app.prefs.selectProfile(p.id)
                        nav.selectTab(Routes.HOME)
                    },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.add_pregnancy), style = NotebookType.label) },
                leadingIcon = { AppIcon(R.drawable.ic_add, null) },
                onClick = { open = false; nav.push(Routes.ADD_PREGNANCY) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.add_child), style = NotebookType.label) },
                leadingIcon = { AppIcon(R.drawable.ic_add, null) },
                onClick = { open = false; nav.push(Routes.ADD_CHILD) },
            )
        }
    }
}
