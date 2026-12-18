package com.wonderful.launcher.system

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel

/**
 * コントローラー用のユーザー補助。ほかのアプリを使っている時も、コントローラーのボタン・コマンドを受け取る。
 * キー入力を受け取れる強い権限なので、ジェスチャー用とは分けてあり、使う人だけが ON にする
 * （どのボタンかだけを見て、外付けのコントローラー以外の入力はそのまま通す。入力した文字は保存しない）。
 */
class ControllerAccessibilityService : AccessibilityService() {

    private var scope: CoroutineScope? = null

    /** ほかのアプリの上に重ねるボタン表示（ホットキーを押した時だけ出す） */
    private var hudView: PadHudView? = null
    private val hudListener: (ControllerHub.HudEvent) -> Unit = { e -> onHud(e) }

    private fun onHud(e: ControllerHub.HudEvent) {
        val cfg = com.wonderful.launcher.data.LauncherStore.get(this).data.value.settings.controller
        // ランチャーの画面ではランチャー側の表示を使う
        if (!cfg.hudOverlay || CylinderService.launcherVisible.value) { removeHud(); return }
        if (e is ControllerHub.HudEvent.Key && !e.hot) return
        if (e is ControllerHub.HudEvent.Mode && !e.collecting && hudView == null) return
        val v = hudView ?: runCatching {
            val view = PadHudView(this)
            val lp = android.view.WindowManager.LayoutParams(
                android.view.WindowManager.LayoutParams.MATCH_PARENT,
                android.view.WindowManager.LayoutParams.MATCH_PARENT,
                android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    android.view.WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT,
            )
            getSystemService(android.view.WindowManager::class.java).addView(view, lp)
            view.onEmpty = { removeHud() }
            view
        }.getOrNull()?.also { hudView = it } ?: return
        v.apply(cfg)
        v.show(e)
    }

    private fun removeHud() {
        val v = hudView ?: return
        hudView = null
        runCatching { getSystemService(android.view.WindowManager::class.java).removeView(v) }
    }

    /** ホットキー中・待ち受け中だけ出す、スティック（ハット）の十字キーの受け口 */
    private var captureView: PadCaptureView? = null
    private val modeListener: (Boolean) -> Unit = { collecting ->
        if (collecting && !CylinderService.launcherVisible.value) addCapture() else removeCapture()
    }

    private fun addCapture() {
        if (captureView != null) return
        runCatching {
            val view = PadCaptureView(this) { code, down -> ControllerHub.handleSynthetic(this, code, down) }
            val lp = android.view.WindowManager.LayoutParams(
                1, 1,
                android.view.WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                android.view.WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    android.view.WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT,
            ).apply { gravity = android.view.Gravity.TOP or android.view.Gravity.START }
            getSystemService(android.view.WindowManager::class.java).addView(view, lp)
            captureView = view
        }
    }

    private fun removeCapture() {
        val v = captureView ?: return
        captureView = null
        runCatching { getSystemService(android.view.WindowManager::class.java).removeView(v) }
    }

    override fun onServiceConnected() {
        instance = this
        ControllerHub.modeListeners.add(modeListener)
        ControllerHub.hudListeners.add(hudListener)
        ControllerHub.reset()
        runCatching { A11yGuard.onServiceBack(this) }
        scope = runCatching { watchPauseApps(this) }.getOrNull()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean =
        runCatching { ControllerHub.handleCommand(this, event) }.getOrDefault(false)

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (instance === this) instance = null
        ControllerHub.hudListeners.remove(hudListener)
        ControllerHub.modeListeners.remove(modeListener)
        removeHud()
        removeCapture()
        ControllerHub.reset()
        scope?.cancel()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        ControllerHub.hudListeners.remove(hudListener)
        ControllerHub.modeListeners.remove(modeListener)
        removeHud()
        removeCapture()
        scope?.cancel()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        runCatching { onPauseAppEvent(this, event) }
    }
    override fun onInterrupt() = Unit

    companion object {
        @Volatile
        private var instance: ControllerAccessibilityService? = null

        val isRunning: Boolean get() = instance != null

        /** ボタン入力を受け取っているか（このときはランチャーの画面ではコマンドを調べない。二重に動かないように） */
        val filtering: Boolean get() = instance != null

        fun turnOff() {
            instance?.let { runCatching { it.disableSelf() } }
        }
    }
}
