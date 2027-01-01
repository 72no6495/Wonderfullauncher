package com.wonderful.launcher.system

import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import rikka.shizuku.Shizuku
import java.util.concurrent.TimeUnit

/**
 * Shizuku の権限（adb と同じ shell、または root）でコマンドを動かす。
 * 普通のアプリにはできない「ほかのアプリを止める」「全アプリのキャッシュを消す」などに使う。
 */
object ShizukuShell {

    private const val REQUEST = 4712
    private val main = Handler(Looper.getMainLooper())

    data class Result(val code: Int, val out: String, val err: String) {
        val ok get() = code == 0
    }

    /** Shizuku が動いていて、このアプリに使わせてもらえる状態か */
    fun ready(): Boolean = runCatching {
        Shizuku.pingBinder() && !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    }.getOrDefault(false)

    /** Shizuku が動いているか（許可はまだでもよい） */
    fun running(): Boolean = runCatching { Shizuku.pingBinder() && !Shizuku.isPreV11() }.getOrDefault(false)

    /** Shizuku が root で動いているか（root ならページキャッシュも捨てられる） */
    fun isRoot(): Boolean = runCatching { Shizuku.getUid() == 0 }.getOrDefault(false)

    /**
     * 使えるようにする（まだなら Shizuku に許可を求める）。結果はメインスレッドで返す。
     * 失敗した時は、理由を日本語で返す
     */
    fun ensure(installed: Boolean, onResult: (Boolean, String) -> Unit) {
        if (!runCatching { Shizuku.pingBinder() }.getOrDefault(false)) {
            onResult(false, if (installed) "Shizuku が動いていません。Shizuku アプリで起動してから、もう一度押してください" else "Shizuku が入っていません")
            return
        }
        if (Shizuku.isPreV11()) {
            onResult(false, "Shizuku が古すぎます。新しくしてください")
            return
        }
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            onResult(true, "")
            return
        }
        val listener = object : Shizuku.OnRequestPermissionResultListener {
            override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                if (requestCode != REQUEST) return
                Shizuku.removeRequestPermissionResultListener(this)
                main.post {
                    if (grantResult == PackageManager.PERMISSION_GRANTED) onResult(true, "")
                    else onResult(false, "Shizuku で許可されませんでした")
                }
            }
        }
        Shizuku.addRequestPermissionResultListener(listener)
        Shizuku.requestPermission(REQUEST)
    }

    /**
     * `sh -c script` を Shizuku の権限で動かして、終わるまで待つ（メインスレッドから呼ばないこと）。
     * Shizuku の newProcess は公開されていないので、名前で呼ぶ（R8 で消されないよう proguard で残してある）
     */
    fun exec(script: String, timeoutSec: Long = 60): Result = runCatching {
        val m = Shizuku::class.java.getDeclaredMethod(
            "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java,
        ).apply { isAccessible = true }
        val p = m.invoke(null, arrayOf("sh", "-c", script), null, null) as Process
        // 出力が詰まって止まらないよう、別のスレッドで読む
        var err = ""
        val t = Thread { err = runCatching { p.errorStream.bufferedReader().readText() }.getOrDefault("") }.apply { start() }
        val out = runCatching { p.inputStream.bufferedReader().readText() }.getOrDefault("")
        val done = p.waitFor(timeoutSec, TimeUnit.SECONDS)
        if (!done) runCatching { p.destroy() }
        t.join(1000)
        Result(if (done) p.exitValue() else -1, out.trim(), err.trim())
    }.getOrElse { Result(-1, "", it.message ?: it.javaClass.simpleName) }
}
