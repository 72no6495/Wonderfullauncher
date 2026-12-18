package com.wonderful.launcher.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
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
import com.wonderful.launcher.data.PAYPAY_PACKAGE
import com.wonderful.launcher.system.A11yGuard
import com.wonderful.launcher.system.ShizukuGrant
import com.wonderful.launcher.ui.components.AppIcon
import com.wonderful.launcher.ui.components.RetroButton
import com.wonderful.launcher.ui.components.RetroLabel
import com.wonderful.launcher.ui.components.SectionHeader
import com.wonderful.launcher.ui.theme.LocalPalette

/**
 * 設定 → 権限 の「ユーザー補助を嫌がるアプリ」。
 * PayPay など、ユーザー補助が ON だと使えないアプリを開く時だけ自動で OFF にする
 */
@Composable
fun A11yPauseSettings(
    s: LauncherSettings,
    update: ((LauncherSettings) -> LauncherSettings) -> Unit,
    apps: List<AppInfo>,
    icons: Map<String, ImageBitmap>,
    onPickApp: ((String) -> Unit) -> Unit,
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    var canWrite by remember { mutableStateOf(A11yGuard.canWriteSecure(context)) }
    LifecycleResumeEffect(Unit) {
        canWrite = A11yGuard.canWriteSecure(context)
        onPauseOrDispose { }
    }

    SectionHeader("ユーザー補助の自動修理")
    RetroLabel(
        "ランチャーが落ちたりシステムに止められたりすると、ユーザー補助が「動作していません」になり、" +
            "手で OFF→ON しないと戻らないことがあります（Android の仕様）。下の許可があれば、ホーム画面に戻った時に自動で入れ直します。",
        size = 11.sp, color = p.text.copy(alpha = 0.65f), maxLines = 8,
    )
    SwitchSetting(
        "止まったユーザー補助を自動で直す", s.a11yAutoRepair,
        "許可が無い時は、ホーム画面の上に「直す」ボタンが出ます",
    ) { v -> update { it.copy(a11yAutoRepair = v) } }
    RetroLabel(
        if (canWrite) "安全な設定の書き込み：許可済み ✓（自動で直せます）"
        else "安全な設定の書き込み：未許可。パソコンにスマホをつないで、次のコマンドを 1 回だけ実行すると、自動で直せるようになります",
        size = 12.sp, color = if (canWrite) p.mint else p.yellow, maxLines = 4,
    )
    if (!canWrite) {
        // Shizuku があれば、パソコンを使わずにボタン 1 つで許可できる
        var busy by remember { mutableStateOf(false) }
        RetroButton(
            if (busy) "Shizuku で許可しています…" else "Shizuku で許可する",
            {
                if (!busy) {
                    busy = true
                    ShizukuGrant.grant(context) { ok, msg ->
                        busy = false
                        canWrite = A11yGuard.canWriteSecure(context)
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        // Shizuku が止まっていたら、起動しやすいように Shizuku を開く
                        if (!ok && ShizukuGrant.installed(context) && msg.contains("動いていません")) ShizukuGrant.openShizuku(context)
                    }
                }
            },
            Modifier.fillMaxWidth(), color = p.mint, filled = true, enabled = !busy,
        )
        RetroLabel("Shizuku が無い時は、パソコンから次のコマンドを 1 回だけ実行してください", size = 11.sp, color = p.text.copy(alpha = 0.6f), maxLines = 2)
        val cmd = A11yGuard.grantCommand(context)
        RetroLabel(cmd, size = 11.sp, color = p.cyan, maxLines = 3)
        RetroButton("コマンドをコピー", {
            context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("adb", cmd))
            Toast.makeText(context, "コピーしました", Toast.LENGTH_SHORT).show()
        }, color = p.cyan)
    }

    SectionHeader("ユーザー補助を嫌がるアプリ")
    RetroLabel(
        "PayPay など、キー入力を受け取れるユーザー補助が ON だと使えないアプリがあります。" +
            "このランチャーのユーザー補助は 2 つに分けてあり、ジェスチャー用は画面もキー入力も見ないので、ふつうはそのままで使えます。" +
            "「コントローラー」の方は、そういうアプリを使う時は OFF にしてください。",
        size = 11.sp, color = p.text.copy(alpha = 0.65f), maxLines = 8,
    )
    SwitchSetting(
        "それでも使えないアプリを開く時だけ、自動で OFF にする（予備）", s.a11yPauseEnabled,
        "ON の間は、下のアプリが開いたことに気づくため、そのアプリの画面の切り替わりだけを受け取ります。これ自体を嫌がるアプリもあるので、困った時だけ ON に",
    ) { v -> update { it.copy(a11yPauseEnabled = v) } }
    if (!s.a11yPauseEnabled) return
    val byPkg = remember(apps) { apps.filter { it.shortcutId == null && !it.isWorkProfile }.associateBy { it.packageName } }
    s.a11yPauseApps.forEach { pkg ->
        val app = byPkg[pkg]
        Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
            if (app != null) AppIcon(icons[app.key], app.label, 30.dp)
            Spacer(Modifier.width(10.dp))
            RetroLabel(
                app?.label ?: if (pkg == PAYPAY_PACKAGE) "PayPay（入っていません）" else "$pkg（入っていません）",
                modifier = Modifier.weight(1f), maxLines = 2,
            )
            RetroButton("✕", { update { it.copy(a11yPauseApps = it.a11yPauseApps - pkg) } }, color = p.pink)
        }
    }
    Spacer(Modifier.height(4.dp))
    RetroButton("+ アプリを追加", {
        onPickApp { key ->
            val pkg = apps.firstOrNull { it.key == key }?.packageName ?: return@onPickApp
            update { if (pkg in it.a11yPauseApps) it else it.copy(a11yPauseApps = it.a11yPauseApps + pkg) }
        }
    }, Modifier.fillMaxWidth(), color = p.mint)
    if (PAYPAY_PACKAGE !in s.a11yPauseApps) {
        RetroButton("PayPay を入れる", { update { it.copy(a11yPauseApps = it.a11yPauseApps + PAYPAY_PACKAGE) } }, Modifier.fillMaxWidth(), color = p.cyan)
    }

    SwitchSetting(
        "ホーム画面に戻ったら自動で ON に戻す", s.a11yAutoResume,
        "上の「安全な設定の書き込み」の許可が必要です。許可が無い時は、ホーム画面の上に「ON に戻す」ボタンが出ます",
    ) { v -> update { it.copy(a11yAutoResume = v) } }
}
