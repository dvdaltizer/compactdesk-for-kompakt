package app.kompakt.desk.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

/** French time in words: plain JUnit, since TimeWordsFr uses no resources. */
class TimeWordsFrTest {
    private fun words(h: Int, m: Int) = TimeWordsFr.words(LocalTime.of(h, m))
    private fun said(h: Int, m: Int) = words(h, m).joinToString(" ") { it.text }

    @Test
    fun timeInWords() {
        assertEquals("Il est dix heures", said(10, 0))
        assertEquals("Il est dix heures cinq", said(10, 5))
        assertEquals("Il est dix heures et quart", said(10, 15))
        assertEquals("Il est neuf heures vingt-cinq", said(9, 25))
        assertEquals("Il est dix heures et demie", said(10, 30))
        assertEquals("Il est quatre heures moins vingt-cinq", said(15, 35))
        assertEquals("Il est onze heures moins vingt", said(10, 40))
        assertEquals("Il est un peu plus de onze heures moins vingt", said(10, 42))
        assertEquals("Il est presque onze heures moins le quart", said(10, 43))
        assertEquals("Il est onze heures moins le quart", said(10, 45))
        assertEquals("Il est onze heures moins cinq", said(10, 55))
    }

    @Test
    fun noonAndMidnight() {
        assertEquals("Il est midi", said(12, 0))
        assertEquals("Il est minuit", said(0, 0))
        assertEquals("Il est midi et demi", said(12, 30))
        assertEquals("Il est minuit cinq", said(0, 5))
        assertEquals("Il est minuit moins le quart", said(23, 45))
        assertEquals("Il est presque midi", said(11, 58))
        assertEquals("Il est presque minuit", said(23, 58))
        assertEquals("Il est un peu plus de minuit", said(0, 1))
    }

    /** "Une heure" agrees with the feminine "heure", and "de" elides before it. */
    @Test
    fun oneOClock() {
        assertEquals("Il est une heure", said(1, 0))
        assertEquals("Il est une heure et demie", said(13, 30))
        assertEquals("Il est une heure moins dix", said(12, 50))
        assertEquals("Il est un peu plus d’une heure", said(13, 1))
        assertEquals("Il est presque une heure", said(0, 58))
    }

    @Test
    fun theHourIsBold() {
        assertEquals(listOf("onze", "heures"), words(10, 42).filter { it.hour }.map { it.text })
        assertEquals(listOf("midi"), words(12, 15).filter { it.hour }.map { it.text })
        assertEquals(listOf("d’une", "heure"), words(13, 1).filter { it.hour }.map { it.text })
        assertEquals(listOf("dix", "heures"), words(10, 0).filter { it.hour }.map { it.text })
    }

    @Test
    fun theLeadIsMarkedAndFirst() {
        assertEquals(listOf("Il", "est", "un", "peu", "plus", "de"), words(10, 42).filter { it.lead }.map { it.text })
        assertEquals(listOf("Il", "est", "presque"), words(10, 43).filter { it.lead }.map { it.text })
        assertEquals(listOf("Il", "est"), words(15, 0).filter { it.lead }.map { it.text })
        assertEquals(listOf("Il", "est", "un", "peu", "plus"), words(13, 1).filter { it.lead }.map { it.text })
        for (m in 0 until 24 * 60) {
            val w = words(m / 60, m % 60)
            // Lead words come first, the hour straight after them, and no word is both or holds a space.
            assertTrue(w.dropWhile { it.lead }.none { it.lead })
            assertTrue(w.dropWhile { it.lead }.first().hour)
            assertTrue(w.none { it.lead && it.hour })
            assertTrue(w.none { ' ' in it.text })
        }
    }

    @Test
    fun frenchIsChosenForFr() {
        assertEquals(TimeWordsFr, TimeWords.of("fr"))
    }
}
