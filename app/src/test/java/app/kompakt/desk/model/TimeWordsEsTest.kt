package app.kompakt.desk.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

/** Spanish time in words, for the Words clock. Plain JUnit: TimeWordsEs is plain Kotlin. */
class TimeWordsEsTest {
    private fun words(h: Int, m: Int) = TimeWordsEs.words(LocalTime.of(h, m))
    private fun said(h: Int, m: Int) = words(h, m).joinToString(" ") { it.text }

    @Test
    fun timeInWords() {
        assertEquals("Son las diez", said(10, 0))
        assertEquals("Son las diez y cinco", said(10, 5))
        assertEquals("Son las diez y cuarto", said(10, 15))
        assertEquals("Son las diez y media", said(10, 30))
        assertEquals("Son las once menos veinte", said(10, 40))
        assertEquals("Son pasadas las once menos veinte", said(10, 42))
        assertEquals("Son casi las once menos cuarto", said(10, 43))
        assertEquals("Son las once menos cuarto", said(10, 45))
        assertEquals("Son las once menos cinco", said(10, 55))
        assertEquals("Son las nueve y veinticinco", said(21, 25))
        assertEquals("Son las once menos veinticinco", said(22, 35))
    }

    @Test
    fun oneIsSingular() {
        assertEquals("Es la una", said(13, 0))
        assertEquals("Es la una y cuarto", said(1, 15))
        assertEquals("Es la una menos veinte", said(12, 40))
        assertEquals("Es pasada la una", said(1, 2))
        assertEquals("Es casi la una", said(12, 58))
    }

    @Test
    fun noonAndMidnight() {
        assertEquals("Es mediodía", said(12, 0))
        assertEquals("Es medianoche", said(0, 0))
        assertEquals("Es casi mediodía", said(11, 58))
        assertEquals("Es pasado el mediodía", said(12, 1))
        assertEquals("Es casi medianoche", said(23, 58))
        assertEquals("Es pasada la medianoche", said(0, 2))
        // Only the hour itself has its own word: a quarter past noon is "las doce y cuarto".
        assertEquals("Son las doce y cuarto", said(12, 15))
        assertEquals("Son las doce menos cuarto", said(11, 45))
        assertEquals("Son las doce menos cinco", said(23, 55))
    }

    @Test
    fun theHourIsMarked() {
        assertEquals(listOf("once"), words(10, 42).filter { it.hour }.map { it.text })
        assertEquals(listOf("diez"), words(10, 15).filter { it.hour }.map { it.text })
        assertEquals(listOf("una"), words(13, 0).filter { it.hour }.map { it.text })
        assertEquals(listOf("mediodía"), words(12, 0).filter { it.hour }.map { it.text })
        assertEquals(listOf("medianoche"), words(23, 58).filter { it.hour }.map { it.text })
    }

    @Test
    fun theLeadIsMarkedAndComesFirst() {
        assertEquals(listOf("Son", "pasadas", "las"), words(10, 42).filter { it.lead }.map { it.text })
        assertEquals(listOf("Son", "casi", "las"), words(10, 43).filter { it.lead }.map { it.text })
        assertEquals(listOf("Son", "las"), words(15, 0).filter { it.lead }.map { it.text })
        assertEquals(listOf("Es", "pasado", "el"), words(12, 1).filter { it.lead }.map { it.text })
        assertEquals(listOf("Es"), words(0, 0).filter { it.lead }.map { it.text })
        for (m in 0 until 24 * 60) {
            val w = words(m / 60, m % 60)
            assertTrue(w.first().lead)
            assertTrue(w.dropWhile { it.lead }.none { it.lead })
            assertEquals(1, w.count { it.hour })
            assertTrue(w.none { it.hour && it.lead })
        }
    }
}
