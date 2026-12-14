@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.wonderful.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.wonderful.launcher.R
import com.wonderful.launcher.data.AppInfo
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import kotlinx.coroutines.launch
import com.wonderful.launcher.data.AppIndex
import com.wonderful.launcher.ui.panels.matchScore
import com.wonderful.launcher.ui.panels.normalizeForSearch
import com.wonderful.launcher.data.LauncherSettings
import com.wonderful.launcher.data.TrayItem
import com.wonderful.launcher.data.DockPosition
import com.wonderful.launcher.data.XpTheme
import com.wonderful.launcher.data.StartShape
import com.wonderful.launcher.data.XpMenuItem
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// スタートボタンはどのテーマでも XP と同じ緑
private val StartTop = Color(0xFF5EB95E)
private val StartMid = Color(0xFF3C9A3C)
private val StartBottom = Color(0xFF2C7A2C)

/** タスクバー・通知領域・スタートメニューの色（XP の 3 テーマ＋好きな色） */
private data class XpColors(
    val barTop: Color, val barMid: Color, val barBottom: Color,
    val trayTop: Color, val trayBottom: Color, val trayBorder: Color,
    val text: Color, val textShadow: Color,
    val menuTop: Color, val menuBottom: Color, val menuRight: Color, val menuBorder: Color,
)

private fun xpColors(theme: XpTheme, custom: Long): XpColors = when (theme) {
    XpTheme.BLUE -> XpColors(
        Color(0xFF3F8CF3), Color(0xFF245EDB), Color(0xFF1941A5),
        Color(0xFF16A2F0), Color(0xFF0E7AD8), Color(0xFF0A5DB8),
        Color.White, Color(0x66000000),
        Color(0xFF1F67D8), Color(0xFF3B8AF0), Color(0xFFD3E5FA), Color(0xFF0A3FA8),
    )
    XpTheme.OLIVE -> XpColors(
        Color(0xFFD6E0B0), Color(0xFFA9B87E), Color(0xFF7D8E52),
        Color(0xFFE6EDC9), Color(0xFFC3CF96), Color(0xFF8A9A5B),
        Color(0xFF2B3316), Color(0x33FFFFFF),
        Color(0xFF8BA05A), Color(0xFFB4C383), Color(0xFFEEF2DC), Color(0xFF6E7F3F),
    )
    XpTheme.SILVER -> XpColors(
        Color(0xFFF7F7FA), Color(0xFFD5D5DF), Color(0xFFA6A6B8),
        Color(0xFFFFFFFF), Color(0xFFE2E2EA), Color(0xFF9C9CB0),
        Color(0xFF1D1D2B), Color(0x33FFFFFF),
        Color(0xFF9EA0B6), Color(0xFFC9CAD8), Color(0xFFF1F1F6), Color(0xFF7C7E98),
    )
    XpTheme.CUSTOM -> {
        val c = if (custom == 0L) Color(0xFF6A3FA0) else Color(custom).copy(alpha = 1f)
        val dark = c.luminance() < 0.45f
        XpColors(
            lerp(c, Color.White, 0.25f), c, lerp(c, Color.Black, 0.3f),
            lerp(c, Color.White, 0.35f), lerp(c, Color.White, 0.15f), lerp(c, Color.Black, 0.2f),
            if (dark) Color.White else Color(0xFF15151F), if (dark) Color(0x66000000) else Color(0x33FFFFFF),
            lerp(c, Color.Black, 0.15f), lerp(c, Color.White, 0.2f), lerp(c, Color.White, 0.85f), lerp(c, Color.Black, 0.35f),
        )
    }
}

private val LocalXp = staticCompositionLocalOf { xpColors(XpTheme.BLUE, 0L) }

/** スタートメニューから開けるもの */
enum class XpMenuAction { SEARCH, RECENT, FOLDERS, WIDGETS, LAUNCHER_SETTINGS, ANDROID_SETTINGS, LOCK, POWER }

/**
 * Windows XP 風のタスクバー。
 * 左：スタートボタン（押すとスタートメニュー）／ピン留めした小さなアイコン／右：通知領域（時刻・電池・通知の数など）
 */
