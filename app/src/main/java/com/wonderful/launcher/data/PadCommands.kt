package com.wonderful.launcher.data

/**
 * コントローラーのボタン入力から、登録したボタン・コマンドを見つける（画面や OS に依存しない部分）。
 *
 * - ホットキーを押している間のボタンは集めて飲み込み（ほかのアプリに届けない）、
 *   ボタンを離した時（またはホットキーを離した時）に、集めた並びと同じ hold = true の登録を実行する
 * - 待ち受けが ON なら、ホットキーだけを押して離すと少しの間待ち受けに入り、その間のボタンも同じように扱う
 * - それ以外のボタンは届けたまま覚えておき、最後に押した並びが hold = false の登録と同じなら実行する
 *   （ボタンの間が [ControllerConfig.commandGapMs] より空いたら最初から）
 */
class PadCommandMatcher {

    data class Result(val consume: Boolean, val fire: PadBinding? = null)

    private var holding = false
    /** 待ち受け中（ホットキーを押して離した後、[ControllerConfig.latchMs] の間ボタンを受け付ける） */
    var armed = false
        private set
    /** 待ち受けが終わる時刻（ボタンを押すたびに延びる） */
    var armedUntil = 0L
        private set
    private val held = ArrayList<Int>()
    private val recent = ArrayList<Int>()
    private var lastTime = 0L
    /** ホットキー中に押されたボタンの「離した」も飲み込むため */
    private val swallowUp = HashSet<Int>()
    /** ホットキー中に押していて、まだ離していないボタン */
    private val pressing = HashSet<Int>()
    /** ホットキー中に最後に何か届いた時刻 */
    private var holdTime = 0L
    /** ホットキーの直前に押した（まだ離していない）ボタンと押した時刻 */
    private val early = HashMap<Int, Long>()
    /** 待ち受けを 2 回目のホットキーで終えた時、その「離した」で待ち受けに入り直さないため */
    private var ignoreHotkeyUp = false
    /** このホットキーの間にボタンを押したか（押していたら、離しても待ち受けに入らない） */
    private var holdUsed = false

    /** ホットキーを押している・待ち受け中（ボタンを集めている） */
    val collecting: Boolean get() = holding || armed

    /** テスト画面用：ホットキーを押している（待ち受け中も）か・押しながら入れた並び・コマンドの途中の並び */
    fun snapshot(): Triple<Boolean, List<Int>, List<Int>> = Triple(holding || armed, held.toList(), recent.toList())

    fun reset() {
        holding = false
        armed = false
        ignoreHotkeyUp = false
        held.clear()
        pressing.clear()
        early.clear()
        recent.clear()
        swallowUp.clear()
    }

    private fun exact(seq: List<Int>, bindings: List<PadBinding>) =
        if (seq.isEmpty()) null else bindings.firstOrNull { it.hold && it.keys == seq }

    private fun hasLonger(seq: List<Int>, bindings: List<PadBinding>) =
        bindings.any { it.hold && it.keys.size > seq.size && it.keys.subList(0, seq.size) == seq }

    /**
     * 待ち受けの時間切れ（time が [armedUntil] を過ぎていたら終える）。
     * もっと長い登録を待っていて、ここまでの並びと同じ登録があればそれを返す
     */
    fun expire(time: Long, bindings: List<PadBinding>): PadBinding? {
        if (!armed || time < armedUntil) return null
        armed = false
        val seq = held.toList()
        held.clear()
        val hit = if (pressing.isEmpty()) exact(seq, bindings) else null
        pressing.clear()
        return hit
    }

