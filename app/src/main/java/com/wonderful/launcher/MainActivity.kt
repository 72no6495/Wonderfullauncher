package com.wonderful.launcher

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
import com.wonderful.launcher.data.HomePadAction
import com.wonderful.launcher.ui.sphere.SphereCommand
import com.wonderful.launcher.system.LauncherAccessibilityService
import com.wonderful.launcher.system.ControllerHub
import android.view.InputDevice
import android.view.MotionEvent
import android.view.KeyEvent
import com.wonderful.launcher.ui.Panel
import com.wonderful.launcher.system.CylinderService
import android.widget.Toast
import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import com.wonderful.launcher.ui.pets.PetScreen
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wonderful.launcher.data.LauncherSettings
import com.wonderful.launcher.data.OrientationMode
import com.wonderful.launcher.data.WidgetKind
import com.wonderful.launcher.data.WidgetTarget
import com.wonderful.launcher.ui.HomeScreen
import com.wonderful.launcher.ui.LauncherViewModel

class MainActivity : ComponentActivity() {

    private val vm: LauncherViewModel by viewModels()

    /** すでにホーム画面が見えている状態か（他アプリから戻った時と区別する） */
    private var atHome = false

    private var hudListener: ((ControllerHub.HudEvent) -> Unit)? = null

    override fun onDestroy() {
        hudListener?.let { ControllerHub.hudListeners.remove(it) }
        super.onDestroy()
    }

    /** 飼育モードを表示中か */
    private var inPetMode = false

    /** 飼育モードを使える向きの設定か（「横固定」の時はいつも通常のホーム） */
    private fun petModeAllowed(s: LauncherSettings) = s.pet.enabled && s.orientation != OrientationMode.LANDSCAPE

