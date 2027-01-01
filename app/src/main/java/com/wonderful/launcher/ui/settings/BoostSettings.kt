package com.wonderful.launcher.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.wonderful.launcher.data.AppInfo
import com.wonderful.launcher.data.LauncherSettings
import com.wonderful.launcher.data.SystemMonitor
import com.wonderful.launcher.system.ShizukuGrant
import com.wonderful.launcher.system.ShizukuShell
import com.wonderful.launcher.ui.components.AppIcon
import com.wonderful.launcher.ui.components.RetroButton
import com.wonderful.launcher.ui.components.RetroLabel
import com.wonderful.launcher.ui.components.SectionHeader
import com.wonderful.launcher.ui.theme.LocalPalette
import kotlinx.coroutines.launch

/**
 * 設定 → 権限 の「Shizuku でメモリ解放・キャッシュ削除」。
 * メモリ解放ウィジェット（GO ボタン）を、Shizuku の権限でしっかり効くようにする
 */
@Composable
fun BoostSettings(
    s: LauncherSettings,
    update: ((LauncherSettings) -> LauncherSettings) -> Unit,
    apps: List<AppInfo>,
    icons: Map<String, ImageBitmap>,
    onPickApp: ((String) -> Unit) -> Unit,
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ready by remember { mutableStateOf(ShizukuShell.ready()) }
    var busy by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<String?>(null) }
    LifecycleResumeEffect(Unit) {
        ready = ShizukuShell.ready()
        onPauseOrDispose { }
    }

    SectionHeader("Shizuku でメモリ解放・キャッシュ削除")
    RetroLabel(
        "ふつうのアプリは、ほかのアプリを少し休ませることしかできません。Shizuku があれば adb と同じ権限で、" +
            "動いているアプリにメモリを手放させて裏のプロセスを全部終わらせたり、全アプリのキャッシュを消したりできます。" +
            "メモリ解放ウィジェット（GO）もこの方法になります。このランチャー・Shizuku・キーボード・再生中のアプリは止めません。",
        size = 11.sp, color = p.text.copy(alpha = 0.65f), maxLines = 10,
    )
    RetroLabel(
        if (ready) "Shizuku：使えます ✓" + (if (ShizukuShell.isRoot()) "（root：ファイルの読み込みキャッシュも捨てます）" else "")
        else "Shizuku：まだ使えません",
        size = 12.sp, color = if (ready) p.mint else p.yellow, maxLines = 3,
    )
    if (!ready) {
        RetroButton("Shizuku を使えるようにする", {
            ShizukuShell.ensure(ShizukuGrant.installed(context)) { ok, msg ->
                ready = ShizukuShell.ready()
                if (!ok) {
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                    if (ShizukuGrant.installed(context) && msg.contains("動いていません")) ShizukuGrant.openShizuku(context)
                }
            }
        }, Modifier.fillMaxWidth(), color = p.mint, filled = true)
    }
    SwitchSetting(
        "メモリ解放に Shizuku を使う", s.deepBoost,
        "OFF にすると、前と同じふつうの方法で解放します",
    ) { v -> update { it.copy(deepBoost = v) } }
    SwitchSetting(
        "強力：裏のアプリを強制停止する", s.boostForceStop,
        "いちばん解放できますが、止めたアプリは次に開くまで通知やアラームが来なくなります。LINE など通知が欲しいアプリは下の「止めないアプリ」に入れてください",
    ) { v -> update { it.copy(boostForceStop = v) } }
    SwitchSetting(
        "メモリ解放と一緒にキャッシュも消す", s.boostWithCache,
        "全アプリのキャッシュを消します。アプリの次の起動や画像の表示が少し遅くなることがあります",
    ) { v -> update { it.copy(boostWithCache = v) } }

    RetroLabel("止めないアプリ", size = 12.sp, modifier = Modifier.padding(top = 6.dp))
    val byPkg = remember(apps) { apps.filter { it.shortcutId == null && !it.isWorkProfile }.associateBy { it.packageName } }
    s.boostKeepApps.forEach { pkg ->
        val app = byPkg[pkg]
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            if (app != null) AppIcon(icons[app.key], app.label, 30.dp)
            Spacer(Modifier.width(10.dp))
            RetroLabel(app?.label ?: "$pkg（入っていません）", modifier = Modifier.weight(1f), maxLines = 2)
            RetroButton("✕", { update { it.copy(boostKeepApps = it.boostKeepApps - pkg) } }, color = p.pink)
        }
    }
    RetroButton("+ 止めないアプリを追加", {
        onPickApp { key ->
            val pkg = apps.firstOrNull { it.key == key }?.packageName ?: return@onPickApp
            update { if (pkg in it.boostKeepApps) it else it.copy(boostKeepApps = it.boostKeepApps + pkg) }
        }
    }, Modifier.fillMaxWidth(), color = p.mint)

    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth()) {
        RetroButton(if (busy == "mem") "解放しています…" else "今すぐメモリ解放", {
            if (busy == null) {
                busy = "mem"; result = null
                scope.launch {
                    val pkgs = apps.map { it.packageName }
                    result = if (s.deepBoost && ShizukuShell.ready()) {
                        val r = SystemMonitor.deepBoost(context, pkgs, s.boostKeepApps.toSet(), s.boostForceStop, s.boostWithCache)
                        buildString {
                            append("メモリ ${SystemMonitor.formatBytes(r.freedMem.coerceAtLeast(0))} 解放（${r.stopped} アプリ）")
                            if (s.boostWithCache) append(" / キャッシュ ${SystemMonitor.formatBytes(r.freedStorage.coerceAtLeast(0))}")
                            r.error?.let { append("\n⚠ ").append(it) }
                        }
                    } else "メモリ ${SystemMonitor.formatBytes(SystemMonitor.boost(context, pkgs).coerceAtLeast(0))} 解放（ふつうの方法）"
                    busy = null
                }
            }
        }, Modifier.weight(1f), color = p.pink, filled = true, enabled = busy == null)
        Spacer(Modifier.width(8.dp))
        RetroButton(if (busy == "cache") "削除しています…" else "キャッシュ削除", {
            if (busy == null) {
                busy = "cache"; result = null
                scope.launch {
                    val (freed, err) = SystemMonitor.clearCaches(context)
                    result = if (err != null && freed <= 0) "⚠ $err" else "キャッシュ ${SystemMonitor.formatBytes(freed.coerceAtLeast(0))} 削除"
                    busy = null
                }
            }
        }, Modifier.weight(1f), color = p.cyan, filled = true, enabled = busy == null && ready)
    }
    result?.let { RetroLabel(it, size = 12.sp, color = p.mint, maxLines = 4, modifier = Modifier.padding(top = 4.dp)) }
}
