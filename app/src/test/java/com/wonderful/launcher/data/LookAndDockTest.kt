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

    @Test
    fun dockLookDefaultsAndClamps() {
        val d = BackupCodec.decode("""{"settings":{"dockIconSizeDp":500,"dockOpacity":-1,"xpBarHeightDp":10,"xpStartScale":9,"dockPosition":"TOP","xpTheme":"OLIVE"}}""")
        assertEquals(96f, d.settings.dockIconSizeDp)
        assertEquals(0f, d.settings.dockOpacity)
        assertEquals(36f, d.settings.xpBarHeightDp)
        assertEquals(1.6f, d.settings.xpStartScale)
        assertEquals(DockPosition.TOP, d.settings.dockPosition)
        assertEquals(XpTheme.OLIVE, d.settings.xpTheme)
        val old = LauncherSettings()
        assertEquals(DockPosition.BOTTOM, old.dockPosition)
        assertEquals(DockAlign.SPREAD, old.dockAlign)
        assertEquals(0L, old.dockColor)
        assertEquals(XpTheme.BLUE, old.xpTheme)
    }

    @Test
    fun startButtonAndMenuDefaultsAndClamps() {
        val old = LauncherSettings()
        assertEquals(StartShape.XP, old.xpStartShape)
        assertEquals(0L, old.xpStartColor)
        assertEquals(XpMenuItem.entries.toList(), old.xpMenuItems)
        assertFalse(old.dockFillBottom)
        val d = BackupCodec.decode("""{"settings":{"xpMenuFrequentCount":99,"xpMenuHeightDp":5,"xpMenuItems":["FOLDERS","FOLDERS","SEARCH"],"xpStartShape":"ORB"}}""")
        assertEquals(16, d.settings.xpMenuFrequentCount)
        assertEquals(220f, d.settings.xpMenuHeightDp)
        assertEquals(listOf(XpMenuItem.FOLDERS, XpMenuItem.SEARCH), d.settings.xpMenuItems)
        assertEquals(StartShape.ORB, d.settings.xpStartShape)
    }

    @Test
    fun mediaPanelDefaultsAndClamps() {
        val old = LauncherSettings()
        assertEquals(DEFAULT_MEDIA_BUTTONS, old.mediaButtons)
        assertEquals(MediaCardStyle.GLASS, old.mediaCardStyle)
        assertEquals(MediaCardPlace.UNDER_CLOCK, old.mediaCardPlace)
        assertTrue(old.mediaWithoutAccess)
        assertTrue(old.mediaShowTitle)
        assertTrue(old.mediaToggleButton)
        assertFalse(old.mediaCollapsed)
        val d = BackupCodec.decode(
            """{"settings":{"mediaButtonScale":9,"mediaCardOpacity":-2,"mediaKeepMinutes":999,""" +
                """"mediaButtons":["NEXT","NEXT","SEEK_FWD"],"mediaCardStyle":"NEON","mediaCardPlace":"ABOVE_DOCK"}}""",
        )
        assertEquals(1.6f, d.settings.mediaButtonScale)
        assertEquals(0f, d.settings.mediaCardOpacity)
        assertEquals(60f, d.settings.mediaKeepMinutes)
        assertEquals(listOf(MediaButton.NEXT, MediaButton.SEEK_FWD), d.settings.mediaButtons)
        assertEquals(MediaCardStyle.NEON, d.settings.mediaCardStyle)
        assertEquals(MediaCardPlace.ABOVE_DOCK, d.settings.mediaCardPlace)
    }

    @Test
    fun controllerExtrasDefaultsAndClamps() {
        val c = LauncherSettings().controller
        assertTrue(c.stickFollowsDpad && c.hud)
        assertFalse(c.hudOverlay)
        assertEquals(HudCorner.BOTTOM_RIGHT, c.hudCorner)
        assertTrue(LauncherSettings().pet.drone)
        val d = BackupCodec.decode("""{"settings":{"controller":{"accel":99,"wobble":-3,"hudScale":0.1,"hudCorner":"TOP_LEFT"}}}""")
        assertEquals(4f, d.settings.controller.accel)
        assertEquals(0f, d.settings.controller.wobble)
        assertEquals(0.6f, d.settings.controller.hudScale)
        assertEquals(HudCorner.TOP_LEFT, d.settings.controller.hudCorner)
    }

    @Test
    fun payPayIsPausedByDefault() {
        assertEquals(listOf(PAYPAY_PACKAGE), LauncherSettings().a11yPauseApps)
        assertTrue(LauncherSettings().a11yAutoResume)
        // 予備の仕組みなので最初は OFF
        assertFalse(LauncherSettings().a11yPauseEnabled)
        assertTrue(LauncherData().a11yPausedServices.isEmpty())
        val d = BackupCodec.decode("""{"settings":{"a11yPauseApps":["a","a"," ",""]},"a11yPausedFor":"x"}""")
        assertEquals(listOf("a"), d.settings.a11yPauseApps)
        assertEquals("x", d.a11yPausedFor)
    }
}