    fun onKey(code: Int, down: Boolean, repeat: Int, time: Long, cfg: ControllerConfig, bindings: List<PadBinding>): Result {
        // ホットキーの「離した」を取りこぼしていた時に、ずっと飲み込み続けないように
        if (holding && time - holdTime > STALE_HOLD_MS) { holding = false; held.clear(); pressing.clear() }
        // 時間切れの待ち受けは終える（実行はタイマー側の expire で）
        if (armed && time > armedUntil) { armed = false; held.clear(); pressing.clear() }
        if (code == cfg.hotkey) {
            if (down) {
                if (repeat == 0) {
                    if (armed) {
                        // 待ち受け中にもう一度ホットキー：ここまでの並びで決定（何も無ければ取り消し）
                        armed = false
                        ignoreHotkeyUp = true
                        val seq = held.toList()
                        held.clear()
                        pressing.clear()
                        return Result(true, exact(seq, bindings))
                    }
                    holding = true
                    holdUsed = false
                    held.clear()
                    pressing.clear()
                    // ホットキーより少しだけ先に押したボタン（ほぼ同時押し）も、ホットキーと一緒に押したことにする
                    // （そのボタンの「押した」はもうアプリに届いているので、「離した」も届ける）
                    early.filter { (_, t) -> time - t <= EARLY_MS }.forEach { (k, _) -> held += k; pressing += k; holdUsed = true }
                }
                early.clear()
                holdTime = time
                return Result(true)
            }
            if (ignoreHotkeyUp) { ignoreHotkeyUp = false; holding = false; return Result(true) }
            holding = false
            val seq = held.toList()
            held.clear()
            // ホットキーだけを押して離した：待ち受けに入る（指を離してからボタンを押せる）
            if (seq.isEmpty() && !holdUsed && cfg.hotkeyLatch) {
                pressing.clear()
                armed = true
                armedUntil = time + cfg.latchMs
                return Result(true)
            }
            pressing.clear()
            return Result(true, exact(seq, bindings))
        }
        if (holding || armed) {
            holdTime = time
            if (armed) armedUntil = time + cfg.latchMs
            if (down) {
                if (repeat == 0 && held.size < 16) { held += code; pressing += code }
                if (holding) holdUsed = true
                swallowUp += code
                return Result(true)
            }
            val swallowed = swallowUp.remove(code)
            pressing.remove(code)
            // ボタンを全部離した時点で登録と同じ並びなら、すぐ実行する
            // （同じ並びで始まるもっと長い登録がある時だけ、続きを待つ）
            if (pressing.isEmpty() && held.isNotEmpty()) {
                val seq = held.toList()
                val hit = exact(seq, bindings)
                val longer = hasLonger(seq, bindings)
                if (hit != null && !longer) {
                    held.clear()
                    armed = false
                    return Result(swallowed, hit)
                }
                // 待ち受け中に、どの登録にも当てはまらない並びになったら終える
                if (armed && hit == null && !longer) { armed = false; held.clear() }
            }
            return Result(swallowed)
        }
        if (!down) {
            early.remove(code)
            return Result(swallowUp.remove(code))
        }
        if (repeat > 0) return Result(false)
        early[code] = time
        if (recent.isNotEmpty() && time - lastTime > cfg.commandGapMs) recent.clear()
        lastTime = time
        recent += code
        if (recent.size > 16) recent.removeAt(0)
        // 一番長く一致するコマンド
        val hit = bindings
            .filter { !it.hold && it.keys.isNotEmpty() && it.keys.size <= recent.size && recent.subList(recent.size - it.keys.size, recent.size) == it.keys }
            .maxByOrNull { it.keys.size }
        if (hit != null) recent.clear()
        return Result(false, hit)
    }

