package com.wonderful.launcher.ui.settings

import android.os.SystemClock
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wonderful.launcher.data.LauncherData
import com.wonderful.launcher.data.PadBinding
import com.wonderful.launcher.data.PadCommandMatcher
import com.wonderful.launcher.system.ControllerHub
import com.wonderful.launcher.system.ItemRunner
import com.wonderful.launcher.ui.components.RetroButton
import com.wonderful.launcher.ui.components.RetroLabel
import com.wonderful.launcher.ui.components.RetroWindow
import com.wonderful.launcher.ui.components.SectionHeader
import com.wonderful.launcher.ui.theme.LocalPalette

/** ログの 1 行 */
private data class PadLog(val time: Long, val text: String, val sub: String, val pad: Boolean)

/** 見せるスティック・トリガーの軸 */
private val AXES = listOf(
    "左スティック 左右" to MotionEvent.AXIS_X,
    "左スティック 上下" to MotionEvent.AXIS_Y,
    "右スティック 左右" to MotionEvent.AXIS_Z,
    "右スティック 上下" to MotionEvent.AXIS_RZ,
    "十字（ハット） 左右" to MotionEvent.AXIS_HAT_X,
    "十字（ハット） 上下" to MotionEvent.AXIS_HAT_Y,
    "L2 トリガー" to MotionEvent.AXIS_LTRIGGER,
    "R2 トリガー" to MotionEvent.AXIS_RTRIGGER,
)

/**
 * コントローラーのテストモード。
 * 押したボタン・スティックが何として届いたか、ホーム画面で何をするか、コマンドがどこまで入力できたかを見せる。
 * テスト中はボタンを止めて、何も実行しない（コマンドも「実行されます」と出すだけ）
 */
