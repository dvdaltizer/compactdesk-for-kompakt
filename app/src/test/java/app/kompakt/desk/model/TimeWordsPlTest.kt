package app.kompakt.desk.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

/** Polish time in words, on the Words clock. Plain JUnit: no Android, no resources. */
class TimeWordsPlTest {
    private fun words(h: Int, m: Int) = TimeWordsPl.words(LocalTime.of(h, m))
    private fun said(h: Int, m: Int) = words(h, m).joinToString(" ") { it.text }

    @Test
    fun sentences() {
        assertEquals("Jest dziesiąta", said(10, 0))
        assertEquals("Jest pięć po dziesiątej", said(10, 5))
        assertEquals("Jest kwadrans po dziesiątej", said(10, 15))
        assertEquals("Jest dwadzieścia pięć po dziewiątej", said(9, 25))
        assertEquals("Jest wpół do jedenastej", said(10, 30))
        assertEquals("Jest za dwadzieścia pięć dziesiąta", said(9, 35))
        assertEquals("Jest za kwadrans jedenasta", said(10, 45))
        assertEquals("Jest za pięć jedenasta", said(10, 55))
        assertEquals("Jest trzecia", said(15, 0))
        assertEquals("Jest dwadzieścia po dziesiątej", said(22, 20))
    }

    @Test
    fun justAfterAndNearly() {
        assertEquals("Jest już za dwadzieścia jedenasta", said(10, 42))
        assertEquals("Jest prawie za kwadrans jedenasta", said(10, 43))
        assertEquals("Jest już dziesiąta", said(10, 1))
        assertEquals("Jest prawie wpół do jedenastej", said(10, 28))
    }

    /** Noon and midnight have their own words on the hour. Just before and after noon, people say "dwunasta". */
    @Test
    fun noonAndMidnight() {
        assertEquals("Jest południe", said(12, 0))
        assertEquals("Jest północ", said(0, 0))
        assertEquals("Jest prawie północ", said(23, 58))
        assertEquals("Jest już północ", said(0, 1))
        assertEquals("Jest dziesięć po północy", said(0, 10))
        assertEquals("Jest za pięć północ", said(23, 55))
        assertEquals("Jest wpół do dwunastej", said(23, 30))
        assertEquals("Jest prawie południe", said(11, 59))
        assertEquals("Jest kwadrans po dwunastej", said(12, 15))
        assertEquals("Jest za pięć dwunasta", said(11, 55))
        assertEquals("Jest wpół do pierwszej", said(12, 30))
        assertEquals("Jest prawie pierwsza", said(12, 58))
    }

    @Test
    fun theHourIsMarked() {
        assertEquals(listOf("jedenasta"), words(10, 42).filter { it.hour }.map { it.text })
        assertEquals(listOf("jedenastej"), words(10, 30).filter { it.hour }.map { it.text })
        assertEquals(listOf("dziesiątej"), words(10, 15).filter { it.hour }.map { it.text })
        assertEquals(listOf("północy"), words(0, 10).filter { it.hour }.map { it.text })
        assertEquals(listOf("południe"), words(12, 0).filter { it.hour }.map { it.text })
    }

    @Test
    fun theLeadComesFirst() {
        assertEquals(listOf("Jest", "już"), words(10, 42).filter { it.lead }.map { it.text })
        assertEquals(listOf("Jest", "prawie"), words(10, 43).filter { it.lead }.map { it.text })
        assertEquals(listOf("Jest"), words(15, 0).filter { it.lead }.map { it.text })
        for (m in 0 until 24 * 60) {
            val w = words(m / 60, m % 60)
            assertTrue(w.first().lead)
            assertTrue(w.dropWhile { it.lead }.none { it.lead })
            assertEquals(1, w.count { it.hour })
            assertTrue(w.none { it.hour && it.lead })
        }
    }

    @Test
    fun polishIsChosenForPl() {
        assertEquals(TimeWordsPl, TimeWords.of("pl"))
    }
}
