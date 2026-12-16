package com.wonderful.launcher.system

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.view.View
import com.wonderful.launcher.data.HudCorner

/**
 * 押したコントローラーのボタンを、画面の端に小さなネオンの札で出す。
 * ランチャーの画面の上と、ほかのアプリの上（ユーザー補助の重ね表示）の両方で使う。
 * 触れない（タッチは下に通る）。何も出ていない時は描き直さない
 */
@SuppressLint("ViewConstructor")
class PadHudView(context: Context) : View(context) {

    var corner = HudCorner.BOTTOM_RIGHT
    var scale = 1f
    var color = NEON_CYAN

    /** 全部消えた時（重ね表示の窓を片付ける） */
    var onEmpty: (() -> Unit)? = null

    private class Chip(val label: String, val hot: Boolean, val born: Long) {
        var held = true
        var releasedAt = 0L
    }

    private val chips = ArrayList<Chip>()
    private var banner: String? = null
    private var bannerOk = true
    private var bannerAt = 0L
    /** 待ち受けが終わる時刻（0 = 待ち受けていない） */
    private var waitUntil = 0L

    private val dp = resources.displayMetrics.density
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val rect = RectF()

    fun press(label: String, hot: Boolean = false) {
        if (chips.any { it.label == label && it.held }) return
        chips += Chip(label, hot, now())
        while (chips.size > MAX_CHIPS) chips.removeAt(0)
        invalidate()
    }

    fun release(label: String) {
        chips.lastOrNull { it.label == label && it.held }?.let { it.held = false; it.releasedAt = now() }
        invalidate()
    }

    fun banner(label: String, ok: Boolean) {
        banner = label
        bannerOk = ok
        bannerAt = now()
        // 実行したら押していた札は少し残して消えていく
        chips.forEach { if (it.held) { it.held = false; it.releasedAt = now() } }
        invalidate()
    }

    /** 設定（角・大きさ・色）を合わせる */
    fun apply(cfg: com.wonderful.launcher.data.ControllerConfig) {
        corner = cfg.hudCorner
        scale = cfg.hudScale
        color = if (cfg.hudColor != 0L) cfg.hudColor.toInt() else NEON_CYAN
    }

    /** ControllerHub からの出来事を表示に反映 */
    fun show(e: ControllerHub.HudEvent) {
        when (e) {
            is ControllerHub.HudEvent.Key -> if (e.down) press(e.label, e.hot) else release(e.label)
            is ControllerHub.HudEvent.Fired -> banner(e.text, e.ok)
            is ControllerHub.HudEvent.Mode -> { waitUntil = e.waitUntil; invalidate() }
        }
    }

    fun clear() {
        chips.clear()
        banner = null
        waitUntil = 0L
        invalidate()
    }

    private fun now() = SystemClock.uptimeMillis()

    private fun chipAlpha(c: Chip, t: Long): Float {
        if (c.held) return 1f
        val since = t - c.releasedAt
        return if (since < KEEP_MS) 1f else (1f - (since - KEEP_MS) / FADE_MS.toFloat()).coerceIn(0f, 1f)
    }

    private fun bannerAlpha(t: Long): Float {
        if (banner == null) return 0f
        val since = t - bannerAt
        return if (since < BANNER_MS) 1f else (1f - (since - BANNER_MS) / FADE_MS.toFloat()).coerceIn(0f, 1f)
    }

