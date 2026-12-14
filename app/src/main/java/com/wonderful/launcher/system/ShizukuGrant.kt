package com.wonderful.launcher.system

import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import rikka.shizuku.Shizuku

/**
 * Shizuku を使って「安全な設定の書き込み」（WRITE_SECURE_SETTINGS）を自分に許可する。
 * パソコンの adb で `pm grant` するのと同じことを、Shizuku の権限で行う。
 */
object ShizukuGrant {

    private const val REQUEST = 4711
    private const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    private val main = Handler(Looper.getMainLooper())

    fun installed(context: Context): Boolean =
        runCatching { context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0); true }.getOrDefault(false)

    /** Shizuku のアプリを開く（起動していない時） */
    fun openShizuku(context: Context) {
        context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)?.let {
            runCatching { context.startActivity(it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    /** 許可する。結果（できたか・説明）はメインスレッドで返す */
    fun grant(context: Context, onResult: (Boolean, String) -> Unit) {
        val app = context.applicationContext
        val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!running) {
            onResult(false, if (installed(app)) "Shizuku が動いていません。Shizuku アプリで起動してから、もう一度押してください" else "Shizuku が入っていません")
            return
        }
        if (Shizuku.isPreV11()) {
            onResult(false, "Shizuku が古すぎます。新しくしてください")
            return
        }
        if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
            run(app, onResult)
            return
        }
        // Shizuku に「このアプリに使わせてよいか」を聞く
        val listener = object : Shizuku.OnRequestPermissionResultListener {
            override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                if (requestCode != REQUEST) return
                Shizuku.removeRequestPermissionResultListener(this)
                if (grantResult == PackageManager.PERMISSION_GRANTED) run(app, onResult)
                else main.post { onResult(false, "Shizuku で許可されませんでした") }
            }
        }
        Shizuku.addRequestPermissionResultListener(listener)
        Shizuku.requestPermission(REQUEST)
    }

    private fun run(context: Context, onResult: (Boolean, String) -> Unit) {
        Thread {
            val msg = runCatching {
                // Shizuku の newProcess は公開されていないので、名前で呼ぶ（R8 で消されないよう proguard で残してある）
                val m = Shizuku::class.java.getDeclaredMethod(
                    "newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java,
                ).apply { isAccessible = true }
                val cmd = "pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS"
                val p = m.invoke(null, arrayOf("sh", "-c", cmd), null, null) as Process
                val err = p.errorStream.bufferedReader().readText().trim()
                val code = p.waitFor()
                if (code == 0) "" else err.ifEmpty { "終了コード $code" }
            }.getOrElse { it.message ?: it.javaClass.simpleName }
            val ok = A11yGuard.canWriteSecure(context)
            main.post { onResult(ok, if (ok) "許可しました" else "許可できませんでした: $msg") }
        }.start()
    }
}
