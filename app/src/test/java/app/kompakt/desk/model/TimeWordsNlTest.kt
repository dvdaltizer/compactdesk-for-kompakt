package app.kompakt.desk.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

/** The Dutch time in words: plain JUnit, no Android needed. */
class TimeWordsNlTest {
    private fun words(h: Int, m: Int) = TimeWordsNl.words(LocalTime.of(h, m))
    private fun said(h: Int, m: Int) = words(h, m).joinToString(" ") { it.text }

    @Test
    fun wholeSentences() {
        assertEquals("Het is tien uur", said(10, 0))
        assertEquals("Het is vijf over tien", said(10, 5))
        assertEquals("Het is kwart over tien", said(10, 15))
        assertEquals("Het is tien voor half elf", said(10, 20))
        assertEquals("Het is vijf voor half elf", said(10, 25))
        assertEquals("Het is half elf", said(10, 30))
        assertEquals("Het is vijf over half elf", said(10, 35))
        assertEquals("Het is tien over half elf", said(10, 40))
        assertEquals("Het is net na tien over half elf", said(10, 42))
        assertEquals("Het is bijna kwart voor elf", said(10, 43))
        assertEquals("Het is kwart voor elf", said(10, 45))
        assertEquals("Het is tien voor elf", said(10, 50))
        assertEquals("Het is vijf voor elf", said(10, 55))
    }

    @Test
    fun noonAndMidnight() {
        assertEquals("Het is twaalf uur", said(12, 0))
        assertEquals("Het is bijna twaalf uur", said(11, 58))
        assertEquals("Het is middernacht", said(0, 0))
        assertEquals("Het is bijna middernacht", said(23, 58))
        assertEquals("Het is net na middernacht", said(0, 1))
        // Past midnight on the hour it's "twaalf" again, as people say it.
        assertEquals("Het is kwart over twaalf", said(0, 15))
        assertEquals("Het is kwart voor twaalf", said(23, 45))
        assertEquals("Het is half één", said(12, 30))
        assertEquals("Het is één uur", said(13, 0))
    }

    @Test
    fun theHourIsMarked() {
        assertEquals(listOf("elf"), words(10, 42).filter { it.hour }.map { it.text })
        assertEquals(listOf("tien"), words(10, 15).filter { it.hour }.map { it.text })
        assertEquals(listOf("tien"), words(10, 0).filter { it.hour }.map { it.text })
        assertEquals(listOf("elf"), words(10, 30).filter { it.hour }.map { it.text })
        assertEquals(listOf("middernacht"), words(0, 0).filter { it.hour }.map { it.text })
        assertEquals(listOf("twaalf"), words(12, 0).filter { it.hour }.map { it.text })
    }

    @Test
    fun theLeadComesFirst() {
        assertEquals(listOf("Het", "is", "net", "na"), words(10, 42).filter { it.lead }.map { it.text })
        assertEquals(listOf("Het", "is", "bijna"), words(10, 43).filter { it.lead }.map { it.text })
        assertEquals(listOf("Het", "is"), words(10, 45).filter { it.lead }.map { it.text })
        for (m in 0 until 24 * 60) {
            val w = TimeWordsNl.words(LocalTime.of(m / 60, m % 60))
            assertTrue(w.first().lead)
            assertTrue(w.dropWhile { it.lead }.none { it.lead })
            assertEquals(1, w.count { it.hour })
            assertTrue(w.none { it.hour && it.lead })
        }
    }

    @Test
    fun dutchIsChosenForDutch() {
        assertEquals(TimeWordsNl, TimeWords.of("nl"))
    }
}
