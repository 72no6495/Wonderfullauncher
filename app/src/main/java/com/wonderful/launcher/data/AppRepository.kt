package com.wonderful.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.Collator
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.cos
import kotlin.math.sin

/** 起動可能なアプリ 1 件 */
data class AppInfo(
    /** 一意キー: "package/class" (+ 仕事用プロファイルなら "@serial") */
    val key: String,
    val label: String,
    val packageName: String,
    val component: ComponentName,
    val user: UserHandle,
    val installTime: Long,
    val isWorkProfile: Boolean,
    /** ブラウザの「ホーム画面に追加」などのショートカットなら、その ID */
    val shortcutId: String? = null,
    /** 名前を変える前の元の名前 */
    val originalLabel: String = label,
)

/** アイコンの見た目の設定（変わったら全部描き直す） */
data class IconSettings(
    val shape: IconShape = IconShape.CIRCLE,
    val pack: String = "",
    val packFallback: Boolean = true,
    val style: IconStyle = IconStyle.NORMAL,
    /** テーマ色（style が THEME の時の色） */
    val tint: Int = 0xFF4FF5FF.toInt(),
    val overrides: Map<String, IconOverride> = emptyMap(),
)

/**
 * LauncherApps を使ってアプリ一覧とアイコンを管理する。
 * インストール/アンインストールは自動で検知して一覧を更新する。
 * ピン留めされたショートカット（Web サイトなど）も、アプリと同じように一覧に入れる。
 */
class AppRepository(private val context: Context, private val scope: CoroutineScope) {

    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    private val _icons = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    val icons: StateFlow<Map<String, ImageBitmap>> = _icons.asStateFlow()

    private val activityInfos = ConcurrentHashMap<String, LauncherActivityInfo>()
    private val rawIcons = ConcurrentHashMap<String, Drawable>()
    @Volatile private var iconSettings = IconSettings()
    /** 設定を受け取るまではアイコンを描かない（起動時に 2 回描かないように） */
    @Volatile private var configured = false
    /** 今 _icons に入っているアイコンの設定 */
    @Volatile private var renderedWith: IconSettings? = null
    @Volatile private var shortcuts: List<PinnedShortcut> = emptyList()
    @Volatile private var pack: IconPack? = null
    private var iconJob: Job? = null
    /** 一覧の作り直しの番号。古い作り直しが後から終わって、新しい一覧を上書きしないように */
    private val refreshGen = java.util.concurrent.atomic.AtomicInteger(0)
    /** 前回調べた時の「パッケージの変更」の番号 */
    @Volatile private var changeSeq = 0

    private val iconPx = (context.resources.displayMetrics.density * 72).toInt().coerceIn(96, 192)

    private val callback = object : LauncherApps.Callback() {
        override fun onPackageRemoved(packageName: String, user: UserHandle) = refresh()
        override fun onPackageAdded(packageName: String, user: UserHandle) = invalidate(packageName)
        override fun onPackageChanged(packageName: String, user: UserHandle) = invalidate(packageName)
        override fun onPackagesAvailable(p: Array<out String>, user: UserHandle, r: Boolean) = refresh()
        override fun onPackagesUnavailable(p: Array<out String>, user: UserHandle, r: Boolean) = refresh()
    }

    init {
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        refresh()
    }

    fun dispose() {
        launcherApps.unregisterCallback(callback)
    }

    /** アップデートでアイコンが変わった可能性があるので作り直す */
    private fun invalidate(pkg: String) {
        rawIcons.keys.removeAll { it.startsWith("$pkg/") }
        _icons.value = _icons.value.filterKeys { !it.startsWith("$pkg/") }
        // アイコンパック自体が更新されたら読み直す
        if (pkg == iconSettings.pack) pack = null
        refresh()
    }

    /** ピン留めされたショートカットを一覧に入れる */
    fun setShortcuts(list: List<PinnedShortcut>) {
        if (list == shortcuts) return
        shortcuts = list
        rawIcons.keys.removeAll { it.startsWith(SHORTCUT_PREFIX) }
        refresh()
    }

    /** アイコンの形・パック・色・アプリごとの変更 */
    fun configure(settings: IconSettings) {
        val old = iconSettings
        if (settings == old && configured) return
        iconSettings = settings
        configured = true
        if (settings.pack != old.pack) pack = null
        // 名前の変更は一覧を作り直す。アイコンだけなら描き直すだけ
        val labelsChanged = old.overrides.mapValues { it.value.label } != settings.overrides.mapValues { it.value.label }
        if (labelsChanged) refresh() else renderIcons(onlyMissing = false)
    }

