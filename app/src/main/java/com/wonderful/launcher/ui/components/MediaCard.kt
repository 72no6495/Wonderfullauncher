package com.wonderful.launcher.ui.components

import android.content.ComponentName
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.KeyEvent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wonderful.launcher.data.LauncherSettings
import com.wonderful.launcher.data.MediaButton
import com.wonderful.launcher.data.MediaCardStyle
import com.wonderful.launcher.system.BadgeListenerService
import kotlinx.coroutines.delay
import com.wonderful.launcher.system.MediaControl
import com.wonderful.launcher.ui.theme.LocalPalette

/** いま再生している（または一時停止中の）メディア */
data class MediaInfo(
    /** 「通知へのアクセス」が無い時は null（音が鳴っていることだけ分かる） */
    val controller: MediaController?,
    val title: String,
    val artist: String,
    val app: String,
    val art: ImageBitmap?,
    val playing: Boolean,
    val state: PlaybackState? = null,
    /** 曲の長さ（ミリ秒。分からなければ 0） */
    val duration: Long = 0L,
)

/**
 * 再生中のメディアを見張る。
 * 「通知へのアクセス」があれば再生しているアプリ（YouTube のバックグラウンド再生も含む）の曲名や状態が分かる。
 * 許可が無い時も withoutAccess なら「音が鳴っている」ことだけを見て、ボタンだけのパネルを出す。
 * 一時停止してから keepMinutes 分たつと消える（0 = ずっと残す）
 */
@Composable
fun rememberMediaInfo(enabled: Boolean, withoutAccess: Boolean = true, keepMinutes: Float = 10f): State<MediaInfo?> {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val state = remember { mutableStateOf<MediaInfo?>(null) }
    DisposableEffect(enabled, withoutAccess, keepMinutes, owner) {
        if (!enabled) {
            state.value = null
            return@DisposableEffect onDispose { }
        }
        val handler = Handler(Looper.getMainLooper())
        val msm = context.getSystemService(MediaSessionManager::class.java)
        val am = context.getSystemService(AudioManager::class.java)
        val keepMs = (keepMinutes * 60_000f).toLong()
        var watching: MediaController? = null
        // 最後に「再生中」を見た時刻（一時停止のあと何分残すかの基準）
        val lastPlaying = HashMap<MediaSession.Token, Long>()
        var audioLastAt = 0L
        var registered = false
        lateinit var update: () -> Unit
        val expire = Runnable { update() }

        /** 一時停止中のものを、まだ出しておくか（出すなら、消える時刻に見直しを予約） */
        fun keep(since: Long, now: Long): Boolean {
            if (keepMs <= 0L) return true
            val left = keepMs - (now - since)
            if (left > 0) handler.postDelayed(expire, left + 50)
            return left > 0
        }

        update = update@{
            handler.removeCallbacks(expire)
            val now = SystemClock.elapsedRealtime()
            val c = watching
            val st = c?.playbackState
            val active = st != null && st.state != PlaybackState.STATE_NONE && st.state != PlaybackState.STATE_STOPPED && st.state != PlaybackState.STATE_ERROR
            if (c != null && st != null && active) {
                val playing = MediaControl.isPlaying(c)
                if (playing) lastPlaying[c.sessionToken] = now
                val since = lastPlaying[c.sessionToken] ?: st.lastPositionUpdateTime.takeIf { it in 1..now } ?: now
                if (!playing && !keep(since, now)) { state.value = null; return@update }
                val md = c.metadata
                val art = md?.let {
                    it.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: it.getBitmap(MediaMetadata.METADATA_KEY_ART)
                        ?: it.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
                }
                val app = runCatching {
                    context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(c.packageName, 0)).toString()
                }.getOrDefault(c.packageName)
                state.value = MediaInfo(
                    controller = c,
                    title = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: app,
                    artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: "",
                    app = app,
                    art = art?.asImageBitmap(),
                    playing = playing,
                    state = st,
                    duration = md?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L,
                )
                return@update
            }
            // 許可が無い時：音が鳴っているかだけを見る（メディアボタンは、最後に再生していたアプリに届く）
            if (withoutAccess && !registered) {
                val playing = am?.isMusicActive == true
                if (playing) audioLastAt = now
                val show = playing || (audioLastAt > 0L && keep(audioLastAt, now))
                state.value = if (!show) null else MediaInfo(
                    controller = null,
                    title = "再生中のメディア",
                    artist = "通知へのアクセスを許可すると曲名も出ます",
                    app = "",
                    art = null,
                    playing = playing,
                )
                return@update
            }
            state.value = null
        }

        // pick と callback がお互いを使うので、先に入れ物だけ用意する
        lateinit var callback: MediaController.Callback
        // 再生中のものを優先して 1 つ選び、それだけを見張る
        fun pick() {
            val c = MediaControl.current(context)
            if (c?.sessionToken != watching?.sessionToken) {
                watching?.unregisterCallback(callback)
                watching = c
                c?.registerCallback(callback, handler)
            }
            update()
        }
        callback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(s: PlaybackState?) = update()
            override fun onMetadataChanged(m: MediaMetadata?) = update()
            override fun onSessionDestroyed() = pick()
        }
        val listener = MediaSessionManager.OnActiveSessionsChangedListener { pick() }
        fun register() {
            if (registered) return
            registered = runCatching {
                msm.addOnActiveSessionsChangedListener(listener, ComponentName(context, BadgeListenerService::class.java), handler)
            }.isSuccess
        }
        // 音の鳴り始め・止まりを知る（許可が要らない）。YouTube などが新しく再生を始めた時の見直しにも使う
        val audio = object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
                // 状態が落ち着いてから見直す
                handler.postDelayed({ pick() }, 300)
            }
        }
        runCatching { am?.registerAudioPlaybackCallback(audio, handler) }
        // 設定で「通知へのアクセス」を許可して戻ってきた時に、見張り直す
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) { register(); pick() }
        }
        owner.lifecycle.addObserver(obs)
        register()
        pick()
        onDispose {
            owner.lifecycle.removeObserver(obs)
            handler.removeCallbacksAndMessages(null)
            if (registered) runCatching { msm.removeOnActiveSessionsChangedListener(listener) }
            runCatching { am?.unregisterAudioPlaybackCallback(audio) }
            watching?.unregisterCallback(callback)
        }
    }
    return state
}

