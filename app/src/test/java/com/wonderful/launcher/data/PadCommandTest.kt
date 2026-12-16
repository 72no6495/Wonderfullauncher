package com.wonderful.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PadCommandTest {
    private val cfg = ControllerConfig(commands = true, hotkey = 109, commandGapMs = 1000)
    private val up = 19; private val down = 20; private val a = 96; private val b = 97
    private val openApp = PadBinding(listOf(a), CylinderItem(app = "x/y"), hold = true)
    private val konami = PadBinding(listOf(up, up, down, down, a), CylinderItem(action = CylinderAction.FLASHLIGHT), hold = false)
    private val single = PadBinding(listOf(b), CylinderItem(action = CylinderAction.HOME), hold = false)

    private fun press(m: PadCommandMatcher, code: Int, t: Long, list: List<PadBinding>): PadCommandMatcher.Result {
        val d = m.onKey(code, true, 0, t, cfg, list)
        val u = m.onKey(code, false, 0, t + 10, cfg, list)
        return if (u.fire != null) u else d.copy(consume = d.consume || u.consume)
    }

    @Test
    fun hotkeyPlusButtonFiresOnRelease() {
        val m = PadCommandMatcher()
        val list = listOf(openApp)
        assertTrue(m.onKey(109, true, 0, 0, cfg, list).consume)
        val ad = m.onKey(a, true, 0, 10, cfg, list)
        assertTrue("buttons while holding are swallowed", ad.consume)
        assertNull(ad.fire)
        assertTrue(m.onKey(a, false, 0, 20, cfg, list).consume)
        val rel = m.onKey(109, false, 0, 30, cfg, list)
        assertEquals(openApp, rel.fire)
        // 離した後の A はふつうに届く
        assertFalse(m.onKey(a, true, 0, 40, cfg, list).consume)
    }

    @Test
    fun wrongHotkeySequenceDoesNothing() {
        val m = PadCommandMatcher()
        m.onKey(109, true, 0, 0, cfg, listOf(openApp))
        m.onKey(b, true, 0, 10, cfg, listOf(openApp))
        assertNull(m.onKey(109, false, 0, 20, cfg, listOf(openApp)).fire)
    }

    @Test
    fun commandMatchesInOrderWithoutSwallowing() {
        val m = PadCommandMatcher()
        val list = listOf(konami)
        var t = 0L
        var last: PadCommandMatcher.Result? = null
        for (k in listOf(a, up, up, down, down, a)) { last = press(m, k, t, list); assertFalse(last.consume); t += 200 }
        assertEquals(konami, last!!.fire)
    }

    @Test
    fun slowCommandStartsOver() {
        val m = PadCommandMatcher()
        val list = listOf(konami)
        var t = 0L
        var last: PadCommandMatcher.Result? = null
        for (k in listOf(up, up, down, down)) { press(m, k, t, list); t += 200 }
        last = press(m, a, t + 2000, list)
        assertNull(last.fire)
    }

    @Test
    fun longestCommandWins() {
        val m = PadCommandMatcher()
        val longer = PadBinding(listOf(up, b), CylinderItem(action = CylinderAction.CAMERA), hold = false)
        press(m, up, 0, listOf(single, longer))
        assertEquals(longer, press(m, b, 100, listOf(single, longer)).fire)
        assertEquals(single, press(m, b, 300, listOf(single, longer)).fire)
    }

    @Test
    fun keyNames() {
        assertEquals("SELECT(−) ↑ A", PadCommandMatcher.describe(listOf(109, 19, 96)))
        assertEquals("#999", PadCommandMatcher.keyName(999))
    }

    @Test
    fun sanitizeDropsEmptyBindings() {
        val d = BackupCodec.decode("""{"padBindings":[{"keys":[],"item":{"app":"a/b"}},{"keys":[96],"item":{}},{"keys":[96],"item":{"action":"HOME"},"hold":false}],
            "settings":{"controller":{"commandGapMs":10}}}""")
        assertEquals(1, d.padBindings.size)
        assertEquals(300, d.settings.controller.commandGapMs)
        assertTrue(d.settings.controller.homeNav)
        assertFalse(LauncherSettings().controller.commands)
    }

    @Test
    fun homeKeyAssignmentMovesKeys() {
        val cfg = ControllerConfig()
        assertEquals(HomePadAction.LAUNCH, PadCommandMatcher.homeActionFor(cfg, 96))
        assertNull(PadCommandMatcher.homeActionFor(cfg, 97))
        // A をシリンダーに割り当てると、起動からは外れる
        val k = PadCommandMatcher.assign(cfg.homeKeys, HomePadAction.CYLINDER, 96)
        assertEquals(listOf(96), k[HomePadAction.CYLINDER])
        assertEquals(listOf(23, 66), k[HomePadAction.LAUNCH])
        // 外す
        assertEquals(emptyList<Int>(), PadCommandMatcher.assign(k, HomePadAction.CYLINDER, null)[HomePadAction.CYLINDER])
    }

    @Test
    fun missingActionsGetDefaultsWithoutStealingKeys() {
        // 古い保存データ：検索だけが B に変えてある（X は空き、Y はフォルダ）
        val saved = mapOf(HomePadAction.SEARCH to listOf(97), HomePadAction.LAUNCH to listOf(99))
        val filled = PadCommandMatcher.fillHomeKeys(saved)
        assertEquals(HomePadAction.entries.toSet(), filled.keys)
        assertEquals(listOf(97), filled[HomePadAction.SEARCH])
        assertEquals(listOf(99), filled[HomePadAction.LAUNCH])
        assertEquals(listOf(100), filled[HomePadAction.FOLDERS])
        val d = BackupCodec.decode("""{"settings":{"controller":{"dpadStep":9,"stickSpeed":0}}}""")
        assertEquals(3f, d.settings.controller.dpadStep)
        assertEquals(0.2f, d.settings.controller.stickSpeed)
        assertEquals(DEFAULT_HOME_KEYS, d.settings.controller.homeKeys)
    }

    @Test
    fun snapshotShowsProgress() {
        val m = PadCommandMatcher()
        m.onKey(109, true, 0, 0, cfg, emptyList())
        m.onKey(96, true, 0, 1, cfg, emptyList())
        val (holding, held, _) = m.snapshot()
        assertTrue(holding)
        assertEquals(listOf(96), held)
    }

    @Test
    fun stickFollowsDpadBindings() {
        val cfg = ControllerConfig()
        // 初期の割り当て：右に倒す = 右へ回す（-x）、上 = 上へ（+y）
        assertEquals(-1f to 0f, PadCommandMatcher.stickRotation(cfg, 1f, 0f))
        assertEquals(0f to 1f, PadCommandMatcher.stickRotation(cfg, 0f, -1f))
        // 十字キーの左右を入れ替えると、スティックの向きも入れ替わる
        var keys = PadCommandMatcher.assign(cfg.homeKeys, HomePadAction.ROTATE_LEFT, 22)
        keys = PadCommandMatcher.assign(keys, HomePadAction.ROTATE_RIGHT, 21)
        val swapped = cfg.copy(homeKeys = keys)
        assertEquals(1f to 0f, PadCommandMatcher.stickRotation(swapped, 1f, 0f))
        assertEquals(-0.5f to 0f, PadCommandMatcher.stickRotation(swapped, -0.5f, 0f))
        // 回転以外を割り当てた向きでは回らない
        val launchRight = cfg.copy(homeKeys = PadCommandMatcher.assign(cfg.homeKeys, HomePadAction.LAUNCH, 22))
        assertEquals(0f to 0f, PadCommandMatcher.stickRotation(launchRight, 1f, 0f))
        // 従わない設定なら昔どおり
        assertEquals(-1f to 0f, PadCommandMatcher.stickRotation(swapped.copy(stickFollowsDpad = false), 1f, 0f))
    }

    @Test
    fun accelerationRampsUp() {
        assertEquals(1f, PadCommandMatcher.accelFactor(2f, 0f))
        assertEquals(1f, PadCommandMatcher.accelFactor(2f, 0.3f))
        val mid = PadCommandMatcher.accelFactor(2f, 1.5f)
        assertTrue(mid > 1f && mid < 3f)
        assertEquals(3f, PadCommandMatcher.accelFactor(2f, 5f))
        assertEquals(1f, PadCommandMatcher.accelFactor(0f, 5f))
    }
}
