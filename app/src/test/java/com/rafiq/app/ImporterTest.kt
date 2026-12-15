package com.rafiq.app

import com.rafiq.app.importer.Importer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImporterTest {

    @Test
    fun chapterKeywordBecomesChapter() {
        val lines = Importer.analyse("الباب الأول: مصادر الالتزام\nنص عادي طويل شوية عن الالتزامات في القانون المدني المصري.")
        assertEquals(1, lines[0].role)
        assertEquals(0, lines[1].role)
    }

    @Test
    fun topicKeywordBecomesTopic() {
        val lines = Importer.analyse("أركان العقد\nنص الشرح.")
        assertEquals(4, lines[0].role)
    }

    @Test
    fun faslAndMabhathAreDistinctLevels() {
        assertEquals(2, Importer.analyse("الفصل الأول\nنص").first().role)
        assertEquals(3, Importer.analyse("المبحث الثاني\nنص").first().role)
        assertEquals(1, Importer.analyse("الباب الأول\nنص").first().role)
    }

    @Test
    fun longSentenceStaysBodyText() {
        val text = "العقد هو توافق إرادتين على إنشاء التزام، وهذا التعريف مستقر في الفقه والقانون."
        val lines = Importer.analyse(text)
        assertEquals(0, lines[0].role)
    }

    @Test
    fun bulletLinesAreBodyText() {
        val lines = Importer.analyse("- الرضا\n- الأهلية")
        assertTrue(lines.all { it.role == 0 })
    }

    @Test
    fun blankLinesAreDropped() {
        val lines = Importer.analyse("أب\n\n\nج د")
        assertEquals(2, lines.size)
    }
}
