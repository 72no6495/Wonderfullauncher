package com.wonderful.launcher.ui.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.wonderful.launcher.data.AppInfo
import com.wonderful.launcher.data.CylinderAction
import com.wonderful.launcher.data.CylinderItem
import com.wonderful.launcher.data.LauncherData
import com.wonderful.launcher.data.PadBinding
import com.wonderful.launcher.data.HomePadAction
import com.wonderful.launcher.data.DEFAULT_HOME_KEYS
import androidx.compose.foundation.layout.Column
import com.wonderful.launcher.data.PadCommandMatcher
import com.wonderful.launcher.data.SpecialPermission
import com.wonderful.launcher.system.ControllerHub
import com.wonderful.launcher.ui.LauncherViewModel
import com.wonderful.launcher.ui.components.RetroButton
import com.wonderful.launcher.ui.components.RetroLabel
import com.wonderful.launcher.ui.components.SectionHeader
import com.wonderful.launcher.ui.theme.LocalPalette

/** 何を記録しているか */
private enum class Capturing { NONE, HOTKEY, KEYS, HOME_KEY }

/** 設定 →「コントローラー」 */
@Composable
fun ControllerSettings(
    data: LauncherData,
    apps: List<AppInfo>,
    vm: LauncherViewModel,
    onPickApp: ((String) -> Unit) -> Unit,
    onOpenTest: () -> Unit = {},
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val c = data.settings.controller
    var devices by remember { mutableStateOf(ControllerHub.connected()) }
    var a11y by remember { mutableStateOf(SpecialPermission.CONTROLLER_ACCESSIBILITY.isGranted(context)) }
    LifecycleResumeEffect(Unit) {
        devices = ControllerHub.connected()
        a11y = SpecialPermission.CONTROLLER_ACCESSIBILITY.isGranted(context)
        onPauseOrDispose { }
    }

    // ── 追加中のボタン・コマンド ──
    var editing by remember { mutableStateOf(false) }
    var hold by remember { mutableStateOf(true) }
    val keys = remember { mutableStateListOf<Int>() }
    var target by remember { mutableStateOf<CylinderItem?>(null) }
    var capturing by remember { mutableStateOf(Capturing.NONE) }
    // ボタンを割り当て直しているホーム画面の動作
    var bindingAction by remember { mutableStateOf<HomePadAction?>(null) }
    // ボタンを記録している間だけ、コントローラーの入力をここで受け取る
    DisposableEffect(capturing, hold, c.hotkey, bindingAction) {
        ControllerHub.capture = when (capturing) {
            Capturing.NONE -> null
            Capturing.HOTKEY -> { code ->
                vm.updateSettings { it.copy(controller = it.controller.copy(hotkey = code)) }
                capturing = Capturing.NONE
            }
            Capturing.KEYS -> { code -> if (!(hold && code == c.hotkey) && keys.size < 16) keys += code }
            Capturing.HOME_KEY -> { code ->
                bindingAction?.let { a ->
                    vm.updateSettings { it.copy(controller = it.controller.copy(homeKeys = PadCommandMatcher.assign(it.controller.homeKeys, a, code))) }
                }
                bindingAction = null
                capturing = Capturing.NONE
            }
        }
        onDispose { ControllerHub.capture = null }
    }
    fun resetDraft() { editing = false; keys.clear(); target = null; capturing = Capturing.NONE; hold = true }

    SectionHeader("コントローラー")
    RetroLabel(
        if (devices.isEmpty()) "つながっているコントローラーはありません（Bluetooth で接続してください）"
        else "接続中: " + devices.joinToString("、"),
        size = 12.sp, color = if (devices.isEmpty()) p.yellow else p.mint, maxLines = 3,
    )
    RetroButton("接続を調べ直す", { devices = ControllerHub.connected() }, color = p.cyan)
    RetroLabel(
        "8BitDo Micro などは「ゲームパッド（Android / D-input）」モードがおすすめです。キーボードモードでも使えます。",
        size = 11.sp, color = p.text.copy(alpha = 0.6f), maxLines = 3,
    )

    SectionHeader("ホーム画面の操作")
    SwitchSetting("コントローラーでホーム画面を操作", c.homeNav) { v -> vm.updateSettings { it.copy(controller = it.controller.copy(homeNav = v)) } }
    RetroButton("🎮 テストモードを開く", onOpenTest, Modifier.fillMaxWidth(), color = p.yellow, filled = true)
    RetroLabel("押したボタン・スティック・コマンドが、何として届いて何をするかをその場で確かめられます（テスト中は何も実行しません）", size = 11.sp, color = p.text.copy(alpha = 0.6f), maxLines = 3)
    if (c.homeNav) {
        SectionHeader("球体を回す速さ")
        SliderSetting("十字キー 1 回で回す量", c.dpadStep, 0.25f..3f, "1 でアイコン 1 個分", format = { "%.2f個分".format(it) }) { v ->
            vm.updateSettings { it.copy(controller = it.controller.copy(dpadStep = v)) }
        }
        SliderSetting("スティックで回す速さ", c.stickSpeed, 0.2f..3f, format = { "%.1f倍".format(it) }) { v ->
            vm.updateSettings { it.copy(controller = it.controller.copy(stickSpeed = v)) }
        }
        SwitchSetting("左右を逆にする", c.invertX) { v -> vm.updateSettings { it.copy(controller = it.controller.copy(invertX = v)) } }
        SwitchSetting("上下を逆にする", c.invertY) { v -> vm.updateSettings { it.copy(controller = it.controller.copy(invertY = v)) } }
        SwitchSetting(
            "スティックも十字キーの割り当てに従う", c.stickFollowsDpad,
            "スティックを右に倒す＝十字キーの → に割り当てた動作。十字キーがスティックとして届くコントローラー（8BitDo Micro など）でも、割り当てどおりに回ります",
        ) { v -> vm.updateSettings { it.copy(controller = it.controller.copy(stickFollowsDpad = v)) } }
        SliderSetting(
            "押し続けた時の加速", c.accel, 0f..4f, "押し続けると約 2 秒かけて段々速くなります。0 で加速しない",
            format = { if (it < 0.05f) "なし" else "最高 %.1f倍".format(1f + it) },
        ) { v -> vm.updateSettings { it.copy(controller = it.controller.copy(accel = v)) } }
        SliderSetting(
            "コントローラーで回した時のぷるぷる", c.wobble, 0f..1f, "大きいほどアイコンが遅れてついてきて、ぷるぷる弾みます。0 でふだんの設定のまま",
            format = { "${(it * 100).toInt()}%" },
        ) { v -> vm.updateSettings { it.copy(controller = it.controller.copy(wobble = v)) } }

        SectionHeader("押したボタンの表示")
        SwitchSetting(
            "押したボタンを画面の端にネオンで出す", c.hud,
            "ランチャー（ホーム画面・飼育モード）でコントローラーを使った時",
        ) { v -> vm.updateSettings { it.copy(controller = it.controller.copy(hud = v)) } }
        SwitchSetting(
            "ほかのアプリでもホットキーで重ねて表示", c.hudOverlay,
            "ほかのアプリを使っている時にホットキーを押すと、押したボタンと実行したコマンドを重ねて出します（コントローラー用のユーザー補助が必要）",
        ) { v -> vm.updateSettings { it.copy(controller = it.controller.copy(hudOverlay = v)) } }
        if (c.hud || c.hudOverlay) {
            ChoiceSetting("表示する場所", com.wonderful.launcher.data.HudCorner.entries, c.hudCorner, { it.label }) { v ->
                vm.updateSettings { it.copy(controller = it.controller.copy(hudCorner = v)) }
            }
            SliderSetting("表示の大きさ", c.hudScale, 0.6f..2f, format = { "${(it * 100).toInt()}%" }) { v ->
                vm.updateSettings { it.copy(controller = it.controller.copy(hudScale = v)) }
            }
            SwitchSetting("ネオンの色をシアンにする", c.hudColor == 0L, "OFF にすると好きな色を選べます") { v ->
                vm.updateSettings { it.copy(controller = it.controller.copy(hudColor = if (v) 0L else 0xFFFF3EA5)) }
            }
            if (c.hudColor != 0L) ColorSetting("ネオンの色", c.hudColor) { v -> vm.updateSettings { it.copy(controller = it.controller.copy(hudColor = v)) } }
        }

        SectionHeader("ボタンの割り当て")
        RetroLabel(
            "「変える」を押してから、コントローラーのボタンを押してください。ほかの動作に使っていたボタンは、そちらから外れます。" +
                "パネルの中では、十字キーで移動・A で決定・B で戻る（Android の標準の動き）になります。",
            size = 11.sp, color = p.text.copy(alpha = 0.6f), maxLines = 4,
        )
        HomePadAction.entries.forEach { a ->
            val keysFor = c.homeKeys[a].orEmpty()
            val waiting = capturing == Capturing.HOME_KEY && bindingAction == a
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    RetroLabel(a.label, size = 13.sp, maxLines = 2)
                    RetroLabel(
                        if (waiting) "ボタンを押して…" else if (keysFor.isEmpty()) "（なし）" else PadCommandMatcher.describe(keysFor),
                        size = 12.sp, color = if (waiting) p.pink else p.yellow, maxLines = 2,
                    )
                }
                RetroButton(
                    if (waiting) "やめる" else "変える",
                    {
                        if (waiting) { capturing = Capturing.NONE; bindingAction = null }
                        else { bindingAction = a; capturing = Capturing.HOME_KEY }
                    },
                    color = p.cyan, filled = waiting,
                )
                Spacer(Modifier.width(4.dp))
                RetroButton("✕", {
                    vm.updateSettings { it.copy(controller = it.controller.copy(homeKeys = PadCommandMatcher.assign(it.controller.homeKeys, a, null))) }
                }, color = p.pink, enabled = keysFor.isNotEmpty())
            }
        }
        RetroButton("割り当てを初期値に戻す", {
            vm.updateSettings { it.copy(controller = it.controller.copy(homeKeys = DEFAULT_HOME_KEYS)) }
        }, Modifier.fillMaxWidth(), color = p.pink)
    }

    SectionHeader("ボタン・コマンドで起動")
    SwitchSetting(
        "ボタン・コマンドでアプリやショートカットを実行", c.commands,
        "ホットキーを押しながらボタンを押す方法と、決めた順にボタンを続けて押す「コマンド」の 2 種類",
    ) { v -> vm.updateSettings { it.copy(controller = it.controller.copy(commands = v)) } }
    if (c.commands) {
        if (!a11y) {
            RetroLabel(
                "いまはランチャーを開いている時だけ使えます。ほかのアプリを使っている時も使うには、ユーザー補助の「wonderful launcher コントローラー」を ON にしてください（キー入力を受け取るので、PayPay など一部のアプリが嫌がることがあります。その時は OFF に）",
                size = 12.sp, color = p.yellow, maxLines = 4,
            )
            RetroButton("ユーザー補助を開く", { SpecialPermission.CONTROLLER_ACCESSIBILITY.request(context) }, Modifier.fillMaxWidth(), color = p.yellow, filled = true)
        } else {
            RetroLabel("ユーザー補助（コントローラー）が ON なので、どのアプリを使っている時でも使えます ✓", size = 12.sp, color = p.mint, maxLines = 2)
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            RetroLabel("ホットキー: ${PadCommandMatcher.keyName(c.hotkey)}", size = 14.sp, modifier = Modifier.weight(1f))
            RetroButton(
                if (capturing == Capturing.HOTKEY) "ボタンを押して…" else "変える",
                { capturing = if (capturing == Capturing.HOTKEY) Capturing.NONE else Capturing.HOTKEY },
                color = p.cyan, filled = capturing == Capturing.HOTKEY,
            )
        }
        RetroLabel("ホットキーは、押している間ほかのアプリに届かなくなります。ゲームであまり使わないボタン（★・HOME・SELECT など）がおすすめ", size = 11.sp, color = p.text.copy(alpha = 0.6f), maxLines = 3)
        SwitchSetting(
            "ホットキーを押して離すと待ち受ける", c.hotkeyLatch,
            "ホットキーだけを押して離すと、少しの間コマンド待ちになります。指を離してから登録したボタンを押せば実行（同時押しが要らない）。もう一度ホットキーで決定、戻るで取り消し",
        ) { v -> vm.updateSettings { it.copy(controller = it.controller.copy(hotkeyLatch = v)) } }
        if (c.hotkeyLatch) {
            SliderSetting("待ち受ける時間", c.latchMs.toFloat(), 1000f..15000f, "ボタンを押すたびにここから数え直します", format = { "%.1f秒".format(it / 1000f) }) { v ->
                vm.updateSettings { it.copy(controller = it.controller.copy(latchMs = (v / 500f).toInt() * 500)) }
            }
        }
        SliderSetting("コマンドのボタンの間隔", c.commandGapMs.toFloat(), 300f..4000f, "これより間が空くと最初からやり直し", format = { "%.1f秒".format(it / 1000f) }) { v ->
            vm.updateSettings { it.copy(controller = it.controller.copy(commandGapMs = v.toInt())) }
        }
        SwitchSetting("実行した時に名前を出して振動", c.feedback) { v -> vm.updateSettings { it.copy(controller = it.controller.copy(feedback = v)) } }

        SectionHeader("登録したボタン・コマンド（${data.padBindings.size}）")
        val byKey = remember(apps) { apps.associateBy { it.key } }
        fun targetName(item: CylinderItem) = item.action?.label ?: item.app?.let { byKey[it]?.label } ?: "（見つかりません）"
        if (data.padBindings.isEmpty()) RetroLabel("まだありません", size = 12.sp, color = p.cyan)
        data.padBindings.forEachIndexed { i, b ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                RetroLabel(
                    (if (b.hold) PadCommandMatcher.keyName(c.hotkey) + " ＋ " else "コマンド ") + PadCommandMatcher.describe(b.keys) + "\n→ " + targetName(b.item),
                    size = 12.sp, maxLines = 3, modifier = Modifier.weight(1f),
                )
                RetroButton("✕", { vm.removePadBinding(i) }, color = p.pink)
            }
        }
        Spacer(Modifier.height(6.dp))
        if (!editing) {
            RetroButton("＋ ボタン・コマンドを追加", { editing = true }, Modifier.fillMaxWidth(), color = p.mint)
        } else {
            RetroLabel("1. 入力のしかた", size = 12.sp, color = p.cyan)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RetroButton("ホットキー＋ボタン", { hold = true; keys.clear() }, color = p.cyan, filled = hold)
                RetroButton("コマンド（そのまま入力）", { hold = false; keys.clear() }, color = p.cyan, filled = !hold)
            }
            RetroLabel(
                if (hold) "${PadCommandMatcher.keyName(c.hotkey)} を押しながら、下で記録したボタンを順に押して、ボタンを離すと実行（ホットキーは押したままでも離してもOK。例: ${PadCommandMatcher.keyName(c.hotkey)}＋A）"
                else "記録したボタンを、この順に続けて押すと実行（例: ↑ ↑ ↓ ↓ A）。ボタンはほかのアプリにもそのまま届きます",
                size = 11.sp, color = p.text.copy(alpha = 0.6f), maxLines = 3,
            )
            RetroLabel("2. ボタン", size = 12.sp, color = p.cyan)
            RetroLabel(if (keys.isEmpty()) "（まだありません）" else PadCommandMatcher.describe(keys), size = 16.sp, color = p.yellow, maxLines = 2)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RetroButton(
                    if (capturing == Capturing.KEYS) "記録を止める" else "コントローラーで記録",
                    { capturing = if (capturing == Capturing.KEYS) Capturing.NONE else Capturing.KEYS },
                    color = p.yellow, filled = capturing == Capturing.KEYS,
                )
                RetroButton("消す", { keys.clear() }, color = p.pink, enabled = keys.isNotEmpty())
            }
            RetroLabel("3. 実行するもの: " + (target?.let(::targetName) ?: "未選択"), size = 12.sp, color = p.cyan, maxLines = 2)
            RetroButton("アプリを選ぶ", { onPickApp { key -> target = CylinderItem(app = key) } }, color = p.mint)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CylinderAction.entries.forEach { a ->
                    RetroButton(a.label + if (a.needsAccessibility) "*" else "", { target = CylinderItem(action = a) }, color = p.purple, filled = target?.action == a)
                }
            }
            val dup = data.padBindings.any { it.hold == hold && it.keys == keys.toList() }
            if (dup) RetroLabel("同じボタンの登録がもうあります", size = 11.sp, color = p.pink)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RetroButton("やめる", { resetDraft() }, color = p.pink)
                RetroButton(
                    "登録する",
                    {
                        val t = target ?: return@RetroButton
                        vm.addPadBinding(PadBinding(keys.toList(), t, hold))
                        resetDraft()
                    },
                    Modifier.weight(1f), color = p.mint, filled = true, enabled = keys.isNotEmpty() && target != null && !dup,
                )
            }
        }
    }
}
