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
        // ボタンを離した時点で実行（ホットキーは押したまま）
        val aUp = m.onKey(a, false, 0, 20, cfg, list)
        assertTrue(aUp.consume)
        assertEquals(openApp, aUp.fire)
        // ホットキーを後で離しても二重には動かない
        assertNull(m.onKey(109, false, 0, 900, cfg, list).fire)
        // 離した後の A はふつうに届く
        assertFalse(m.onKey(a, true, 0, 40, cfg, list).consume)
    }

    @Test
    fun hotkeyReleasedFirstStillFires() {
        val m = PadCommandMatcher()
        val list = listOf(openApp)
        m.onKey(109, true, 0, 0, cfg, list)
        m.onKey(a, true, 0, 10, cfg, list)
        // ホットキーを先に離す
        assertEquals(openApp, m.onKey(109, false, 0, 500, cfg, list).fire)
        // A の「離した」は飲み込み、二重に動かない
        val aUp = m.onKey(a, false, 0, 800, cfg, list)
        assertTrue(aUp.consume)
        assertNull(aUp.fire)
    }

    @Test
    fun holdingHotkeyCanRunTwice() {
        val m = PadCommandMatcher()
        val list = listOf(openApp)
        m.onKey(109, true, 0, 0, cfg, list)
        assertEquals(openApp, press(m, a, 10, list).fire)
        assertEquals(openApp, press(m, a, 400, list).fire)
        assertNull(m.onKey(109, false, 0, 900, cfg, list).fire)
    }

    @Test
    fun longerHoldBindingWaitsForMore() {
        val m = PadCommandMatcher()
        val ab = PadBinding(listOf(a, b), CylinderItem(action = CylinderAction.CAMERA), hold = true)
        val list = listOf(openApp, ab)
        m.onKey(109, true, 0, 0, cfg, list)
        assertNull(press(m, a, 10, list).fire)
        assertEquals(ab, press(m, b, 300, list).fire)
        // A だけでホットキーを離すと A の登録
        m.onKey(109, false, 0, 600, cfg, list)
        m.onKey(109, true, 0, 1000, cfg, list)
        assertNull(press(m, a, 1010, list).fire)
        assertEquals(openApp, m.onKey(109, false, 0, 1500, cfg, list).fire)
    }

    @Test
    fun buttonPressedJustBeforeHotkeyCounts() {
        val m = PadCommandMatcher()
        val list = listOf(openApp)
        assertFalse(m.onKey(a, true, 0, 0, cfg, list).consume)
        m.onKey(109, true, 0, 60, cfg, list)
        // 先に押した A の「離した」はアプリに届ける（押したが届いているので）
        val aUp = m.onKey(a, false, 0, 200, cfg, list)
        assertFalse(aUp.consume)
        assertEquals(openApp, aUp.fire)
    }

    @Test
    fun staleHoldIsForgotten() {
        val m = PadCommandMatcher()
        val list = listOf(openApp)
        m.onKey(109, true, 0, 0, cfg, list)
        // ホットキーの「離した」を取りこぼした後のボタンは、ふつうに届く
        assertFalse(m.onKey(a, true, 0, 60_000, cfg, list).consume)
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

    private val latchCfg = cfg.copy(hotkeyLatch = true, latchMs = 3000)

    private fun pressL(m: PadCommandMatcher, code: Int, t: Long, list: List<PadBinding>): PadCommandMatcher.Result {
        val d = m.onKey(code, true, 0, t, latchCfg, list)
        val u = m.onKey(code, false, 0, t + 10, latchCfg, list)
        return if (u.fire != null) u else d.copy(consume = d.consume || u.consume)
    }

    @Test
    fun latchLetsYouReleaseHotkeyFirst() {
        val m = PadCommandMatcher()
        val list = listOf(openApp)
        // ホットキーだけを押して離す → 待ち受け
        pressL(m, 109, 0, list)
        assertTrue(m.armed && m.collecting)
        // 指を離してから A
        val r = pressL(m, a, 1500, list)
        assertTrue(r.consume)
        assertEquals(openApp, r.fire)
        assertFalse(m.armed)
        // 待ち受けが終わった後の A はふつうに届く
        assertFalse(pressL(m, a, 2000, list).consume)
    }

    @Test
    fun latchTimesOut() {
        val m = PadCommandMatcher()
        val list = listOf(openApp)
        pressL(m, 109, 0, list)
        assertNull(m.expire(1000, list))
        assertTrue(m.armed)
        assertNull(m.expire(3100, list))
        assertFalse(m.armed)
        assertFalse(pressL(m, a, 3200, list).consume)
    }

    @Test
    fun latchWaitsForLongerThenFiresOnTimeoutOrHotkey() {
        val m = PadCommandMatcher()
        val ab = PadBinding(listOf(a, b), CylinderItem(action = CylinderAction.CAMERA), hold = true)
        val list = listOf(openApp, ab)
        pressL(m, 109, 0, list)
        assertNull(pressL(m, a, 500, list).fire)
        // 時間切れで、ここまでの並び（A）を実行
        assertEquals(openApp, m.expire(500 + 10 + 3000, list))
        // もう一度：A のあとホットキーで決定
        pressL(m, 109, 5000, list)
        pressL(m, a, 5200, list)
        assertEquals(openApp, m.onKey(109, true, 0, 5400, latchCfg, list).fire)
        assertTrue(m.onKey(109, false, 0, 5450, latchCfg, list).consume)
        // 決定のホットキーを離しても、待ち受けに入り直さない
        assertFalse(m.armed)
        // A → B なら長い方
        pressL(m, 109, 6000, list)
        pressL(m, a, 6100, list)
        assertEquals(ab, pressL(m, b, 6300, list).fire)
    }

    @Test
    fun latchWrongButtonEnds() {
        val m = PadCommandMatcher()
        val list = listOf(openApp)
        pressL(m, 109, 0, list)
        val r = pressL(m, b, 200, list)
        assertTrue(r.consume)
        assertNull(r.fire)
        assertFalse(m.armed)
    }

    @Test
    fun holdWithButtonDoesNotLatch() {
        val m = PadCommandMatcher()
        val list = listOf(openApp)
        m.onKey(109, true, 0, 0, latchCfg, list)
        assertEquals(openApp, pressL(m, a, 10, list).fire)
        m.onKey(109, false, 0, 100, latchCfg, list)
        assertFalse(m.armed)
    }

    @Test
    fun latchDefaultsAndClamps() {
        assertFalse(ControllerConfig().hotkeyLatch)
        val d = BackupCodec.decode("""{"settings":{"controller":{"hotkeyLatch":true,"latchMs":99}}}""")
        assertTrue(d.settings.controller.hotkeyLatch)
        assertEquals(1000, d.settings.controller.latchMs)
    }
}