/**
 * メディアパネル：ジャケット・曲名・アプリ名・再生位置と、設定で選んだボタン（ガラス / ネオン / 1行）
 */
@Composable
fun MediaCard(info: MediaInfo, s: LauncherSettings, modifier: Modifier = Modifier, onToggle: (() -> Unit)? = null) {
    val p = LocalPalette.current
    val accent = if (s.mediaCardColor != 0L) Color(s.mediaCardColor) else p.pink
    val neon = s.mediaCardStyle == MediaCardStyle.NEON
    val compact = s.mediaCardStyle == MediaCardStyle.COMPACT
    val op = s.mediaCardOpacity.coerceIn(0f, 1f)
    val shape = RoundedCornerShape(if (compact) 16.dp else 20.dp)
    val bg = if (neon) {
        Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.62f * op), Color.Black.copy(alpha = 0.45f * op)))
    } else {
        Brush.verticalGradient(listOf(accent.copy(alpha = 0.10f * op), Color.White.copy(alpha = 0.10f * op), Color.Black.copy(alpha = 0.22f * op)))
    }
    val border = if (neon) Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.5f)))
    else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f * op.coerceAtLeast(0.3f)), Color.White.copy(alpha = 0.1f)))
    val buttons = s.mediaButtons.filter { it != MediaButton.OPEN || info.controller != null }
    val scale = s.mediaButtonScale.coerceIn(0.6f, 1.6f) * if (compact) 0.78f else 1f
    val showTop = s.mediaShowTitle || (s.mediaCardArt && info.art != null)
    val textColor = if (neon) accent else p.cyan

    @Composable
    fun Art(size: androidx.compose.ui.unit.Dp) {
        if (s.mediaCardArt && info.art != null) {
            Image(info.art, null, Modifier.size(size).clip(RoundedCornerShape(size / 4.6f)), contentScale = ContentScale.Crop)
            Spacer(Modifier.width(10.dp))
        }
    }

    @Composable
    fun Titles(modifier: Modifier) {
        Column(modifier) {
            if (s.mediaShowTitle) {
                Text(info.title, style = TextStyle(color = Color.White, fontSize = if (compact) 13.sp else 15.sp, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = listOf(info.artist, info.app).filter { it.isNotBlank() }.distinct().joinToString(" ・ ")
                if (sub.isNotBlank()) Text(sub, style = TextStyle(color = textColor, fontSize = if (compact) 11.sp else 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

    // 開く / 畳むボタン（畳んだ時は 1 行：ジャケット・曲名・再生/一時停止だけ）
    val toggleable = onToggle != null && s.mediaToggleButton
    val collapsed = toggleable && s.mediaCollapsed

    @Composable
    fun Toggle() {
        if (!toggleable) return
        Spacer(Modifier.width(6.dp))
        GlassButton(28.dp, if (collapsed) "メディアパネルを開く" else "メディアパネルを畳む", { onToggle?.invoke() }, neon = neon, accent = accent) {
            chevronIcon(up = !collapsed)
        }
    }

    @Composable
    fun Buttons(modifier: Modifier, arrangement: Arrangement.Horizontal) {
        Row(modifier, horizontalArrangement = arrangement, verticalAlignment = Alignment.CenterVertically) {
            buttons.forEach { b -> MediaButtonView(b, info, scale, accent, neon) }
        }
    }

    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(shape)
            .background(bg)
            .border(if (neon) 1.5.dp else 1.dp, border, shape)
            .padding(if (compact) 8.dp else 12.dp),
    ) {
        if (collapsed) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Art(30.dp)
                Column(Modifier.weight(1f)) {
                    Text(info.title, style = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (MediaButton.PLAY_PAUSE in buttons) MediaButtonView(MediaButton.PLAY_PAUSE, info, 0.66f, accent, neon)
                Toggle()
            }
        } else if (compact) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Art(34.dp)
                if (s.mediaShowTitle) Titles(Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
                Buttons(Modifier, Arrangement.spacedBy(6.dp))
                Toggle()
            }
            if (s.mediaShowProgress) ProgressBar(info, accent, Modifier.padding(top = 6.dp))
        } else {
            if (showTop || toggleable) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Art(46.dp)
                    Titles(Modifier.weight(1f))
                    Toggle()
                }
            }
            if (s.mediaShowProgress) ProgressBar(info, accent, Modifier.padding(top = if (showTop) 8.dp else 0.dp))
            if (buttons.isNotEmpty()) {
                Spacer(Modifier.size(if (showTop || s.mediaShowProgress) 10.dp else 0.dp))
                Buttons(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly)
            }
        }
    }
}

@Composable
private fun MediaButtonView(b: MediaButton, info: MediaInfo, scale: Float, accent: Color, neon: Boolean) {
    val context = LocalContext.current
    val c = info.controller
    val base = when (b) {
        MediaButton.PLAY_PAUSE -> 54f
        MediaButton.PREV, MediaButton.NEXT -> 42f
        else -> 36f
    }
    val size = (base * scale).dp
    val tint = if (b == MediaButton.PLAY_PAUSE) accent else Color.White
    when (b) {
        MediaButton.VOL_DOWN -> GlassButton(size, b.label, { MediaControl.volume(context, false) }, neon = neon, accent = accent) { volumeIcon(false) }
        MediaButton.VOL_UP -> GlassButton(size, b.label, { MediaControl.volume(context, true) }, neon = neon, accent = accent) { volumeIcon(true) }
        MediaButton.PREV -> GlassButton(size, b.label, {
            c?.transportControls?.skipToPrevious() ?: MediaControl.key(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }, neon = neon, accent = accent) { skipIcon(false) }
        MediaButton.NEXT -> GlassButton(size, b.label, {
            c?.transportControls?.skipToNext() ?: MediaControl.key(context, KeyEvent.KEYCODE_MEDIA_NEXT)
        }, neon = neon, accent = accent) { skipIcon(true) }
        MediaButton.PLAY_PAUSE -> GlassButton(size, if (info.playing) "一時停止" else "再生", {
            when {
                c == null -> MediaControl.key(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                info.playing -> c.transportControls.pause()
                else -> c.transportControls.play()
            }
        }, tint = tint, neon = neon, accent = accent) { if (info.playing) pauseIcon() else playIcon() }
        MediaButton.OPEN -> GlassButton(size, b.label, { MediaControl.openApp(context, c) }, neon = neon, accent = accent) { openIcon() }
        MediaButton.SEEK_BACK -> GlassButton(size, b.label, { MediaControl.seekBy(context, -10_000L, c) }, neon = neon, accent = accent) { seekIcon(false) }
        MediaButton.SEEK_FWD -> GlassButton(size, b.label, { MediaControl.seekBy(context, 10_000L, c) }, neon = neon, accent = accent) { seekIcon(true) }
    }
}

/** 再生位置のバー。タップした位置へ移動（アプリが対応していれば） */
@Composable
private fun ProgressBar(info: MediaInfo, accent: Color, modifier: Modifier = Modifier) {
    val st = info.state ?: return
    val dur = info.duration
    if (dur <= 0L) return
    var pos by remember { mutableLongStateOf(MediaControl.position(st)) }
    LaunchedEffect(st, info.playing) {
        while (true) {
            pos = MediaControl.position(st).coerceAtMost(dur)
            if (!info.playing) break
            delay(500)
        }
    }
    val canSeek = (st.actions and PlaybackState.ACTION_SEEK_TO) != 0L
    val frac = (pos.toFloat() / dur).coerceIn(0f, 1f)
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(16.dp)
                .then(
                    if (canSeek) Modifier.pointerInput(info.controller, dur) {
                        detectTapGestures { o ->
                            val f = (o.x / size.width).coerceIn(0f, 1f)
                            val target = (dur * f).toLong()
                            pos = target
                            info.controller?.transportControls?.seekTo(target)
                        }
                    } else Modifier,
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                val r = androidx.compose.ui.geometry.CornerRadius(size.height / 2)
                drawRoundRect(Color.White.copy(alpha = 0.18f), cornerRadius = r)
                drawRoundRect(accent, size = Size(size.width * frac, size.height), cornerRadius = r)
                drawCircle(Color.White, radius = size.height * 1.4f, center = Offset(size.width * frac, size.height / 2))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            Text(timeText(pos), style = TextStyle(color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp))
            Spacer(Modifier.weight(1f))
            Text(timeText(dur), style = TextStyle(color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp))
        }
    }
}

private fun timeText(ms: Long): String {
    val t = ms / 1000
    val h = t / 3600
    val m = t % 3600 / 60
    val sec = t % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%d:%02d".format(m, sec)
}

/** ツルツルのガラスの丸いボタン（上半分に光沢、押すと少し沈む） */
@Composable
private fun GlassButton(
    size: androidx.compose.ui.unit.Dp,
    label: String,
    onClick: () -> Unit,
    tint: Color = Color.White,
    neon: Boolean = false,
    accent: Color = Color.White,
    icon: DrawScope.() -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        Modifier
            .scale(if (pressed) 0.9f else 1f)
            .size(size)
            .clip(CircleShape)
            .background(
                if (neon) Brush.radialGradient(listOf(accent.copy(alpha = if (tint == Color.White) 0.10f else 0.32f), Color.Transparent))
                else Brush.verticalGradient(listOf(tint.copy(alpha = 0.45f), tint.copy(alpha = 0.12f), Color.Black.copy(alpha = 0.25f))),
            )
            .border(
                if (neon) 1.5.dp else 1.dp,
                if (neon) Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.6f)))
                else Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.8f), Color.White.copy(alpha = 0.15f))),
                CircleShape,
            )
            .clickable(interaction, null, onClickLabel = label, onClick = onClick)
            .drawWithContent {
                drawContent()
                if (neon) return@drawWithContent
                // 上半分の光沢
                drawOval(
                    Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.04f)), 0f, this.size.height * 0.5f),
                    Offset(this.size.width * 0.14f, this.size.height * 0.05f),
                    Size(this.size.width * 0.72f, this.size.height * 0.45f),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size * 0.42f)) { icon() }
    }
}