    /**
     * ホーム画面に戻った時など：前回からアプリが入った・消えた・更新されたなら一覧を作り直す。
     * （端末によっては、ランチャーが裏にいる間の知らせが届かないことがあるため）
     */
    fun checkForChanges() {
        scope.launch(Dispatchers.IO) {
            val changed = runCatching { context.packageManager.getChangedPackages(changeSeq) }.getOrNull() ?: return@launch
            val first = changeSeq == 0
            changeSeq = changed.sequenceNumber
            if (!first && changed.packageNames.isNotEmpty()) {
                changed.packageNames.forEach { pkg -> rawIcons.keys.removeAll { it.startsWith("$pkg/") } }
                _icons.value = _icons.value.filterKeys { k -> changed.packageNames.none { k.startsWith("$it/") } }
                refresh()
            }
        }
    }

    fun refresh() {
        val gen = refreshGen.incrementAndGet()
        scope.launch(Dispatchers.IO) {
            val myUser = Process.myUserHandle()
            val collator = Collator.getInstance(Locale.getDefault())
            val overrides = iconSettings.overrides
            fun named(key: String, label: String) = overrides[key]?.label?.takeIf { it.isNotBlank() } ?: label
            val list = mutableListOf<AppInfo>()
            val seen = HashSet<String>()
            for (user in userManager.userProfiles) {
                val activities = runCatching { launcherApps.getActivityList(null, user) }
                    .getOrDefault(emptyList())
                for (info in activities) {
                    if (info.componentName.packageName == context.packageName) continue
                    val work = user != myUser
                    val key = info.componentName.flattenToShortString() +
                        if (work) "@" + userManager.getSerialNumberForUser(user) else ""
                    if (!seen.add(key)) continue
                    activityInfos[key] = info
                    val label = info.label?.toString()?.trim().orEmpty().ifEmpty { info.componentName.packageName }
                    list += AppInfo(
                        key = key,
                        label = named(key, label),
                        packageName = info.componentName.packageName,
                        component = info.componentName,
                        user = user,
                        installTime = info.firstInstallTime,
                        isWorkProfile = work,
                        originalLabel = label,
                    )
                }
            }
            // Web サイトなどのショートカット
            for (sc in shortcuts) {
                if (!seen.add(sc.key)) continue
                val user = if (sc.userSerial >= 0) userManager.getUserForSerialNumber(sc.userSerial) ?: continue else myUser
                list += AppInfo(
                    key = sc.key,
                    label = named(sc.key, sc.label),
                    packageName = sc.pkg,
                    component = ComponentName(sc.pkg, sc.shortcutId),
                    user = user,
                    installTime = sc.addedAt,
                    isWorkProfile = user != myUser,
                    shortcutId = sc.shortcutId,
                    originalLabel = sc.label,
                )
            }
            list.sortWith { a, b -> collator.compare(a.label, b.label) }
            // もっと新しい作り直しが始まっていたら、この結果は捨てる
            if (gen != refreshGen.get()) return@launch
            activityInfos.keys.retainAll(seen)
            rawIcons.keys.retainAll(seen)
            _apps.value = list
            renderIcons(onlyMissing = true)
        }
    }

    private fun renderIcons(onlyMissing: Boolean) {
        if (!configured) return
        iconJob?.cancel()
        iconJob = scope.launch(Dispatchers.Default) {
            val settings = iconSettings
            // 設定が変わった（または途中で中断された）なら全部描き直す
            val full = !onlyMissing || renderedWith != settings
            val existing = _icons.value
            val targets = if (full) _apps.value else _apps.value.filter { it.key !in existing }
            if (settings.pack.isNotEmpty() && pack?.pkg != settings.pack) {
                pack = runCatching { IconPack(context, settings.pack) }.getOrNull()
            }
            // 古いアイコンを残したまま少しずつ差し替える（ちらつき防止）
            val alive = _apps.value.mapTo(HashSet()) { it.key }
            val result = HashMap(existing.filterKeys { it in alive })
            targets.chunked(16).forEach { chunk ->
                val rendered = chunk.map { app ->
                    async { runCatching { app.key to render(app, settings).asImageBitmap() }.getOrNull() }
                }.awaitAll().filterNotNull()
                result.putAll(rendered)
                _icons.value = HashMap(result)
            }
            _icons.value = result
            renderedWith = settings
        }
    }

