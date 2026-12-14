package com.wonderful.launcher.ui.panels

import android.text.format.DateUtils
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wonderful.launcher.data.AppInfo
import com.wonderful.launcher.data.LauncherSettings
import com.wonderful.launcher.data.RecentSource
import com.wonderful.launcher.data.RecentTab
import com.wonderful.launcher.data.SystemActions
import com.wonderful.launcher.ui.RecentItem
import com.wonderful.launcher.ui.components.AppIcon
import com.wonderful.launcher.ui.components.EmptyMessage
import com.wonderful.launcher.ui.components.NeonText
import com.wonderful.launcher.ui.components.RetroButton
import com.wonderful.launcher.ui.components.RetroLabel
import com.wonderful.launcher.ui.components.RetroWindow
import com.wonderful.launcher.ui.theme.LocalPalette

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RecentPanel(
    settings: LauncherSettings,
    recentItems: List<RecentItem>,
    todayItems: List<RecentItem>,
    installedItems: List<RecentItem>,
    icons: Map<String, ImageBitmap>,
    onTab: (RecentTab) -> Unit,
    onLaunch: (AppInfo) -> Unit,
    onMenu: (AppInfo) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val needsPermission = settings.recentSource == RecentSource.SYSTEM && !SystemActions.hasUsageAccess(context)
    // 選んだタブは設定に保存されるので、閉じても次に開いた時に同じタブ
    val tab = settings.recentTab
    val today = tab == RecentTab.TODAY
    val installed = tab == RecentTab.INSTALLED
    val items = when (tab) {
        RecentTab.TODAY -> todayItems
        RecentTab.INSTALLED -> installedItems
        RecentTab.RECENT -> recentItems
    }

    RetroWindow(if (today) "TODAY.LOG" else if (installed) "INSTALL.LOG" else "RECENT.LOG", onClose, modifier) {
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RecentTab.entries.forEach { t ->
                RetroButton(
                    t.label, { onTab(t) }, Modifier.weight(1f),
                    color = when (t) { RecentTab.TODAY -> p.yellow; RecentTab.INSTALLED -> p.mint; else -> p.cyan },
                    filled = t == tab,
                )
            }
        }
        if (!installed) Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            RetroLabel(
                "SOURCE: " + if (settings.recentSource == RecentSource.SYSTEM) "SYSTEM" else "LAUNCHER",
                color = p.cyan, size = 11.sp, modifier = Modifier.weight(1f),
            )
            if (settings.recentSource == RecentSource.LAUNCHER && items.isNotEmpty()) {
                RetroButton("履歴を消去", onClear, color = p.pink)
            }
        }
        if (installed) Spacer(Modifier.size(10.dp))
        if (needsPermission && !installed) {
            Column(Modifier.fillMaxWidth().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                RetroLabel("システム履歴を使うには「使用状況へのアクセス」の許可が必要です", maxLines = 3)
                Spacer(Modifier.size(10.dp))
                RetroButton("許可する", { SystemActions.openUsageAccessSettings(context) }, color = p.yellow, filled = true)
            }
        }
        if (items.isEmpty() && (!needsPermission || installed)) {
            EmptyMessage(
                if (installed) "アプリがありません"
                else if (today) "今日はまだアプリを起動していません\nスフィアからアプリを起動してみよう"
                else "まだ履歴がありません\nスフィアからアプリを起動してみよう",
            )
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(items, key = { _, it -> "${tab.name}/${it.app.key}" }) { index, item ->
                // 上から順にスライドインする
                val anim = remember { Animatable(0f) }
                LaunchedEffect(Unit) {
                    kotlinx.coroutines.delay(index * 35L)
                    anim.animateTo(1f, tween((380 / settings.animSpeed).toInt()))
                }
                val shape = RoundedCornerShape(10.dp)
                Row(
                    Modifier
                        .animateItem()
                        .graphicsLayer {
                            alpha = anim.value
                            translationX = (1f - anim.value) * -120f
                        }
                        .fillMaxWidth()
                        .clip(shape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    (if (index % 2 == 0) p.pink else p.cyan).copy(alpha = 0.18f),
                                    Color.Transparent,
                                ),
                            ),
                        )
                        .border(1.dp, (if (index % 2 == 0) p.pink else p.cyan).copy(alpha = 0.5f), shape)
                        .combinedClickable(onClick = { onLaunch(item.app) }, onLongClick = { onMenu(item.app) })
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NeonText(
                        "%02d".format(index + 1), size = 13.sp, color = p.yellow, glow = p.yellow,
                        chromatic = false,
                    )
                    Spacer(Modifier.width(10.dp))
                    AppIcon(icons[item.app.key], item.app.label, 42.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        RetroLabel(item.app.label, size = 15.sp)
                        if (installed) {
                            RetroLabel(
                                (if (item.app.shortcutId != null) "追加: " else "インストール: ") +
                                    DateUtils.getRelativeTimeSpanString(item.time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS),
                                size = 11.sp, color = p.mint,
                            )
                        } else if (today) {
                            RetroLabel("今日 ${item.count} 回", size = 11.sp, color = p.yellow)
                        } else if (settings.recentShowTime) {
                            RetroLabel(
                                DateUtils.getRelativeTimeSpanString(item.time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString(),
                                size = 11.sp, color = p.cyan,
                            )
                        }
                    }
                    if (settings.recentSource == RecentSource.LAUNCHER && !today && !installed) {
                        RetroLabel(
                            "✕", color = p.pink, size = 18.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .combinedClickable(onClick = { onRemove(item.app.key) })
                                .padding(8.dp),
                        )
                    }
                }
            }
        }
    }
}
