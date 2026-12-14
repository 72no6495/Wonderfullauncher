package com.wonderful.launcher.system

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import com.wonderful.launcher.data.LauncherStore

/**
 * PayPay のように「ユーザー補助が ON だと使えない」アプリのための仕組み。
 *
 * ユーザー補助は「どのアプリには効かない」と分けることができず、ON になっているだけで嫌がられる。
 * そこで、そのアプリを開く時だけこのランチャーのユーザー補助を OFF にし、
 * ホーム画面に戻ったら ON に戻す（戻すには「安全な設定の書き込み」の許可が要る。無ければ案内を出す）。
 */
object A11yGuard {

    private val main = Handler(Looper.getMainLooper())

    fun pauseApps(context: Context): List<String> = LauncherStore.get(context).data.value.settings.a11yPauseApps

    /** このアプリを開く前にユーザー補助を OFF にすべきか */
    fun needsPause(context: Context, pkg: String): Boolean =
        pkg in pauseApps(context) && LauncherAccessibilityService.isRunning

    /**
     * アプリを開く。ユーザー補助を嫌がるアプリなら、先に OFF にして少し待ってから開く
     * （開いた瞬間に調べられても見つからないように）
     */
    fun launch(context: Context, pkg: String, open: () -> Unit) {
        if (!needsPause(context, pkg)) {
            open()
            return
        }
        pauseFor(context, pkg)
        main.postDelayed(open, 350)
    }

    /** ユーザー補助を OFF にして、誰のために OFF にしたかを覚えておく */
    fun pauseFor(context: Context, pkg: String) {
        LauncherStore.get(context).update { it.copy(a11yPausedFor = pkg) }
        LauncherStore.get(context).flush()
        LauncherAccessibilityService.turnOff()
    }

    /** 「安全な設定の書き込み」が許可されているか（パソコンから 1 回だけ許可する） */
    fun canWriteSecure(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED

    /** 許可するためのコマンド（パソコンの adb で 1 回だけ実行） */
    fun grantCommand(context: Context): String =
        "adb shell pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS"

    /**
     * ホーム画面に戻った時。OFF にしたままなら、できれば自動で ON に戻す。
     * 戻せたら true（戻せなかった時はホーム画面に案内を出す）
     */
    fun onHome(context: Context): Boolean {
        val store = LauncherStore.get(context)
        val d = store.data.value
        if (d.a11yPausedFor.isEmpty()) return true
        if (LauncherAccessibilityService.isRunning) {
            store.update { it.copy(a11yPausedFor = "") }
            return true
        }
        if (!d.settings.a11yAutoResume || !canWriteSecure(context)) return false
        if (!turnOnBySettings(context)) return false
        store.update { it.copy(a11yPausedFor = "") }
        return true
    }

    /** 戻すのをやめる（案内を消す） */
    fun forget(context: Context) = LauncherStore.get(context).update { it.copy(a11yPausedFor = "") }

    /** 設定値を書き換えてユーザー補助を ON にする（WRITE_SECURE_SETTINGS が要る） */
    private fun turnOnBySettings(context: Context): Boolean = runCatching {
        val me = ComponentName(context, LauncherAccessibilityService::class.java).flattenToString()
        val cr = context.contentResolver
        val current = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        val list = current.split(':').filter { it.isNotBlank() }
        if (list.none { ComponentName.unflattenFromString(it)?.flattenToString() == me }) {
            Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, (list + me).joinToString(":"))
        }
        Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        true
    }.getOrDefault(false)
}
