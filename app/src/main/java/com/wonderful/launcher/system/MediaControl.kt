package com.wonderful.launcher.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.view.KeyEvent

/**
 * 再生中の音楽・動画の操作（ホーム画面のメディアパネル・コントローラー・シリンダーメニューで共通）。
 * どのアプリが再生しているかを知るには「通知へのアクセス」（通知バッジ用のサービス）が要る。
 * 許可が無い時も、再生/一時停止・前後は「メディアボタンを押した」ことにして、いま再生中のアプリに届ける
 */
object MediaControl {

    private fun listener(context: Context) = ComponentName(context, BadgeListenerService::class.java)

    /** いま動いているメディア（許可が無ければ空） */
    fun controllers(context: Context): List<MediaController> = runCatching {
        context.getSystemService(MediaSessionManager::class.java).getActiveSessions(listener(context))
    }.getOrDefault(emptyList())

    fun isPlaying(c: MediaController?): Boolean = c?.playbackState?.state.let {
        it == PlaybackState.STATE_PLAYING || it == PlaybackState.STATE_BUFFERING
    }

    /** 再生中のものを優先し、無ければ一時停止中のもの */
    fun current(context: Context): MediaController? {
        val list = controllers(context)
        return list.firstOrNull { isPlaying(it) } ?: list.firstOrNull {
            val st = it.playbackState?.state
            st != null && st != PlaybackState.STATE_NONE && st != PlaybackState.STATE_STOPPED && st != PlaybackState.STATE_ERROR
        }
    }

    fun playPause(context: Context) {
        val c = current(context)
        when {
            c == null -> key(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
            isPlaying(c) -> c.transportControls.pause()
            else -> c.transportControls.play()
        }
    }

    fun next(context: Context) = current(context)?.transportControls?.skipToNext() ?: key(context, KeyEvent.KEYCODE_MEDIA_NEXT)

    fun previous(context: Context) = current(context)?.transportControls?.skipToPrevious() ?: key(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)

    /** 「通知へのアクセス」があって、どのアプリが再生しているか分かるか */
    fun hasAccess(context: Context): Boolean = runCatching {
        context.getSystemService(MediaSessionManager::class.java).getActiveSessions(listener(context)); true
    }.getOrDefault(false)

    /** 何かのアプリが音楽・動画の音を鳴らしているか（許可が無くても分かる） */
    fun isAudioPlaying(context: Context): Boolean =
        context.getSystemService(AudioManager::class.java)?.isMusicActive == true

    /** 再生位置を前後に動かす（ミリ秒）。分からない時は早送り/巻き戻しボタンを押したことにする */
    fun seekBy(context: Context, deltaMs: Long, c: MediaController? = current(context)) {
        val st = c?.playbackState
        if (c == null || st == null || (st.actions and PlaybackState.ACTION_SEEK_TO) == 0L) {
            if (c != null && deltaMs > 0) c.transportControls.fastForward()
            else if (c != null) c.transportControls.rewind()
            else key(context, if (deltaMs > 0) KeyEvent.KEYCODE_MEDIA_FAST_FORWARD else KeyEvent.KEYCODE_MEDIA_REWIND)
            return
        }
        val dur = c.metadata?.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val target = (position(st) + deltaMs).coerceAtLeast(0L).let { if (dur > 0) it.coerceAtMost(dur) else it }
        c.transportControls.seekTo(target)
    }

    /** いまの再生位置（最後に知らされた位置から、再生中なら経過時間ぶん進める） */
    fun position(st: PlaybackState): Long {
        if (st.position < 0) return 0L
        if (st.state != PlaybackState.STATE_PLAYING) return st.position
        val dt = SystemClock.elapsedRealtime() - st.lastPositionUpdateTime
        return st.position + (dt * st.playbackSpeed).toLong().coerceAtLeast(0L)
    }

    /** 音量（音楽の音量。OS の音量バーも出す） */
    fun volume(context: Context, up: Boolean) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        am.adjustStreamVolume(AudioManager.STREAM_MUSIC, if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI)
    }

    /**
     * 再生しているアプリを開く（そのアプリが用意した再生画面があればそれを）。
     * Android 14 からは、送る側が「画面を開いてよい」と明示しないと PendingIntent から画面が開かれず、
     * 失敗しても何も言われないので、明示したうえで、だめならアプリ自体を開く
     */
    fun openApp(context: Context, c: MediaController? = current(context)) {
        c ?: return
        val pi = c.sessionActivity
        val opened = pi != null && runCatching {
            val opts = if (android.os.Build.VERSION.SDK_INT >= 34) {
                android.app.ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(android.app.ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                    .toBundle()
            } else null
            pi.send(context, 0, null, null, null, null, opts)
            true
        }.getOrDefault(false)
        if (!opened) openPackage(context, c.packageName)
    }

    private fun openPackage(context: Context, pkg: String) {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return
        runCatching {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
        }
    }

    /** メディアボタンを押したことにする（いま再生しているアプリに届く） */
    fun key(context: Context, code: Int) {
        val am = context.getSystemService(AudioManager::class.java) ?: return
        val t = SystemClock.uptimeMillis()
        am.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_DOWN, code, 0))
        am.dispatchMediaKeyEvent(KeyEvent(t, t, KeyEvent.ACTION_UP, code, 0))
    }
}