@Composable
fun XpTaskbar(
    s: LauncherSettings,
    pinned: List<AppInfo>,
    frequent: List<AppInfo>,
    allApps: List<AppInfo>,
    icons: Map<String, ImageBitmap>,
    notificationCount: Int?,
    battery: BatteryState,
    onLaunch: (AppInfo) -> Unit,
    onLongPress: (AppInfo) -> Unit,
    onMenuAction: (XpMenuAction) -> Unit,
    modifier: Modifier = Modifier,
    /** タスクバーの下をこの高さだけタスクバーの色で塗る（ナビゲーションバーの隙間を埋める） */
    fillBelow: Dp = 0.dp,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val barHeight = s.xpBarHeightDp.dp
    val colors = remember(s.xpTheme, s.dockColor) { xpColors(s.xpTheme, s.dockColor) }
    val top = s.dockPosition == DockPosition.TOP
    CompositionLocalProvider(LocalXp provides colors) {
    Box(
        modifier.fillMaxWidth().drawBehind {
            val h = fillBelow.toPx()
            if (h > 0f) drawRect(colors.barBottom, Offset(0f, size.height - 1f), Size(size.width, h + 1f))
        },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(barHeight)
                .background(Brush.verticalGradient(0f to colors.barTop, 0.12f to colors.barMid, 0.85f to colors.barMid, 1f to colors.barBottom)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StartButton(s, barHeight, menuOpen) { menuOpen = !menuOpen }
            // クイック起動（ピン留めしたアプリ）
            Row(
                Modifier.weight(1f).padding(horizontal = 6.dp).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                pinned.forEach { app ->
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(3.dp))
                            .combinedClickable(onClick = { onLaunch(app) }, onLongClick = { onLongPress(app) })
                            .padding(4.dp),
                    ) { AppIcon(icons[app.key], app.label, s.xpIconSizeDp.dp) }
                }
            }
            // 文字の大きさはタスクバーの高さに合わせる
            Tray(s.xpTray, notificationCount, battery, (s.xpBarHeightDp / 46f).coerceIn(0.8f, 1.5f))
        }
        if (menuOpen) {
            val heightPx = with(LocalDensity.current) { barHeight.roundToPx() }
            // 画面の上にある時は、メニューを下に開く
            Popup(
                alignment = if (top) Alignment.TopStart else Alignment.BottomStart,
                offset = IntOffset(0, if (top) heightPx else -heightPx),
                onDismissRequest = { menuOpen = false },
                properties = PopupProperties(focusable = true),
            ) {
                StartMenu(
                    s, pinned, frequent, allApps, icons,
                    onLaunch = { menuOpen = false; onLaunch(it) },
                    onLongPress = { menuOpen = false; onLongPress(it) },
                    onAction = { menuOpen = false; onMenuAction(it) },
                )
            }
        }
    }
}
}

@Composable
private fun StartButton(s: LauncherSettings, barHeight: Dp, pressed: Boolean, onClick: () -> Unit) {
    val scale = s.xpStartScale
    // 色：初期値は XP の緑。好きな色なら、その色から明るい・暗い色を作る
    val base = if (s.xpStartColor == 0L) StartMid else Color(s.xpStartColor).copy(alpha = 1f)
    val top = if (s.xpStartColor == 0L) StartTop else lerp(base, Color.White, 0.3f)
    val bottom = if (s.xpStartColor == 0L) StartBottom else lerp(base, Color.Black, 0.3f)
    val ink = if (base.luminance() > 0.6f) Color(0xFF15151F) else Color.White
    val fill = if (pressed) Brush.verticalGradient(listOf(bottom, base, bottom))
    else Brush.verticalGradient(0f to top, 0.15f to base, 1f to bottom)
    val icon: @Composable () -> Unit = {
        if (s.xpStartAppIcon) AppLogo(Modifier.size(26.dp * scale)) else WindowsFlag(Modifier.size(22.dp * scale))
    }
    if (s.xpStartShape == StartShape.ORB) {
        // 丸ボタン：文字は出さず、光沢のある丸に絵だけ
        val d = (barHeight - 4.dp) * scale.coerceAtMost(1f)
        Box(
            Modifier
                .padding(horizontal = 6.dp)
                .size(d)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(top, base, bottom)))
                .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape)
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            icon()
            // 上半分のツヤ
            Box(Modifier.matchParentSize().drawBehind {
                drawOval(Color.White.copy(alpha = 0.22f), Offset(size.width * 0.12f, size.height * 0.04f), Size(size.width * 0.76f, size.height * 0.46f))
            })
        }
        return
    }
    val shape = when (s.xpStartShape) {
        StartShape.PILL -> RoundedCornerShape(50)
        StartShape.SQUARE -> RoundedCornerShape(3.dp)
        else -> RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp)
    }
    val outer = if (s.xpStartShape == StartShape.XP) Modifier.fillMaxHeight() else Modifier.fillMaxHeight().padding(horizontal = 4.dp, vertical = 5.dp)
    Row(
        outer
            .clip(shape)
            .background(fill)
            .clickable(onClick = onClick)
            .padding(start = 10.dp * scale, end = 18.dp * scale),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        if (s.xpStartLabel.isNotEmpty()) {
            Spacer(Modifier.width(6.dp))
            Text(
                s.xpStartLabel,
                style = TextStyle(
                    color = ink, fontSize = 18.sp * scale, fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic,
                    shadow = Shadow(if (ink == Color.White) Color(0xAA000000) else Color(0x55FFFFFF), Offset(1.5f, 1.5f), 2f),
                ),
                maxLines = 1,
            )
        }
    }
}

