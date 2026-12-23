package com.xblackbytesx.ballista.ui

import com.xblackbytesx.ballista.notifications.AppNotices
import android.graphics.Rect
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.BiasAlignment
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.material3.Text
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.xblackbytesx.ballista.apps.AppCatalog
import com.xblackbytesx.ballista.apps.AppEntry
import com.xblackbytesx.ballista.calendar.AgendaEvent
import com.xblackbytesx.ballista.haptics.Haptic
import com.xblackbytesx.ballista.settings.GestureAction
import com.xblackbytesx.ballista.settings.Hand
import com.xblackbytesx.ballista.settings.Settings
import com.xblackbytesx.ballista.ui.home.AgendaList
import com.xblackbytesx.ballista.ui.home.Clock
import com.xblackbytesx.ballista.ui.home.HomeItemsList
import com.xblackbytesx.ballista.apps.HomeItem
import com.xblackbytesx.ballista.apps.HomeItems
import com.xblackbytesx.ballista.settings.ClockPlacement
import com.xblackbytesx.ballista.ui.menu.FolderMenu
import com.xblackbytesx.ballista.ui.menu.FolderPanel
import com.xblackbytesx.ballista.ui.menu.FolderPick
import com.xblackbytesx.ballista.ui.list.AppList
import com.xblackbytesx.ballista.ui.list.ListModel
import com.xblackbytesx.ballista.ui.list.ListRow
import com.xblackbytesx.ballista.ui.menu.AnchoredCard
import com.xblackbytesx.ballista.ui.menu.AppMenu
import com.xblackbytesx.ballista.ui.menu.HomeMenu
import com.xblackbytesx.ballista.ui.menu.RenameCard
import com.xblackbytesx.ballista.R
import com.xblackbytesx.ballista.ui.theme.LocalStyle
import com.xblackbytesx.ballista.ui.wave.AlphabetWave
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** What the activity tells the screen. */
enum class LauncherEvent {
    /** Home was pressed while Ballista is in front: close whatever is open, animated. */
    HOME_PRESSED,
    /** Another app came to the front: be back at home next time, no animation. */
    LEFT,
}

private sealed interface Overlay {
    data class App(val app: AppEntry, val bounds: Rect?) : Overlay
    data class Rename(val app: AppEntry) : Overlay
    data class Home(val bounds: Rect?) : Overlay
    /** A folder's panel; looked up by id so it follows edits while open. */
    data class Folder(val homeId: String, val bounds: Rect?) : Overlay
    data class FolderActions(val homeId: String, val bounds: Rect?) : Overlay
    data class FolderPick(val app: AppEntry, val bounds: Rect?) : Overlay
}

/**
 * The launcher: the home screen (clock, agenda, favorites) and, over it,
 * the app list with search, both driven by one progress value from 0
 * (home) to 1 (list) (decision 18). Gestures, the wave and predictive back
 * all move that value; everything that follows it reads it in the layout
 * or draw phase, so an opening list recomposes nothing.
 */
