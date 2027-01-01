package com.wonderful.launcher.data

/**
 * Shizuku を使った「しっかりメモリ解放」「キャッシュ削除」のコマンド作り（Android に依存しない部分）。
 * `cmd activity …` は binder を直接呼ぶので、`am …` より 1 回ずつがずっと速い。
 */
object DeepClean {

    /** パッケージ名・プロセス名として安全な文字だけか（コマンドに混ぜても壊れない） */
    private val SAFE = Regex("^[A-Za-z0-9_.]+(:[A-Za-z0-9_.]+)?$")

    fun safe(name: String): Boolean = name.length in 1..200 && SAFE.matches(name)

    /** `ps -A -o NAME` の出力を、プロセス名の一覧にする（見出しや空行は捨てる） */
    fun parseProcesses(ps: String): List<String> =
        ps.lineSequence().map { it.trim() }.filter { it.isNotEmpty() && it != "NAME" && it != "CMD" }.distinct().toList()

    data class Targets(val processes: List<String>, val packages: List<String>)

    /**
     * 動いているプロセスのうち、止めてよいアプリのもの。
     * [installed] はアプリ一覧にあるパッケージ（システムの裏方は入っていない）、[keep] は止めないもの
     */
    fun targets(processes: List<String>, installed: Set<String>, keep: Set<String>): Targets {
        val procs = processes.filter { safe(it) }.filter { p ->
            val pkg = p.substringBefore(':')
            pkg in installed && pkg !in keep
        }
        return Targets(procs, procs.map { it.substringBefore(':') }.distinct())
    }

    /** アプリにメモリを手放すよう頼む（一番強い段階）→ 裏のプロセスを全部終わらせる */
    fun boostScript(t: Targets, forceStop: Boolean, root: Boolean): String = buildString {
        t.processes.forEach { append("cmd activity send-trim-memory ").append(it).append(" COMPLETE >/dev/null 2>&1\n") }
        if (forceStop) t.packages.forEach { append("cmd activity force-stop ").append(it).append(" >/dev/null 2>&1\n") }
        append("cmd activity kill-all >/dev/null 2>&1\n")
        // root の時だけ：ファイルの読み込みキャッシュも捨てる
        if (root) append("sync; echo 3 > /proc/sys/vm/drop_caches 2>/dev/null\n")
        append("true\n")
    }

    /** 全アプリのキャッシュを消す（空き容量をたくさん要求すると、Android が全部のキャッシュを消す） */
    fun cacheScript(): String = "cmd package trim-caches 9999G 2>&1 || pm trim-caches 9999G 2>&1"
}
