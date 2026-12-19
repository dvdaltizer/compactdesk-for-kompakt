package app.kompakt.desk.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

/** European Portuguese time in words, as said in Portugal. Plain JUnit: TimeWordsPt uses no resources. */
class TimeWordsPtTest {
    private fun words(h: Int, m: Int) = TimeWordsPt.words(LocalTime.of(h, m))
    private fun said(h: Int, m: Int) = words(h, m).joinToString(" ") { it.text }

    @Test
    fun timeInWords() {
        assertEquals("São dez horas", said(10, 0))
        assertEquals("São dez e cinco", said(10, 5))
        assertEquals("São dez e um quarto", said(10, 15))
        assertEquals("São dez e vinte e cinco", said(10, 25))
        assertEquals("São dez e meia", said(10, 30))
        assertEquals("São onze menos vinte", said(10, 40))
        assertEquals("São onze menos um quarto", said(10, 45))
        assertEquals("São onze menos cinco", said(10, 55))
        assertEquals("É uma hora", said(13, 0))
        assertEquals("É uma menos vinte", said(12, 40))
        assertEquals("São três e meia", said(15, 30))
    }

    @Test
    fun noonAndMidnight() {
        assertEquals("É meio-dia", said(12, 0))
        assertEquals("É meia-noite", said(0, 0))
        assertEquals("É meio-dia e um quarto", said(12, 15))
        assertEquals("É meia-noite e meia", said(0, 30))
        assertEquals("É meio-dia menos cinco", said(11, 55))
        assertEquals("É quase meia-noite", said(23, 58))
        assertEquals("Passa pouco da meia-noite", said(0, 1))
        assertEquals("Passa pouco do meio-dia", said(12, 2))
    }

    @Test
    fun justAfterAndNearly() {
        assertEquals("Passa pouco das onze menos vinte", said(10, 42))
        assertEquals("São quase onze menos um quarto", said(10, 43))
        assertEquals("Passa pouco das dez", said(10, 1))
        assertEquals("São quase dez horas", said(9, 58))
        assertEquals("Passa pouco da uma", said(13, 2))
        assertEquals("É quase uma hora", said(0, 59))
    }

    @Test
    fun theHourIsMarked() {
        assertEquals(listOf("onze"), words(10, 42).filter { it.hour }.map { it.text })
        assertEquals(listOf("dez"), words(10, 15).filter { it.hour }.map { it.text })
        assertEquals(listOf("meio-dia"), words(12, 0).filter { it.hour }.map { it.text })
        assertEquals(listOf("meia-noite"), words(23, 45).filter { it.hour }.map { it.text })
    }

    @Test
    fun theLeadIsMarkedAndComesFirst() {
        assertEquals(listOf("Passa", "pouco", "das"), words(10, 42).filter { it.lead }.map { it.text })
        assertEquals(listOf("São", "quase"), words(10, 43).filter { it.lead }.map { it.text })
        assertEquals(listOf("São"), words(10, 0).filter { it.lead }.map { it.text })
        assertEquals(listOf("É"), words(13, 30).filter { it.lead }.map { it.text })
        for (m in 0 until 24 * 60) {
            val w = TimeWordsPt.words(LocalTime.of(m / 60, m % 60))
            assertTrue(w.dropWhile { it.lead }.none { it.lead })
            assertEquals(1, w.count { it.hour })
        }
    }

    @Test
    fun portugueseIsChosenForPt() {
        assertEquals(TimeWordsPt, TimeWords.of("pt"))
    }
}
