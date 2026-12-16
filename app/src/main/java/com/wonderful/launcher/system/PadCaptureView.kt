package com.wonderful.launcher.system

import android.annotation.SuppressLint
import android.content.Context
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View

/**
 * ホットキーを押している間・待ち受け中だけ、ほかのアプリの上に重ねる見えない受け口。
 * ユーザー補助はスティックの動きを受け取れないので、十字キーをハットスイッチ（スティック）として送る
 * コントローラーの十字キーを、ここで受け取って十字キーのボタンとして ControllerHub に渡す
 */
@SuppressLint("ViewConstructor")
class PadCaptureView(context: Context, private val onKey: (Int, Boolean) -> Unit) : View(context) {

    private var hat = 0 to 0
    private var stick = 0 to 0

    init {
        isFocusable = true
        isFocusableInTouchMode = true
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        requestFocus()
    }

    override fun onGenericMotionEvent(ev: MotionEvent): Boolean {
        if (!ev.isFromSource(InputDevice.SOURCE_JOYSTICK) || ev.action != MotionEvent.ACTION_MOVE) return super.onGenericMotionEvent(ev)
        fun digital(v: Float, th: Float) = if (v > th) 1 else if (v < -th) -1 else 0
        val h = digital(ev.getAxisValue(MotionEvent.AXIS_HAT_X), 0.5f) to digital(ev.getAxisValue(MotionEvent.AXIS_HAT_Y), 0.5f)
        val s = digital(ev.getAxisValue(MotionEvent.AXIS_X), 0.6f) to digital(ev.getAxisValue(MotionEvent.AXIS_Y), 0.6f)
        if (h != hat) { dirChanges(hat, h); hat = h }
        if (s != stick) { dirChanges(stick, s); stick = s }
        return true
    }

    private fun dirChanges(old: Pair<Int, Int>, new: Pair<Int, Int>) = dirKeys(old, new, onKey)

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // 戻るで待ち受けを取り消す
        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            if (event.action == KeyEvent.ACTION_UP) ControllerHub.cancel()
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    companion object {
        /** 十字キーの向き (x, y) の変化を、十字キーのボタンの「押した・離した」にする */
        fun dirKeys(old: Pair<Int, Int>, new: Pair<Int, Int>, onKey: (Int, Boolean) -> Unit) {
            fun code(axis: Int, v: Int) = if (axis == 0) (if (v > 0) KeyEvent.KEYCODE_DPAD_RIGHT else KeyEvent.KEYCODE_DPAD_LEFT)
            else (if (v > 0) KeyEvent.KEYCODE_DPAD_DOWN else KeyEvent.KEYCODE_DPAD_UP)
            if (old.first != new.first) { if (old.first != 0) onKey(code(0, old.first), false); if (new.first != 0) onKey(code(0, new.first), true) }
            if (old.second != new.second) { if (old.second != 0) onKey(code(1, old.second), false); if (new.second != 0) onKey(code(1, new.second), true) }
        }
    }
}
