package app.kompakt.desk.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

/** Czech time in words: plain JUnit, no Android needed. */
class TimeWordsCsTest {
    private fun words(h: Int, m: Int) = TimeWordsCs.words(LocalTime.of(h, m))
    private fun said(h: Int, m: Int) = words(h, m).joinToString(" ") { it.text }

    @Test
    fun timeInWords() {
        assertEquals("Je deset hodin", said(10, 0))
        assertEquals("Je pět minut po desáté", said(10, 5))
        assertEquals("Je deset minut po desáté", said(10, 10))
        assertEquals("Je čtvrt na jedenáct", said(10, 15))
        assertEquals("Je za deset minut půl jedenácté", said(10, 20))
        assertEquals("Je za pět minut půl jedenácté", said(10, 25))
        assertEquals("Je půl jedenácté", said(10, 30))
        assertEquals("Je pět minut po půl jedenácté", said(10, 35))
        assertEquals("Je deset minut po půl jedenácté", said(10, 40))
        assertEquals("Právě bylo deset minut po půl jedenácté", said(10, 42))
        assertEquals("Je skoro tři čtvrtě na jedenáct", said(10, 43))
        assertEquals("Je tři čtvrtě na jedenáct", said(10, 45))
        assertEquals("Je za deset minut jedenáct", said(10, 50))
        assertEquals("Je za pět minut jedenáct", said(10, 55))
        assertEquals("Je poledne", said(12, 0))
        assertEquals("Je půlnoc", said(0, 0))
    }

    @Test
    fun noonAndMidnight() {
        assertEquals("Je za pět minut poledne", said(11, 55))
        assertEquals("Je pět minut po poledni", said(12, 5))
        assertEquals("Je čtvrt na jednu", said(12, 15))
        assertEquals("Je půl jedné", said(12, 30))
        assertEquals("Je skoro půlnoc", said(23, 58))
        assertEquals("Právě byla půlnoc", said(0, 1))
        assertEquals("Je deset minut po půlnoci", said(0, 10))
        assertEquals("Je tři čtvrtě na dvanáct", said(23, 45))
        assertEquals("Je půl dvanácté", said(11, 30))
        assertEquals("Je skoro poledne", said(11, 59))
        assertEquals("Právě bylo poledne", said(12, 2))
    }

    /** The verb and "hodina" agree with the hour: one, two to four, five and more. */
    @Test
    fun theVerbAgrees() {
        assertEquals("Je jedna hodina", said(13, 0))
        assertEquals("Jsou dvě hodiny", said(14, 0))
        assertEquals("Jsou čtyři hodiny", said(4, 0))
        assertEquals("Je pět hodin", said(17, 0))
        assertEquals("Právě byla jedna hodina", said(1, 2))
        assertEquals("Právě byly tři hodiny", said(15, 1))
        assertEquals("Právě bylo sedm hodin", said(19, 2))
        assertEquals("Jsou skoro dvě hodiny", said(1, 58))
        assertEquals("Je skoro jedna hodina", said(0, 59))
        assertEquals("Je pět minut po jedné", said(13, 5))
        assertEquals("Je za pět minut jedna", said(12, 55))
    }

    @Test
    fun theHourIsMarked() {
        assertEquals(listOf("jedenácté"), words(10, 42).filter { it.hour }.map { it.text })
        assertEquals(listOf("jedenáct"), words(10, 43).filter { it.hour }.map { it.text })
        assertEquals(listOf("deset"), words(10, 0).filter { it.hour }.map { it.text })
        assertEquals(listOf("desáté"), words(10, 5).filter { it.hour }.map { it.text })
        assertEquals(listOf("poledne"), words(12, 0).filter { it.hour }.map { it.text })
        assertEquals(listOf("půlnoci"), words(0, 5).filter { it.hour }.map { it.text })
        // Every time of day names its hour in exactly one word.
        for (m in 0 until 24 * 60) assertEquals(1, words(m / 60, m % 60).count { it.hour })
    }

    @Test
    fun theLeadIsMarkedAndComesFirst() {
        assertEquals(listOf("Právě", "bylo"), words(10, 42).filter { it.lead }.map { it.text })
        assertEquals(listOf("Je", "skoro"), words(10, 43).filter { it.lead }.map { it.text })
        assertEquals(listOf("Je"), words(10, 15).filter { it.lead }.map { it.text })
        assertEquals(listOf("Jsou"), words(14, 0).filter { it.lead }.map { it.text })
        for (m in 0 until 24 * 60) {
            val w = words(m / 60, m % 60)
            assertTrue(w.first().lead)
            assertTrue(w.dropWhile { it.lead }.none { it.lead })
            assertTrue(w.none { it.lead && it.hour })
            assertTrue(w.none { it.text.contains(' ') })
        }
    }

    @Test
    fun czechIsChosenForCs() {
        assertEquals(TimeWordsCs, TimeWords.of("cs"))
    }
}