@Composable
fun ControllerTestScreen(data: LauncherData, onClose: () -> Unit, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val cfg = data.settings.controller
    val config by rememberUpdatedState(cfg)
    val bindings by rememberUpdatedState(data.padBindings)
    val matcher = remember { PadCommandMatcher() }
    val log = remember { mutableStateListOf<PadLog>() }
    val axes = remember { mutableStateMapOf<Int, Float>() }
    var last by remember { mutableStateOf<PadLog?>(null) }
    var commandState by remember { mutableStateOf(Triple(false, emptyList<Int>(), emptyList<Int>())) }
    var fired by remember { mutableStateOf<PadBinding?>(null) }
    var devices by remember { mutableStateOf(deviceList()) }

    DisposableEffect(Unit) {
        ControllerHub.tester = { e ->
            val pad = ControllerHub.isPad(e)
            if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) {
                val c = config
                val action = PadCommandMatcher.homeActionFor(c, e.keyCode)
                val parts = buildList {
                    add(if (pad) "コントローラー" else "コントローラー以外（扱わない）")
                    if (e.keyCode == c.hotkey) add("ホットキー")
                    add(if (action != null) "ホーム: ${action.label}" else "ホーム: 割り当てなし")
                }
                val line = PadLog(
                    SystemClock.uptimeMillis(),
                    "${PadCommandMatcher.keyName(e.keyCode)}  (${KeyEvent.keyCodeToString(e.keyCode).removePrefix("KEYCODE_")} / ${e.keyCode})",
                    (e.device?.name ?: "不明な機器") + " ・ " + parts.joinToString(" ・ "),
                    pad,
                )
                last = line
                log.add(0, line)
                if (log.size > 30) log.removeAt(log.lastIndex)
            }
            // コマンドの判定（テストなので実行はしない）
            if (pad && (e.action == KeyEvent.ACTION_DOWN || e.action == KeyEvent.ACTION_UP)) {
                val r = matcher.onKey(e.keyCode, e.action == KeyEvent.ACTION_DOWN, e.repeatCount, e.eventTime, config, bindings)
                if (r.fire != null) fired = r.fire
                commandState = matcher.snapshot()
            }
        }
        ControllerHub.motionTester = { ev ->
            AXES.forEach { (_, axis) -> axes[axis] = ev.getAxisValue(axis) }
        }
        onDispose {
            ControllerHub.tester = null
            ControllerHub.motionTester = null
        }
    }

    RetroWindow("PAD_TEST.EXE", onClose, modifier) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            RetroLabel(
                "コントローラーのボタンやスティックを動かしてみてください。テスト中は何も実行しません。閉じるには右上の ✕ か、スマホの戻る操作で。",
                size = 11.sp, color = p.text.copy(alpha = 0.65f), maxLines = 4, modifier = Modifier.padding(top = 10.dp),
            )

            SectionHeader("つながっている機器")
            if (devices.isEmpty()) RetroLabel("見つかりません（Bluetooth で接続してください）", size = 12.sp, color = p.yellow)
            devices.forEach { (name, kind) ->
                RetroLabel("・$name", size = 13.sp, maxLines = 2)
                RetroLabel("　$kind", size = 11.sp, color = p.cyan, maxLines = 2)
            }
            RetroButton("調べ直す", { devices = deviceList() }, color = p.cyan)

            SectionHeader("いま押したボタン")
            val l = last
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background((if (l?.pad == false) p.pink else p.mint).copy(alpha = 0.12f))
                    .border(1.dp, if (l?.pad == false) p.pink else p.mint, RoundedCornerShape(10.dp))
                    .padding(12.dp),
            ) {
                if (l == null) RetroLabel("まだ何も押されていません", size = 13.sp, color = p.text.copy(alpha = 0.6f))
                else Column {
                    RetroLabel(l.text, size = 16.sp, color = p.yellow, maxLines = 2)
                    RetroLabel(l.sub, size = 12.sp, maxLines = 4)
                }
            }

            SectionHeader("スティック・トリガー")
            AXES.forEach { (name, axis) -> AxisBar(name, axes[axis] ?: 0f, if (axis == MotionEvent.AXIS_LTRIGGER || axis == MotionEvent.AXIS_RTRIGGER) 0f..1f else -1f..1f) }

            SectionHeader("コマンドのテスト")
            val (holding, held, recent) = commandState
            RetroLabel(
                if (!cfg.commands) "（ボタン・コマンドは OFF です。テストはできますが、ふだんは動きません）" else "ボタン・コマンドは ON です",
                size = 11.sp, color = if (cfg.commands) p.mint else p.yellow, maxLines = 2,
            )
            RetroLabel(
                "ホットキー（${PadCommandMatcher.keyName(cfg.hotkey)}）: " + if (holding) "押している ●" else "離している",
                size = 13.sp, color = if (holding) p.pink else p.text,
            )
            RetroLabel("押しながら入れたボタン: " + if (held.isEmpty()) "—" else PadCommandMatcher.describe(held), size = 13.sp, maxLines = 2)
            RetroLabel("続けて押したボタン: " + if (recent.isEmpty()) "—" else PadCommandMatcher.describe(recent), size = 13.sp, maxLines = 2)
            val f = fired
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(p.yellow.copy(alpha = if (f != null) 0.15f else 0.05f)).padding(12.dp),
            ) {
                if (f == null) RetroLabel("登録したボタン・コマンドを入力すると、ここに何が実行されるかが出ます", size = 12.sp, color = p.text.copy(alpha = 0.6f), maxLines = 3)
                else RetroLabel("▶ 「${ItemRunner.label(context, f.item)}」が実行されます（テストなので実行はしません）", size = 14.sp, color = p.yellow, maxLines = 3)
            }

            SectionHeader("このコントローラーでできること")
            RetroLabel("ホーム画面", size = 12.sp, color = p.cyan)
            cfg.homeKeys.filterValues { it.isNotEmpty() }.forEach { (a, k) ->
                Row(Modifier.fillMaxWidth()) {
                    RetroLabel(PadCommandMatcher.describe(k), size = 12.sp, color = p.yellow, modifier = Modifier.width(120.dp), maxLines = 2)
                    RetroLabel(a.label, size = 12.sp, modifier = Modifier.weight(1f), maxLines = 2)
                }
            }
            RetroLabel("十字キー/スティックで回す量: ${"%.2f".format(cfg.dpadStep)}個分 ・ スティックの速さ: ${"%.1f".format(cfg.stickSpeed)}倍", size = 11.sp, color = p.text.copy(alpha = 0.6f), maxLines = 2)
            Spacer(Modifier.height(6.dp))
            RetroLabel("ボタン・コマンド" + if (cfg.commands) "" else "（いまは OFF）", size = 12.sp, color = p.cyan)
            if (data.padBindings.isEmpty()) RetroLabel("登録はありません", size = 12.sp, color = p.text.copy(alpha = 0.6f))
            data.padBindings.forEach { b ->
                Row(Modifier.fillMaxWidth()) {
                    RetroLabel(
                        (if (b.hold) PadCommandMatcher.keyName(cfg.hotkey) + "＋" else "") + PadCommandMatcher.describe(b.keys),
                        size = 12.sp, color = p.yellow, modifier = Modifier.width(120.dp), maxLines = 3,
                    )
                    RetroLabel(ItemRunner.label(context, b.item), size = 12.sp, modifier = Modifier.weight(1f), maxLines = 2)
                }
            }

            SectionHeader("履歴")
            if (log.isEmpty()) RetroLabel("—", size = 12.sp)
            log.forEach { e ->
                Column(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    RetroLabel(e.text, size = 12.sp, color = if (e.pad) p.text else p.pink, maxLines = 1)
                    RetroLabel(e.sub, size = 10.sp, color = p.text.copy(alpha = 0.55f), maxLines = 2)
                }
            }
            RetroButton("履歴を消す", { log.clear(); last = null; fired = null; matcher.reset(); commandState = matcher.snapshot() }, color = p.pink)
        }
    }
}

