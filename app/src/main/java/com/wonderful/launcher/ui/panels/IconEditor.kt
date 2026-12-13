package com.wonderful.launcher.ui.panels

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wonderful.launcher.data.AppInfo
import com.wonderful.launcher.data.AppRepository
import com.wonderful.launcher.data.IconOverride
import com.wonderful.launcher.data.IconPack
import com.wonderful.launcher.data.IconPackInfo
import com.wonderful.launcher.data.LauncherData
import com.wonderful.launcher.ui.LauncherViewModel
import com.wonderful.launcher.ui.components.AppIcon
import com.wonderful.launcher.ui.components.NeonText
import com.wonderful.launcher.ui.components.RetroButton
import com.wonderful.launcher.ui.components.RetroLabel
import com.wonderful.launcher.ui.components.RetroTextField
import com.wonderful.launcher.ui.components.RetroWindow
import com.wonderful.launcher.ui.components.SectionHeader
import com.wonderful.launcher.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class EditMode { MENU, TEXT, PACKS, PACK_ICONS }

/**
 * アプリ 1 つの見た目を変える画面：名前・ギャラリーの画像・文字アイコン・アイコンパックの絵
 */
@Composable
fun IconEditor(
    app: AppInfo,
    icon: ImageBitmap?,
    data: LauncherData,
    vm: LauncherViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val ov = data.iconOverrides[app.key]
    var mode by remember { mutableStateOf(EditMode.MENU) }
    var name by remember(app.key) { mutableStateOf(ov?.label ?: "") }
    var chosenPack by remember { mutableStateOf<IconPackInfo?>(null) }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.setIconImage(app.key, uri)
    }
    fun save(f: (IconOverride) -> IconOverride) = vm.setIconOverride(app.key, f(ov ?: IconOverride()))

    RetroWindow("ICON_EDIT.EXE", onClose, modifier) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(icon, app.label, 64.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                NeonText(app.label, size = 18.sp, maxLines = 2)
                if (app.label != app.originalLabel) RetroLabel("元の名前: ${app.originalLabel}", size = 11.sp, color = p.cyan)
            }
        }
        when (mode) {
            EditMode.MENU -> Column(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SectionHeader("名前")
                RetroTextField(name, { name = it }, app.originalLabel, Modifier.fillMaxWidth(), onAction = { save { it.copy(label = name.trim().ifEmpty { null }) } })
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RetroButton("名前を保存", { save { it.copy(label = name.trim().ifEmpty { null }) } }, color = p.mint, filled = true)
                    RetroButton("元の名前", { name = ""; save { it.copy(label = null) } }, color = p.cyan)
                }
                SectionHeader("アイコン")
                RetroButton("ギャラリーの画像にする", {
                    pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }, Modifier.fillMaxWidth(), color = p.cyan)
                RetroButton("文字アイコンにする", { mode = EditMode.TEXT }, Modifier.fillMaxWidth(), color = p.yellow)
                RetroButton("アイコンパックの絵にする", { mode = EditMode.PACKS }, Modifier.fillMaxWidth(), color = p.purple)
                RetroButton(
                    "アイコンを元に戻す",
                    { save { it.copy(image = null, text = null, packPkg = null, drawable = null) } },
                    Modifier.fillMaxWidth(), color = p.pink, enabled = ov?.hasIcon == true,
                )
                RetroLabel("形（丸・角丸など）と色の雰囲気は 設定 → アイコン で全体に効きます", size = 11.sp, color = p.text.copy(alpha = 0.6f), maxLines = 2)
            }
            EditMode.TEXT -> TextIconEditor(ov, app.label, onBack = { mode = EditMode.MENU }) { text, bg ->
                save { it.copy(text = text, textBg = bg, image = null, packPkg = null, drawable = null) }
                mode = EditMode.MENU
            }
            EditMode.PACKS -> {
                val packs by produceState<List<IconPackInfo>?>(null) {
                    value = withContext(Dispatchers.IO) { IconPack.installed(context) }
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
                    RetroButton("◀ 戻る", { mode = EditMode.MENU }, color = p.text)
                    Spacer(Modifier.height(8.dp))
                    val list = packs
                    when {
                        list == null -> RetroLabel("さがしています…", color = p.cyan)
                        list.isEmpty() -> RetroLabel(
                            "アイコンパックが入っていません。Play ストアで「アイコンパック」を入れると選べるようになります",
                            size = 12.sp, color = p.yellow, maxLines = 3,
                        )
                        else -> LazyColumn(Modifier.fillMaxWidth().height(360.dp)) {
                            items(list, key = { it.pkg }) { pack ->
                                RetroLabel(
                                    pack.label, size = 15.sp,
                                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                        .clickable { chosenPack = pack; mode = EditMode.PACK_ICONS }.padding(12.dp),
                                )
                            }
                        }
                    }
                }
            }
            EditMode.PACK_ICONS -> chosenPack?.let { pack ->
                PackIconPicker(pack, app, onBack = { mode = EditMode.PACKS }) { drawable ->
                    save { it.copy(packPkg = pack.pkg, drawable = drawable, image = null, text = null) }
                    mode = EditMode.MENU
                }
            }
        }
    }
}

