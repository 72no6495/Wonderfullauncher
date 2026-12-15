package com.wonderful.launcher.system

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.InputDevice
import android.view.KeyEvent
import android.widget.Toast
import com.wonderful.launcher.data.LauncherStore
import com.wonderful.launcher.data.PadBinding
import com.wonderful.launcher.data.PadCommandMatcher

/**
 * コントローラー（8BitDo Micro など）のボタン入力の受け口。
 * ユーザー補助が ON ならどのアプリを使っている時でも、OFF ならランチャーを開いている時だけ、
 * 登録したボタン・コマンドでアプリやショートカットを実行する。
 */
object ControllerHub {

    private val matcher = PadCommandMatcher()
    private val main = Handler(Looper.getMainLooper())

    /** 設定画面でボタンを登録している間の受け取り先（この間はコマンドとして扱わない） */
    @Volatile var capture: ((Int) -> Unit)? = null

    /** テスト画面を開いている間の受け取り先（この間は何も実行しない） */
    @Volatile var tester: ((KeyEvent) -> Unit)? = null
    @Volatile var motionTester: ((android.view.MotionEvent) -> Unit)? = null

    /** 本体のボタン（音量・電源など）は扱わない */
    private val systemKeys = setOf(
        KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_POWER, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN,
        KeyEvent.KEYCODE_VOLUME_MUTE, KeyEvent.KEYCODE_APP_SWITCH, KeyEvent.KEYCODE_CAMERA, KeyEvent.KEYCODE_ASSIST,
    )

    /** 外付けのコントローラー（キーボードモードのものも含む）からの入力か */
    fun isPad(e: KeyEvent): Boolean {
        if (e.keyCode in systemKeys) return false
        val d = e.device ?: return false
        if (d.isVirtual) return false
        val s = d.sources
        val gamepad = s and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD ||
            s and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK
        if (gamepad) return true
        // キーボードモードのコントローラー：外付けの機器だけ
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && d.isExternal &&
            (s and InputDevice.SOURCE_KEYBOARD == InputDevice.SOURCE_KEYBOARD || s and InputDevice.SOURCE_DPAD == InputDevice.SOURCE_DPAD)
    }

    /** つながっているコントローラーの名前 */
    fun connected(): List<String> = InputDevice.getDeviceIds().toList().mapNotNull { id ->
        val d = InputDevice.getDevice(id) ?: return@mapNotNull null
        if (d.isVirtual) return@mapNotNull null
        val s = d.sources
        val pad = s and InputDevice.SOURCE_GAMEPAD == InputDevice.SOURCE_GAMEPAD || s and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK ||
            (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && d.isExternal && s and InputDevice.SOURCE_KEYBOARD == InputDevice.SOURCE_KEYBOARD)
        if (pad) d.name else null
    }.distinct()

    /**
     * ボタン入力をコマンドとして調べる。ほかのアプリに届けない（飲み込む）なら true
     */
    fun handleCommand(context: Context, e: KeyEvent): Boolean {
        if (capture != null || tester != null || !isPad(e)) return false
        val data = LauncherStore.get(context).data.value
        val cfg = data.settings.controller
        if (!cfg.commands || data.padBindings.isEmpty() && e.keyCode != cfg.hotkey) return false
        val down = e.action == KeyEvent.ACTION_DOWN
        if (!down && e.action != KeyEvent.ACTION_UP) return false
        val r = matcher.onKey(e.keyCode, down, e.repeatCount, e.eventTime, cfg, data.padBindings)
        r.fire?.let { b -> main.post { fire(context.applicationContext, b, cfg.feedback) } }
        return r.consume
    }

    fun reset() = matcher.reset()

    private fun fire(context: Context, b: PadBinding, feedback: Boolean) {
        val ok = ItemRunner.run(context, b.item)
        if (!feedback) return
        val name = ItemRunner.label(context, b.item)
        Toast.makeText(context, if (ok) "🎮 $name" else "🎮 $name を実行できませんでした", Toast.LENGTH_SHORT).show()
        runCatching {
            val v = context.getSystemService(Vibrator::class.java)
            v?.vibrate(VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }
}
