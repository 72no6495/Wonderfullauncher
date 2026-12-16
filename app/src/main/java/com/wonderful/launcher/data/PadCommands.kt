package com.wonderful.launcher.data

/**
 * コントローラーのボタン入力から、登録したボタン・コマンドを見つける（画面や OS に依存しない部分）。
 *
 * - ホットキーを押している間のボタンは集めて飲み込み（ほかのアプリに届けない）、
 *   ホットキーを離した時に、集めた並びと同じ hold = true の登録を実行する
 * - それ以外のボタンは届けたまま覚えておき、最後に押した並びが hold = false の登録と同じなら実行する
 *   （ボタンの間が [ControllerConfig.commandGapMs] より空いたら最初から）
 */
class PadCommandMatcher {

    data class Result(val consume: Boolean, val fire: PadBinding? = null)

    private var holding = false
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

    /** テスト画面用：ホットキーを押しているか・押しながら入れた並び・コマンドの途中の並び */
    fun snapshot(): Triple<Boolean, List<Int>, List<Int>> = Triple(holding, held.toList(), recent.toList())

    fun reset() {
        holding = false
        held.clear()
        pressing.clear()
        early.clear()
        recent.clear()
        swallowUp.clear()
    }

    fun onKey(code: Int, down: Boolean, repeat: Int, time: Long, cfg: ControllerConfig, bindings: List<PadBinding>): Result {
        // ホットキーの「離した」を取りこぼしていた時に、ずっと飲み込み続けないように
        if (holding && time - holdTime > STALE_HOLD_MS) { holding = false; held.clear(); pressing.clear() }
        if (code == cfg.hotkey) {
            if (down) {
                if (repeat == 0) {
                    holding = true
                    held.clear()
                    pressing.clear()
                    // ホットキーより少しだけ先に押したボタン（ほぼ同時押し）も、ホットキーと一緒に押したことにする
                    // （そのボタンの「押した」はもうアプリに届いているので、「離した」も届ける）
                    early.filter { (_, t) -> time - t <= EARLY_MS }.forEach { (k, _) -> held += k; pressing += k }
                }
                early.clear()
                holdTime = time
                return Result(true)
            }
            holding = false
            val seq = held.toList()
            held.clear()
            pressing.clear()
            return Result(true, if (seq.isEmpty()) null else bindings.firstOrNull { it.hold && it.keys == seq })
        }
        if (holding) {
            holdTime = time
            if (down) {
                if (repeat == 0 && held.size < 16) { held += code; pressing += code }
                swallowUp += code
                return Result(true)
            }
            val swallowed = swallowUp.remove(code)
            pressing.remove(code)
            // ボタンを全部離した時点で登録と同じ並びなら、ホットキーを押したままでもすぐ実行する
            // （同じ並びで始まるもっと長い登録がある時だけ、ホットキーを離すまで待つ）
            if (pressing.isEmpty() && held.isNotEmpty()) {
                val seq = held.toList()
                val exact = bindings.firstOrNull { it.hold && it.keys == seq }
                val longer = bindings.any { it.hold && it.keys.size > seq.size && it.keys.subList(0, seq.size) == seq }
                if (exact != null && !longer) {
                    held.clear()
                    return Result(swallowed, exact)
                }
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
