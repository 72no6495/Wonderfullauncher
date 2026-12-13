package com.wonderful.launcher.ui.settings

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wonderful.launcher.data.AppInfo
import com.wonderful.launcher.data.IconPack
import com.wonderful.launcher.data.IconPackInfo
import com.wonderful.launcher.data.IconShape
import com.wonderful.launcher.data.IconStyle
import com.wonderful.launcher.data.LauncherData
import com.wonderful.launcher.ui.LauncherViewModel
import com.wonderful.launcher.ui.components.AppIcon
import com.wonderful.launcher.ui.components.RetroButton
import com.wonderful.launcher.ui.components.RetroLabel
import com.wonderful.launcher.ui.components.SectionHeader
import com.wonderful.launcher.ui.theme.LocalPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 設定 →「アイコン」：形・アイコンパック・色の雰囲気・アプリごとの変更 */
@Composable
fun IconSettingsTab(data: LauncherData, apps: List<AppInfo>, icons: Map<String, ImageBitmap>, vm: LauncherViewModel) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val s = data.settings
    val packs by produceState<List<IconPackInfo>?>(null) {
        value = withContext(Dispatchers.IO) { IconPack.installed(context) }
    }

    SectionHeader("アイコンの形")
    ChoiceSetting("形", IconShape.entries, s.iconShape, { it.label }) { v -> vm.updateSettings { it.copy(iconShape = v) } }

    SectionHeader("アイコンパック")
    val list = packs
    when {
        list == null -> RetroLabel("さがしています…", size = 12.sp, color = p.cyan)
        list.isEmpty() -> RetroLabel(
            "アイコンパックが入っていません。Play ストアなどで Nova / ADW 対応のアイコンパックを入れると、ここで選べます",
            size = 12.sp, color = p.yellow, maxLines = 3,
        )
        else -> {
            val options = listOf<IconPackInfo?>(null) + list
            val current = list.firstOrNull { it.pkg == s.iconPack }
            ChoiceSetting("使うパック", options, current, { it?.label ?: "使わない" }) { v ->
                vm.updateSettings { it.copy(iconPack = v?.pkg ?: "") }
            }
        }
    }
    if (s.iconPack.isNotEmpty()) {
        SwitchSetting("パックに無いアプリにも背景と枠を付ける", s.iconPackFallback, "パックが用意している背景・型抜きで、ほかのアイコンとそろえます") { v ->
            vm.updateSettings { it.copy(iconPackFallback = v) }
        }
    }

    SectionHeader("色の雰囲気")
    ChoiceSetting("すべてのアイコン", IconStyle.entries, s.iconStyle, { it.label }, "テーマ色は「見た目 → カラーテーマ」の色で染めます") { v ->
        vm.updateSettings { it.copy(iconStyle = v) }
    }

    SectionHeader("アプリごとの変更")
    RetroLabel(
        "アプリを長押し →「見た目を変える」で、1 つずつ名前・ギャラリーの画像・文字アイコン・アイコンパックの絵に変えられます。",
        size = 11.sp, color = p.text.copy(alpha = 0.65f), maxLines = 4,
    )
    val byKey = apps.associateBy { it.key }
    val changed = data.iconOverrides.keys.mapNotNull { byKey[it] }
    if (changed.isEmpty()) {
        RetroLabel("変更したアプリはありません", size = 12.sp, color = p.cyan, modifier = Modifier.padding(vertical = 6.dp))
    }
    changed.forEach { app ->
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(icons[app.key], app.label, 34.dp)
            Spacer(Modifier.width(10.dp))
            RetroLabel(app.label, modifier = Modifier.weight(1f))
            RetroButton("元に戻す", { vm.setIconOverride(app.key, null) }, color = p.pink)
        }
    }
    if (changed.size > 1) {
        Spacer(Modifier.height(6.dp))
        RetroButton("すべて元に戻す", { changed.forEach { vm.setIconOverride(it.key, null) } }, Modifier.fillMaxWidth(), color = p.pink)
    }
}