/** -1〜1（トリガーは 0〜1）の値を棒で見せる */
@Composable
private fun AxisBar(name: String, value: Float, range: ClosedFloatingPointRange<Float>) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        RetroLabel(name, size = 11.sp, modifier = Modifier.width(130.dp))
        Box(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(Color.White.copy(alpha = 0.08f))) {
            val t = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
            val center = if (range.start < 0f) 0.5f else 0f
            val from = minOf(center, t)
            val to = maxOf(center, t)
            Row(Modifier.fillMaxSize()) {
                if (from > 0f) Spacer(Modifier.weight(from))
                if (to - from > 0.001f) Box(Modifier.weight(to - from).fillMaxSize().background(if (kotlin.math.abs(value) > 0.2f) p.mint else p.cyan))
                if (to < 1f) Spacer(Modifier.weight(1f - to))
            }
        }
        RetroLabel("%+.2f".format(value), size = 11.sp, color = p.yellow, modifier = Modifier.width(52.dp).padding(start = 6.dp))
    }
}

/** つながっている入力機器（コントローラーらしいもの）の名前と種類 */
private fun deviceList(): List<Pair<String, String>> = InputDevice.getDeviceIds().toList().mapNotNull { id ->
    val d = InputDevice.getDevice(id) ?: return@mapNotNull null
    if (d.isVirtual) return@mapNotNull null
    val s = d.sources
    fun has(src: Int) = s and src == src
    val kinds = buildList {
        if (has(InputDevice.SOURCE_GAMEPAD)) add("ゲームパッド")
        if (has(InputDevice.SOURCE_JOYSTICK)) add("スティック")
        if (has(InputDevice.SOURCE_DPAD)) add("十字キー")
        if (has(InputDevice.SOURCE_KEYBOARD) && d.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC) add("キーボード")
    }
    val external = android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q || d.isExternal
    if (kinds.isEmpty() || !external) return@mapNotNull null
    d.name to kinds.joinToString("・") + " ・ ID %04X:%04X".format(d.vendorId, d.productId)
}.distinctBy { it.first }