    override fun onDraw(canvas: Canvas) {
        val t = now()
        chips.removeAll { chipAlpha(it, t) <= 0f }
        if (bannerAlpha(t) <= 0f) banner = null
        if (waitUntil != 0L && t > waitUntil + 300L) waitUntil = 0L
        if (chips.isEmpty() && banner == null && waitUntil == 0L) {
            // 描いている途中で窓を片付けないよう、あとで（その間に新しく出ていなければ）
            if (onEmpty != null) post { if (chips.isEmpty() && banner == null && waitUntil == 0L) onEmpty?.invoke() }
            return
        }
        val s = scale.coerceIn(0.6f, 2f) * dp
        val h = 28f * s
        val gap = 6f * s
        val pad = 10f * s
        text.textSize = 14f * s
        val right = corner == HudCorner.TOP_RIGHT || corner == HudCorner.BOTTOM_RIGHT
        val bottom = corner == HudCorner.BOTTOM_LEFT || corner == HudCorner.BOTTOM_RIGHT
        // 画面の端から（ステータスバー・ナビゲーションバーを避ける）
        val mx = 16f * dp
        val rowY = if (bottom) height - 64f * dp - h else 40f * dp

        // 札の幅を測って、角から並べる
        val widths = chips.map { (text.measureText(it.label) + pad * 2).coerceAtLeast(h) }
        var x = if (right) width - mx - (widths.sum() + gap * (widths.size - 1).coerceAtLeast(0)) else mx
        chips.forEachIndexed { i, c ->
            val a = chipAlpha(c, t)
            val pop = ((t - c.born) / 120f).coerceIn(0f, 1f)
            val grow = 0.7f + 0.3f * pop
            val w = widths[i]
            val cx = x + w / 2
            val cy = rowY + h / 2
            rect.set(cx - w / 2 * grow, cy - h / 2 * grow, cx + w / 2 * grow, cy + h / 2 * grow)
            neon(canvas, rect, if (c.hot) NEON_PINK else color, a, c.held)
            text.color = Color.WHITE
            text.alpha = (255 * a).toInt()
            text.setShadowLayer(6f * s, 0f, 0f, withAlpha(if (c.hot) NEON_PINK else color, a))
            canvas.drawText(c.label, cx, cy - (text.descent() + text.ascent()) / 2, text)
            x += w + gap
        }

        // 待ち受け中：残り時間と、ボタンを押してね の札
        if (waitUntil != 0L) {
            val left = ((waitUntil - t) / 1000f).coerceAtLeast(0f)
            val label = "⌨ コマンド待ち %.1fs".format(left)
            text.textSize = 13f * s
            val w = text.measureText(label) + pad * 2
            val by = if (bottom) rowY - (h + gap) * 2 else rowY + (h + gap) * 2
            val bx = if (right) width - mx - w else mx
            rect.set(bx, by, bx + w, by + h)
            val pulse = 0.75f + 0.25f * kotlin.math.sin(t / 140f).toFloat()
            neon(canvas, rect, NEON_PINK, pulse, true)
            text.color = Color.WHITE
            text.alpha = 255
            text.setShadowLayer(6f * s, 0f, 0f, NEON_PINK)
            canvas.drawText(label, rect.centerX(), rect.centerY() - (text.descent() + text.ascent()) / 2, text)
        }

        // 実行したコマンドの名前
        banner?.let { b ->
            val a = bannerAlpha(t)
            val label = (if (bannerOk) "▶ " else "✕ ") + b
            text.textSize = 13f * s
            val w = text.measureText(label) + pad * 2
            val by = if (bottom) rowY - h - gap else rowY + h + gap
            val bx = if (right) width - mx - w else mx
            rect.set(bx, by, bx + w, by + h)
            val c = if (bannerOk) NEON_GREEN else NEON_RED
            neon(canvas, rect, c, a, true)
            text.color = Color.WHITE
            text.alpha = (255 * a).toInt()
            text.setShadowLayer(6f * s, 0f, 0f, withAlpha(c, a))
            canvas.drawText(label, rect.centerX(), rect.centerY() - (text.descent() + text.ascent()) / 2, text)
        }
        postInvalidateOnAnimation()
    }

    /** ネオン管のような角丸の札：外側に何重かの光、中は暗いガラス */
    private fun neon(canvas: Canvas, r: RectF, c: Int, a: Float, bright: Boolean) {
        val rad = r.height() / 2
        fill.color = Color.argb((150 * a).toInt(), 8, 4, 20)
        canvas.drawRoundRect(r, rad, rad, fill)
        val glow = if (bright) 1f else 0.6f
        for ((wMul, al) in GLOW) {
            stroke.strokeWidth = r.height() * wMul
            stroke.color = withAlpha(c, a * al * glow)
            canvas.drawRoundRect(r, rad, rad, stroke)
        }
        stroke.strokeWidth = r.height() * 0.06f
        stroke.color = withAlpha(Color.WHITE, a * 0.85f * glow)
        canvas.drawRoundRect(r, rad, rad, stroke)
    }

    private fun withAlpha(c: Int, a: Float) = Color.argb((255 * a.coerceIn(0f, 1f)).toInt(), Color.red(c), Color.green(c), Color.blue(c))

    companion object {
        const val NEON_CYAN = 0xFF00E5FF.toInt()
        const val NEON_PINK = 0xFFFF3EA5.toInt()
        const val NEON_GREEN = 0xFF39FF88.toInt()
        const val NEON_RED = 0xFFFF4D4D.toInt()
        private const val MAX_CHIPS = 8
        private const val KEEP_MS = 700L
        private const val FADE_MS = 500L
        private const val BANNER_MS = 1600L
        private val GLOW = listOf(0.42f to 0.10f, 0.26f to 0.22f, 0.13f to 0.55f)
    }
}