/** このアプリのアイコン（背景と前景を重ねて丸く切り抜く） */
@Composable
private fun AppLogo(modifier: Modifier) {
    Box(modifier.clip(CircleShape).border(1.dp, Color.White.copy(alpha = 0.6f), CircleShape)) {
        Image(painterResource(R.drawable.ic_launcher_background), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        // アダプティブアイコンは 108 のうち真ん中の 72 が見える範囲なので、その分だけ拡大して切り抜く
        Image(
            painterResource(R.drawable.ic_launcher_foreground), null,
            Modifier.matchParentSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f },
        )
    }
}

/** 4 色の旗（少し波打たせる） */
@Composable
private fun WindowsFlag(modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width / 2f - 1f
        val h = size.height / 2f - 1f
        val skew = size.height * 0.06f
        fun tile(x: Float, y: Float, c: Color) = drawRect(c, Offset(x, y + skew * (x / size.width)), Size(w, h))
        tile(0f, 0f, Color(0xFFF35325))
        tile(w + 2f, 0f, Color(0xFF81BC06))
        tile(0f, h + 2f, Color(0xFF05A6F0))
        tile(w + 2f, h + 2f, Color(0xFFFFBA08))
    }
}

/** 右端の通知領域 */
@Composable
private fun Tray(items: List<TrayItem>, notificationCount: Int?, battery: BatteryState, scale: Float) {
    val xp = LocalXp.current
    if (items.isEmpty()) return
    // 分が変わる時だけ書き換える
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(60_000L - value % 60_000L + 50L)
        }
    }
    Row(
        Modifier
            .fillMaxHeight()
            .background(Brush.verticalGradient(listOf(xp.trayTop, xp.trayBottom)))
            .border(width = 1.dp, color = xp.trayBorder)
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val style = TextStyle(color = xp.text, fontSize = 13.sp * scale, shadow = Shadow(xp.textShadow, Offset(1f, 1f), 1f))
        items.forEach { item ->
            when (item) {
                TrayItem.CLOCK -> Text(SimpleDateFormat("H:mm", Locale.getDefault()).format(Date(now)), style = style)
                TrayItem.DATE -> Text(SimpleDateFormat("M/d", Locale.getDefault()).format(Date(now)), style = style)
                TrayItem.WEEKDAY -> Text(SimpleDateFormat("E", Locale.JAPANESE).format(Date(now)), style = style)
                TrayItem.BATTERY -> Row(verticalAlignment = Alignment.CenterVertically) {
                    BatteryGlyph(battery, xp.text, Modifier.size(width = 18.dp * scale, height = 10.dp * scale))
                    Spacer(Modifier.width(3.dp))
                    Text("${battery.level}%", style = style)
                }
                TrayItem.NOTIFICATIONS -> Row(verticalAlignment = Alignment.CenterVertically) {
                    // 吹き出し
                    Box(
                        Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)).background(Color(0xFFFFF8C0)),
                        contentAlignment = Alignment.Center,
                    ) { Text("i", style = TextStyle(color = Color(0xFF1941A5), fontSize = 11.sp, fontWeight = FontWeight.Bold)) }
                    Spacer(Modifier.width(3.dp))
                    Text(notificationCount?.toString() ?: "-", style = style)
                }
            }
        }
    }
}

