package com.wonderful.launcher.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wonderful.launcher.ui.theme.RetroPalette
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** フリップ時計：数字を 1 文字ずつ黒いカードに載せ、真ん中に切れ目 */
@Composable
fun FlipClock(time: String, size: TextUnit) {
    val cardH = (size.value * 1.25f).dp
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        time.forEach { ch ->
            if (!ch.isDigit()) {
                Text(ch.toString(), style = TextStyle(color = Color.White.copy(alpha = 0.8f), fontSize = size * 0.8f, fontWeight = FontWeight.Bold))
                return@forEach
            }
            Box(
                Modifier
                    .width((size.value * 0.78f).dp)
                    .size(width = (size.value * 0.78f).dp, height = cardH)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF2E2E36), Color(0xFF1A1A20), Color(0xFF111116), Color(0xFF26262E))))
                    .drawWithContent {
                        drawContent()
                        // 真ん中の切れ目と、上半分の少し明るい面
                        val h = this.size.height
                        val w = this.size.width
                        drawLine(Color.Black.copy(alpha = 0.85f), Offset(0f, h / 2), Offset(w, h / 2), 2.dp.toPx())
                        drawRect(Color.White.copy(alpha = 0.04f), Offset.Zero, Size(w, h / 2))
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(ch.toString(), style = TextStyle(color = Color(0xFFF2F2F2), fontSize = size, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif))
            }
        }
    }
}

/** アナログ時計：ネオンの文字盤と針（秒を表示する設定なら秒針も） */
@Composable
fun AnalogClock(now: Long, showSeconds: Boolean, scale: Float, p: RetroPalette) {
    val cal = Calendar.getInstance().apply { timeInMillis = now }
    val sec = cal.get(Calendar.SECOND)
    val min = cal.get(Calendar.MINUTE) + sec / 60f
    val hour = cal.get(Calendar.HOUR) + min / 60f
    Canvas(Modifier.size((150 * scale).dp)) {
        val c = Offset(size.width / 2, size.height / 2)
        val r = size.minDimension / 2 * 0.92f
        // 文字盤
        drawCircle(Brush.radialGradient(listOf(p.purple.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.55f)), c, r), r, c)
        drawCircle(p.pink.copy(alpha = 0.25f), r, c, style = Stroke(10.dp.toPx() * scale))
        drawCircle(p.pink, r, c, style = Stroke(2.dp.toPx()))
        for (i in 0 until 60) {
            val a = (i / 60f * 2 * PI - PI / 2).toFloat()
            val big = i % 5 == 0
            val inner = r * if (big) 0.82f else 0.9f
            drawLine(
                if (big) p.cyan else p.cyan.copy(alpha = 0.4f),
                Offset(c.x + cos(a) * inner, c.y + sin(a) * inner),
                Offset(c.x + cos(a) * r * 0.96f, c.y + sin(a) * r * 0.96f),
                (if (big) 2.5f else 1.2f).dp.toPx(), StrokeCap.Round,
            )
        }
        fun hand(turns: Float, length: Float, width: Float, color: Color) {
            val a = (turns * 2 * PI - PI / 2).toFloat()
            val end = Offset(c.x + cos(a) * r * length, c.y + sin(a) * r * length)
            drawLine(color.copy(alpha = 0.3f), c, end, width * 3f, StrokeCap.Round)
            drawLine(color, c, end, width, StrokeCap.Round)
        }
        hand(hour / 12f, 0.5f, 5.dp.toPx() * scale, Color.White)
        hand(min / 60f, 0.75f, 3.5.dp.toPx() * scale, p.cyan)
        if (showSeconds) hand(sec / 60f, 0.85f, 1.5.dp.toPx(), p.pink)
        drawCircle(p.yellow, 4.dp.toPx() * scale, c)
    }
}

/** ニキシー管：オレンジに光る数字を、1 文字ずつガラス管に入れる */
@Composable
fun NixieClock(time: String, size: TextUnit) {
    val glow = Color(0xFFFF8A2A)
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        time.forEach { ch ->
            if (!ch.isDigit()) {
                Text("·", style = TextStyle(color = glow, fontSize = size * 0.8f, shadow = Shadow(glow, Offset.Zero, 24f)))
                return@forEach
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
                    .background(Brush.verticalGradient(listOf(Color(0x33FFFFFF), Color(0x1A2A1406), Color(0x55000000))))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(topStart = 40.dp, topEnd = 40.dp, bottomStart = 8.dp, bottomEnd = 8.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                // 奥にほかの数字（の針金）がうっすら見える
                Text("8", style = TextStyle(color = glow.copy(alpha = 0.08f), fontSize = size, fontFamily = FontFamily.Serif))
                Text(ch.toString(), style = TextStyle(color = Color(0xFFFFD2A0), fontSize = size, fontFamily = FontFamily.Serif, shadow = Shadow(glow, Offset.Zero, 28f)))
            }
        }
    }
}

/** ドット時計：3×5 の点で数字を描く */
@Composable
fun DotClock(time: String, scale: Float, p: RetroPalette) {
    val font = mapOf(
        '0' to "111101101101111", '1' to "010110010010111", '2' to "111001111100111", '3' to "111001111001111",
        '4' to "101101111001001", '5' to "111100111001111", '6' to "111100111101111", '7' to "111001001001001",
        '8' to "111101111101111", '9' to "111101111001111",
    )
    val dot = (11 * scale).dp
    Row(horizontalArrangement = Arrangement.spacedBy(dot * 0.8f), verticalAlignment = Alignment.CenterVertically) {
        time.forEach { ch ->
            val bits = font[ch]
            if (bits == null) {
                // コロン：点 2 つ
                Canvas(Modifier.size(width = dot, height = dot * 5)) {
                    val r = size.width * 0.38f
                    drawCircle(p.cyan, r, Offset(size.width / 2, size.height * 0.3f))
                    drawCircle(p.cyan, r, Offset(size.width / 2, size.height * 0.7f))
                }
                return@forEach
            }
            Canvas(Modifier.size(width = dot * 3, height = dot * 5)) {
                val cell = size.width / 3
                for (i in 0 until 15) {
                    val on = bits[i] == '1'
                    val cx = (i % 3 + 0.5f) * cell
                    val cy = (i / 3 + 0.5f) * cell
                    if (on) drawCircle(p.cyan.copy(alpha = 0.25f), cell * 0.55f, Offset(cx, cy))
                    drawCircle(if (on) p.cyan else p.cyan.copy(alpha = 0.08f), cell * 0.36f, Offset(cx, cy))
                }
            }
        }
    }
}

/** アウトライン：中が透けた縁取りだけの文字（ピンクとシアンのグラデーション） */
@Composable
fun OutlineClock(time: String, size: TextUnit, p: RetroPalette) {
    Text(
        time,
        style = TextStyle(
            brush = Brush.horizontalGradient(listOf(p.pink, p.cyan)),
            fontSize = size, fontWeight = FontWeight.Black, fontFamily = FontFamily.SansSerif, letterSpacing = 3.sp,
            drawStyle = Stroke(width = 5f),
        ),
    )
}

/** ミニマル：細くて大きい白い数字だけ */
@Composable
fun MinimalClock(time: String, size: TextUnit) {
    Text(time, style = TextStyle(color = Color.White, fontSize = size * 1.15f, fontWeight = FontWeight.Thin, fontFamily = FontFamily.SansSerif, letterSpacing = 2.sp))
}
