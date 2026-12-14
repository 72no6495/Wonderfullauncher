package com.wonderful.launcher.system

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.wonderful.launcher.data.LauncherStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * 画面ロック・スクリーンショット・電源メニューなど、
 * 普通のアプリには許されていない操作をジェスチャーから行うためのユーザー補助サービス。
 * 画面の内容は一切読み取らない（イベントも受け取らない設定）。
 * コントローラーのコマンドが ON の時だけ、ボタン入力を受け取って登録したボタン・コマンドを探す
 * （どのボタンかだけを見る。文字入力の内容は保存しない）。
 */
class LauncherAccessibilityService : AccessibilityService() {

    private var scope: CoroutineScope? = null

    override fun onServiceConnected() {
        instance = this
        val sc = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        scope = sc
        // ON に戻ったので、一時的に OFF にしていた印を消す
        val store = LauncherStore.get(this)
        if (store.data.value.a11yPausedFor.isNotEmpty()) store.update { it.copy(a11yPausedFor = "") }
        // コマンドが ON の時だけボタン入力を受け取る（OFF なら一切見ない）。
        // ユーザー補助を嫌がるアプリ（PayPay など）が開いたことだけは知る必要があるので、そのアプリの画面の切り替わりだけを受け取る
        sc.launch {
            store.data
                .map { it.settings.controller.commands to it.settings.a11yPauseApps }
                .distinctUntilChanged()
                .collect { (on, apps) -> configure(on, apps) }
        }
    }

    private fun configure(keys: Boolean, pauseApps: List<String>) {
        val info = serviceInfo ?: return
        info.flags = if (keys) info.flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        else info.flags and AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS.inv()
        if (pauseApps.isEmpty()) {
            info.eventTypes = AccessibilityEvent.TYPE_ANNOUNCEMENT
            info.packageNames = null
        } else {
            info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
            info.packageNames = pauseApps.toTypedArray()
        }
        serviceInfo = info
        filtering = keys
        if (!keys) ControllerHub.reset()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean =
        runCatching { ControllerHub.handleCommand(this, event) }.getOrDefault(false)

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (instance === this) { instance = null; filtering = false }
        scope?.cancel()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) { instance = null; filtering = false }
        scope?.cancel()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // ユーザー補助を嫌がるアプリが開いたら、すぐに OFF にする（ホームに戻ったら ON に戻す）
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg in A11yGuard.pauseApps(this)) A11yGuard.pauseFor(this, pkg)
    }
    override fun onInterrupt() = Unit

    companion object {
        @Volatile
        private var instance: LauncherAccessibilityService? = null

        val isRunning: Boolean get() = instance != null

        /** ボタン入力を受け取っているか（このときはランチャーの画面ではコマンドを調べない。二重に動かないように） */
        @Volatile var filtering = false
            private set

        /** 自分でユーザー補助を OFF にする（ON に戻すのは設定画面か、許可があれば A11yGuard） */
        fun turnOff() {
            instance?.let { runCatching { it.disableSelf() } }
        }

        /** GLOBAL_ACTION_* を実行。サービスが無効なら false */
        fun perform(action: Int): Boolean = instance?.performGlobalAction(action) ?: false
    }
}
