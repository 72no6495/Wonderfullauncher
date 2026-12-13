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

    fun reset() {
        holding = false
        held.clear()
        recent.clear()
        swallowUp.clear()
    }

    fun onKey(code: Int, down: Boolean, repeat: Int, time: Long, cfg: ControllerConfig, bindings: List<PadBinding>): Result {
        if (code == cfg.hotkey) {
            if (down) {
                if (repeat == 0) { holding = true; held.clear() }
                return Result(true)
            }
            holding = false
            val seq = held.toList()
            held.clear()
            return Result(true, if (seq.isEmpty()) null else bindings.firstOrNull { it.hold && it.keys == seq })
        }
        if (holding) {
            if (down) {
                if (repeat == 0 && held.size < 16) held += code
                swallowUp += code
            } else swallowUp.remove(code)
            return Result(true)
        }
        if (!down) return Result(swallowUp.remove(code))
        if (repeat > 0) return Result(false)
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

        fun describe(keys: List<Int>): String = keys.joinToString(" ") { keyName(it) }
    }
}
