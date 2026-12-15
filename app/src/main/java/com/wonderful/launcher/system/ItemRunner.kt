package com.wonderful.launcher.system

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import com.wonderful.launcher.MainActivity
import com.wonderful.launcher.data.AppOrder
import com.wonderful.launcher.data.CylinderAction
import com.wonderful.launcher.data.CylinderItem
import com.wonderful.launcher.data.LauncherStore
import com.wonderful.launcher.data.PinnedShortcut
import com.wonderful.launcher.data.SHORTCUT_PREFIX
import com.wonderful.launcher.data.SystemActions

/**
 * アプリ・ショートカット・ランチャーの機能を、ランチャーの画面が無くても実行する
 * （シリンダーメニューとコントローラーのコマンドで共通）。
 */
object ItemRunner {

    /** 実行する。できたら true */
    fun run(context: Context, item: CylinderItem, screenshotDelayMs: Long = 0L): Boolean {
        val key = item.app
        if (key != null) {
            // PayPay など、ユーザー補助を嫌がるアプリは先に OFF にしてから開く
            val pkg = shortcut(context, key)?.pkg ?: key.substringBefore('/')
            if (A11yGuard.needsPause(context, pkg)) {
                A11yGuard.launch(context, pkg) { launchKey(context, key) }
                return true
            }
            return launchKey(context, key)
        }
        when (item.action ?: return false) {
            CylinderAction.HOME -> openLauncher(context, null)
            CylinderAction.SEARCH -> openLauncher(context, "SEARCH")
            CylinderAction.RECENT -> openLauncher(context, "RECENT")
            CylinderAction.FOLDERS -> openLauncher(context, "FOLDERS")
            CylinderAction.WIDGETS -> openLauncher(context, "WIDGETS")
            CylinderAction.SETTINGS -> openLauncher(context, "SETTINGS")
            CylinderAction.NOTIFICATIONS -> SystemActions.expandNotifications(context)
            CylinderAction.QUICK_SETTINGS -> SystemActions.expandQuickSettings(context)
            CylinderAction.CAMERA -> SystemActions.openCamera(context)
            CylinderAction.ASSISTANT -> SystemActions.openAssistant(context)
            CylinderAction.FLASHLIGHT -> SystemActions.toggleFlashlight(context)
            CylinderAction.DND -> SystemActions.toggleDnd(context)
            CylinderAction.ALARM -> SystemActions.openAlarms(context)
            CylinderAction.LOCK_SCREEN -> SystemActions.lockScreen(context)
            CylinderAction.SCREENSHOT -> {
                if (screenshotDelayMs > 0) {
                    Handler(Looper.getMainLooper()).postDelayed({ SystemActions.screenshot(context) }, screenshotDelayMs)
                } else SystemActions.screenshot(context)
            }
            CylinderAction.SYSTEM_RECENTS -> SystemActions.globalAction(context, AccessibilityService.GLOBAL_ACTION_RECENTS)
            CylinderAction.POWER_MENU -> SystemActions.globalAction(context, AccessibilityService.GLOBAL_ACTION_POWER_DIALOG)
            CylinderAction.CYLINDER -> CylinderService.showNow(context)
            CylinderAction.MEDIA_PLAY_PAUSE -> MediaControl.playPause(context)
            CylinderAction.MEDIA_NEXT -> MediaControl.next(context)
            CylinderAction.MEDIA_PREV -> MediaControl.previous(context)
            CylinderAction.MEDIA_OPEN -> MediaControl.openApp(context)
            CylinderAction.VOLUME_UP -> MediaControl.volume(context, true)
            CylinderAction.VOLUME_DOWN -> MediaControl.volume(context, false)
        }
        return true
    }

    /** 表示用の名前（名前を変えていればその名前） */
    fun label(context: Context, item: CylinderItem): String {
        item.action?.let { return it.label }
        val key = item.app ?: return "?"
        val d = LauncherStore.get(context).data.value
        d.iconOverrides[key]?.label?.takeIf { it.isNotBlank() }?.let { return it }
        shortcut(context, key)?.let { return it.label }
        return resolve(context, key)?.label?.toString() ?: key.substringBefore('/')
    }

    private fun launchKey(context: Context, key: String): Boolean {
        val store = LauncherStore.get(context)
        val la = context.getSystemService(LauncherApps::class.java)
        val ok = runCatching {
            val sc = shortcut(context, key)
            if (sc != null) {
                val user = userOf(context, sc.userSerial) ?: return false
                la.startShortcut(sc.pkg, sc.shortcutId, null, null, user)
            } else {
                val info = resolve(context, key) ?: return false
                la.startMainActivity(info.componentName, info.user, null, null)
            }
        }.isSuccess
        if (ok) store.update { AppOrder.recordLaunch(it, key, System.currentTimeMillis(), java.time.LocalDate.now().toEpochDay()) }
        return ok
    }

    fun shortcut(context: Context, key: String): PinnedShortcut? =
        if (key.startsWith(SHORTCUT_PREFIX)) LauncherStore.get(context).data.value.pinnedShortcuts.firstOrNull { it.key == key } else null

    private fun userOf(context: Context, serial: Long): UserHandle? =
        if (serial >= 0) context.getSystemService(UserManager::class.java).getUserForSerialNumber(serial) else Process.myUserHandle()

    /** "パッケージ/クラス(@ユーザー番号)" からアプリを探す */
    fun resolve(context: Context, key: String): LauncherActivityInfo? = runCatching {
        val la = context.getSystemService(LauncherApps::class.java)
        val at = key.lastIndexOf('@')
        val base = if (at > 0) key.substring(0, at) else key
        val user = if (at > 0) userOf(context, key.substring(at + 1).toLong()) ?: return null else Process.myUserHandle()
        val cn = ComponentName.unflattenFromString(base) ?: return null
        la.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(cn), user)
    }.getOrNull()

    private fun openLauncher(context: Context, panel: String?) {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            .apply { if (panel != null) putExtra(MainActivity.EXTRA_PANEL, panel) }
        SystemActions.safeStart(context, intent)
    }
}