@Composable
private fun TextIconEditor(ov: IconOverride?, label: String, onBack: () -> Unit, onDone: (String, Long) -> Unit) {
    val p = LocalPalette.current
    var text by remember { mutableStateOf(ov?.text ?: label.take(1)) }
    val colors = p.swatches + listOf(Color(0xFF222222), Color.White, Color(0xFF2E7D32), Color(0xFF1565C0))
    var bg by remember { mutableStateOf(ov?.textBg ?: (p.pink.toArgb().toLong() and 0xFFFFFFFFL)) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp).padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RetroButton("◀ 戻る", onBack, color = p.text)
        RetroLabel("文字（3 文字まで。絵文字も使えます）", size = 12.sp, color = p.cyan)
        RetroTextField(text, { text = it.take(6) }, "例: ★", Modifier.fillMaxWidth())
        RetroLabel("背景の色", size = 12.sp, color = p.cyan)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            colors.forEach { c ->
                val argb = c.toArgb().toLong() and 0xFFFFFFFFL
                Box(
                    Modifier.size(if (argb == bg) 40.dp else 34.dp).clip(CircleShape).background(c)
                        .border(if (argb == bg) 3.dp else 1.dp, if (argb == bg) Color.White else Color.Black, CircleShape)
                        .clickable { bg = argb },
                )
            }
        }
        RetroButton("この文字アイコンにする", { if (text.isNotBlank()) onDone(text.trim(), bg) }, Modifier.fillMaxWidth(), color = p.mint, filled = true)
    }
}

/** アイコンパックの絵を一覧から選ぶ。アプリ名に近いものを先に並べる */
@Composable
private fun PackIconPicker(pack: IconPackInfo, app: AppInfo, onBack: () -> Unit, onPick: (String) -> Unit) {
    val p = LocalPalette.current
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    val loaded by produceState<Pair<IconPack?, List<String>>?>(null, pack.pkg) {
        value = withContext(Dispatchers.IO) {
            val ip = runCatching { IconPack(context, pack.pkg) }.getOrNull()
            ip to (ip?.drawableNames() ?: emptyList())
        }
    }
    // パッケージ名の単語（"com.android.chrome" → chrome）に合うものを先に
    val hints = remember(app) {
        (app.packageName.split('.').filter { it.length > 2 && it !in setOf("com", "android", "app", "google", "apps") } + app.label.lowercase())
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RetroButton("◀", onBack, color = p.text)
            Spacer(Modifier.width(8.dp))
            RetroTextField(query, { query = it }, "${pack.label} の中を検索", Modifier.weight(1f))
        }
        val data = loaded
        if (data == null) {
            RetroLabel("読み込み中…", color = p.cyan, modifier = Modifier.padding(12.dp))
            return@Column
        }
        val (ip, names) = data
        val q = query.trim().lowercase()
        val shown = remember(names, q) {
            val base = if (q.isEmpty()) names else names.filter { it.lowercase().contains(q) }
            base.sortedByDescending { n -> hints.any { h -> n.lowercase().contains(h) } }
        }
        if (ip == null || shown.isEmpty()) {
            RetroLabel("絵が見つかりません", color = p.yellow, modifier = Modifier.padding(12.dp))
            return@Column
        }
        LazyVerticalGrid(GridCells.Adaptive(64.dp), Modifier.fillMaxWidth().height(420.dp)) {
            items(shown, key = { it }) { n ->
                val bmp by produceState<ImageBitmap?>(null, n) {
                    value = withContext(Dispatchers.IO) {
                        ip.load(n)?.let { AppRepository.renderPlain(it, 128).asImageBitmap() }
                    }
                }
                Box(
                    Modifier.padding(4.dp).aspectRatio(1f).clip(RoundedCornerShape(10.dp)).clickable { onPick(n) },
                    contentAlignment = Alignment.Center,
                ) {
                    bmp?.let { Image(it, n, Modifier.size(52.dp)) }
                }
            }
        }
    }
}
