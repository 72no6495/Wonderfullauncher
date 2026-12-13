package com.wonderful.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LookAndDockTest {
    @Test
    fun shortcutKeys() {
        assertEquals("shortcut:com.android.chrome/abc", shortcutKey("com.android.chrome", "abc"))
        assertEquals("shortcut:com.android.chrome/abc@10", shortcutKey("com.android.chrome", "abc", 10))
    }

    @Test
    fun oldBackupsGetNewDefaults() {
        val d = BackupCodec.decode("""{"settings":{"showDock":true}}""")
        assertEquals(DockStyle.CLASSIC, d.settings.dockStyle)
        assertEquals(listOf(TrayItem.NOTIFICATIONS, TrayItem.BATTERY, TrayItem.CLOCK), d.settings.xpTray)
        assertEquals("", d.settings.iconPack)
        assertEquals(IconStyle.NORMAL, d.settings.iconStyle)
        assertTrue(d.settings.batterySaver)
        assertEquals(30, d.settings.batterySaverLevel)
        assertTrue(d.pinnedShortcuts.isEmpty())
        assertTrue(d.iconOverrides.isEmpty())
    }

    @Test
    fun sanitizeClampsAndDropsBadShortcuts() {
        val d = BackupCodec.decode(
            """{"settings":{"batterySaverLevel":500,"xpTray":["CLOCK","CLOCK","BATTERY"]},
               "pinnedShortcuts":[{"key":"shortcut:a/1","pkg":"a","shortcutId":"1","label":"A"},
                                  {"key":"shortcut:a/1","pkg":"a","shortcutId":"1","label":"dup"},
                                  {"key":"bogus","pkg":"a","shortcutId":"2","label":"B"}],
               "iconOverrides":{"x/y":{"text":"★","label":"星"}}}""",
        )
        assertEquals(80, d.settings.batterySaverLevel)
        assertEquals(listOf(TrayItem.CLOCK, TrayItem.BATTERY), d.settings.xpTray)
        assertEquals(listOf("A"), d.pinnedShortcuts.map { it.label })
        assertEquals("★", d.iconOverrides["x/y"]?.text)
        assertTrue(d.iconOverrides["x/y"]!!.hasIcon)
        assertFalse(IconOverride(label = "x").hasIcon)
    }

    @Test
    fun lowBatteryLightensOnlyWhenEnabled() {
        val s = LauncherSettings(trailLength = 0.5f, autoRotate = true, idleSleepSec = 0f, fpsLimit = 60)
        val saved = s.effective(lowBattery = true)
        assertEquals(0f, saved.trailLength)
        assertFalse(saved.autoRotate)
        assertEquals(20f, saved.idleSleepSec)
        assertEquals(30, saved.fpsLimit)
        // 保存されている設定は変わらない
        assertEquals(0.5f, s.trailLength)
        // 電池が十分ならそのまま
        assertEquals(s, s.effective(lowBattery = false))
        // 設定で OFF なら電池が少なくてもそのまま
        assertEquals(s.copy(batterySaver = false), s.copy(batterySaver = false).effective(lowBattery = true))
    }
}
