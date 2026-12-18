package com.wonderful.launcher.ui

import android.accessibilityservice.AccessibilityService
import android.widget.Toast
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import com.wonderful.launcher.ui.wallpaper.ScreenEffects
import com.wonderful.launcher.ui.wallpaper.WallpaperTouch
import com.wonderful.launcher.data.WallpaperType
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.CompositionLocalProvider
import com.wonderful.launcher.ui.theme.LocalAnimTime
import com.wonderful.launcher.ui.theme.rememberTicker
import androidx.compose.runtime.mutableLongStateOf
import android.os.SystemClock
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.wonderful.launcher.data.effective
import kotlinx.coroutines.delay
import com.wonderful.launcher.ui.wallpaper.ChargeEvent
import com.wonderful.launcher.ui.wallpaper.ChargeListener
import com.wonderful.launcher.ui.wallpaper.ChargingOverlay
import com.wonderful.launcher.data.GestureSlot
import com.wonderful.launcher.data.actionFor
import com.wonderful.launcher.ui.components.SwipeDir
import com.wonderful.launcher.ui.components.swipeGestures
import com.wonderful.launcher.ui.panels.AddSystemWidget
import com.wonderful.launcher.ui.panels.WidgetPanel
import com.wonderful.launcher.ui.panels.WidgetChooser
import com.wonderful.launcher.ui.panels.WidgetPopup
import com.wonderful.launcher.ui.panels.SlotWidget
import com.wonderful.launcher.ui.panels.EmptySlot
import com.wonderful.launcher.data.WidgetTarget
import com.wonderful.launcher.data.showsClock
import com.wonderful.launcher.data.showsTopWidget
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wonderful.launcher.data.AppInfo
import com.wonderful.launcher.data.CornerAction
import com.wonderful.launcher.data.GestureAction
import com.wonderful.launcher.data.LauncherSettings
import com.wonderful.launcher.data.PanelAnim
import com.wonderful.launcher.data.SortOrder
import com.wonderful.launcher.data.SystemActions
import com.wonderful.launcher.ui.components.CornerButton
import com.wonderful.launcher.ui.components.Dock
import com.wonderful.launcher.ui.components.EmptyMessage
import com.wonderful.launcher.ui.components.RetroClock
import com.wonderful.launcher.ui.components.Scrim
import com.wonderful.launcher.ui.panels.AppMenu
import com.wonderful.launcher.ui.panels.FolderActions
import com.wonderful.launcher.ui.panels.FolderPanel
import com.wonderful.launcher.ui.panels.RecentPanel
import com.wonderful.launcher.ui.panels.SearchPanel
import com.wonderful.launcher.ui.settings.SettingsPanel
import com.wonderful.launcher.ui.sphere.SphereView
import com.wonderful.launcher.ui.theme.LocalPalette
import com.wonderful.launcher.ui.theme.RetroTheme
import com.wonderful.launcher.ui.wallpaper.CrtOverlay
import com.wonderful.launcher.ui.wallpaper.WallpaperLayer
import com.wonderful.launcher.ui.panels.IconEditor
import com.wonderful.launcher.ui.components.rememberBatteryState
import com.wonderful.launcher.ui.components.rememberMediaInfo
import com.wonderful.launcher.ui.components.MediaCard
import com.wonderful.launcher.data.MediaCardPlace
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import com.wonderful.launcher.ui.components.XpTaskbar
import com.wonderful.launcher.ui.components.XpMenuAction
import com.wonderful.launcher.data.DockStyle
import com.wonderful.launcher.data.DockPosition
import com.wonderful.launcher.data.SpecialPermission
import com.wonderful.launcher.ui.wallpaper.rememberMirrorCapture
import kotlin.math.min
import kotlin.random.Random

