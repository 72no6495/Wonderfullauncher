package com.wonderful.launcher.system

import android.accessibilityservice.AccessibilityService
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
 * 画面の内容もキー入力も一切見ない（決済アプリなどに嫌がられないよう、できることを最小にしてある）。
 * コントローラーのボタン入力は、別のユーザー補助（[ControllerAccessibilityService]）で受け取る。
 */
class LauncherAccessibilityService : AccessibilityService() {

    private var scope: CoroutineScope? = null

    override fun onServiceConnected() {
        instance = this
        runCatching { A11yGuard.onServiceBack(this) }
        scope = runCatching { watchPauseApps(this) }.getOrNull()
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (instance === this) instance = null
        scope?.cancel()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        scope?.cancel()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        runCatching { onPauseAppEvent(this, event) }
    }
    override fun onInterrupt() = Unit

    companion object {
        @Volatile
        private var instance: LauncherAccessibilityService? = null

        val isRunning: Boolean get() = instance != null

        /** 自分でユーザー補助を OFF にする（ON に戻すのは設定画面か、許可があれば A11yGuard） */
        fun turnOff() {
            instance?.let { runCatching { it.disableSelf() } }
        }

        /** GLOBAL_ACTION_* を実行。サービスが無効なら false */
        fun perform(action: Int): Boolean = instance?.performGlobalAction(action) ?: false
    }
}

/**
 * 予備の仕組み（設定 → 権限 で ON にした時だけ）：ユーザー補助を嫌がるアプリが開いたことに気づくため、
 * そのアプリの画面の切り替わりだけを受け取る。OFF の時は何も受け取らない
 */
internal fun watchPauseApps(service: AccessibilityService): CoroutineScope {
    val sc = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    sc.launch {
        LauncherStore.get(service).data
            .map { if (it.settings.a11yPauseEnabled) it.settings.a11yPauseApps else emptyList() }
            .distinctUntilChanged()
            .collect { apps ->
                val info = service.serviceInfo ?: return@collect
                if (apps.isEmpty()) {
                    info.eventTypes = 0
                    info.packageNames = null
                } else {
                    info.eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                    info.packageNames = apps.toTypedArray()
                }
                service.serviceInfo = info
            }
    }
    return sc
}

/** 見張っているアプリが開いたら、ユーザー補助をすぐに OFF にする（ホームに戻ったら ON に戻す） */
internal fun onPauseAppEvent(service: AccessibilityService, event: AccessibilityEvent?) {
    if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
    val pkg = event.packageName?.toString() ?: return
    if (pkg in A11yGuard.pauseApps(service)) A11yGuard.pauseFor(service, pkg)
}