    companion object {
        /** ホットキーと「同時」とみなす、ホットキーより先に押した時間（ミリ秒） */
        const val EARLY_MS = 150L
        /** これだけ何も届かなければ、ホットキーの「離した」を取りこぼしたとみなす */
        const val STALE_HOLD_MS = 15_000L

        /** ボタンの表示名（よく使うものだけ。ほかは番号） */
        fun keyName(code: Int): String = when (code) {
            19 -> "↑"; 20 -> "↓"; 21 -> "←"; 22 -> "→"; 23 -> "決定"
            96 -> "A"; 97 -> "B"; 98 -> "C"; 99 -> "X"; 100 -> "Y"; 101 -> "Z"
            102 -> "L"; 103 -> "R"; 104 -> "L2"; 105 -> "R2"; 106 -> "L3"; 107 -> "R3"
            108 -> "START(+)"; 109 -> "SELECT(−)"; 110 -> "HOME"
            66 -> "Enter"; 62 -> "Space"; 4 -> "戻る"
            in 29..54 -> ('A' + (code - 29)).toString().lowercase()
            in 7..16 -> (code - 7).toString()
            else -> "#$code"
        }

        /** 回転の動作 → 回す向き（左へ = +x、上へ = +y。SPIN は 3 倍） */
        fun rotationOf(a: HomePadAction?): Pair<Float, Float>? = when (a) {
            HomePadAction.ROTATE_LEFT -> 1f to 0f
            HomePadAction.ROTATE_RIGHT -> -1f to 0f
            HomePadAction.ROTATE_UP -> 0f to 1f
            HomePadAction.ROTATE_DOWN -> 0f to -1f
            HomePadAction.SPIN_LEFT -> 3f to 0f
            HomePadAction.SPIN_RIGHT -> -3f to 0f
            else -> null
        }

        /**
         * スティックの傾き（右 = +x、下 = +y）を、球体を回す向きに直す。
         * followDpad なら十字キーの割り当てに従う（右に倒す = 十字キーの → に割り当てた動作）。
         * 十字キーをスティックとして送るコントローラーでも、割り当てどおりに回るようにするため
         */
        fun stickRotation(cfg: ControllerConfig, x: Float, y: Float): Pair<Float, Float> {
            if (!cfg.stickFollowsDpad) return (0f - x) to (0f - y)
            var rx = 0f
            var ry = 0f
            fun add(code: Int, amount: Float) {
                rotationOf(homeActionFor(cfg, code))?.let { rx += it.first * amount; ry += it.second * amount }
            }
            if (x > 0f) add(22, x) else if (x < 0f) add(21, -x)
            if (y > 0f) add(20, y) else if (y < 0f) add(19, -y)
            return rx to ry
        }

        /** 押し続けた時間（秒）に応じた回る速さの倍率。0.4 秒を過ぎてから約 2 秒かけて 1 + accel 倍まで上がる */
        fun accelFactor(accel: Float, heldSec: Float): Float {
            val t = ((heldSec - 0.4f) / 2.2f).coerceIn(0f, 1f)
            return 1f + accel.coerceAtLeast(0f) * t * t * (3f - 2f * t)
        }

        fun describe(keys: List<Int>): String = keys.joinToString(" ") { keyName(it) }

        /** このボタンにホーム画面で割り当てられている動作 */
        fun homeActionFor(cfg: ControllerConfig, code: Int): HomePadAction? =
            cfg.homeKeys.entries.firstOrNull { code in it.value }?.key

        /**
         * 動作にボタンを割り当てる（null なら割り当てを外す）。
         * そのボタンがほかの動作に使われていたら、そちらからは外す（1 つのボタンは 1 つの動作だけ）
         */
        fun assign(keys: Map<HomePadAction, List<Int>>, action: HomePadAction, code: Int?): Map<HomePadAction, List<Int>> {
            val cleared = if (code == null) keys else keys.mapValues { (_, v) -> v - code }
            return cleared + (action to listOfNotNull(code))
        }

        /**
         * 保存された割り当てに無い動作（新しく増えた動作など）に初期の割り当てを足す。
         * ただし、もうほかの動作に使っているボタンは足さない
         */
        fun fillHomeKeys(keys: Map<HomePadAction, List<Int>>): Map<HomePadAction, List<Int>> {
            val used = keys.values.flatten().toMutableSet()
            val out = LinkedHashMap<HomePadAction, List<Int>>()
            for (a in HomePadAction.entries) {
                val v = keys[a] ?: DEFAULT_HOME_KEYS[a].orEmpty().filter { it !in used }.also { used += it }
                out[a] = v.distinct()
            }
            return out
        }
    }
}
