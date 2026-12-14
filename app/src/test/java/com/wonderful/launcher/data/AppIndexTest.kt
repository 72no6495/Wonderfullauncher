package com.wonderful.launcher.data

import org.junit.Assert.assertEquals
import org.junit.Test

class AppIndexTest {
    private fun sec(label: String) = AppIndex.sectionOf(label).label

    @Test
    fun sectionsByFirstLetter() {
        assertEquals("#", sec("2048"))
        assertEquals("C", sec("Chrome"))
        assertEquals("C", sec("chrome"))
        assertEquals("E", sec("Éclair"))
        assertEquals("Y", sec("ＹｏｕＴｕｂｅ")) // 全角
        assertEquals("あ", sec("アマゾン"))      // カタカナはひらがなの行へ
        assertEquals("か", sec("ギャラリー"))
        assertEquals("さ", sec("ｼｮｯﾋﾟﾝｸﾞ"))     // 半角カナ
        assertEquals("は", sec("ぱずる"))
        assertEquals("わ", sec("ワンセグ"))
        assertEquals("漢", sec("電話"))
        assertEquals("M", sec("+ Messages"))     // 先頭の記号は飛ばす
        assertEquals("他", sec("★☆"))
    }

    @Test
    fun groupsInOrderDigitsLatinKanaKanji() {
        val labels = listOf("電話", "カメラ", "Zoom", "2048", "あそび", "Amazon", "時計", "★")
        val groups = AppIndex.group(labels) { it }
        assertEquals(listOf("#", "A", "Z", "あ", "か", "漢", "他"), groups.map { it.first.label })
        assertEquals(listOf("時計", "電話").sorted().toSet(), groups.first { it.first.label == "漢" }.second.toSet())
    }
}