// ── ボタンの絵（Canvas で描く） ──

private fun DrawScope.playIcon() {
    val w = size.width; val h = size.height
    drawPath(Path().apply { moveTo(w * 0.22f, 0f); lineTo(w, h / 2); lineTo(w * 0.22f, h); close() }, Color.White)
}

private fun DrawScope.pauseIcon() {
    val w = size.width; val h = size.height
    drawRoundRect(Color.White, Offset(w * 0.12f, 0f), Size(w * 0.28f, h), androidx.compose.ui.geometry.CornerRadius(w * 0.06f))
    drawRoundRect(Color.White, Offset(w * 0.6f, 0f), Size(w * 0.28f, h), androidx.compose.ui.geometry.CornerRadius(w * 0.06f))
}

private fun DrawScope.skipIcon(forward: Boolean) {
    val w = size.width; val h = size.height
    fun tri(x0: Float, x1: Float) = Path().apply { moveTo(x0, 0f); lineTo(x1, h / 2); lineTo(x0, h); close() }
    if (forward) {
        drawPath(tri(0f, w * 0.45f), Color.White)
        drawPath(tri(w * 0.42f, w * 0.87f), Color.White)
        drawRect(Color.White, Offset(w * 0.87f, 0f), Size(w * 0.13f, h))
    } else {
        drawPath(tri(w, w * 0.55f), Color.White)
        drawPath(tri(w * 0.58f, w * 0.13f), Color.White)
        drawRect(Color.White, Offset(0f, 0f), Size(w * 0.13f, h))
    }
}