@Composable
private fun BatteryGlyph(b: BatteryState, ink: Color, modifier: Modifier) {
    Canvas(modifier) {
        val tip = size.width * 0.1f
        val body = Size(size.width - tip, size.height)
        drawRect(ink, Offset.Zero, body, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
        drawRect(ink, Offset(body.width, size.height * 0.3f), Size(tip, size.height * 0.4f))
        val c = when {
            b.charging -> Color(0xFF7CFC5A)
            b.level < 20 -> Color(0xFFFF5040)
            else -> ink
        }
        drawRect(c, Offset(2f, 2f), Size((body.width - 4f) * b.level / 100f, size.height - 4f))
    }
}

/** スタートメニュー：左に使うアプリ（すべてのプログラム）、右にランチャーの機能、下にロック・電源 */
@Composable
private fun StartMenu(
    s: LauncherSettings,
    pinned: List<AppInfo>,
    frequent: List<AppInfo>,
    allApps: List<AppInfo>,
    icons: Map<String, ImageBitmap>,
    onLaunch: (AppInfo) -> Unit,
    onLongPress: (AppInfo) -> Unit,
    onAction: (XpMenuAction) -> Unit,
) {
    var all by remember { mutableStateOf(false) }
    // スタートメニュー専用の検索（入力すると左側が検索結果になる）
    var query by remember { mutableStateOf("") }
    val q = normalizeForSearch(query.trim())
    val results = remember(q, allApps) {
        if (q.isEmpty()) emptyList()
        else allApps.map { it to matchScore(it, q, false) }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    }
    val xp = LocalXp.current
    BoxWithConstraints {
        val width = minOf(maxWidth * 0.94f, 380.dp)
        Column(
            Modifier
                .padding(start = 2.dp)
                .width(width)
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                .border(2.dp, xp.menuBorder, RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                .background(Color.White),
        ) {
            // 上：ユーザー名
            if (s.xpMenuShowUser) Row(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(xp.menuTop, xp.menuBottom))).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (s.xpMenuUserAppIcon) {
                    Box(Modifier.size(40.dp).clip(RoundedCornerShape(5.dp)).background(Color.White).padding(2.dp)) { AppLogo(Modifier.matchParentSize()) }
                } else Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(5.dp)).background(Color.White).padding(2.dp)
                        .clip(RoundedCornerShape(4.dp)).background(Brush.linearGradient(listOf(Color(0xFFFFB347), Color(0xFFE0457B)))),
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    s.xpUserName,
                    style = TextStyle(color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, shadow = Shadow(Color(0x88000000), Offset(1f, 1f), 2f)),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            if (s.xpMenuShowUser) Box(Modifier.fillMaxWidth().height(2.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, Color(0xFFF7A43B), Color.Transparent))))
            // 高さは固定（中のリストの長さで変わらないように）
            Row(Modifier.fillMaxWidth().height(s.xpMenuHeightDp.dp)) {
                // 左：ピン留め・よく使うアプリ / すべてのプログラム
                Column(Modifier.weight(1.1f).fillMaxHeight().background(Color.White)) {
                    if (q.isNotEmpty()) {
                        if (results.isEmpty()) {
                            Text("見つかりません", style = TextStyle(color = Color(0xFF666666), fontSize = 13.sp), modifier = Modifier.padding(12.dp))
                        } else {
                            LazyColumn(Modifier.weight(1f)) {
                                items(results, key = { "q/" + it.key }) { app -> MenuApp(app, icons[app.key], onLaunch, onLongPress, small = true) }
                            }
                        }
                    } else if (!all) {
                        val pin = if (s.xpMenuShowPinned) pinned else emptyList()
                        val freq = if (s.xpMenuShowFrequent) frequent.filter { f -> pin.none { it.key == f.key } } else emptyList()
                        LazyColumn(Modifier.weight(1f)) {
                            items(pin, key = { "pin/" + it.key }) { app -> MenuApp(app, icons[app.key], onLaunch, onLongPress, bold = true) }
                            if (pin.isNotEmpty() && freq.isNotEmpty()) item(key = "sep") {
                                Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).height(1.dp).background(Color(0xFFD6D3CE)))
                            }
                            items(freq, key = { it.key }) { app -> MenuApp(app, icons[app.key], onLaunch, onLongPress) }
                        }
                        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp).height(1.dp).background(Color(0xFFD6D3CE)))
                        MenuLink("すべてのプログラム ▶", bold = true) { all = true }
                    } else {
                        MenuLink("◀ 戻る", bold = true) { all = false }
                        AllPrograms(allApps, icons, onLaunch, onLongPress, xp.menuTop, Modifier.weight(1f))
                    }
                }
                // 右：ランチャーの機能（設定で選んだものを、選んだ順に）
                if (s.xpMenuItems.isNotEmpty()) Column(
                    Modifier.weight(1f).fillMaxHeight().background(xp.menuRight).border(width = 1.dp, color = xp.menuBorder.copy(alpha = 0.35f)).padding(vertical = 4.dp),
                ) {
                    s.xpMenuItems.forEach { item ->
                        val settingsLike = item == XpMenuItem.LAUNCHER_SETTINGS || item == XpMenuItem.ANDROID_SETTINGS
                        MenuLink(item.label, bold = !settingsLike) {
                            onAction(
                                when (item) {
                                    XpMenuItem.SEARCH -> XpMenuAction.SEARCH
                                    XpMenuItem.RECENT -> XpMenuAction.RECENT
                                    XpMenuItem.FOLDERS -> XpMenuAction.FOLDERS
                                    XpMenuItem.WIDGETS -> XpMenuAction.WIDGETS
                                    XpMenuItem.LAUNCHER_SETTINGS -> XpMenuAction.LAUNCHER_SETTINGS
                                    XpMenuItem.ANDROID_SETTINGS -> XpMenuAction.ANDROID_SETTINGS
                                },
                            )
                        }
                    }
                }
            }
            // 検索欄：入力すると左側に結果。決定キーでいちばん上を起動
            Row(
                Modifier.fillMaxWidth().background(Color(0xFFF3F6FB)).padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color(0xFF1A1A1A), fontSize = 14.sp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(onGo = { results.firstOrNull()?.let(onLaunch) }),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)).background(Color.White)
                                .border(1.dp, xp.menuBorder.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.weight(1f)) {
                                if (query.isEmpty()) Text("アプリを検索", style = TextStyle(color = Color(0xFF8A8A8A), fontSize = 14.sp, fontStyle = FontStyle.Italic))
                                inner()
                            }
                            if (query.isNotEmpty()) {
                                Text(
                                    "✕", style = TextStyle(color = Color(0xFF666666), fontSize = 14.sp),
                                    modifier = Modifier.clip(CircleShape).clickable { query = "" }.padding(horizontal = 6.dp),
                                )
                            }
                        }
                    },
                )
            }
            // 下：ロック・電源
            if (s.xpMenuShowPower) Row(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(xp.menuBottom, xp.menuTop))).padding(8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PowerButton("ロック", Color(0xFFF0A020)) { onAction(XpMenuAction.LOCK) }
                Spacer(Modifier.width(14.dp))
                PowerButton("電源", Color(0xFFE0402A)) { onAction(XpMenuAction.POWER) }
            }
        }
    }
}

