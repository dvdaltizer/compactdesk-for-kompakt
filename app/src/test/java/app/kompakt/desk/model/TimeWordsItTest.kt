package app.kompakt.desk.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

/** Italian time in words, for the Words clock (plain JUnit: no resources needed). */
class TimeWordsItTest {
    private fun said(h: Int, m: Int) = TimeWordsIt.words(LocalTime.of(h, m)).joinToString(" ") { it.text }

    @Test
    fun timeInWords() {
        assertEquals("Sono le dieci", said(10, 0))
        assertEquals("Sono le dieci e cinque", said(10, 5))
        assertEquals("Sono le dieci e un quarto", said(10, 15))
        assertEquals("Sono le dieci e mezza", said(10, 30))
        assertEquals("Sono le undici meno venticinque", said(10, 35))
        assertEquals("Sono le undici meno venti", said(10, 40))
        assertEquals("Sono appena passate le undici meno venti", said(10, 42))
        assertEquals("Sono quasi le undici meno un quarto", said(10, 43))
        assertEquals("Sono le undici meno un quarto", said(10, 45))
        assertEquals("Sono le undici meno cinque", said(10, 55))
        assertEquals("Sono le nove e venticinque", said(21, 25))
        assertEquals("Sono le tre e venti", said(15, 20))
    }

    @Test
    fun noonMidnightAndOne() {
        assertEquals("È mezzogiorno", said(12, 0))
        assertEquals("È mezzanotte", said(0, 0))
        assertEquals("È l’una", said(13, 0))
        assertEquals("È l’una e mezza", said(1, 30))
        assertEquals("È mezzogiorno e un quarto", said(12, 15))
        assertEquals("È mezzanotte e dieci", said(0, 10))
        // From :35 the next hour is named, so the verb follows it.
        assertEquals("È mezzogiorno meno un quarto", said(11, 45))
        assertEquals("È l’una meno cinque", said(12, 55))
        assertEquals("È mezzanotte meno venti", said(23, 40))
    }

    /** "passato" agrees with the hour named; "quasi" never changes. */
    @Test
    fun justAfterAndNearly() {
        assertEquals("Sono appena passate le dieci", said(10, 1))
        assertEquals("Sono quasi le dieci", said(9, 58))
        assertEquals("È appena passata l’una", said(13, 2))
        assertEquals("È quasi l’una", said(0, 59))
        assertEquals("È appena passato mezzogiorno", said(12, 1))
        assertEquals("È quasi mezzogiorno", said(11, 58))
        assertEquals("È appena passata mezzanotte", said(0, 1))
        assertEquals("È quasi mezzanotte", said(23, 58))
        assertEquals("Sono quasi le due", said(1, 59))
    }

    @Test
    fun theHourIsBold() {
        assertEquals(listOf("undici"), TimeWordsIt.words(LocalTime.of(10, 42)).filter { it.hour }.map { it.text })
        assertEquals(listOf("dieci"), TimeWordsIt.words(LocalTime.of(10, 10)).filter { it.hour }.map { it.text })
        assertEquals(listOf("l’una"), TimeWordsIt.words(LocalTime.of(13, 30)).filter { it.hour }.map { it.text })
        assertEquals(listOf("mezzogiorno"), TimeWordsIt.words(LocalTime.of(12, 0)).filter { it.hour }.map { it.text })
        assertEquals(listOf("mezzanotte"), TimeWordsIt.words(LocalTime.of(23, 50)).filter { it.hour }.map { it.text })
        // Minutes that share a number's word ("e dieci") stay plain.
        assertEquals(listOf("le", "e", "dieci"), TimeWordsIt.words(LocalTime.of(10, 10)).filter { !it.hour && !it.lead }.map { it.text })
    }

    @Test
    fun theLeadIsMarkedAndComesFirst() {
        assertEquals(listOf("Sono", "appena", "passate"), TimeWordsIt.words(LocalTime.of(10, 42)).filter { it.lead }.map { it.text })
        assertEquals(listOf("Sono", "quasi"), TimeWordsIt.words(LocalTime.of(10, 43)).filter { it.lead }.map { it.text })
        assertEquals(listOf("Sono"), TimeWordsIt.words(LocalTime.of(15, 0)).filter { it.lead }.map { it.text })
        assertEquals(listOf("È"), TimeWordsIt.words(LocalTime.of(12, 0)).filter { it.lead }.map { it.text })
        for (m in 0 until 24 * 60) {
            val w = TimeWordsIt.words(LocalTime.of(m / 60, m % 60))
            assertTrue(w.first().lead)
            assertTrue(w.dropWhile { it.lead }.none { it.lead })
            assertEquals(1, w.count { it.hour })
            assertTrue(w.none { it.text.contains(' ') })
        }
    }

    @Test
    fun italianIsChosen() {
        assertEquals(TimeWordsIt, TimeWords.of("it"))
    }
}