@Composable
fun HomeScreen(vm: LauncherViewModel, onAddSystemWidget: AddSystemWidget) {
    val data by vm.data.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    val icons by vm.icons.collectAsStateWithLifecycle()
    val sphereApps by vm.sphereApps.collectAsStateWithLifecycle()
    val dockApps by vm.dockApps.collectAsStateWithLifecycle()
    val sphereOrdered by vm.sphereOrdered.collectAsStateWithLifecycle()
    val todayTop by vm.todayTop.collectAsStateWithLifecycle()
    val panel by vm.panel.collectAsStateWithLifecycle()
    val menuApp by vm.menuApp.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val badges by vm.badges.collectAsStateWithLifecycle()
    // 電池が少なくて充電していない時は、自動で軽量モード（設定で OFF にできる）
    val battery by rememberBatteryState()
    val lowBattery = data.settings.batterySaver && !battery.charging && battery.level < data.settings.batterySaverLevel
    // 描画には軽量モードを反映した設定を使う（保存されている設定はそのまま）
    val s = data.settings.effective(lowBattery)
    val context = LocalContext.current

    // しばらく触らなかったら動く壁紙と自動回転を止める（軽量化）
    var lastTouch by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }
    var idle by remember { mutableStateOf(false) }
    LaunchedEffect(s.idleSleepSec) {
        if (s.idleSleepSec <= 0f) { idle = false; return@LaunchedEffect } // OFF なら見張らない
        while (true) {
            idle = s.idleSleepSec > 0f && SystemClock.uptimeMillis() - lastTouch > (s.idleSleepSec * 1000).toLong()
            delay(1000)
        }
    }

    RetroTheme(s) {
        // 飾りのアニメーション（ボタンの浮遊・時計の明滅など）は 1 本の時計を共有。最大 30fps・放置中は停止
        val animTime = rememberTicker(1f, paused = idle, maxFps = if (s.fpsLimit == 0) 30 else min(s.fpsLimit, 30))
        CompositionLocalProvider(LocalAnimTime provides animTime) {
        val p = LocalPalette.current
        var resetRequests by remember { mutableIntStateOf(0) }
        var spinRequests by remember { mutableIntStateOf(0) }
        // 最後に開いていたアプリメニューの対象（閉じるアニメーション中も表示するため）
        val lastMenuApp = remember { arrayOfNulls<AppInfo>(1) }
        if (menuApp != null) lastMenuApp[0] = menuApp

        // ジェスチャーで出しているウィジェット / ウィジェットを選んでいる置き場所
        var popupSlot by remember { mutableStateOf<GestureSlot?>(null) }
        // 見た目を変えているアプリ
        var lookKey by remember { mutableStateOf<String?>(null) }
        var chooserTarget by remember { mutableStateOf<WidgetTarget?>(null) }
        // 小さな画面が開いている間は、コントローラーで球体を動かさない（十字キーは画面の中の移動に使う）
        SideEffect { vm.overlayOpen = lookKey != null || popupSlot != null || chooserTarget != null }

        fun runGesture(slot: GestureSlot) {
            when (s.actionFor(slot)) {
                GestureAction.NONE -> Unit
                GestureAction.SEARCH -> vm.openPanel(Panel.SEARCH)
                GestureAction.SETTINGS -> vm.openPanel(Panel.SETTINGS)
                GestureAction.RECENT -> vm.openPanel(Panel.RECENT)
                GestureAction.FOLDERS -> vm.openPanel(Panel.FOLDERS)
                GestureAction.WIDGETS -> vm.openPanel(Panel.WIDGETS)
                GestureAction.NOTIFICATIONS -> SystemActions.expandNotifications(context)
                GestureAction.QUICK_SETTINGS -> SystemActions.expandQuickSettings(context)
                GestureAction.RESET_SPHERE -> resetRequests++
                GestureAction.SPIN_SPHERE -> spinRequests++
                GestureAction.SHUFFLE_SPHERE -> vm.updateSettings {
                    it.copy(sortOrder = SortOrder.SHUFFLE, shuffleSeed = Random.nextInt())
                }
                GestureAction.LAUNCH_APP -> {
                    val app = s.gestureApps[slot.name]?.let { key -> apps.firstOrNull { it.key == key } }
                    if (app != null) vm.launch(app)
                    else Toast.makeText(context, "設定 → ジェスチャー で起動するアプリを選んでください", Toast.LENGTH_SHORT).show()
                }
                GestureAction.ALARM -> SystemActions.openAlarms(context)
                GestureAction.SHOW_WIDGET -> {
                    // まだ選んでいなければ、その場で選ぶ画面を出す
                    if (data.gestureWidgets[slot.name] != null) popupSlot = slot
                    else chooserTarget = WidgetTarget.Gesture(slot.name)
                }
                GestureAction.CAMERA -> SystemActions.openCamera(context)
                GestureAction.ASSISTANT -> SystemActions.openAssistant(context)
                GestureAction.FLASHLIGHT -> SystemActions.toggleFlashlight(context)
                GestureAction.DND -> SystemActions.toggleDnd(context)
                GestureAction.LOCK_SCREEN -> SystemActions.lockScreen(context)
                GestureAction.SCREENSHOT -> SystemActions.screenshot(context)
                GestureAction.SYSTEM_RECENTS ->
                    SystemActions.globalAction(context, AccessibilityService.GLOBAL_ACTION_RECENTS)
                GestureAction.POWER_MENU ->
                    SystemActions.globalAction(context, AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
            }
        }

        // 充電アニメーション
        var chargeEvent by remember { mutableStateOf<ChargeEvent?>(null) }
        ChargeListener(s.chargeAnim) { e -> if (e.plugged || s.chargeOnUnplug) chargeEvent = e }
        LaunchedEffect(vm) {
            vm.chargePreview.collect { chargeEvent = com.wonderful.launcher.ui.wallpaper.chargeEvent(context, true) }
        }

        // ホーム画面でホームボタン
        val onHomeButton by rememberUpdatedState { runGesture(GestureSlot.HOME_BUTTON) }
        LaunchedEffect(vm) {
            vm.homePresses.collect { onHomeButton() }
        }

        val launchFromPanel: (AppInfo) -> Unit = { app ->
            vm.launch(app)
            vm.closePanel()
        }

        BackHandler(enabled = panel != Panel.NONE || menuApp != null || popupSlot != null || chooserTarget != null) {
            when {
                chooserTarget != null -> chooserTarget = null
                popupSlot != null -> popupSlot = null
                menuApp != null -> vm.showMenu(null)
                else -> vm.closePanel()
            }
        }

        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    // 触れたことだけ記録して、タッチはそのまま下へ流す
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial)
                            lastTouch = SystemClock.uptimeMillis()
                            if (idle) idle = false
                        }
                    }
                },
        ) {
            val rootW = constraints.maxWidth.toFloat()
            val rootH = constraints.maxHeight.toFloat()

            // パネルを開いている間は後ろ（壁紙＋ホーム）をぼかす
            val backdropBlur by animateFloatAsState(
                if (s.panelBlur && (panel != Panel.NONE || menuApp != null)) 1f else 0f,
                tween((350 / s.animSpeed).toInt()), label = "backdrop",
            )
            // 合わせ鏡：壁紙＋ホームを少し遅れて撮り、次の壁紙にする
            val mirrorCapture = rememberMirrorCapture(
                enabled = s.wallpaperType == WallpaperType.MIRROR,
                paused = panel != Panel.NONE || idle,
                cfg = s.mirror,
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (backdropBlur > 0.01f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val r = backdropBlur * 14.dp.toPx()
                            renderEffect = BlurEffect(r, r, TileMode.Clamp)
                        }
                    }
                    .then(mirrorCapture),
            ) {
            WallpaperLayer(s, p, paused = panel != Panel.NONE || idle)

            // ドック（設定で画面の下か上に置く）
            val dock: @Composable (Modifier) -> Unit = { m ->
                // 下にある時、ドックの下（端からの距離＋ナビゲーションバー）をドックの色で埋める
                val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                val fill = if (s.dockFillBottom && s.dockPosition == DockPosition.BOTTOM) s.dockMarginDp.dp + navBottom else 0.dp
                    if (s.showDock && s.dockStyle == DockStyle.XP) {
                        // Windows XP 風のタスクバー
                        val frequent = remember(apps, data.launchCounts, data.hiddenApps, s.xpMenuFrequentCount) {
                            apps.filter { it.key !in data.hiddenApps && (data.launchCounts[it.key] ?: 0) > 0 }
                                .sortedByDescending { data.launchCounts[it.key] ?: 0 }.take(s.xpMenuFrequentCount)
                                .ifEmpty { sphereApps.take(s.xpMenuFrequentCount) }
                        }
                        val notifAccess = remember(panel) { SpecialPermission.NOTIFICATIONS.isGranted(context) }
                        XpTaskbar(
                            s, dockApps, frequent, apps.filter { it.key !in data.hiddenApps }, icons,
                            notificationCount = if (notifAccess) badges.values.sum() else null,
                            battery = battery,
                            modifier = m,
                            fillBelow = fill,
                            onLaunch = { vm.launch(it) },
                            onLongPress = { vm.showMenu(it) },
                            onMenuAction = { a ->
                                when (a) {
                                    XpMenuAction.SEARCH -> vm.openPanel(Panel.SEARCH)
                                    XpMenuAction.RECENT -> vm.openPanel(Panel.RECENT)
                                    XpMenuAction.FOLDERS -> vm.openPanel(Panel.FOLDERS)
                                    XpMenuAction.WIDGETS -> vm.openPanel(Panel.WIDGETS)
                                    XpMenuAction.LAUNCHER_SETTINGS -> vm.openPanel(Panel.SETTINGS)
                                    XpMenuAction.ANDROID_SETTINGS -> SystemActions.safeStart(
                                        context, android.content.Intent(android.provider.Settings.ACTION_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                                    )
                                    XpMenuAction.LOCK -> SystemActions.lockScreen(context)
                                    XpMenuAction.POWER -> SystemActions.globalAction(context, AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
                                }
                            },
                        )
                    } else if (s.showDock && dockApps.isNotEmpty()) {
                        Dock(
                            dockApps, icons, badges,
                            onLaunch = { vm.launch(it) }, onLongPress = { vm.showMenu(it) },
                            onReorder = { vm.setDockOrder(it) },
                            modifier = m,
                            fillBelow = fill,
                        )
                    }
            }

            // ── ホーム ──
            Column(Modifier.fillMaxSize().systemBarsPadding()) {
                if (s.dockPosition == DockPosition.TOP) dock(Modifier.padding(top = s.dockMarginDp.dp))
                // 上部: 時計＋スワイプ（下・左・右）の受付エリア、その下に球体。
                // 再生中はメディアパネルを重ねて出す。球体の位置はなるべく変えず、
                // 時計を縮めた分と、球体の上下の空きにパネルを収める（足りない時だけ球体を少しずらす）
                val media by rememberMediaInfo(s.mediaCard, s.mediaWithoutAccess, s.mediaKeepMinutes)
                val lastMedia = remember { arrayOfNulls<com.wonderful.launcher.ui.components.MediaInfo>(1) }
                media?.let { lastMedia[0] = it }
                var areaH by remember { mutableIntStateOf(0) }
                var topH by remember { mutableIntStateOf(0) }
                var clockH by remember { mutableIntStateOf(0) }
                var sphereW by remember { mutableIntStateOf(0) }
                var cardH by remember { mutableIntStateOf(0) }
                val density = LocalDensity.current
                val underClock = s.mediaCardPlace == MediaCardPlace.UNDER_CLOCK
                val fit = remember(media != null, areaH, topH, clockH, sphereW, cardH, s.sphereSize, s.iconSizeDp, underClock) {
                    mediaFit(
                        shown = media != null, areaH = areaH, topH = topH, clockH = clockH, sphereW = sphereW, cardH = cardH,
                        sphereSize = s.sphereSize, iconHalf = with(density) { (s.iconSizeDp / 2f + 6f).dp.toPx() },
                        underClock = underClock,
                    )
                }
                val clockK by animateFloatAsState(fit.clockScale, tween(320), label = "clockK")
                val pushPx by animateFloatAsState(fit.pushPx, tween(320), label = "push")
                Box(Modifier.weight(1f).fillMaxWidth().onSizeChanged { areaH = it.height }) {
                Column(Modifier.fillMaxSize()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .onSizeChanged { topH = it.height }
                            .swipeGestures(
                                enabled = { dir ->
                                    when (dir) {
                                        SwipeDir.DOWN -> s.swipeDownAction != GestureAction.NONE
                                        SwipeDir.LEFT -> s.swipeLeftAction != GestureAction.NONE
                                        SwipeDir.RIGHT -> s.swipeRightAction != GestureAction.NONE
                                        SwipeDir.UP -> false
                                    }
                                },
                            ) { dir ->
                                when (dir) {
                                    SwipeDir.DOWN -> runGesture(GestureSlot.SWIPE_DOWN)
                                    SwipeDir.LEFT -> runGesture(GestureSlot.SWIPE_LEFT)
                                    SwipeDir.RIGHT -> runGesture(GestureSlot.SWIPE_RIGHT)
                                    SwipeDir.UP -> Unit
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            Modifier
                                .onSizeChanged { clockH = it.height }
                                .graphicsLayer {
                                    // メディアパネルの場所を作るため、時計を上に寄せて縮める（球体は動かさない）
                                    scaleX = clockK; scaleY = clockK
                                    transformOrigin = TransformOrigin(0.5f, 0f)
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            if (s.showsClock) {
                                RetroClock(onClick = { runGesture(GestureSlot.CLOCK_TAP) })
                            }
                            // 時計の位置のウィジェット
                            if (s.showsTopWidget) {
                                val top = data.topWidget
                                val h = s.topWidgetHeightDp.dp
                                Box(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                                    if (top != null) SlotWidget(top, vm, h, onAddSystemWidget)
                                    else EmptySlot(h, { chooserTarget = WidgetTarget.Top })
                                }
                            }
                        }
                    }
                    if (underClock) Spacer(Modifier.height(with(density) { pushPx.toDp() }))
                    Box(Modifier.weight(1f).fillMaxWidth().onSizeChanged { sphereW = it.width }) {
                        SphereView(
                            apps = sphereApps,
                            icons = icons,
                            settings = s,
                            palette = p,
                            // 設定画面は半透明なので、後ろの球体で変更をその場で確認できるよう止めない
                            // パネル表示中は止める（背景をぼかしている時に球体が動くと、毎フレームぼかし直しになり重い）
                            paused = (panel != Panel.NONE && (panel != Panel.SETTINGS || s.panelBlur)) || idle,
                            spinRequests = spinRequests,
                            resetRequests = resetRequests,
                            badges = badges,
                            onLaunch = { app, rect, opts -> vm.launch(app, rect, opts) },
                            onLongPressApp = { vm.showMenu(it) },
                            onLongPressEmpty = { runGesture(GestureSlot.LONG_PRESS) },
                            onDoubleTapEmpty = if (s.doubleTapAction != GestureAction.NONE) {
                                { runGesture(GestureSlot.DOUBLE_TAP) }
                            } else null,
                            onSizeCommitted = { v -> vm.updateSettings { it.copy(sphereSize = v) } },
                            onTwoFingerSwipe = { up ->
                                runGesture(if (up) GestureSlot.TWO_FINGER_UP else GestureSlot.TWO_FINGER_DOWN)
                            },
                            // 触れる壁紙（ライフゲーム）にタップ位置を渡す
                            onTapEmpty = if ((s.wallpaperType == WallpaperType.LIFE || s.wallpaperType == WallpaperType.LIFE_FOLLOW) && s.life.touch) {
                                { pos -> WallpaperTouch.taps.tryEmit(pos) }
                            } else null,
                            commands = vm.sphereCommands,
                            stick = vm.stick,
                        )
                        if (sphereApps.isEmpty() && apps.isNotEmpty()) {
                            EmptyMessage(
                                "スフィアが空っぽです\n検索 →「球体を編集」でアプリを追加",
                                Modifier.align(Alignment.Center),
                            )
                        }
                        CornerButtons(s, rootW, rootH) { action, origin ->
                            when (action) {
                                CornerAction.SEARCH -> vm.openPanel(Panel.SEARCH, origin)
                                CornerAction.SETTINGS -> vm.openPanel(Panel.SETTINGS, origin)
                                CornerAction.RECENT -> vm.openPanel(Panel.RECENT, origin)
                                CornerAction.FOLDERS -> vm.openPanel(Panel.FOLDERS, origin)
                                CornerAction.WIDGETS -> vm.openPanel(Panel.WIDGETS, origin)
                                CornerAction.NONE -> Unit
                            }
                        }
                    }
                    if (!underClock) Spacer(Modifier.height(with(density) { pushPx.toDp() }))
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = media != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .offset {
                            val y = if (underClock) (topH - clockH) / 2f + clockH * clockK else areaH - cardH.toFloat()
                            IntOffset(0, y.toInt())
                        }
                        .onSizeChanged { if (it.height > 0) cardH = it.height },
                    enter = fadeIn(tween(250)) + androidx.compose.animation.scaleIn(tween(250), initialScale = 0.92f),
                    exit = fadeOut(tween(200)) + androidx.compose.animation.scaleOut(tween(200), targetScale = 0.92f),
                ) {
                    lastMedia[0]?.let {
                        MediaCard(it, s, onToggle = { vm.updateSettings { st -> st.copy(mediaCollapsed = !st.mediaCollapsed) } })
                    }
                }
                }
                // 下部: ドック＋上スワイプの受付エリア
                Box(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 40.dp)
                        .swipeGestures(enabled = { it == SwipeDir.UP && s.swipeUpAction != GestureAction.NONE }) {
                            runGesture(GestureSlot.SWIPE_UP)
                        },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (s.dockPosition == DockPosition.BOTTOM) dock(Modifier.padding(bottom = s.dockMarginDp.dp))
                }
            }

            }

            // ── パネル ──
            AnimatedVisibility(panel != Panel.NONE || menuApp != null, enter = fadeIn(tween(200)), exit = fadeOut(tween(250))) {
                Box(Modifier.fillMaxSize()) { Scrim { if (menuApp != null) vm.showMenu(null) else vm.closePanel() } }
            }

            val origin = vm.panelOrigin
            PanelHost(panel == Panel.SEARCH, s, origin) {
                SearchPanel(
                    data, apps, icons,
                    onLaunch = launchFromPanel,
                    onMenu = { vm.showMenu(it) },
                    onToggleSphere = { vm.toggleSphere(it) },
                    onClose = { vm.closePanel() },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            PanelHost(panel == Panel.RECENT, s, origin) {
                // 新しく入れた順（インストール日時。ショートカットは追加した日時）
                val installedItems = remember(apps, data.hiddenApps, s.recentCount) {
                    apps.filter { it.key !in data.hiddenApps && it.installTime > 0 }
                        .sortedByDescending { it.installTime }
                        .take(s.recentCount.coerceAtLeast(20))
                        .map { RecentItem(it, it.installTime) }
                }
                RecentPanel(
                    s, recent, todayTop, installedItems, icons,
                    onTab = { vm.setRecentTab(it) },
                    onLaunch = launchFromPanel,
                    onMenu = { vm.showMenu(it) },
                    onRemove = { vm.removeRecent(it) },
                    onClear = { vm.clearRecent() },
                    onClose = { vm.closePanel() },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            PanelHost(panel == Panel.FOLDERS, s, origin) {
                FolderPanel(
                    data, apps, sphereOrdered, icons,
                    actions = remember(vm) {
                        FolderActions(
                            create = { n, c, a -> vm.createFolder(n, c, a) },
                            rename = { id, n, c -> vm.updateFolder(id) { it.copy(name = n, colorIndex = c) } },
                            delete = { vm.deleteFolder(it) },
                            setApps = { id, a -> vm.updateFolder(id) { it.copy(apps = a) } },
                            removeApp = { id, k -> vm.removeFromFolder(id, k) },
                            move = { id, d -> vm.moveFolder(id, d) },
                            reorder = { id, a -> vm.updateFolder(id) { it.copy(apps = a) } },
                            reorderSphere = { vm.reorderSphere(it) },
                            setSphere = { vm.setSphereKeepingOrder(it) },
                            removeFromSphere = { vm.toggleSphere(it) },
                        )
                    },
                    onLaunch = launchFromPanel,
                    onMenu = { vm.showMenu(it) },
                    onClose = { vm.closePanel() },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            PanelHost(panel == Panel.WIDGETS, s, origin) {
                WidgetPanel(
                    data, vm,
                    onAddSystem = onAddSystemWidget,
                    onClose = { vm.closePanel() },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            PanelHost(panel == Panel.SETTINGS, s, origin) {
                SettingsPanel(
                    data, apps, icons, vm,
                    onAddSystemWidget = onAddSystemWidget,
                    onResetSphere = { resetRequests++ },
                    onClose = { vm.closePanel() },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // ── ジェスチャーで呼び出したウィジェット ──
            val lastPopup = remember { arrayOfNulls<GestureSlot>(1) }
            if (popupSlot != null) lastPopup[0] = popupSlot
            AnimatedVisibility(
                popupSlot != null,
                enter = fadeIn(tween(180)), exit = fadeOut(tween(220)),
            ) {
                Box(Modifier.fillMaxSize()) { Scrim { popupSlot = null } }
            }
            AnimatedVisibility(
                visible = popupSlot != null,
                enter = scaleIn(spring(dampingRatio = 0.6f, stiffness = 420f), initialScale = 0.5f) + fadeIn(tween(150)),
                exit = scaleOut(tween(180), targetScale = 0.85f) + fadeOut(tween(180)),
                modifier = Modifier.align(Alignment.Center),
            ) {
                val slot = lastPopup[0]
                val item = slot?.let { data.gestureWidgets[it.name] }
                if (slot != null && item != null) {
                    WidgetPopup(
                        item = item,
                        title = "WIDGET.EXE",
                        rows = s.popupWidgetRows,
                        vm = vm,
                        onAddSystem = onAddSystemWidget,
                        onChange = { popupSlot = null; chooserTarget = WidgetTarget.Gesture(slot.name) },
                        onClose = { popupSlot = null },
                        modifier = Modifier.systemBarsPadding().padding(16.dp),
                    )
                }
            }

            // ── ウィジェットを選ぶ画面（時計の位置・ジェスチャー） ──
            val lastChooser = remember { arrayOfNulls<WidgetTarget>(1) }
            if (chooserTarget != null) lastChooser[0] = chooserTarget
            PanelHost(chooserTarget != null, s, TransformOrigin.Center) {
                val target = lastChooser[0]
                if (target != null) {
                    WidgetChooser(
                        title = when (target) {
                            WidgetTarget.Top -> "時計の位置に表示するウィジェット"
                            is WidgetTarget.Gesture -> {
                                val label = GestureSlot.entries.firstOrNull { it.name == target.slot }?.label ?: ""
                                "「$label」で表示するウィジェット"
                            }
                            else -> "ウィジェットを選ぶ"
                        },
                        target = target,
                        vm = vm,
                        onAddSystem = onAddSystemWidget,
                        onClose = { chooserTarget = null },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            // ── アプリメニュー ──
            AnimatedVisibility(
                visible = menuApp != null,
                enter = scaleIn(spring(dampingRatio = 0.65f, stiffness = 500f), initialScale = 0.6f) + fadeIn(tween(150)),
                exit = scaleOut(tween(160), targetScale = 0.8f) + fadeOut(tween(160)),
                modifier = Modifier.align(Alignment.Center),
            ) {
                lastMenuApp[0]?.let { app ->
                    AppMenu(
                        app, icons[app.key], data, vm,
                        onDismiss = { vm.showMenu(null) },
                        modifier = Modifier.padding(24.dp).widthIn(max = 420.dp).systemBarsPadding(),
                        onEditLook = { lookKey = it.key },
                    )
                }
            }

            // ── アイコン・名前の変更 ──
            val lookApp = lookKey?.let { k -> apps.firstOrNull { it.key == k } }
            if (lookApp != null) {
                androidx.activity.compose.BackHandler { lookKey = null }
                Box(Modifier.fillMaxSize()) { Scrim { lookKey = null } }
                IconEditor(
                    lookApp, icons[lookApp.key], data, vm,
                    onClose = { lookKey = null },
                    modifier = Modifier.align(Alignment.Center).padding(16.dp).widthIn(max = 460.dp).systemBarsPadding(),
                )
            }

            // PayPay などのために OFF にしたユーザー補助を自動で戻せなかった時の案内
            if (data.a11yPausedFor.isNotEmpty() && com.wonderful.launcher.system.A11yGuard.stillPaused(context)) {
                val name = apps.firstOrNull { it.packageName == data.a11yPausedFor }?.label ?: data.a11yPausedFor
                Row(
                    Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 8.dp, start = 16.dp, end = 16.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.75f))
                        .border(1.dp, p.yellow, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    com.wonderful.launcher.ui.components.RetroLabel(
                        "「$name」のためにユーザー補助を OFF にしています",
                        size = 12.sp, color = p.yellow, maxLines = 2, modifier = Modifier.weight(1f, fill = false),
                    )
                    com.wonderful.launcher.ui.components.RetroButton("ON に戻す", { SpecialPermission.ACCESSIBILITY.request(context) }, color = p.mint, filled = true)
                    com.wonderful.launcher.ui.components.RetroButton("✕", { com.wonderful.launcher.system.A11yGuard.forget(context) }, color = p.pink)
                }
            }

            // ON なのに「動作していません」になったユーザー補助の案内（許可があれば自動で直すので、直せなかった時だけ出る）
            val a11yStopped by com.wonderful.launcher.system.A11yGuard.stopped.collectAsStateWithLifecycle()
            var a11yHide by remember { mutableStateOf(com.wonderful.launcher.system.A11yGuard.dismissed) }
            if (a11yStopped.isNotEmpty() && !a11yHide && data.a11yPausedFor.isEmpty()) {
                val names = a11yStopped.joinToString("・") {
                    if (it == com.wonderful.launcher.system.A11yGuard.CONTROLLER) "コントローラー" else "ジェスチャー"
                }
                var fixing by remember { mutableStateOf(false) }
                Row(
                    Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 8.dp, start = 16.dp, end = 16.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.75f))
                        .border(1.dp, p.yellow, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    com.wonderful.launcher.ui.components.RetroLabel(
                        "ユーザー補助（$names）が止まっています",
                        size = 12.sp, color = p.yellow, maxLines = 2, modifier = Modifier.weight(1f, fill = false),
                    )
                    com.wonderful.launcher.ui.components.RetroButton(if (fixing) "直しています…" else "直す", {
                        val g = com.wonderful.launcher.system.A11yGuard
                        if (g.canWriteSecure(context)) {
                            if (!fixing) {
                                fixing = true
                                g.repair(context) { ok ->
                                    fixing = false
                                    if (!ok) SpecialPermission.ACCESSIBILITY.request(context)
                                }
                            }
                        } else {
                            android.widget.Toast.makeText(
                                context, "一度 OFF にしてから ON に戻してください（設定 → 権限 で許可すると次から自動で直せます）",
                                android.widget.Toast.LENGTH_LONG,
                            ).show()
                            SpecialPermission.ACCESSIBILITY.request(context)
                        }
                    }, color = p.mint, filled = true)
                    com.wonderful.launcher.ui.components.RetroButton("✕", {
                        com.wonderful.launcher.system.A11yGuard.dismissed = true
                        a11yHide = true
                    }, color = p.pink)
                }
            }

            ScreenEffects(s, p, paused = idle)
            ChargingOverlay(chargeEvent, s, p) { chargeEvent = null }
            CrtOverlay(s)
        }
        }
    }
}

/** パネルを設定に応じたアニメーションで出し入れする */
@Composable
private fun PanelHost(
    visible: Boolean,
    s: LauncherSettings,
    origin: TransformOrigin,
    content: @Composable () -> Unit,
) {
    val dur = (380 / s.animSpeed).toInt()
    val (enter, exit) = panelTransitions(s.panelAnim, origin, dur)
    AnimatedVisibility(visible, enter = enter, exit = exit) {
        Box(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 16.dp)
                .glitch(this, s.panelAnim == PanelAnim.GLITCH),
        ) { content() }
    }
}

private fun panelTransitions(anim: PanelAnim, origin: TransformOrigin, dur: Int): Pair<EnterTransition, ExitTransition> =
    when (anim) {
        PanelAnim.ZOOM ->
            (scaleIn(spring(dampingRatio = 0.72f, stiffness = 320f), initialScale = 0.05f, transformOrigin = origin) + fadeIn(tween(dur / 2))) to
                (scaleOut(tween(dur * 2 / 3), targetScale = 0.05f, transformOrigin = origin) + fadeOut(tween(dur * 2 / 3)))
        PanelAnim.SLIDE ->
            (slideInVertically(spring(dampingRatio = 0.8f, stiffness = 300f)) { it } + fadeIn(tween(dur / 2))) to
                (slideOutVertically(tween(dur * 2 / 3)) { it } + fadeOut(tween(dur * 2 / 3)))
        PanelAnim.GLITCH ->
            (fadeIn(tween(dur)) + scaleIn(tween(dur), initialScale = 1.15f)) to
                (fadeOut(tween(dur / 2)) + scaleOut(tween(dur / 2), targetScale = 1.1f))
        PanelAnim.FADE -> fadeIn(tween(dur)) to fadeOut(tween(dur))
    }

/** グリッチ演出：出入りの途中で横にガタガタずれる */
@Composable
private fun Modifier.glitch(scope: AnimatedVisibilityScope, enabled: Boolean): Modifier {
    if (!enabled) return this
    val progress by scope.transition.animateFloat(
        transitionSpec = { tween(420) },
        label = "glitch",
    ) { if (it == EnterExitState.Visible) 1f else 0f }
    return graphicsLayer {
        if (progress < 1f) {
            val k = 1f - progress
            val r = Random((progress * 30).toInt())
            translationX = (r.nextFloat() - 0.5f) * 80f * k
            translationY = (r.nextFloat() - 0.5f) * 20f * k
            scaleY = 1f + (r.nextFloat() - 0.5f) * 0.2f * k
        }
    }
}

/**
 * スフィアの左上/右上/左下/右下にボタンを置く。
 * 球体の大きさに合わせて位置が変わり、はみ出す場合は内側に寄せる。
 */
@Composable
private fun CornerButtons(
    s: LauncherSettings,
    rootW: Float,
    rootH: Float,
    onClick: (CornerAction, TransformOrigin) -> Unit,
) {
    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val radius = min(w, h) / 2f * 0.78f * s.sphereSize
        val half = with(density) { (s.cornerSizeDp.dp / 2 + 14.dp).toPx() }
        val dx = min(radius * s.cornerSpread, w / 2f - half - with(density) { 6.dp.toPx() })
        val dy = min(radius * s.cornerSpread, h / 2f - half - with(density) { 10.dp.toPx() })
        val corners = listOf(
            Triple(s.cornerTopLeft, -1f, -1f),
            Triple(s.cornerTopRight, 1f, -1f),
            Triple(s.cornerBottomLeft, -1f, 1f),
            Triple(s.cornerBottomRight, 1f, 1f),
        )
        corners.forEachIndexed { i, (action, sx, sy) ->
            val pos = remember { FloatArray(2) }
            CornerButton(
                action = action,
                phase = i * 0.27f,
                onClick = {
                    val origin = if (rootW > 0 && rootH > 0) {
                        TransformOrigin((pos[0] / rootW).coerceIn(0f, 1f), (pos[1] / rootH).coerceIn(0f, 1f))
                    } else TransformOrigin.Center
                    onClick(action, origin)
                },
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(
                        x = with(density) { (dx * sx).toDp() },
                        y = with(density) { (dy * sy).toDp() },
                    )
                    .onGloballyPositioned {
                        val p = it.positionInRoot()
                        pos[0] = p.x + it.size.width / 2f
                        pos[1] = p.y + it.size.height / 2f
                    },
            )
        }
    }
}

/** メディアパネルを出す時の、時計の縮め方と球体をずらす量 */
private data class MediaFit(val clockScale: Float, val pushPx: Float)

/**
 * パネル（高さ cardH）を、球体の上（時計の下）か下（ドックの上）の空きに収める。
 * 時計の下に出す時は、まず球体の上の空き、次に時計を縮めた分を使い、それでも足りない分だけ球体を下げる。
 * ドックの上に出す時は、球体の下の空きで足りない分だけ球体を上げる。
 * 球体の大きさは SphereView と同じ式（短い辺の半分 × 0.78 × 大きさ）＋アイコンの半分で見積もる
 */
private fun mediaFit(
    shown: Boolean, areaH: Int, topH: Int, clockH: Int, sphereW: Int, cardH: Int,
    sphereSize: Float, iconHalf: Float, underClock: Boolean,
): MediaFit {
    if (!shown || areaH <= 0 || sphereW <= 0 || cardH <= 0) return MediaFit(1f, 0f)
    val boxH = (areaH - topH).coerceAtLeast(1)
    val r = kotlin.math.min(sphereW, boxH) / 2f * 0.78f * sphereSize
    var gap = (boxH / 2f - r - iconHalf).coerceAtLeast(0f)
    // 時計エリアのうち時計より下の余白もパネルに使える
    if (underClock) gap += ((topH - clockH) / 2f).coerceAtLeast(0f)
    var need = cardH - gap
    if (need <= 0f) return MediaFit(1f, 0f)
    var k = 1f
    if (underClock && clockH > 0) {
        k = (1f - need / clockH).coerceIn(0.5f, 1f)
        need -= clockH * (1f - k)
    }
    // 球体の箱が縮むと中心は半分しか動かないので、足りない分の 2 倍ずらす（ただし箱の 1/3 まで）
    val push = if (need > 0f) (need * 2f).coerceAtMost(boxH / 3f) else 0f
    return MediaFit(k, push)
}