private fun DrawScope.volumeIcon(up: Boolean) {
    val w = size.width; val h = size.height
    drawPath(
        Path().apply {
            moveTo(0f, h * 0.35f); lineTo(w * 0.25f, h * 0.35f); lineTo(w * 0.55f, h * 0.08f)
            lineTo(w * 0.55f, h * 0.92f); lineTo(w * 0.25f, h * 0.65f); lineTo(0f, h * 0.65f); close()
        },
        Color.White,
    )
    val sw = w * 0.11f
    drawLine(Color.White, Offset(w * 0.68f, h / 2), Offset(w, h / 2), sw)
    if (up) drawLine(Color.White, Offset(w * 0.84f, h * 0.34f), Offset(w * 0.84f, h * 0.66f), sw)
}

/** 円い矢印と小さな「10」の代わりの 2 本線：10 秒戻す / 進める */
private fun DrawScope.seekIcon(forward: Boolean) {
    val w = size.width; val h = size.height
    val sw = w * 0.11f
    val start = if (forward) -60f else -120f
    val sweep = if (forward) 270f else -270f
    drawArc(Color.White, start, sweep, false, Offset(w * 0.08f, h * 0.08f), Size(w * 0.84f, h * 0.84f), style = Stroke(sw))
    // 矢じり
    val tipX = if (forward) w * 0.71f else w * 0.29f
    val dir = if (forward) 1f else -1f
    drawPath(
        Path().apply {
            moveTo(tipX + dir * w * 0.2f, h * 0.1f)
            lineTo(tipX - dir * w * 0.06f, 0f)
            lineTo(tipX + dir * w * 0.04f, h * 0.3f)
            close()
        },
        Color.White,
    )
    drawLine(Color.White, Offset(w * 0.42f, h * 0.38f), Offset(w * 0.42f, h * 0.64f), sw)
    drawLine(Color.White, Offset(w * 0.58f, h * 0.38f), Offset(w * 0.58f, h * 0.64f), sw)
}

