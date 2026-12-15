package com.wonderful.launcher.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.composed
import androidx.compose.runtime.rememberUpdatedState
import kotlin.math.abs
import kotlin.math.PI
import kotlin.math.sin
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.input.pointer.positionChange
import com.wonderful.launcher.data.AppInfo
import com.wonderful.launcher.data.AppOrder
import com.wonderful.launcher.data.DockAlign
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.lerp
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import kotlin.math.roundToInt
import com.wonderful.launcher.data.ClockStyle
import com.wonderful.launcher.data.CornerAction
import com.wonderful.launcher.ui.theme.LocalPalette
import com.wonderful.launcher.ui.theme.LocalRetroFont
import com.wonderful.launcher.ui.theme.LocalSettings
import com.wonderful.launcher.ui.theme.jelly
import com.wonderful.launcher.ui.theme.LocalAnimTime
import com.wonderful.launcher.ui.theme.wave
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ─────────────────────────────────────────────
// 時計
// ─────────────────────────────────────────────

@Composable
fun RetroClock(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val s = LocalSettings.current
    val p = LocalPalette.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.showSeconds) {
        while (true) {
            now = System.currentTimeMillis()
            val step = if (s.showSeconds) 1000L else 60_000L
            delay(step - now % step + 5)
        }
    }
    val pattern = buildString {
        append(if (s.clock24h) "HH:mm" else "h:mm")
        if (s.showSeconds) append(":ss")
    }
    val time = remember(now, pattern) { SimpleDateFormat(pattern, Locale.getDefault()).format(Date(now)) }
    val ampm = remember(now) { SimpleDateFormat("a", Locale.US).format(Date(now)) }
    val date = remember(now) { SimpleDateFormat("yyyy.MM.dd (E)", Locale.JAPAN).format(Date(now)) }

    val anim = LocalAnimTime.current
    val size = (64 * s.clockScale).sp
    val font = LocalRetroFont.current

    Column(
        modifier
            .clickable(remember { MutableInteractionSource() }, null, onClick = onClick)
            .padding(top = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            when (s.clockStyle) {
                ClockStyle.NEON -> NeonText(
                    time, size = size, color = Color.White, glow = p.pink,
                    letterSpacing = 4.sp, modifier = Modifier.graphicsLayer { alpha = 0.85f + 0.15f * anim.wave(3.6f) },
                )
                ClockStyle.CHROME -> {
                    // 80 年代ロゴ風のクローム文字
                    Text(
                        time,
                        style = TextStyle(
                            brush = Brush.verticalGradient(
                                listOf(Color.White, p.cyan, Color(0xFF1B1B5E), p.pink, p.yellow),
                            ),
                            fontSize = size,
                            fontWeight = FontWeight.Black,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            fontFamily = FontFamily.SansSerif,
                            letterSpacing = 2.sp,
                            shadow = Shadow(p.purple, Offset(5f, 5f), 4f),
                        ),
                    )
                }
                ClockStyle.LCD -> Box {
                    val ghost = time.map { if (it.isDigit()) '8' else it }.joinToString("")
                    val st = TextStyle(fontFamily = FontFamily.Monospace, fontSize = size, letterSpacing = 3.sp)
                    Text(ghost, style = st.copy(color = p.mint.copy(alpha = 0.1f)))
                    Text(time, style = st.copy(color = p.mint, shadow = Shadow(p.mint, Offset.Zero, 20f)))
                }
                ClockStyle.FLIP -> FlipClock(time, size * 0.8f)
                ClockStyle.ANALOG -> AnalogClock(now, s.showSeconds, s.clockScale, p)
                ClockStyle.NIXIE -> NixieClock(time, size * 0.8f)
                ClockStyle.DOTS -> DotClock(time, s.clockScale, p)
                ClockStyle.OUTLINE -> OutlineClock(time, size, p)
                ClockStyle.MINIMAL -> MinimalClock(time, size)
            }
            if (!s.clock24h && s.clockStyle != ClockStyle.ANALOG) {
                Spacer(Modifier.size(6.dp))
                NeonText(ampm, size = (16 * s.clockScale).sp, color = p.cyan, glow = p.cyan, modifier = Modifier.padding(bottom = 12.dp))
            }
        }
        if (s.showDate) {
            Text(
                date,
                style = TextStyle(
                    fontFamily = font, fontSize = (15 * s.clockScale).sp, color = p.cyan,
                    letterSpacing = 3.sp, shadow = Shadow(p.cyan, Offset.Zero, 12f), textAlign = TextAlign.Center,
                ),
            )
        }
    }
}

// ─────────────────────────────────────────────
// 四隅のボタン
// ─────────────────────────────────────────────