    /** OS が持っている元のアイコン */
    private fun rawIcon(app: AppInfo): Drawable? = rawIcons.getOrPut(app.key) {
        if (app.shortcutId != null) {
            val file = shortcuts.firstOrNull { it.key == app.key }?.icon?.takeIf { it.isNotEmpty() }
                ?.let { java.io.File(shortcutIconDir(context), it) }
            val bmp = file?.takeIf { it.exists() }?.let { android.graphics.BitmapFactory.decodeFile(it.absolutePath) }
                ?: return null
            android.graphics.drawable.BitmapDrawable(context.resources, bmp)
        } else {
            val info = activityInfos[app.key] ?: return null
            runCatching { info.getBadgedIcon(context.resources.displayMetrics.densityDpi) }.getOrNull() ?: return null
        }
    }

    /** 1 つのアイコンを、アプリごとの変更 → アイコンパック → 元のアイコン の順で決めて描く */
    private fun render(app: AppInfo, s: IconSettings): Bitmap {
        val ov = s.overrides[app.key]
        val packNow = pack
        val bmp: Bitmap = when {
            ov?.image != null -> {
                val f = java.io.File(customIconDir(context), ov.image)
                val b = android.graphics.BitmapFactory.decodeFile(f.absolutePath)
                if (b != null) renderShaped(android.graphics.drawable.BitmapDrawable(context.resources, b), s.shape, iconPx, photo = true)
                else fallbackIcon(app, s, packNow)
            }
            ov?.text != null -> textIcon(ov.text, ov.textBg.toInt(), s.shape, iconPx)
            ov?.packPkg != null && ov.drawable != null -> {
                val d = (if (packNow?.pkg == ov.packPkg) packNow else runCatching { IconPack(context, ov.packPkg) }.getOrNull())
                    ?.load(ov.drawable)
                if (d != null) renderPlain(d, iconPx) else fallbackIcon(app, s, packNow)
            }
            else -> fallbackIcon(app, s, packNow)
        }
        return applyStyle(bmp, s.style, s.tint)
    }

    private fun fallbackIcon(app: AppInfo, s: IconSettings, packNow: IconPack?): Bitmap {
        // アイコンパックに絵があればそれをそのまま（パックの絵は形を切り抜かない）
        if (packNow != null && app.shortcutId == null) {
            packNow.drawableFor(app.component)?.let { return renderPlain(it, iconPx) }
        }
        val raw = rawIcon(app) ?: return textIcon(app.label.take(1), 0xFF6A3FA0.toInt(), s.shape, iconPx)
        if (packNow != null && s.packFallback && packNow.hasFallback) return packNow.decorate(raw, app.key, iconPx)
        return renderShaped(raw, s.shape, iconPx)
    }

    fun iconFor(key: String): ImageBitmap? = _icons.value[key]

    fun findApp(key: String): AppInfo? = _apps.value.firstOrNull { it.key == key }

    fun findByPackage(pkg: String): AppInfo? = _apps.value.firstOrNull { it.packageName == pkg && !it.isWorkProfile }

    companion object {

        /** ショートカットのアイコン・自分で選んだ画像の保存場所 */
        fun shortcutIconDir(context: Context) = java.io.File(context.filesDir, "shortcut_icons").apply { mkdirs() }
        fun customIconDir(context: Context) = java.io.File(context.filesDir, "custom_icons").apply { mkdirs() }

        /** 形を切り抜かずにそのまま描く（アイコンパックの絵） */
        fun renderPlain(d: Drawable, size: Int): Bitmap {
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            d.setBounds(0, 0, size, size)
            d.draw(Canvas(bmp))
            return bmp
        }

        /** 文字アイコン：形を色で塗って、真ん中に文字 */
        fun textIcon(text: String, bg: Int, shape: IconShape, size: Int): Bitmap {
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bg }
            c.drawPath(shapePath(if (shape == IconShape.ORIGINAL) IconShape.ROUNDED else shape, size.toFloat()), paint)
            val t = text.trim().take(3).ifEmpty { "?" }
            paint.color = if (android.graphics.Color.luminance(bg) > 0.6f) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()
            paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = size * when (t.codePointCount(0, t.length)) { 1 -> 0.5f; 2 -> 0.38f; else -> 0.28f }
            val fm = paint.fontMetrics
            c.drawText(t, size / 2f, size / 2f - (fm.ascent + fm.descent) / 2f, paint)
            return bmp
        }

