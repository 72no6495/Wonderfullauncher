package com.wonderful.launcher.ui.components

import android.content.ComponentName
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wonderful.launcher.system.BadgeListenerService
import com.wonderful.launcher.system.MediaControl
import com.wonderful.launcher.ui.theme.LocalPalette

/** いま再生している（または一時停止中の）メディア */
data class MediaInfo(
    val controller: MediaController,
    val title: String,
    val artist: String,
    val app: String,
    val art: ImageBitmap?,
    val playing: Boolean,
)

/**
 * 再生中のメディアを見張る。どのアプリが再生しているかは「通知へのアクセス」が無いと分からないので、
 * 許可が無い時はいつも null
 */
@Composable
fun rememberMediaInfo(enabled: Boolean): State<MediaInfo?> {
    val context = LocalContext.current
    val state = remember { mutableStateOf<MediaInfo?>(null) }
    DisposableEffect(enabled) {
        if (!enabled) {
            state.value = null
            return@DisposableEffect onDispose { }
        }
        val handler = Handler(Looper.getMainLooper())
        val msm = context.getSystemService(MediaSessionManager::class.java)
        var watching: MediaController? = null
        fun update() {
            val c = watching
            val st = c?.playbackState?.state
            val active = st != null && st != PlaybackState.STATE_NONE && st != PlaybackState.STATE_STOPPED && st != PlaybackState.STATE_ERROR
            state.value = if (c == null || !active) null else {
                val md = c.metadata
                val art = md?.let {
                    it.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: it.getBitmap(MediaMetadata.METADATA_KEY_ART)
                        ?: it.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
                }
                val app = runCatching {
                    context.packageManager.getApplicationLabel(context.packageManager.getApplicationInfo(c.packageName, 0)).toString()
                }.getOrDefault(c.packageName)
                MediaInfo(
                    controller = c,
                    title = md?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: md?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: app,
                    artist = md?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: "",
                    app = app,
                    art = art?.asImageBitmap(),
                    playing = MediaControl.isPlaying(c),
                )
            }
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
        val registered = runCatching {
            msm.addOnActiveSessionsChangedListener(listener, ComponentName(context, BadgeListenerService::class.java), handler)
        }.isSuccess
        pick()
        onDispose {
            if (registered) runCatching { msm.removeOnActiveSessionsChangedListener(listener) }
            watching?.unregisterCallback(callback)
        }
    }
    return state
}

/**
 * 時計の下に出すメディアパネル：ジャケット・曲名・アプリ名と、
 * 前へ・再生/一時停止・次へ・音量・再生元のアプリへ のガラスのようなボタン
 */
@Composable
fun MediaCard(info: MediaInfo, showArt: Boolean, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.05f), Color.Black.copy(alpha = 0.2f))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.1f))), shape)
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showArt && info.art != null) {
                Image(info.art, null, Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                Spacer(Modifier.width(10.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(info.title, style = TextStyle(color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                val sub = listOf(info.artist, info.app).filter { it.isNotBlank() }.distinct().joinToString(" ・ ")
                Text(sub, style = TextStyle(color = p.cyan, fontSize = 12.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.size(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            GlassButton(36.dp, "音量を下げる", { MediaControl.volume(context, false) }) { volumeIcon(false) }
            GlassButton(42.dp, "前へ", { info.controller.transportControls.skipToPrevious() }) { skipIcon(false) }
            GlassButton(54.dp, if (info.playing) "一時停止" else "再生", {
                if (info.playing) info.controller.transportControls.pause() else info.controller.transportControls.play()
            }, tint = p.pink) { if (info.playing) pauseIcon() else playIcon() }
            GlassButton(42.dp, "次へ", { info.controller.transportControls.skipToNext() }) { skipIcon(true) }
            GlassButton(36.dp, "音量を上げる", { MediaControl.volume(context, true) }) { volumeIcon(true) }
            GlassButton(36.dp, "再生しているアプリを開く", { MediaControl.openApp(context, info.controller) }) { openIcon() }
        }
    }
}

/** ツルツルのガラスの丸いボタン（上半分に光沢、押すと少し沈む） */
@Composable
private fun GlassButton(size: androidx.compose.ui.unit.Dp, label: String, onClick: () -> Unit, tint: Color = Color.White, icon: DrawScope.() -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    Box(
        Modifier
            .scale(if (pressed) 0.9f else 1f)
            .size(size)
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.45f), tint.copy(alpha = 0.12f), Color.Black.copy(alpha = 0.25f))))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.8f), Color.White.copy(alpha = 0.15f))), CircleShape)
            .clickable(interaction, null, onClickLabel = label, onClick = onClick)
            .drawWithContent {
                drawContent()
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

private fun DrawScope.openIcon() {
    val w = size.width; val h = size.height
    val sw = w * 0.12f
    drawRoundRect(Color.White, Offset(0f, h * 0.2f), Size(w * 0.8f, h * 0.8f), androidx.compose.ui.geometry.CornerRadius(w * 0.12f), style = Stroke(sw))
    drawLine(Color.White, Offset(w * 0.45f, h * 0.55f), Offset(w, 0f), sw)
    drawLine(Color.White, Offset(w * 0.6f, 0f), Offset(w, 0f), sw)
    drawLine(Color.White, Offset(w, 0f), Offset(w, h * 0.4f), sw)
}