fun CornerAction.glyph(): Glyph = when (this) {
    CornerAction.SEARCH -> Glyph.SEARCH
    CornerAction.SETTINGS -> Glyph.SETTINGS
    CornerAction.RECENT -> Glyph.RECENT
    CornerAction.FOLDERS -> Glyph.FOLDER
    CornerAction.WIDGETS -> Glyph.WIDGETS
    CornerAction.NONE -> Glyph.NONE
}

fun CornerAction.englishLabel(): String = when (this) {
    CornerAction.SEARCH -> "SEARCH"
    CornerAction.SETTINGS -> "CONFIG"
    CornerAction.RECENT -> "RECENT"
    CornerAction.FOLDERS -> "FOLDER"
    CornerAction.WIDGETS -> "WIDGET"
    CornerAction.NONE -> ""
}

/**
 * ふわふわ浮かぶネオンのボタン。押すとバネで縮んでから光る。
 * [phase] をずらすと 4 つのボタンがバラバラに揺れる。
 */
@Composable
fun CornerButton(
    action: CornerAction,
    phase: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (action == CornerAction.NONE) return
    val s = LocalSettings.current
    val p = LocalPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.82f else 1f, spring(dampingRatio = s.jelly(0.3f), stiffness = 500f), label = "corner")
    // 共通の時計で sin 波を作る（端で折り返さないので途中でカクッとならない）。
    // 浮遊・グローが OFF なら値を読まないので、その分の描き直しも起きない
    val anim = LocalAnimTime.current
    val bobPeriod = 3.2f / s.cornerFloatSpeed.coerceAtLeast(0.05f)
    val floatPx = with(LocalDensity.current) { (8.dp * s.cornerFloatAmount).toPx() }
    val color = when (action) {
        CornerAction.SEARCH -> p.cyan
        CornerAction.SETTINGS -> p.yellow
        CornerAction.RECENT -> p.pink
        CornerAction.FOLDERS -> p.mint
        CornerAction.WIDGETS -> p.purple
        CornerAction.NONE -> p.text
    }
    val sizeDp = s.cornerSizeDp.dp
    val shape = RoundedCornerShape(30)
    Column(
        modifier
            .graphicsLayer {
                translationY = if (s.cornerFloat) (anim.wave(bobPeriod, phase) * 2f - 1f) * floatPx else 0f
                scaleX = scale; scaleY = scale
                alpha = s.cornerOpacity
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(sizeDp)
                .drawBehind {
                    if (s.cornerGlow) {
                        drawCircle(
                            Brush.radialGradient(listOf(color.copy(alpha = 0.55f * (0.4f + 0.6f * anim.wave(3f, phase))), Color.Transparent)),
                            radius = size.minDimension * 0.95f,
                        )
                    }
                }
                .clip(shape)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), color.copy(alpha = 0.25f))))
                .border(2.dp, color, shape)
                .clickable(interaction, null, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            RetroGlyph(action.glyph(), color, Modifier.size(sizeDp * 0.5f))
        }
        if (s.cornerLabels) {
            Spacer(Modifier.height(3.dp))
            Text(
                action.englishLabel(),
                style = TextStyle(
                    fontFamily = LocalRetroFont.current, fontSize = 10.sp, color = color, letterSpacing = 2.sp,
                    fontWeight = FontWeight.Bold, shadow = Shadow(color, Offset.Zero, 10f),
                ),
            )
        }
    }
}

// ─────────────────────────────────────────────
// ドック
// ─────────────────────────────────────────────

/**
 * ドック。タップで起動、長押しして離すとメニュー、長押ししたまま左右に動かすと並べ替え
 */