        /** アイコン全体の色の雰囲気（モノクロ・セピア・テーマ色・反転） */
        fun applyStyle(src: Bitmap, style: IconStyle, tint: Int): Bitmap {
            if (style == IconStyle.NORMAL) return src
            val m = android.graphics.ColorMatrix()
            when (style) {
                IconStyle.NORMAL -> Unit
                IconStyle.MONO -> m.setSaturation(0f)
                IconStyle.SEPIA -> {
                    m.setSaturation(0f)
                    m.postConcat(android.graphics.ColorMatrix().apply { setScale(1.08f, 0.9f, 0.68f, 1f) })
                }
                IconStyle.THEME -> {
                    // 明るさだけ残してテーマ色に染める
                    m.setSaturation(0f)
                    val r = android.graphics.Color.red(tint) / 255f
                    val g = android.graphics.Color.green(tint) / 255f
                    val b = android.graphics.Color.blue(tint) / 255f
                    m.postConcat(android.graphics.ColorMatrix(floatArrayOf(
                        r * 1.1f, 0f, 0f, 0f, 20f,
                        0f, g * 1.1f, 0f, 0f, 20f,
                        0f, 0f, b * 1.1f, 0f, 20f,
                        0f, 0f, 0f, 1f, 0f,
                    )))
                }
                IconStyle.NEGATIVE -> m.set(floatArrayOf(
                    -1f, 0f, 0f, 0f, 255f,
                    0f, -1f, 0f, 0f, 255f,
                    0f, 0f, -1f, 0f, 255f,
                    0f, 0f, 0f, 1f, 0f,
                ))
            }
            val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            Canvas(out).drawBitmap(src, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply { colorFilter = android.graphics.ColorMatrixColorFilter(m) })
            src.recycle()
            return out
        }

        /** アイコンを指定形状のビットマップにする（photo は写真：背景を付けずに全面に敷く） */
        fun renderShaped(d: Drawable, shape: IconShape, size: Int, photo: Boolean = false): Bitmap {
            val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            if (shape == IconShape.ORIGINAL && !photo) {
                d.setBounds(0, 0, size, size)
                d.draw(canvas)
                return bmp
            }
            val path = shapePath(shape, size.toFloat())
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            // マスクを描いてから SRC_IN で中身を合成する（アンチエイリアスの効いた切り抜き）
            canvas.drawPath(path, paint)
            val layer = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val lc = Canvas(layer)
            if (d is AdaptiveIconDrawable) {
                // アダプティブアイコンは前景/背景をはみ出し気味に描いて全面を使う
                val inset = (size * 0.25f).toInt()
                d.background?.let { it.setBounds(-inset, -inset, size + inset, size + inset); it.draw(lc) }
                d.foreground?.let { it.setBounds(-inset, -inset, size + inset, size + inset); it.draw(lc) }
            } else if (photo) {
                d.setBounds(0, 0, size, size)
                d.draw(lc)
            } else {
                // 旧形式のアイコンは暗い背景の上に少し小さめに置く
                lc.drawColor(0xFF221133.toInt())
                val pad = (size * 0.14f).toInt()
                d.setBounds(pad, pad, size - pad, size - pad)
                d.draw(lc)
            }
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(layer, 0f, 0f, paint)
            layer.recycle()
            return bmp
        }

        fun shapePath(shape: IconShape, size: Float): Path {
            val p = Path()
            when (shape) {
                IconShape.CIRCLE, IconShape.ORIGINAL -> p.addCircle(size / 2, size / 2, size / 2, Path.Direction.CW)
                IconShape.ROUNDED -> p.addRoundRect(RectF(0f, 0f, size, size), size * 0.22f, size * 0.22f, Path.Direction.CW)
                IconShape.SQUIRCLE -> {
                    // 超楕円 |x|^4 + |y|^4 = 1
                    val r = size / 2
                    val steps = 72
                    for (i in 0..steps) {
                        val t = (i.toDouble() / steps) * 2 * Math.PI
                        val c = cos(t); val s = sin(t)
                        val x = r + r * Math.signum(c) * Math.pow(Math.abs(c), 0.5)
                        val y = r + r * Math.signum(s) * Math.pow(Math.abs(s), 0.5)
                        if (i == 0) p.moveTo(x.toFloat(), y.toFloat()) else p.lineTo(x.toFloat(), y.toFloat())
                    }
                    p.close()
                }
                IconShape.HEXAGON -> {
                    val r = size / 2
                    for (i in 0 until 6) {
                        val a = Math.toRadians(60.0 * i - 90)
                        val x = r + r * cos(a).toFloat()
                        val y = r + r * sin(a).toFloat()
                        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                    }
                    p.close()
                }
            }
            return p
        }
    }
}