/**
 * すべてのプログラム：頭文字（# A〜Z あ〜わ 漢）ごとに見出しを付けて並べ、
 * 左の点をさわると（なぞると）その見出しまで飛ぶ
 */
@Composable
private fun AllPrograms(
    apps: List<AppInfo>,
    icons: Map<String, ImageBitmap>,
    onLaunch: (AppInfo) -> Unit,
    onLongPress: (AppInfo) -> Unit,
    accent: Color,
    modifier: Modifier,
) {
    val groups = remember(apps) { AppIndex.group(apps) { it.label } }
    // 見出しが一覧の何番目にあるか
    val headerAt = remember(groups) {
        var i = 0
        groups.map { (sec, list) -> (sec to i).also { i += 1 + list.size } }
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var touching by remember { mutableStateOf<AppIndex.Section?>(null) }
    var touchY by remember { mutableStateOf(0f) }
    // いま一番上に見えている見出し
    val current by remember(headerAt) {
        derivedStateOf { headerAt.lastOrNull { it.second <= listState.firstVisibleItemIndex }?.first }
    }
    Row(modifier.fillMaxWidth()) {
        // 左の点（見出しの数だけ）
        Box(
            Modifier.width(22.dp).fillMaxHeight().pointerInput(headerAt) {
                fun pick(y: Float) {
                    if (headerAt.isEmpty()) return
                    val i = (y / size.height * headerAt.size).toInt().coerceIn(0, headerAt.lastIndex)
                    val (sec, at) = headerAt[i]
                    touchY = y
                    if (sec != touching) {
                        touching = sec
                        scope.launch { listState.scrollToItem(at) }
                    }
                }
                awaitEachGesture {
                    val down = awaitFirstDown()
                    pick(down.position.y)
                    down.consume()
                    while (true) {
                        val ch = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        pick(ch.position.y)
                        ch.consume()
                    }
                    touching = null
                }
            },
        ) {
            Column(Modifier.fillMaxSize().padding(vertical = 4.dp), verticalArrangement = Arrangement.SpaceEvenly, horizontalAlignment = Alignment.CenterHorizontally) {
                headerAt.forEach { (sec, _) ->
                    val on = sec == (touching ?: current)
                    Box(Modifier.size(if (on) 8.dp else 5.dp).clip(CircleShape).background(if (on) accent else accent.copy(alpha = 0.45f)))
                }
            }
        }
        Box(Modifier.weight(1f).fillMaxHeight()) {
            LazyColumn(Modifier.fillMaxSize(), state = listState) {
                groups.forEach { (sec, list) ->
                    item(key = "h/" + sec.label) {
                        Text(
                            sec.label,
                            style = TextStyle(color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                            modifier = Modifier.fillMaxWidth().background(Color(0xFFF1F4FA)).padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                    items(list, key = { it.key }) { app -> MenuApp(app, icons[app.key], onLaunch, onLongPress, small = true) }
                }
            }
            // なぞっている間は、いまの見出しを大きく出す
            touching?.let { sec ->
                val d = LocalDensity.current
                Box(
                    Modifier.offset { IntOffset(with(d) { 8.dp.roundToPx() }, (touchY - with(d) { 22.dp.toPx() }).toInt().coerceAtLeast(0)) }
                        .size(44.dp).clip(RoundedCornerShape(10.dp)).background(accent),
                    contentAlignment = Alignment.Center,
                ) { Text(sec.label, style = TextStyle(color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)) }
            }
        }
    }
}

@Composable
private fun MenuApp(app: AppInfo, icon: ImageBitmap?, onLaunch: (AppInfo) -> Unit, onLongPress: (AppInfo) -> Unit, small: Boolean = false, bold: Boolean = false) {
    Row(
        Modifier.fillMaxWidth()
            .combinedClickable(onClick = { onLaunch(app) }, onLongClick = { onLongPress(app) })
            .padding(horizontal = 8.dp, vertical = if (small) 4.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(icon, app.label, if (small) 24.dp else 32.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            app.label, style = TextStyle(color = Color(0xFF222222), fontSize = if (small) 13.sp else 14.sp, fontWeight = if (bold) FontWeight.Bold else if (small) FontWeight.Normal else FontWeight.Medium),
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MenuLink(text: String, bold: Boolean = false, onClick: () -> Unit) {
    Text(
        text,
        style = TextStyle(color = Color(0xFF0A246A), fontSize = 14.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal),
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 9.dp),
    )
}

@Composable
private fun PowerButton(label: String, color: Color, onClick: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onClick).padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(24.dp).clip(RoundedCornerShape(4.dp)).background(color).border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) { Box(Modifier.size(10.dp).clip(CircleShape).border(2.dp, Color.White, CircleShape)) }
        Spacer(Modifier.width(5.dp))
        Text(label, style = TextStyle(color = Color.White, fontSize = 13.sp))
    }
}
