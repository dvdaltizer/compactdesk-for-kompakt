package app.kompakt.desk.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalTime

/** German time in words ([TimeWordsDe]): plain JUnit, no Android. */
class TimeWordsDeTest {
    private fun words(h: Int, m: Int) = TimeWordsDe.words(LocalTime.of(h, m))
    private fun said(h: Int, m: Int) = words(h, m).joinToString(" ") { it.text }

    @Test
    fun sentences() {
        assertEquals("Es ist zehn Uhr", said(10, 0))
        assertEquals("Es ist fünf nach zehn", said(10, 5))
        assertEquals("Es ist zehn nach zehn", said(10, 10))
        assertEquals("Es ist Viertel nach zehn", said(10, 15))
        assertEquals("Es ist zwanzig nach zehn", said(10, 20))
        assertEquals("Es ist fünf vor halb elf", said(10, 25))
        assertEquals("Es ist halb elf", said(10, 30))
        assertEquals("Es ist fünf nach halb elf", said(10, 35))
        assertEquals("Es ist zwanzig vor elf", said(10, 40))
        assertEquals("Es ist kurz nach zwanzig vor elf", said(10, 42))
        assertEquals("Es ist gleich Viertel vor elf", said(10, 43))
        assertEquals("Es ist Viertel vor elf", said(10, 45))
        assertEquals("Es ist zehn vor elf", said(10, 50))
        assertEquals("Es ist fünf vor elf", said(10, 55))
        assertEquals("Es ist Mittag", said(12, 0))
        assertEquals("Es ist Mitternacht", said(0, 0))
    }

    /** Noon and midnight are named only on the hour. Around them the hour is "zwölf", and one is "ein" before "Uhr". */
    @Test
    fun noonMidnightAndOne() {
        assertEquals("Es ist gleich Mittag", said(11, 58))
        assertEquals("Es ist kurz nach Mitternacht", said(0, 1))
        assertEquals("Es ist gleich Mitternacht", said(23, 58))
        assertEquals("Es ist Viertel nach zwölf", said(12, 15))
        assertEquals("Es ist halb zwölf", said(23, 30))
        assertEquals("Es ist fünf vor zwölf", said(11, 55))
        assertEquals("Es ist halb eins", said(0, 30))
        assertEquals("Es ist ein Uhr", said(13, 0))
        assertEquals("Es ist Viertel nach eins", said(1, 15))
        assertEquals("Es ist fünf vor eins", said(12, 55))
        assertEquals("Es ist sieben Uhr", said(19, 0))
    }

    @Test
    fun theHourIsMarked() {
        assertEquals(listOf("elf"), words(10, 42).filter { it.hour }.map { it.text })
        assertEquals(listOf("elf"), words(10, 30).filter { it.hour }.map { it.text })
        assertEquals(listOf("zehn"), words(10, 15).filter { it.hour }.map { it.text })
        assertEquals(listOf("zehn"), words(10, 0).filter { it.hour }.map { it.text })
        assertEquals(listOf("Mittag"), words(12, 0).filter { it.hour }.map { it.text })
        assertEquals(listOf("Mitternacht"), words(0, 0).filter { it.hour }.map { it.text })
        // "Uhr" and the minutes are plain.
        assertEquals(listOf("Uhr"), words(10, 0).filter { !it.hour && !it.lead }.map { it.text })
        assertEquals(listOf("fünf", "vor", "halb"), words(10, 25).filter { !it.hour && !it.lead }.map { it.text })
    }

    @Test
    fun theLeadIsMarkedAndFirst() {
        assertEquals(listOf("Es", "ist", "kurz", "nach"), words(10, 42).filter { it.lead }.map { it.text })
        assertEquals(listOf("Es", "ist", "gleich"), words(10, 43).filter { it.lead }.map { it.text })
        assertEquals(listOf("Es", "ist"), words(10, 0).filter { it.lead }.map { it.text })
        for (m in 0 until 24 * 60) {
            val w = words(m / 60, m % 60)
            assertTrue(w.first().lead)
            assertTrue(w.dropWhile { it.lead }.none { it.lead })
            assertEquals(1, w.count { it.hour })
        }
    }

    @Test
    fun germanIsChosenForDe() {
        assertEquals(TimeWordsDe, TimeWords.of("de"))
    }
}
