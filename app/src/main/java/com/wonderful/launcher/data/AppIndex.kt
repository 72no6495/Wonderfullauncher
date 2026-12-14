package com.wonderful.launcher.data

import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/**
 * アプリ一覧を頭文字で分ける（スタートメニューの「すべてのプログラム」用）。
 * 並びは 数字 → A〜Z → ひらがな（あ行〜わ行。カタカナもここ）→ 漢字 → その他。
 */
object AppIndex {

    /** 見出し（# / A〜Z / あ か さ … わ / 漢 / 他）と、その並び順 */
    data class Section(val label: String, val order: Int)

    private val KANA_ROWS = listOf(
        "あ" to "あいうえおぁぃぅぇぉゔ",
        "か" to "かきくけこがぎぐげごゕゖ",
        "さ" to "さしすせそざじずぜぞ",
        "た" to "たちつてとだぢづでどっ",
        "な" to "なにぬねの",
        "は" to "はひふへほばびぶべぼぱぴぷぺぽ",
        "ま" to "まみむめも",
        "や" to "やゆよゃゅょ",
        "ら" to "らりるれろ",
        "わ" to "わをんゎゐゑ",
    )

    val DIGITS = Section("#", 0)
    val KANJI = Section("漢", 1 + 26 + KANA_ROWS.size)
    val OTHER = Section("他", KANJI.order + 1)

    /** 名前の最初の文字（記号や空白は飛ばす）から見出しを決める */
    fun sectionOf(label: String): Section {
        val s = Normalizer.normalize(label, Normalizer.Form.NFKC)
        var i = 0
        while (i < s.length) {
            val cp = s.codePointAt(i)
            if (Character.isLetterOrDigit(cp)) return sectionOfChar(cp)
            i += Character.charCount(cp)
        }
        return OTHER
    }

    private fun sectionOfChar(cp: Int): Section {
        if (cp in '0'.code..'9'.code) return DIGITS
        // アクセント記号を外してから A〜Z（É → E）
        val base = Normalizer.normalize(String(Character.toChars(cp)), Normalizer.Form.NFD)[0].uppercaseChar()
        if (base in 'A'..'Z') return Section(base.toString(), 1 + (base - 'A'))
        // カタカナはひらがなに直して行を探す
        val hira = if (cp in 0x30A1..0x30F6) cp - 0x60 else cp
        if (hira in 0x3041..0x3096) {
            val ch = hira.toChar()
            KANA_ROWS.forEachIndexed { row, (name, chars) -> if (ch in chars) return Section(name, 27 + row) }
        }
        if (cp in 0x4E00..0x9FFF || cp in 0x3400..0x4DBF || cp in 0xF900..0xFAFF || cp == '々'.code || cp == '〆'.code) return KANJI
        return OTHER
    }

    /** 見出しごとにまとめて、見出しの順・名前の順に並べる */
    fun <T> group(items: List<T>, label: (T) -> String): List<Pair<Section, List<T>>> {
        val collator = Collator.getInstance(Locale.JAPANESE)
        return items.groupBy { sectionOf(label(it)) }
            .toList()
            .sortedBy { it.first.order }
            .map { (sec, list) -> sec to list.sortedWith { a, b -> collator.compare(label(a), label(b)) } }
    }
}
