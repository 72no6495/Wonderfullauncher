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

    override fun onServiceConnected() {
        instance = this
        ControllerHub.reset()
        A11yGuard.onServiceBack(this)
        scope = watchPauseApps(this)
    }

    override fun onKeyEvent(event: KeyEvent): Boolean =
        runCatching { ControllerHub.handleCommand(this, event) }.getOrDefault(false)

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        if (instance === this) instance = null
        ControllerHub.reset()
        scope?.cancel()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        scope?.cancel()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = onPauseAppEvent(this, event)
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
