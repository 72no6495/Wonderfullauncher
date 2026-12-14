package com.wonderful.launcher

import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.Process
import android.os.UserManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.wonderful.launcher.data.AppRepository
import com.wonderful.launcher.data.LauncherStore
import com.wonderful.launcher.data.PinnedShortcut
import com.wonderful.launcher.data.shortcutKey
import com.wonderful.launcher.ui.components.RetroButton
import com.wonderful.launcher.ui.components.RetroLabel
import com.wonderful.launcher.ui.components.RetroTextField
import com.wonderful.launcher.ui.components.RetroWindow
import com.wonderful.launcher.ui.settings.SwitchSetting
import com.wonderful.launcher.ui.theme.LocalPalette
import com.wonderful.launcher.ui.theme.RetroTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * ブラウザの「ホーム画面に追加」などで届く、ショートカットを置いてよいかの確認。
 * 追加すると、アプリと同じように球体・フォルダ・ドック・検索で使える。
 */
class AddShortcutActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val la = getSystemService(LauncherApps::class.java)
        val request = runCatching { la.getPinItemRequest(intent) }.getOrNull()
        val info = request?.shortcutInfo
        if (request == null || request.requestType != LauncherApps.PinItemRequest.REQUEST_TYPE_SHORTCUT || info == null || !request.isValid) {
            finish()
            return
        }
        val label = (info.shortLabel ?: info.longLabel ?: info.`package`).toString()
        val iconPx = (resources.displayMetrics.density * 96).toInt()
        val icon: Bitmap? = runCatching {
            la.getShortcutIconDrawable(info, resources.displayMetrics.densityDpi)?.let { d ->
                Bitmap.createBitmap(iconPx, iconPx, Bitmap.Config.ARGB_8888).also { b ->
                    d.setBounds(0, 0, iconPx, iconPx)
                    d.draw(Canvas(b))
                }
            }
        }.getOrNull()
        val store = LauncherStore.get(this)

        setContent {
            RetroTheme(store.data.value.settings) {
                val p = LocalPalette.current
                var name by remember { mutableStateOf(label) }
                var toSphere by remember { mutableStateOf(true) }
                var toDock by remember { mutableStateOf(false) }
                Box(
                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f)).clickable { finish() },
                    contentAlignment = Alignment.Center,
                ) {
                    RetroWindow("ADD_SHORTCUT.EXE", { finish() }, Modifier.padding(20.dp).widthIn(max = 420.dp)
                            // 窓の中をタップしても閉じないように
                            .clickable(remember { androidx.compose.foundation.interaction.MutableInteractionSource() }, null) {}) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (icon != null) Image(icon.asImageBitmap(), null, Modifier.size(56.dp))
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    RetroLabel("ホーム画面に追加", size = 12.sp, color = p.cyan)
                                    RetroLabel(info.`package`, size = 10.sp, color = p.text.copy(alpha = 0.55f))
                                }
                            }
                            RetroTextField(name, { name = it }, "名前", Modifier.fillMaxWidth())
                            SwitchSetting("球体に入れる", toSphere) { toSphere = it }
                            SwitchSetting("ドックに入れる", toDock) { toDock = it }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RetroButton("キャンセル", { finish() }, color = p.pink)
                                RetroButton("追加", {
                                    add(request, info, name.trim().ifEmpty { label }, icon, toSphere, toDock)
                                }, Modifier.weight(1f), color = p.mint, filled = true)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun add(
        request: LauncherApps.PinItemRequest,
        info: android.content.pm.ShortcutInfo,
        name: String,
        icon: Bitmap?,
        toSphere: Boolean,
        toDock: Boolean,
    ) {
        if (!runCatching { request.accept() }.getOrDefault(false)) {
            Toast.makeText(this, "追加できませんでした", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        val store = LauncherStore.get(this)
        val serial = if (info.userHandle == Process.myUserHandle()) -1L
        else getSystemService(UserManager::class.java).getSerialNumberForUser(info.userHandle)
        val key = shortcutKey(info.`package`, info.id, serial)
        lifecycleScope.launch {
            val file = withContext(Dispatchers.IO) {
                icon?.let { b ->
                    val f = "${UUID.randomUUID()}.png"
                    runCatching {
                        java.io.File(AppRepository.shortcutIconDir(this@AddShortcutActivity), f).outputStream().use {
                            b.compress(Bitmap.CompressFormat.PNG, 100, it)
                        }
                        f
                    }.getOrNull()
                } ?: ""
            }
            store.update { d ->
                val sc = PinnedShortcut(key, info.`package`, info.id, serial, name, file, addedAt = System.currentTimeMillis())
                d.copy(
                    pinnedShortcuts = d.pinnedShortcuts.filter { it.key != key } + sc,
                    // 球体の表示数の上限で後ろが切れても見えるよう、先頭に入れる
                    sphereApps = if (toSphere) listOf(key) + (d.sphereApps - key) else d.sphereApps,
                    dockApps = if (toDock && key !in d.dockApps) (d.dockApps + key).takeLast(com.wonderful.launcher.ui.LauncherViewModel.DOCK_MAX) else d.dockApps,
                )
            }
            withContext(Dispatchers.IO) { store.flush() }
            Toast.makeText(this@AddShortcutActivity, "「$name」を追加しました（最近 →「新しく入れた」にも出ます）", Toast.LENGTH_LONG).show()
            finish()
        }
    }
}
