package com.wonderful.launcher.data

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.Drawable
import android.util.DisplayMetrics
import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import kotlin.math.abs

/** インストールされているアイコンパック 1 つ */
data class IconPackInfo(val pkg: String, val label: String)

/**
 * ADW / Nova / Apex 形式のアイコンパック。appfilter.xml を読んで
 * 「どのアプリにどの絵を使うか」と、パックに無いアプリ用の背景・型抜き・枠を覚える。
 */
class IconPack(context: Context, val pkg: String) {

    private val res: Resources = context.packageManager.getResourcesForApplication(pkg)
    private val assetsContext = runCatching { context.createPackageContext(pkg, 0) }.getOrNull()

    /** "パッケージ/クラス" → drawable 名 */
    private val map = HashMap<String, String>()
    /** パッケージ名だけでも探せるように（クラス名が変わったアプリ用） */
    private val byPackage = HashMap<String, String>()
    private val backs = ArrayList<String>()
    private var mask: String? = null
    private var upon: String? = null
    private var scale = 1f
    private val extraNames = LinkedHashSet<String>()

    init {
        parseAppFilter()
        parseDrawableList()
    }

    /** パックに無いアプリにも付けられる背景などがあるか */
    val hasFallback: Boolean get() = backs.isNotEmpty() || mask != null || upon != null

    fun drawableFor(cn: ComponentName): Drawable? {
        val name = map[cn.packageName + "/" + cn.className] ?: byPackage[cn.packageName] ?: return null
        return load(name)
    }

    /** パックの中の絵を名前で読む（高解像度のものを優先） */
    fun load(name: String): Drawable? = runCatching {
        var id = res.getIdentifier(name, "drawable", pkg)
        if (id == 0) id = res.getIdentifier(name, "mipmap", pkg)
        if (id == 0) null else res.getDrawableForDensity(id, DisplayMetrics.DENSITY_XXXHIGH, null)
    }.getOrNull()

    /** 選べる絵の名前（並べ替え済み） */
    fun drawableNames(): List<String> = (extraNames + map.values).distinct().sorted()

    /**
     * パックに無いアプリのアイコンに、パックの背景・型抜き・枠を付ける。
     * key でどの背景を使うかを決める（毎回同じ背景になるように）
     */
    fun decorate(base: Drawable, key: String, size: Int): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        if (backs.isNotEmpty()) {
            load(backs[abs(key.hashCode()) % backs.size])?.let { it.setBounds(0, 0, size, size); it.draw(canvas) }
        }
        // アイコン本体は少し小さく置き、型抜き（mask）で削る
        val layer = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val lc = Canvas(layer)
        val s = (size * scale.coerceIn(0.3f, 1.2f)).toInt()
        val off = (size - s) / 2
        base.setBounds(off, off, off + s, off + s)
        base.draw(lc)
        mask?.let(::load)?.let { m ->
            val maskBmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            m.setBounds(0, 0, size, size)
            m.draw(Canvas(maskBmp))
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }
            lc.drawBitmap(maskBmp, 0f, 0f, p)
            maskBmp.recycle()
        }
        canvas.drawBitmap(layer, 0f, 0f, null)
        layer.recycle()
        upon?.let(::load)?.let { it.setBounds(0, 0, size, size); it.draw(canvas) }
        return out
    }

    private fun parser(name: String): XmlPullParser? {
        val id = res.getIdentifier(name, "xml", pkg)
        if (id != 0) return res.getXml(id)
        val stream = runCatching { assetsContext?.assets?.open("$name.xml") }.getOrNull() ?: return null
        return Xml.newPullParser().apply { setInput(stream, "UTF-8") }
    }

    private fun parseAppFilter() {
        val p = parser("appfilter") ?: return
        runCatching {
            while (p.next() != XmlPullParser.END_DOCUMENT) {
                if (p.eventType != XmlPullParser.START_TAG) continue
                when (p.name) {
                    "item" -> {
                        val comp = p.getAttributeValue(null, "component") ?: continue
                        val drawable = p.getAttributeValue(null, "drawable") ?: continue
                        val cn = componentOf(comp) ?: continue
                        map[cn] = drawable
                        byPackage.putIfAbsent(cn.substringBefore('/'), drawable)
                    }
                    "iconback" -> for (i in 0 until p.attributeCount) {
                        if (p.getAttributeName(i).startsWith("img")) backs += p.getAttributeValue(i)
                    }
                    "iconmask" -> mask = p.getAttributeValue(null, "img1") ?: mask
                    "iconupon" -> upon = p.getAttributeValue(null, "img1") ?: upon
                    "scale" -> scale = p.getAttributeValue(null, "factor")?.toFloatOrNull() ?: scale
                }
            }
        }
    }

    /** drawable.xml（パックの全アイコン一覧）があれば読む */
    private fun parseDrawableList() {
        val p = parser("drawable") ?: return
        runCatching {
            while (p.next() != XmlPullParser.END_DOCUMENT) {
                if (p.eventType == XmlPullParser.START_TAG && p.name == "item") {
                    p.getAttributeValue(null, "drawable")?.let { extraNames += it }
                }
            }
        }
    }

    companion object {
        /** アイコンパックが名乗る intent（ランチャーごとに違う） */
        private val ACTIONS = listOf(
            "org.adw.launcher.THEMES",
            "org.adw.launcher.icons.ACTION_PICK_ICON",
            "com.novalauncher.THEME",
            "com.teslacoilsw.launcher.THEME",
            "com.gau.go.launcherex.theme",
            "com.anddoes.launcher.THEME",
            "com.fede.launcher.THEME_ICONPACK",
        )

        fun installed(context: Context): List<IconPackInfo> {
            val pm = context.packageManager
            val seen = LinkedHashMap<String, IconPackInfo>()
            for (a in ACTIONS) {
                val list = runCatching { pm.queryIntentActivities(Intent(a), 0) }.getOrDefault(emptyList())
                for (ri in list) {
                    val pkg = ri.activityInfo?.packageName ?: continue
                    if (pkg !in seen) seen[pkg] = IconPackInfo(pkg, ri.loadLabel(pm).toString())
                }
            }
            return seen.values.sortedBy { it.label.lowercase() }
        }

        /** "ComponentInfo{pkg/cls}" → "pkg/完全なクラス名" */
        fun componentOf(raw: String): String? {
            val s = raw.removePrefix("ComponentInfo{").removeSuffix("}").trim()
            val slash = s.indexOf('/')
            if (slash <= 0 || slash == s.lastIndex) return null
            val pkg = s.substring(0, slash)
            val cls = s.substring(slash + 1)
            return pkg + "/" + if (cls.startsWith(".")) pkg + cls else cls
        }
    }
}