@Composable
fun LauncherScreen(
    settings: Settings,
    catalog: AppCatalog,
    now: Long,
    agenda: List<AgendaEvent>,
    callbacks: LauncherCallbacks,
    events: Flow<LauncherEvent>,
    /** Notifications by app (decision 27); empty without notification access. */
    notices: Map<String, AppNotices> = emptyMap(),
    onListProgress: (Float) -> Unit = {},
    initiallyOpen: Boolean = false,
    initialQuery: String = "",
) {
    val style = LocalStyle.current
    val look = settings.look
    val hand = look.hand
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val progress = remember { Animatable(if (initiallyOpen) 1f else 0f) }
    val query = rememberTextFieldState(initialQuery)
    val listState = rememberLazyListState()
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    var overlay by remember { mutableStateOf<Overlay?>(null) }
    val settingsNow by rememberUpdatedState(settings)
    val listProgressNow by rememberUpdatedState(onListProgress)
    // Decision 38: Move apps, the edit mode for where the home block sits.
    var moving by remember { mutableStateOf(false) }

    val includeHidden = settings.search.includeHidden
    val searchModel = remember(catalog, includeHidden) {
        derivedStateOf { ListModel.build(catalog, query.text.toString(), includeHidden) }
    }
    val model by searchModel
    // For the query collector, which outlives any one catalog.
    val searchModelNow by rememberUpdatedState(searchModel)
    // The wave always shows the full alphabet, also while a search is typed.
    val fullModel = remember(catalog) { ListModel.build(catalog, "", false) }
    val homeItems = remember(settings.favorites, settings.folders, catalog) { HomeItems.resolve(settings, catalog) }
    fun group(homeId: String) = homeItems.firstOrNull { it.id == homeId } as? HomeItem.Group
    val listOpen by remember { derivedStateOf { progress.value > 0f } }
    // The letter the thumb is on while it holds the wave, or -1 (decision 23).
    var waveIndex by remember { mutableIntStateOf(-1) }
    // Read only inside AppList, so a new letter recomposes the list and nothing else.
    val shownModel = remember(catalog, includeHidden) { derivedStateOf { if (waveIndex >= 0) fullModel.focus(waveIndex) else model } }

    val openSpring = spring<Float>(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)
    val closeSpring = spring<Float>(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)

    fun open(search: Boolean) {
        scope.launch { progress.animateTo(1f, openSpring) }
        if (search) {
            focus.requestFocus()
            if (settingsNow.search.autoKeyboard) keyboard?.show()
        }
    }

    fun close(animated: Boolean = true) {
        overlay = null
        keyboard?.hide()
        focusManager.clearFocus(force = true)
        scope.launch {
            if (animated) progress.animateTo(0f, closeSpring) else progress.snapTo(0f)
            query.clearText()
            listState.scrollToItem(0)
        }
    }

    fun act(action: GestureAction) = when (action) {
        GestureAction.NONE -> Unit
        GestureAction.SEARCH -> open(search = true)
        GestureAction.APP_LIST -> open(search = false)
        GestureAction.NOTIFICATIONS, GestureAction.SETTINGS -> callbacks.gesture(action)
    }

    /** What opening something felt like: a tick when it opened, a refusal when it could not. */
    fun opened(ok: Boolean) = callbacks.haptic(if (ok) Haptic.LAUNCH else Haptic.REJECT)

    fun launch(app: AppEntry, bounds: Rect?) = opened(callbacks.launch(app, bounds))

    fun webSearch(q: String) = opened(callbacks.webSearch(q))

    fun menu(app: AppEntry, bounds: Rect?) {
        callbacks.haptic(Haptic.LONG_PRESS)
        keyboard?.hide()
        overlay = Overlay.App(app, bounds)
    }

    fun openFolder(g: HomeItem.Group, bounds: Rect?) {
        callbacks.haptic(Haptic.WAVE_GRAB)
        overlay = Overlay.Folder(g.id, bounds)
    }

    fun folderMenu(g: HomeItem.Group, bounds: Rect?) {
        callbacks.haptic(Haptic.LONG_PRESS)
        overlay = Overlay.FolderActions(g.id, bounds)
    }

    LaunchedEffect(events) {
        events.collect { e ->
            when (e) {
                LauncherEvent.HOME_PRESSED -> when {
                    moving -> moving = false
                    overlay != null -> overlay = null
                    progress.targetValue > 0f -> close()
                }
                LauncherEvent.LEFT -> {
                    moving = false
                    close(animated = false)
                }
            }
        }
    }
    LaunchedEffect(Unit) { snapshotFlow { progress.value }.collect { listProgressNow(it) } }
    LaunchedEffect(Unit) {
        snapshotFlow { query.text.toString() }.distinctUntilChanged().collect { q ->
            listState.scrollToItem(0)
            if (q.isNotBlank() && settingsNow.search.autoLaunch) {
                searchModelNow.value.rows.filterIsInstance<ListRow.App>().singleOrNull()?.let { launch(it.app, null) }
            }
        }
    }

    PredictiveBackHandler(enabled = listOpen || overlay != null) { backEvents ->
        if (overlay != null) {
            try {
                backEvents.collect { }
                overlay = null
            } catch (_: CancellationException) {
            }
            return@PredictiveBackHandler
        }
        try {
            backEvents.collect { e -> progress.snapTo(1f - e.progress * 0.3f) }
            close()
        } catch (e: CancellationException) {
            scope.launch { progress.animateTo(1f, openSpring) }
            throw e
        }
    }

    val openDistance = with(density) { 260.dp.toPx() }
    val downDistance = with(density) { 56.dp.toPx() }
    val closeConnection = remember(openDistance) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Partly pulled closed and the finger goes back up: reopen before scrolling.
                if (source == NestedScrollSource.UserInput && available.y < 0 && progress.value < 1f && progress.value > 0f) {
                    val p = (progress.value - available.y / openDistance).coerceAtMost(1f)
                    scope.launch { progress.snapTo(p) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                // At the top and still pulling down: the list follows the finger closed.
                if (source == NestedScrollSource.UserInput && available.y > 0 && progress.value > 0f) {
                    val before = progress.value
                    val p = (before - available.y / openDistance).coerceAtLeast(0.001f)
                    if (before >= 0.7f && p < 0.7f) callbacks.haptic(Haptic.THRESHOLD)
                    if (before < 0.7f && p >= 0.7f) callbacks.haptic(Haptic.THRESHOLD_BACK)
                    scope.launch { progress.snapTo(p) }
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val p = progress.value
                if (p < 1f && p > 0f) {
                    if (p < 0.7f || available.y > 2500f) close() else progress.animateTo(1f, openSpring)
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    // The cutout counts too: with the status bar hidden (decision 38) the bars report
    // nothing at the top, and nothing should sit under the camera.
    val safe = WindowInsets.systemBars.union(WindowInsets.displayCutout)
    val bars = safe.asPaddingValues()

    // The Move apps drag is read in the draw phase (translationY) and becomes the saved
    // position when the finger lifts. The states keep their identity, so a drag begun
    // while the last one is still being saved carries on.
    val savedBias = settings.home.favoritesBias.coerceIn(0f, 1f)
    var shownBias by remember { mutableFloatStateOf(savedBias) }
    LaunchedEffect(savedBias) { shownBias = savedBias }
    val dragPx = remember { mutableFloatStateOf(0f) }
    val spaceAbove = remember { mutableIntStateOf(0) }
    val spaceBelow = remember { mutableIntStateOf(0) }
    BackHandler(enabled = moving) { moving = false }
    val waveSidePad = 56.dp
    val homeDim = look.homeDim
    // The list's own slider, 0 (clear) to 1 (black); true black leaves it alone (decision 32).
    val listDim = look.listDim

    Box(
        Modifier
            .fillMaxSize()
            .drawBehind {
                val p = progress.value
                val a = homeDim + (listDim - homeDim) * p
                if (a > 0.001f) drawRect(Color.Black, alpha = a.coerceIn(0f, 1f))
            },
    ) {
        // Home.
        Column(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val p = progress.value
                    alpha = (1f - p * 1.5f).coerceIn(0f, 1f)
                    translationY = -p * 48.dp.toPx()
                    val s = 1f - 0.03f * p
                    scaleX = s
                    scaleY = s
                }
                .pointerInput(settings.gestures) {
                    val g = settings.gestures
                    val tracker = VelocityTracker()
                    var total = 0f
                    var fired = false
                    var past = false
                    val interactiveUp = g.swipeUp == GestureAction.SEARCH || g.swipeUp == GestureAction.APP_LIST
                    detectVerticalDragGestures(
                        onDragStart = {
                            total = 0f
                            fired = false
                            past = false
                            tracker.resetTracking()
                        },
                        onVerticalDrag = { change, dy ->
                            tracker.addPointerInputChange(change)
                            total += dy
                            if (total < 0 && interactiveUp) {
                                val p = (-total / openDistance).coerceIn(0f, 1f)
                                if (!past && p >= 0.4f) callbacks.haptic(Haptic.THRESHOLD)
                                if (past && p < 0.4f) callbacks.haptic(Haptic.THRESHOLD_BACK)
                                past = p >= 0.4f
                                scope.launch { progress.snapTo(p) }
                            } else if (total < -downDistance && !interactiveUp && !fired) {
                                fired = true
                                callbacks.haptic(Haptic.THRESHOLD)
                                act(g.swipeUp)
                            } else if (total > downDistance && !fired) {
                                fired = true
                                callbacks.haptic(Haptic.THRESHOLD)
                                act(g.swipeDown)
                            }
                        },
                        onDragEnd = {
                            if (interactiveUp && total < 0) {
                                val v = tracker.calculateVelocity().y
                                if (v < -900f || (progress.value >= 0.4f && v < 600f)) {
                                    open(search = g.swipeUp == GestureAction.SEARCH)
                                } else {
                                    close()
                                }
                            }
                        },
                        onDragCancel = { if (interactiveUp && progress.targetValue < 1f) close() },
                    )
                }
                .pointerInput(settings.gestures.doubleTap) {
                    val dt = settings.gestures.doubleTap
                    detectTapGestures(
                        onDoubleTap = if (dt == GestureAction.NONE) null else { _ -> act(dt) },
                        onLongPress = { pos ->
                            callbacks.haptic(Haptic.LONG_PRESS)
                            overlay = Overlay.Home(Rect(pos.x.toInt(), pos.y.toInt(), pos.x.toInt(), pos.y.toInt()))
                        },
                    )
                }
                .windowInsetsPadding(safe)
                .padding(
                    start = if (hand == Hand.LEFT) waveSidePad else 28.dp,
                    end = if (hand == Hand.LEFT) 28.dp else waveSidePad,
                ),
        ) {
            // Decision 22: the clock sits right on top of the apps (Niagara style), or at the top.
            val above = look.clockPlacement == ClockPlacement.ABOVE_APPS
            val bias = shownBias.coerceIn(0.001f, 0.999f)
            Spacer(Modifier.height(if (above) 24.dp else 36.dp))
            val clock: @Composable () -> Unit = {
                Clock(now, hand, onClockClick = callbacks::openAlarms, onDateClick = callbacks::openCalendar)
                if (settings.home.agenda) AgendaList(agenda, now, hand, onEvent = callbacks::openEvent)
            }
            if (!above) clock()
            Spacer(Modifier.weight(bias).onSizeChanged { spaceAbove.intValue = it.height })
            // The block that moves: clock (when right on top) and the apps.
            Column(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer { translationY = dragPx.floatValue }
                    .then(
                        if (!moving) {
                            Modifier
                        } else {
                            Modifier.drawBehind {
                                val pad = 10.dp.toPx()
                                drawRoundRect(
                                    color = style.accent.copy(alpha = 0.7f),
                                    topLeft = Offset(-pad, -pad),
                                    size = Size(size.width + 2 * pad, size.height + 2 * pad),
                                    cornerRadius = CornerRadius(16.dp.toPx()),
                                    style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 6.dp.toPx()))),
                                )
                            }
                        },
                    ),
            ) {
                if (above) {
                    clock()
                    Spacer(Modifier.height(20.dp))
                }
                HomeItemsList(
                    items = homeItems,
                    hand = hand,
                    onLaunch = ::launch,
                    onMenu = ::menu,
                    onFolderOpen = ::openFolder,
                    onFolderMenu = ::folderMenu,
                    haptic = callbacks::haptic,
                    notices = notices,
                    dots = settings.home.notificationDots,
                    previews = settings.home.notificationPreviews,
                    onOpenNotice = { n ->
                        opened(callbacks.openNotice(n))
                    },
                    onDismissNotice = { n ->
                        callbacks.haptic(Haptic.TOGGLE_OFF)
                        callbacks.dismissNotice(n)
                    },
                )
            }
            Spacer(Modifier.weight(1f - bias).onSizeChanged { spaceBelow.intValue = it.height })
            Spacer(Modifier.height(24.dp))
        }

        // The list, kept composed so it opens without building anything; off screen while closed.
        AppList(
            model = { shownModel.value },
            query = query,
            listState = listState,
            hand = hand,
            focus = focus,
            closeConnection = closeConnection,
            contentPadding = bars,
            onLaunch = ::launch,
            onMenu = ::menu,
            onPrivateToggle = callbacks::togglePrivateSpace,
            onPrivateSettings = callbacks::privateSpaceSettings,
            onWebSearch = ::webSearch,
            notices = if (settings.home.notificationDots) notices else emptyMap(),
            onGo = { model.top?.let { launch(it, null) } ?: query.text.toString().takeIf { it.isNotBlank() }?.let(::webSearch) },
            modifier = Modifier
                .offset { IntOffset(0, if (progress.value <= 0f) OFFSCREEN else 0) }
                .graphicsLayer {
                    val p = progress.value
                    alpha = p.coerceIn(0f, 1f)
                    translationY = (1f - p) * 72.dp.toPx()
                }
                .imePadding(),
        )

        // The alphabet wave, on top of both.
        AlphabetWave(
            letters = fullModel.letters,
            hand = hand,
            onGrab = {
                if (query.text.isNotEmpty()) scope.launch { query.clearText() }
                keyboard?.hide()
                if (progress.targetValue < 1f) open(search = false)
            },
            onLetter = { i ->
                // Only this letter's apps while sliding; the full list returns on release.
                waveIndex = i
                // Applied in the same layout pass as the new rows: no coroutine, no extra pass.
                listState.requestScrollToItem(0)
            },
            onRelease = {
                val row = fullModel.letterRows.getOrNull(waveIndex)
                // Where the letter's header is on screen now (row 0 of the focused list):
                // the full list comes back with it in the same place (decision 33).
                val at = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == 0 }?.offset ?: 0
                waveIndex = -1
                if (row != null) listState.requestScrollToItem(row, -at)
            },
            haptic = callbacks::haptic,
            modifier = Modifier
                // A compact strip a bit below the middle, where the thumb rests.
                .align(BiasAlignment(if (hand == Hand.LEFT) -1f else 1f, look.wavePosition.coerceIn(0f, 1f) * 2f - 1f))
                .padding(top = bars.calculateTopPadding() + 96.dp, bottom = bars.calculateBottomPadding() + 48.dp)
                .padding(horizontal = 8.dp),
        )

        if (moving) {
            // Over everything, the wave included: one drag anywhere moves the block,
            // a tap finishes. Free, with a pull toward top, middle and bottom.
            val magnet = with(density) { 20.dp.toPx() }
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        var raw = 0f
                        var snapped: Float? = null
                        fun commit() {
                            val free = (spaceAbove.intValue + spaceBelow.intValue).toFloat()
                            if (free > 0f && dragPx.floatValue != 0f) {
                                val b = (shownBias + dragPx.floatValue / free).coerceIn(0f, 1f)
                                shownBias = b
                                callbacks.setHomePosition(b)
                            }
                            dragPx.floatValue = 0f
                            raw = 0f
                            snapped = null
                        }
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, dy ->
                                change.consume()
                                val free = (spaceAbove.intValue + spaceBelow.intValue).toFloat()
                                if (free <= 0f) return@detectVerticalDragGestures
                                raw += dy
                                val b = (shownBias + raw / free).coerceIn(0f, 1f)
                                val snap = HOME_SNAPS.firstOrNull { abs(b - it) * free < magnet }
                                if (snap != null && snap != snapped) callbacks.haptic(Haptic.THRESHOLD)
                                snapped = snap
                                dragPx.floatValue = ((snap ?: b) - shownBias) * free
                            },
                            onDragEnd = ::commit,
                            onDragCancel = ::commit,
                        )
                    }
                    .pointerInput(Unit) {
                        detectTapGestures(onTap = {
                            callbacks.haptic(Haptic.TOGGLE_OFF)
                            moving = false
                        })
                    },
            ) {
                Text(
                    stringResource(R.string.home_move_hint),
                    style = style.small.copy(color = style.text),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = bars.calculateTopPadding() + 12.dp),
                )
            }
        }

        when (val o = overlay) {
            is Overlay.App -> AnchoredCard(o.bounds, onDismiss = { overlay = null }) {
                AppMenu(
                    app = o.app,
                    isFavorite = o.app.id in settings.favorites,
                    loadShortcuts = { callbacks.shortcuts(o.app) },
                    loadIcon = { callbacks.shortcutIcon(it, with(density) { 22.dp.roundToPx() }) },
                    onShortcut = {
                        overlay = null
                        opened(callbacks.launchShortcut(it, o.bounds))
                    },
                    onFavorite = {
                        overlay = null
                        callbacks.haptic(if (it) Haptic.TOGGLE_ON else Haptic.TOGGLE_OFF)
                        callbacks.setFavorite(o.app, it)
                    },
                    onRename = { overlay = Overlay.Rename(o.app) },
                    onFolders = { overlay = Overlay.FolderPick(o.app, o.bounds) },
                    onHide = {
                        overlay = null
                        callbacks.haptic(if (it) Haptic.TOGGLE_OFF else Haptic.TOGGLE_ON)
                        callbacks.setHidden(o.app, it)
                    },
                    onInfo = {
                        overlay = null
                        callbacks.appInfo(o.app, o.bounds)
                    },
                    onUninstall = {
                        overlay = null
                        callbacks.uninstall(o.app)
                    },
                )
            }
            is Overlay.Rename -> AnchoredCard(null, onDismiss = { overlay = null }) {
                RenameCard(o.app, onDone = {
                    overlay = null
                    keyboard?.hide()
                    callbacks.rename(o.app, it)
                }, onCancel = {
                    overlay = null
                    keyboard?.hide()
                })
            }
            is Overlay.Home -> AnchoredCard(o.bounds, onDismiss = { overlay = null }) {
                HomeMenu(
                    onWallpaper = {
                        overlay = null
                        callbacks.wallpaper()
                    },
                    onSettings = {
                        overlay = null
                        callbacks.settings()
                    },
                    onFolders = {
                        overlay = null
                        callbacks.editFolders(null)
                    },
                    onMove = {
                        overlay = null
                        callbacks.haptic(Haptic.TOGGLE_ON)
                        moving = true
                    },
                )
            }
            is Overlay.Folder -> {
                val g = group(o.homeId)
                if (g == null) {
                    LaunchedEffect(o) { overlay = null }
                } else {
                    AnchoredCard(o.bounds, onDismiss = { overlay = null }) {
                        FolderPanel(
                            group = g,
                            onLaunch = { app, r ->
                                overlay = null
                                launch(app, r)
                            },
                            onMenu = { app, r -> menu(app, r) },
                            onEdit = {
                                overlay = null
                                callbacks.editFolders(g.folder.id)
                            },
                        )
                    }
                }
            }
            is Overlay.FolderActions -> {
                val g = group(o.homeId)
                if (g == null) {
                    LaunchedEffect(o) { overlay = null }
                } else {
                    AnchoredCard(o.bounds, onDismiss = { overlay = null }) {
                        FolderMenu(
                            group = g,
                            onOpen = { overlay = Overlay.Folder(g.id, o.bounds) },
                            onEdit = {
                                overlay = null
                                callbacks.editFolders(g.folder.id)
                            },
                        )
                    }
                }
            }
            is Overlay.FolderPick -> AnchoredCard(o.bounds, onDismiss = { overlay = null }) {
                FolderPick(
                    app = o.app,
                    folders = settings.folders,
                    onToggle = { f ->
                        callbacks.haptic(if (o.app.id in f.apps) Haptic.TOGGLE_OFF else Haptic.TOGGLE_ON)
                        callbacks.toggleFolderMember(o.app, f.id)
                    },
                    onManage = {
                        overlay = null
                        callbacks.editFolders(null)
                    },
                )
            }
            null -> Unit
        }
    }
}

private const val OFFSCREEN = 100_000

/** Where Move apps pulls the home block: top, middle, bottom (decision 38). */
private val HOME_SNAPS = listOf(0f, 0.5f, 1f)