/** 開く（下向き）/ 畳む（上向き）の山形 */
private fun DrawScope.chevronIcon(up: Boolean) {
    val w = size.width; val h = size.height
    val sw = w * 0.16f
    val yTop = if (up) h * 0.3f else h * 0.7f
    val yMid = if (up) h * 0.7f else h * 0.3f
    drawLine(Color.White, Offset(w * 0.12f, yMid), Offset(w * 0.5f, yTop), sw, androidx.compose.ui.graphics.StrokeCap.Round)
    drawLine(Color.White, Offset(w * 0.5f, yTop), Offset(w * 0.88f, yMid), sw, androidx.compose.ui.graphics.StrokeCap.Round)
}

private fun DrawScope.openIcon() {
    val w = size.width; val h = size.height
    val sw = w * 0.12f
    drawRoundRect(Color.White, Offset(0f, h * 0.2f), Size(w * 0.8f, h * 0.8f), androidx.compose.ui.geometry.CornerRadius(w * 0.12f), style = Stroke(sw))
    drawLine(Color.White, Offset(w * 0.45f, h * 0.55f), Offset(w, 0f), sw)
    drawLine(Color.White, Offset(w * 0.6f, 0f), Offset(w, 0f), sw)
    drawLine(Color.White, Offset(w, 0f), Offset(w, h * 0.4f), sw)
}
