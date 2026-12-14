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
 * PayPay のように「ユーザー補助が ON だと使えない」アプリのための予備の仕組み（設定で ON にした時だけ働く）。
 *
 * ふだんはユーザー補助を 2 つに分けてあり、ジェスチャー用は弱い（キー入力も画面も見ない）ので、まずそれで足りるはず。
 * それでも嫌がるアプリのために、そのアプリを開く時だけこのランチャーのユーザー補助を OFF にし、
 * ホーム画面に戻ったら ON に戻す（戻すには「安全な設定の書き込み」の許可が要る。無ければ案内を出す）。
 */
object A11yGuard {

    const val GESTURE = "gesture"
    const val CONTROLLER = "controller"

    private val main = Handler(Looper.getMainLooper())

    /** 見張るアプリ（予備の仕組みが OFF なら空） */
    fun pauseApps(context: Context): List<String> {
        val s = LauncherStore.get(context).data.value.settings
        return if (s.a11yPauseEnabled) s.a11yPauseApps else emptyList()
    }

    private fun running(): List<String> = buildList {
        if (LauncherAccessibilityService.isRunning) add(GESTURE)
        if (ControllerAccessibilityService.isRunning) add(CONTROLLER)
    }

    /** このアプリを開く前にユーザー補助を OFF にすべきか */
    fun needsPause(context: Context, pkg: String): Boolean = pkg in pauseApps(context) && running().isNotEmpty()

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

    /** ON になっているユーザー補助を全部 OFF にして、誰のために・どれを OFF にしたかを覚えておく */
    fun pauseFor(context: Context, pkg: String) {
        val store = LauncherStore.get(context)
        val now = running()
        store.update { d -> d.copy(a11yPausedFor = pkg, a11yPausedServices = (d.a11yPausedServices + now).distinct()) }
        store.flush()
        LauncherAccessibilityService.turnOff()
        ControllerAccessibilityService.turnOff()
    }

    /** OFF にしたものが全部 ON に戻っているか */
    private fun allBack(services: List<String>): Boolean =
        services.all { (it == GESTURE && LauncherAccessibilityService.isRunning) || (it == CONTROLLER && ControllerAccessibilityService.isRunning) }

    /** OFF にしていたユーザー補助がまだ戻っていないか（ホーム画面の案内用） */
    fun stillPaused(context: Context): Boolean {
        val d = LauncherStore.get(context).data.value
        return d.a11yPausedFor.isNotEmpty() && !allBack(d.a11yPausedServices)
    }

    /** ユーザー補助が ON になった時（戻ったものが揃ったら印を消す） */
    fun onServiceBack(context: Context) {
        val store = LauncherStore.get(context)
        val d = store.data.value
        if (d.a11yPausedFor.isNotEmpty() && allBack(d.a11yPausedServices)) forget(context)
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
        val d = LauncherStore.get(context).data.value
        if (d.a11yPausedFor.isEmpty()) return true
        if (allBack(d.a11yPausedServices)) {
            forget(context)
            return true
        }
        if (!d.settings.a11yAutoResume || !canWriteSecure(context)) return false
        val comps = d.a11yPausedServices.map {
            if (it == CONTROLLER) ComponentName(context, ControllerAccessibilityService::class.java)
            else ComponentName(context, LauncherAccessibilityService::class.java)
        }
        if (!turnOnBySettings(context, comps)) return false
        forget(context)
        return true
    }

    /** 戻すのをやめる（案内を消す） */
    fun forget(context: Context) = LauncherStore.get(context).update { it.copy(a11yPausedFor = "", a11yPausedServices = emptyList()) }

    /** 設定値を書き換えてユーザー補助を ON にする（WRITE_SECURE_SETTINGS が要る） */
    private fun turnOnBySettings(context: Context, comps: List<ComponentName>): Boolean = runCatching {
        val cr = context.contentResolver
        val current = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        val list = current.split(':').filter { it.isNotBlank() }.toMutableList()
        val present = list.mapNotNull { ComponentName.unflattenFromString(it) }.toSet()
        comps.filter { it !in present }.forEach { list += it.flattenToString() }
        Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, list.joinToString(":"))
        Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1)
        true
    }.getOrDefault(false)
}