@Composable
fun Dock(
    apps: List<AppInfo>,
    icons: Map<String, ImageBitmap>,
    badges: Map<String, Int>,
    onLaunch: (AppInfo) -> Unit,
    onLongPress: (AppInfo) -> Unit,
    onReorder: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    /** ドックの下をこの高さだけドックの色で塗る（ナビゲーションバーの隙間を埋める） */
    fillBelow: androidx.compose.ui.unit.Dp = 0.dp,
) {
    if (apps.isEmpty()) return
    val s = LocalSettings.current
    val p = LocalPalette.current
    val haptics = LocalHapticFeedback.current
    // 下の隙間を埋める時は、下の角を四角にして画面の下までつなげる
    val shape = if (fillBelow > 0.dp) RoundedCornerShape(topStart = s.dockCornerDp.dp, topEnd = s.dockCornerDp.dp)
    else RoundedCornerShape(s.dockCornerDp.dp)
    // ドラッグ中だけ画面の中で並びを入れ替える。離したら保存
    var local by remember { mutableStateOf(apps) }
    var dragKey by remember { mutableStateOf<String?>(null) }
    var pressedKey by remember { mutableStateOf<String?>(null) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var rowW by remember { mutableIntStateOf(0) }
    LaunchedEffect(apps) { if (dragKey == null) local = apps }
    val current by rememberUpdatedState(local)
    val latestApps by rememberUpdatedState(apps)
    val launch by rememberUpdatedState(onLaunch)
    val long by rememberUpdatedState(onLongPress)
    val reorder by rememberUpdatedState(onReorder)
    val density = LocalDensity.current
    val iconPx = with(density) { s.dockIconSizeDp.dp.toPx() }
    // 1 つ分の幅（名前を出す時は少し広く）
    val slotDp = s.dockIconSizeDp.dp + if (s.dockShowLabels) 14.dp else 0.dp
    val slotPx = with(density) { slotDp.toPx() }
    val gapPx = with(density) { s.dockIconGapDp.dp.toPx() }
    // i 番目の中心＝first + i × step（並べ方の設定と同じ計算）
    fun firstAndStep(n: Int): Pair<Float, Float> = if (s.dockAlign == DockAlign.SPREAD) {
        val gap = ((rowW - n * slotPx) / (n + 1)).coerceAtLeast(0f)
        (gap + slotPx / 2) to (gap + slotPx)
    } else {
        val total = n * slotPx + (n - 1) * gapPx
        val start = when (s.dockAlign) {
            DockAlign.CENTER -> (rowW - total) / 2
            DockAlign.END -> rowW - total
            else -> 0f
        }
        (start + slotPx / 2) to (slotPx + gapPx)
    }
    fun center(i: Int, n: Int): Float = firstAndStep(n).let { (f, st) -> f + i * st }
    fun indexAt(x: Float, n: Int): Int {
        val (f, st) = firstAndStep(n)
        return ((x - f) / st.coerceAtLeast(1f)).roundToInt().coerceIn(0, n - 1)
    }
    val bgColor = if (s.dockColor == 0L) null else Color(s.dockColor)
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = s.dockSideMarginDp.dp)
            .let {
                // 下の隙間を埋める：ドックの下端の色で画面の下まで伸ばす
                if (s.dockGlass && fillBelow > 0.dp) it.drawBehind {
                    val a = s.dockOpacity.coerceIn(0f, 1f)
                    val c = if (bgColor == null) Color.Black.copy(alpha = 0.45f * a)
                    else lerp(bgColor, Color.Black, 0.3f).copy(alpha = bgColor.alpha * a)
                    drawRect(c, Offset(0f, size.height), androidx.compose.ui.geometry.Size(size.width, fillBelow.toPx()))
                } else it
            }
            .let {
                if (s.dockGlass) {
                    val a = s.dockOpacity.coerceIn(0f, 1f)
                    val bg = if (bgColor == null) {
                        Brush.verticalGradient(listOf(p.purple.copy(alpha = 0.25f * a), Color.Black.copy(alpha = 0.45f * a)))
                    } else {
                        Brush.verticalGradient(listOf(bgColor.copy(alpha = bgColor.alpha * a), lerp(bgColor, Color.Black, 0.3f).copy(alpha = bgColor.alpha * a)))
                    }
                    it.clip(shape).background(bg).let { m ->
                        if (s.dockBorder) m.border(1.dp, Brush.horizontalGradient(listOf(p.pink, p.cyan)), shape) else m
                    }
                } else it
            }
            .padding(vertical = s.dockPaddingDp.dp, horizontal = 8.dp)
            .onSizeChanged { rowW = it.width }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val n = current.size
                    val idx = indexAt(down.position.x, n)
                    // アイコンから離れた所（隙間）は無視
                    if (abs(down.position.x - center(idx, n)) > iconPx * 0.75f) return@awaitEachGesture
                    val key = current[idx].key
                    pressedKey = key
                    var tapped = false
                    val longPressed = try {
                        withTimeout(viewConfiguration.longPressTimeoutMillis) {
                            tapped = waitForUpOrCancellation() != null
                        }
                        false
                    } catch (_: PointerEventTimeoutCancellationException) {
                        true
                    }
                    if (!longPressed) {
                        pressedKey = null
                        if (tapped) current.firstOrNull { it.key == key }?.let(launch)
                        return@awaitEachGesture
                    }
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    dragKey = key
                    dragX = down.position.x
                    var moved = 0f
                    while (true) {
                        val ev = awaitPointerEvent(PointerEventPass.Initial)
                        val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) { ch.consume(); break }
                        val d = ch.positionChange()
                        moved += abs(d.x) + abs(d.y)
                        dragX = ch.position.x.coerceIn(0f, rowW.toFloat())
                        ch.consume()
                        val from = current.indexOfFirst { it.key == key }
                        val to = indexAt(dragX, n)
                        if (from >= 0 && to != from) local = AppOrder.move(current, from, to)
                    }
                    val app = current.firstOrNull { it.key == key }
                    val changed = current.map { it.key } != latestApps.map { it.key }
                    dragKey = null
                    pressedKey = null
                    if (moved < viewConfiguration.touchSlop && !changed) app?.let(long)
                    else if (changed) reorder(current.map { it.key })
                }
            },
        horizontalArrangement = when (s.dockAlign) {
            DockAlign.SPREAD -> Arrangement.SpaceEvenly
            DockAlign.CENTER -> Arrangement.spacedBy(s.dockIconGapDp.dp, Alignment.CenterHorizontally)
            DockAlign.START -> Arrangement.spacedBy(s.dockIconGapDp.dp, Alignment.Start)
            DockAlign.END -> Arrangement.spacedBy(s.dockIconGapDp.dp, Alignment.End)
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        local.forEachIndexed { i, app ->
            key(app.key) {
                val dragging = app.key == dragKey
                val sc by animateFloatAsState(
                    when { dragging -> 1.2f; pressedKey == app.key -> 0.8f; else -> 1f },
                    spring(dampingRatio = s.jelly(0.35f)), label = "dock",
                )
                // 並びが変わったら、前の場所からすべるように動く
                val target = center(i, local.size)
                val slide by animateFloatAsState(target, spring(stiffness = 600f), label = "dockSlide")
                Column(
                    Modifier
                        .width(slotDp)
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer {
                            translationX = if (dragging) dragX - target else slide - target
                            scaleX = sc; scaleY = sc
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box {
                        AppIcon(icons[app.key], app.label, s.dockIconSizeDp.dp)
                        val count = if (app.isWorkProfile) 0 else badges[app.packageName] ?: 0
                        if (s.showBadges && count > 0) {
                            Badge(count, s.badgeShowCount, Modifier.align(Alignment.TopEnd))
                        }
                    }
                    if (s.dockShowLabels) {
                        Text(
                            app.label, color = p.text, fontSize = 10.sp, maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                }
            }
        }
    }
}

/** 通知件数のバッジ */
@Composable
fun Badge(count: Int, showCount: Boolean, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    val anim = LocalAnimTime.current
    Box(
        modifier
            // 描画時に読むので、脈打っても再コンポーズは起きない
            .graphicsLayer { val k = 0.85f + 0.25f * anim.wave(1.4f); scaleX = k; scaleY = k }
            .size(if (showCount) 19.dp else 11.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .background(p.pink)
            .border(1.5.dp, Color.White, androidx.compose.foundation.shape.CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (showCount) {
            Text(
                if (count > 99) "99+" else count.toString(),
                color = Color.White, fontSize = if (count > 9) 8.sp else 10.sp, fontWeight = FontWeight.Bold,
            )
        }
    }
}

enum class SwipeDir { UP, DOWN, LEFT, RIGHT }

/**
 * 1 本指のスワイプを検出する。タップや長押しは子要素にそのまま届く。
 * [enabled] で方向ごとに有効/無効を切り替え、無効な方向のドラッグは消費しない。
 */
fun Modifier.swipeGestures(enabled: (SwipeDir) -> Boolean, onSwipe: (SwipeDir) -> Unit): Modifier = composed {
    val isEnabled by rememberUpdatedState(enabled)
    val callback by rememberUpdatedState(onSwipe)
    pointerInput(Unit) {
        val threshold = 56.dp.toPx()
        awaitEachGesture {
            // Initial パスで先に受け取り、スワイプと判定したら子（時計のタップ等）に渡さない
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var total = Offset.Zero
            var fired = false
            while (true) {
                val ev = awaitPointerEvent(PointerEventPass.Initial)
                val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                if (!ch.pressed) {
                    if (fired) ch.consume()
                    break
                }
                if (ev.changes.count { it.pressed } > 1) break // 2 本指は別ジェスチャー
                total += ch.positionChange()
                if (!fired && total.getDistance() > threshold) {
                    val dir = if (abs(total.x) > abs(total.y)) {
                        if (total.x > 0) SwipeDir.RIGHT else SwipeDir.LEFT
                    } else {
                        if (total.y > 0) SwipeDir.DOWN else SwipeDir.UP
                    }
                    if (!isEnabled(dir)) break
                    fired = true
                    callback(dir)
                }
                if (fired) ch.consume()
            }
        }
    }
}