    /** 追加途中の Android ウィジェット（許可画面・設定画面から戻るまで保持） */
    private data class PendingWidget(
        val appWidgetId: Int,
        val info: AppWidgetProviderInfo,
        val w: Int,
        val h: Int,
        val target: WidgetTarget,
    )
    private var pendingWidget: PendingWidget? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val data by vm.data.collectAsStateWithLifecycle()
            val s = data.settings
            LaunchedEffect(s.hideStatusBar, s.hideNavBar, s.orientation, s.pet.enabled, s.pet.ignoreRotationLock) { applySystemUi(s) }
            // シリンダーメニューを ON/OFF したら常駐サービスを動かす / 止める
            LaunchedEffect(s.cylinder.enabled, s.cylinder.keepAlive) { CylinderService.sync(this@MainActivity) }
            // 横持ちの時だけ飼育モード。縦の時は飼育モードの画面ごと無いので、計算も描画も一切しない
            val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
            val petMode = landscape && petModeAllowed(s)
            SideEffect { inPetMode = petMode }
            if (petMode) PetScreen(vm, onAddSystemWidget = ::startAddWidget) else HomeScreen(vm, onAddSystemWidget = ::startAddWidget)
        }
        // 押したコントローラーのボタンを画面の端にネオンで出す（タッチは下の画面に通る普通の View を一番上に重ねる）
        val hudView = com.wonderful.launcher.system.PadHudView(this)
        (window.decorView as android.view.ViewGroup).addView(
            hudView, android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.MATCH_PARENT),
        )
        val l: (ControllerHub.HudEvent) -> Unit = { e ->
            val cfg = vm.data.value.settings.controller
            if (cfg.hud && CylinderService.launcherVisible.value) { hudView.apply(cfg); hudView.show(e) }
        }
        ControllerHub.hudListeners.add(l)
        hudListener = l
        openRequestedPanel(intent)
    }

    /** ホーム画面表示中に HOME ボタンが押されたとき */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openRequestedPanel(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME) && !inPetMode) {
            vm.onHomePressed(alreadyHome = atHome)
        }
    }

    // ─────────────────────────────────────────────
    // コントローラー
    // ─────────────────────────────────────────────

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // テスト画面：どのボタンが届いたかを見せる（コントローラーのボタンはここで止める）
        ControllerHub.tester?.let { t ->
            t(event)
            if (ControllerHub.isPad(event)) return true
        }
        if (ControllerHub.isPad(event)) {
            // 設定画面でボタンを登録している
            ControllerHub.capture?.let { cb ->
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) cb(event.keyCode)
                return true
            }
            // ユーザー補助で受け取っていない時は、ランチャーを開いている間だけここでコマンドを調べる
            if (!com.wonderful.launcher.system.ControllerAccessibilityService.filtering && ControllerHub.handleCommand(this, event)) return true
            // ユーザー補助が受け取った時も、待ち受け中のボタンはここでも止める（念のため）
            if (ControllerHub.collecting && event.keyCode != KeyEvent.KEYCODE_BACK) return true
            if (inPetMode) { if (handlePetPad(event)) return true }
            else if (handleHomeNav(event)) return true
        }
        return super.dispatchKeyEvent(event)
    }

    // ── 球体を回し続ける（スティック・押しっぱなしの十字キー） ──

    private val padHandler = android.os.Handler(android.os.Looper.getMainLooper())
    /** 押している回転のボタン（キーコード → 回す向き）と、押して少したって回し続けているもの */
    private val heldRot = LinkedHashMap<Int, Pair<Float, Float>>()
    private val heldLive = HashSet<Int>()
    /** スティックの回す向き */
    private var stickRot = 0f to 0f

    private fun pushStick() {
        val cfg = vm.data.value.settings.controller
        var x = stickRot.first
        var y = stickRot.second
        heldRot.forEach { (code, v) ->
            if (code in heldLive) { x += v.first * cfg.dpadStep * 1.2f; y += v.second * cfg.dpadStep * 1.2f }
        }
        vm.stick.value = x to y
    }

    private fun releaseHeld() {
        heldRot.clear()
        heldLive.clear()
        padHandler.removeCallbacksAndMessages(null)
        stickRot = 0f to 0f
        vm.stick.value = 0f to 0f
    }

    /** ホーム画面のコントローラー操作（ボタンの割り当ては 設定 → コントローラー で変えられる） */
    private fun handleHomeNav(e: KeyEvent): Boolean {
        val cfg = vm.data.value.settings.controller
        val code = e.keyCode
        // 離した時は、何が開いていても回し続けるのをやめる
        if (e.action == KeyEvent.ACTION_UP && heldRot.remove(code) != null) { heldLive.remove(code); pushStick() }
        if (inPetMode || !cfg.homeNav) return false
        // パネルやメニューが開いている時は、十字キーで項目を移動・A で決定・B で戻る（Android の標準の動き）
        if (vm.panel.value != Panel.NONE || vm.menuApp.value != null || vm.overlayOpen) return false
        val down = e.action == KeyEvent.ACTION_DOWN
        val first = down && e.repeatCount == 0
        val sx = if (cfg.invertX) -1f else 1f
        val sy = if (cfg.invertY) -1f else 1f
        fun rotate(v: Pair<Float, Float>): Boolean {
            if (first) {
                val dx = v.first * sx
                val dy = v.second * sy
                // 1 回押すとアイコン 1 個ぶん。押し続けると少ししてから回し続ける（段々速く）
                vm.sphereCommands.tryEmit(SphereCommand.Rotate(dx * cfg.dpadStep, dy * cfg.dpadStep))
                heldRot[code] = dx to dy
                padHandler.postDelayed({ if (heldRot.containsKey(code)) { heldLive += code; pushStick() } }, 320L)
            }
            return true
        }
        fun once(action: () -> Unit): Boolean {
            if (first) action()
            return true
        }
        val action = com.wonderful.launcher.data.PadCommandMatcher.homeActionFor(cfg, code)
        com.wonderful.launcher.data.PadCommandMatcher.rotationOf(action)?.let { return rotate(it) }
        return when (action) {
            HomePadAction.LAUNCH -> once { vm.sphereCommands.tryEmit(SphereCommand.LaunchFront) }
            HomePadAction.RESET -> once { vm.sphereCommands.tryEmit(SphereCommand.Reset) }
            HomePadAction.SEARCH -> once { vm.openPanel(Panel.SEARCH) }
            HomePadAction.FOLDERS -> once { vm.openPanel(Panel.FOLDERS) }
            HomePadAction.RECENT -> once { vm.openPanel(Panel.RECENT) }
            HomePadAction.WIDGETS -> once { vm.openPanel(Panel.WIDGETS) }
            HomePadAction.SETTINGS -> once { vm.openPanel(Panel.SETTINGS) }
            HomePadAction.CYLINDER -> once { CylinderService.showNow(this) }
            HomePadAction.NOTIFICATIONS -> once { com.wonderful.launcher.data.SystemActions.expandNotifications(this) }
            HomePadAction.MEDIA_PLAY_PAUSE -> once { com.wonderful.launcher.system.MediaControl.playPause(this) }
            HomePadAction.MEDIA_NEXT -> once { com.wonderful.launcher.system.MediaControl.next(this) }
            HomePadAction.MEDIA_PREV -> once { com.wonderful.launcher.system.MediaControl.previous(this) }
            // 音量は押しっぱなしで続けて変わる
            HomePadAction.VOLUME_UP -> { if (down) com.wonderful.launcher.system.MediaControl.volume(this, true); true }
            HomePadAction.VOLUME_DOWN -> { if (down) com.wonderful.launcher.system.MediaControl.volume(this, false); true }
            // 回転は上で扱った
            HomePadAction.ROTATE_LEFT, HomePadAction.ROTATE_RIGHT, HomePadAction.ROTATE_UP, HomePadAction.ROTATE_DOWN,
            HomePadAction.SPIN_LEFT, HomePadAction.SPIN_RIGHT -> true
            // 何も割り当てていない B はホームでは何もしない（戻る先がない）
            null -> code == KeyEvent.KEYCODE_BUTTON_B
        }
    }

    // ── 飼育モードのドローン ──

    /** 飼育モードでドローンを動かしている十字キー */
    private val petDirs = HashSet<Int>()
    private var petStickRaw = 0f to 0f

    private fun pushPetStick() {
        var x = petStickRaw.first
        var y = petStickRaw.second
        if (KeyEvent.KEYCODE_DPAD_LEFT in petDirs) x -= 1f
        if (KeyEvent.KEYCODE_DPAD_RIGHT in petDirs) x += 1f
        if (KeyEvent.KEYCODE_DPAD_UP in petDirs) y -= 1f
        if (KeyEvent.KEYCODE_DPAD_DOWN in petDirs) y += 1f
        vm.petStick.value = x.coerceIn(-1f, 1f) to y.coerceIn(-1f, 1f)
    }

    /** 飼育モード：十字キー・スティックでドローンを動かし、A/B/X/Y/START で操作する */
    private fun handlePetPad(e: KeyEvent): Boolean {
        val code = e.keyCode
        val down = e.action == KeyEvent.ACTION_DOWN
        if (!down && petDirs.remove(code)) { pushPetStick(); return true }
        if (!vm.data.value.settings.pet.drone || vm.petUiBusy) return false
        val first = down && e.repeatCount == 0
        when (code) {
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                if (down) { petDirs += code; pushPetStick() }
                return true
            }
        }
        val button = when (code) {
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> com.wonderful.launcher.ui.pets.DroneButton.GRAB
            KeyEvent.KEYCODE_BUTTON_B -> com.wonderful.launcher.ui.pets.DroneButton.FOOD
            KeyEvent.KEYCODE_BUTTON_X -> com.wonderful.launcher.ui.pets.DroneButton.GUST
            KeyEvent.KEYCODE_BUTTON_Y -> com.wonderful.launcher.ui.pets.DroneButton.PAT
            KeyEvent.KEYCODE_BUTTON_START -> com.wonderful.launcher.ui.pets.DroneButton.TOGGLE
            else -> return false
        }
        if (first) vm.petButtons.tryEmit(button)
        return true
    }

    /** 左スティック・ハットスイッチ（十字キーをスティックとして送るコントローラー） */
    private var hat = 0 to 0
    /** スティックを大きく倒している向き（十字キーとして扱う時用） */
    private var stickDir = 0 to 0

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        val joystick = ev.isFromSource(InputDevice.SOURCE_JOYSTICK) && ev.action == MotionEvent.ACTION_MOVE
        // テスト画面：スティックの傾きを見せる
        ControllerHub.motionTester?.let { t ->
            if (joystick) { t(ev); return true }
        }
        if (!joystick) return super.dispatchGenericMotionEvent(ev)
        val cfg = vm.data.value.settings.controller
        fun dead(v: Float) = if (kotlin.math.abs(v) < 0.2f) 0f else v
        fun digital(v: Float, th: Float) = if (v > th) 1 else if (v < -th) -1 else 0
        val ax = dead(ev.getAxisValue(MotionEvent.AXIS_X))
        val ay = dead(ev.getAxisValue(MotionEvent.AXIS_Y))
        val hx = digital(ev.getAxisValue(MotionEvent.AXIS_HAT_X), 0.5f)
        val hy = digital(ev.getAxisValue(MotionEvent.AXIS_HAT_Y), 0.5f)
        val sd = digital(ax, 0.6f) to digital(ay, 0.6f)

        // ハットやスティックの「押した・離した」を十字キーのボタンとして扱う（設定の登録・ボタン表示・割り当て）
        fun dirChanges(old: Pair<Int, Int>, new: Pair<Int, Int>, onKey: (Int, Boolean) -> Unit) {
            fun code(axis: Int, v: Int) = if (axis == 0) (if (v > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT)
            else (if (v > 0) KeyEvent.KEYCODE_DPAD_DOWN else KeyEvent.KEYCODE_DPAD_UP)
            if (old.first != new.first) { if (old.first != 0) onKey(code(0, old.first), false); if (new.first != 0) onKey(code(0, new.first), true) }
            if (old.second != new.second) { if (old.second != 0) onKey(code(1, old.second), false); if (new.second != 0) onKey(code(1, new.second), true) }
        }
        val capture = ControllerHub.capture
        val homeOk = !inPetMode && cfg.homeNav && vm.panel.value == Panel.NONE && vm.menuApp.value == null && !vm.overlayOpen
        fun asKey(code: Int, down: Boolean, fromStick: Boolean) {
            if (capture != null) { if (down) capture(code); return }
            // ホットキー＋十字キーのコマンドにも使う（ボタン表示もここから出る）。ホットキー中・待ち受け中は飲み込む
            if (ControllerHub.handleSynthetic(this, code, down)) return
            val k = KeyEvent(if (down) KeyEvent.ACTION_DOWN else KeyEvent.ACTION_UP, code)
            when {
                inPetMode -> if (!fromStick) handlePetPad(k)
                // スティックは回転を下で連続して扱うので、回転以外の割り当て（起動など）だけ
                fromStick -> if (homeOk && cfg.stickFollowsDpad &&
                    com.wonderful.launcher.data.PadCommandMatcher.rotationOf(com.wonderful.launcher.data.PadCommandMatcher.homeActionFor(cfg, code)) == null
                ) handleHomeNav(k)
                else -> handleHomeNav(k)
            }
        }
        if ((hx to hy) != hat) { val old = hat; hat = hx to hy; dirChanges(old, hat) { c, d -> asKey(c, d, false) } }
        if (sd != stickDir) { val old = stickDir; stickDir = sd; dirChanges(old, sd) { c, d -> asKey(c, d, true) } }
        if (capture != null) return true

        if (inPetMode) {
            petStickRaw = ax to ay
            pushPetStick()
            return true
        }
        if (homeOk && ControllerHub.collecting) {
            // ホットキー中・待ち受け中はスティックで球体を回さない（コマンドの入力に使う）
            if (stickRot != (0f to 0f)) { stickRot = 0f to 0f; pushStick() }
            return true
        }
        if (homeOk) {
            // スティックで回す向きも十字キーの割り当てに従う
            val (rx, ry) = com.wonderful.launcher.data.PadCommandMatcher.stickRotation(cfg, ax, ay)
            stickRot = rx * (if (cfg.invertX) -1f else 1f) * cfg.stickSpeed to ry * (if (cfg.invertY) -1f else 1f) * cfg.stickSpeed
            pushStick()
            return true
        }
        if (stickRot != (0f to 0f)) { stickRot = 0f to 0f; pushStick() }
        return super.dispatchGenericMotionEvent(ev)
    }

    /** シリンダーメニューの「検索」などから開かれた時は、そのパネルを開く */
    private fun openRequestedPanel(intent: Intent?) {
        val name = intent?.getStringExtra(EXTRA_PANEL) ?: return
        intent.removeExtra(EXTRA_PANEL)
        Panel.entries.firstOrNull { it.name == name }?.let { vm.openPanel(it) }
    }

    override fun onStart() {
        super.onStart()
        CylinderService.launcherVisible.value = true
        vm.widgets.startListening()
    }

    override fun onResume() {
        super.onResume()
        atHome = true
        // 裏にいる間にアプリが入った・消えたのに知らせが来ないことがあるので、変わっていれば一覧を作り直す
        vm.checkAppChanges()
        // 「他のアプリに重ねて表示」を許可して戻ってきた時などに合わせる
        CylinderService.sync(this)
        // PayPay などのために OFF にしたユーザー補助を、できれば ON に戻す
        com.wonderful.launcher.system.A11yGuard.onHome(this)
        // ランチャーが落ちた後などに「動作していません」になったユーザー補助を、許可があれば自動で入れ直す
        com.wonderful.launcher.system.A11yGuard.scheduleRepair(this)
        // ※ アプリ一覧はインストール/削除の通知（LauncherApps.Callback）で更新されるので、
        //   ホームに戻るたびに全アプリを読み直す必要はない。最近の履歴もパネルを開いた時に読む。
    }

    override fun onStop() {
        atHome = false
        releaseHeld()
        petDirs.clear()
        petStickRaw = 0f to 0f
        vm.petStick.value = 0f to 0f
        CylinderService.launcherVisible.value = false
        vm.widgets.stopListening()
        vm.flush()
        super.onStop()
    }

    // ── ウィジェット追加の流れ ──
    // 1. ID を確保 → 2. 未許可なら「ウィジェットの作成を許可」画面 → 3. 必要ならウィジェット自身の設定画面 → 4. 配置

    private fun startAddWidget(info: AppWidgetProviderInfo, w: Int, h: Int, target: WidgetTarget) {
        val id = vm.widgets.allocateId()
        pendingWidget = PendingWidget(id, info, w, h, target)
        if (vm.widgets.bindIfAllowed(id, info)) {
            configureOrFinish()
        } else {
            val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
            runCatching {
                @Suppress("DEPRECATION")
                startActivityForResult(intent, REQ_BIND)
            }.onFailure { cancelWidget("ウィジェットを追加できませんでした") }
        }
    }

    private fun configureOrFinish() {
        val pending = pendingWidget ?: return
        if (pending.info.configure != null) {
            runCatching {
                vm.widgets.host.startAppWidgetConfigureActivityForResult(this, pending.appWidgetId, 0, REQ_CONFIG, null)
            }.onFailure { finishWidget() } // 設定画面を開けなくても置いておく
        } else {
            finishWidget()
        }
    }

    private fun finishWidget() {
        val p = pendingWidget ?: return
        pendingWidget = null
        vm.placeWidget(p.target, WidgetKind.SYSTEM, p.w, p.h, p.appWidgetId, p.info.provider.flattenToString())
    }

    private fun cancelWidget(message: String?) {
        pendingWidget?.let { vm.widgets.deleteId(it.appWidgetId) }
        pendingWidget = null
        if (message != null) Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    @Deprecated("ウィジェットの許可・設定画面の結果を受け取るため")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        when (requestCode) {
            REQ_BIND -> if (resultCode == Activity.RESULT_OK) configureOrFinish() else cancelWidget(null)
            REQ_CONFIG -> if (resultCode == Activity.RESULT_OK) finishWidget() else cancelWidget(null)
        }
    }

    companion object {
        /** 開いた時に出すパネル（Panel の名前） */
        const val EXTRA_PANEL = "com.wonderful.launcher.PANEL"
        private const val REQ_BIND = 4101
        private const val REQ_CONFIG = 4102
    }

    private fun applySystemUi(s: LauncherSettings) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (s.hideStatusBar) controller.hide(WindowInsetsCompat.Type.statusBars())
        else controller.show(WindowInsetsCompat.Type.statusBars())
        if (s.hideNavBar) controller.hide(WindowInsetsCompat.Type.navigationBars())
        else controller.show(WindowInsetsCompat.Type.navigationBars())
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false

        requestedOrientation = when (s.orientation) {
            // 飼育モードを使う時は横にもできるようにする（回転ロックに従うかは設定次第）
            OrientationMode.PORTRAIT -> when {
                !s.pet.enabled -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                s.pet.ignoreRotationLock -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
                else -> ActivityInfo.SCREEN_ORIENTATION_USER
            }
            OrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            OrientationMode.AUTO -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }
}

