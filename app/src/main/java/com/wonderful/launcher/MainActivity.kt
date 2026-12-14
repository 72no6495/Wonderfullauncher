package com.wonderful.launcher

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.Intent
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
        if (ControllerHub.isPad(event)) {
            // 設定画面でボタンを登録している
            ControllerHub.capture?.let { cb ->
                if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) cb(event.keyCode)
                return true
            }
            // ユーザー補助で受け取っていない時は、ランチャーを開いている間だけここでコマンドを調べる
            if (!com.wonderful.launcher.system.ControllerAccessibilityService.filtering && ControllerHub.handleCommand(this, event)) return true
            if (handleHomeNav(event)) return true
        }
        return super.dispatchKeyEvent(event)
    }

    /** ホーム画面では十字キーで球体を回し、A で起動、X/Y/L/R/START でパネルを開く */
    private fun handleHomeNav(e: KeyEvent): Boolean {
        if (inPetMode || !vm.data.value.settings.controller.homeNav) return false
        // パネルやメニューが開いている時は、十字キーで項目を移動・A で決定・B で戻る（Android の標準の動き）
        if (vm.panel.value != Panel.NONE || vm.menuApp.value != null || vm.overlayOpen) return false
        val down = e.action == KeyEvent.ACTION_DOWN
        val first = down && e.repeatCount == 0
        fun rotate(dx: Float, dy: Float): Boolean {
            if (down) vm.sphereCommands.tryEmit(SphereCommand.Rotate(dx, dy))
            return true
        }
        fun once(action: () -> Unit): Boolean {
            if (first) action()
            return true
        }
        return when (e.keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> rotate(1f, 0f)
            KeyEvent.KEYCODE_DPAD_RIGHT -> rotate(-1f, 0f)
            KeyEvent.KEYCODE_DPAD_UP -> rotate(0f, 1f)
            KeyEvent.KEYCODE_DPAD_DOWN -> rotate(0f, -1f)
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER ->
                once { vm.sphereCommands.tryEmit(SphereCommand.LaunchFront) }
            KeyEvent.KEYCODE_BUTTON_X -> once { vm.openPanel(Panel.SEARCH) }
            KeyEvent.KEYCODE_BUTTON_Y -> once { vm.openPanel(Panel.FOLDERS) }
            KeyEvent.KEYCODE_BUTTON_L1 -> once { vm.openPanel(Panel.RECENT) }
            KeyEvent.KEYCODE_BUTTON_R1 -> once { vm.openPanel(Panel.WIDGETS) }
            KeyEvent.KEYCODE_BUTTON_START -> once { vm.openPanel(Panel.SETTINGS) }
            KeyEvent.KEYCODE_BUTTON_L2 -> rotate(3f, 0f)
            KeyEvent.KEYCODE_BUTTON_R2 -> rotate(-3f, 0f)
            // B はホームでは何もしない（戻る先がない）
            KeyEvent.KEYCODE_BUTTON_B -> true
            else -> false
        }
    }

    /** 左スティック・ハットスイッチ（十字キーをスティックとして送るコントローラー） */
    private var hat = 0 to 0

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        val joystick = ev.isFromSource(InputDevice.SOURCE_JOYSTICK) && ev.action == MotionEvent.ACTION_MOVE
        if (joystick && !inPetMode && vm.data.value.settings.controller.homeNav &&
            vm.panel.value == Panel.NONE && vm.menuApp.value == null && !vm.overlayOpen
        ) {
            fun dead(v: Float) = if (kotlin.math.abs(v) < 0.2f) 0f else v
            vm.stick.value = dead(ev.getAxisValue(MotionEvent.AXIS_X)) to dead(ev.getAxisValue(MotionEvent.AXIS_Y))
            val hx = ev.getAxisValue(MotionEvent.AXIS_HAT_X).let { if (it > 0.5f) 1 else if (it < -0.5f) -1 else 0 }
            val hy = ev.getAxisValue(MotionEvent.AXIS_HAT_Y).let { if (it > 0.5f) 1 else if (it < -0.5f) -1 else 0 }
            if ((hx to hy) != hat) {
                // 押した瞬間だけ 1 つ分回す
                if (hx != 0 && hx != hat.first) vm.sphereCommands.tryEmit(SphereCommand.Rotate(-hx.toFloat(), 0f))
                if (hy != 0 && hy != hat.second) vm.sphereCommands.tryEmit(SphereCommand.Rotate(0f, -hy.toFloat()))
                hat = hx to hy
            }
            return true
        }
        if (vm.stick.value != (0f to 0f)) vm.stick.value = 0f to 0f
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
        // ※ アプリ一覧はインストール/削除の通知（LauncherApps.Callback）で更新されるので、
        //   ホームに戻るたびに全アプリを読み直す必要はない。最近の履歴もパネルを開いた時に読む。
    }

    override fun onStop() {
        atHome = false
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
