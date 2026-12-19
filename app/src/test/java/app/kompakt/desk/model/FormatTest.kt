package app.kompakt.desk.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime

/** Robolectric, for the words in strings_art.xml and the phone's date patterns; English unless a test says otherwise. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class FormatTest {
    private fun said(h: Int, m: Int) = Format.words(LocalTime.of(h, m)).joinToString(" ") { it.text }

    @Test
    fun timeInWords() {
        assertEquals("It's just after twenty to eleven", said(10, 42))
        assertEquals("It's twenty to eleven", said(10, 40))
        assertEquals("It's nearly quarter to eleven", said(10, 44))
        assertEquals("It's half past three", said(15, 30))
        assertEquals("It's three o'clock", said(15, 0))
        assertEquals("It's noon", said(12, 0))
        assertEquals("It's nearly midnight", said(23, 58))
        assertEquals("It's just after midnight", said(0, 1))
        assertEquals("It's twenty-five past nine", said(9, 25))
        assertEquals("It's five to one", said(12, 55))
        assertEquals("It's quarter past noon", said(12, 15))
    }

    @Test
    fun theHourIsBold() {
        val w = Format.words(LocalTime.of(10, 42))
        assertEquals(listOf("eleven"), w.filter { it.hour }.map { it.text })
    }

    /** The light opening words are marked by the language's own words, not found by matching English. */
    @Test
    fun theLeadIsMarked() {
        assertEquals(listOf("It's", "just", "after"), Format.words(LocalTime.of(10, 42)).filter { it.lead }.map { it.text })
        assertEquals(listOf("It's", "nearly"), Format.words(LocalTime.of(10, 44)).filter { it.lead }.map { it.text })
        assertEquals(listOf("It's"), Format.words(LocalTime.of(15, 0)).filter { it.lead }.map { it.text })
        // Lead words always come first.
        for (m in 0 until 24 * 60 step 7) {
            val w = Format.words(LocalTime.of(m / 60, m % 60))
            assertTrue(w.dropWhile { it.lead }.none { it.lead })
        }
    }

    @Test
    fun everyLanguageRoundsTheSameWay() {
        assertEquals(TimeWords.Nearest(10, 40, 2), TimeWords.nearest(LocalTime.of(10, 42)))
        assertEquals(TimeWords.Nearest(10, 45, -1), TimeWords.nearest(LocalTime.of(10, 44)))
        assertEquals(TimeWords.Nearest(0, 0, -2), TimeWords.nearest(LocalTime.of(23, 58)))
        assertEquals(TimeWordsEn, TimeWords.of("xx"))
    }

    @Test
    fun clocks() {
        assertEquals("10:42", Format.hm(LocalTime.of(10, 42), false))
        assertEquals("12:05", Format.hm(LocalTime.of(0, 5), false))
        assertEquals("00:05", Format.hm(LocalTime.of(0, 5), true))
        assertEquals("9 AM", Format.shortTime(LocalTime.of(9, 0), false))
        assertEquals("2:30 PM", Format.shortTime(LocalTime.of(14, 30), false))
        assertEquals("10:42 PM", Format.time(LocalTime.of(22, 42), false))
        assertEquals("in 18 min", Format.inTime(Duration.ofMinutes(18)))
        assertEquals("in 1 h 5 min", Format.inTime(Duration.ofMinutes(65)))
        assertEquals("in 4 h", Format.inTime(Duration.ofMinutes(230)))
        assertEquals("9a", Format.tinyTime(LocalTime.of(9, 0), false))
        assertEquals("6:30p", Format.tinyTime(LocalTime.of(18, 30), false))
        assertEquals("09:00", Format.tinyTime(LocalTime.of(9, 0), true))
    }

    /** English dates come out as they always have. */
    @Test
    fun englishDates() {
        val d = LocalDate.of(2026, 11, 7)
        assertEquals("Saturday, November 7", Format.longDate(d))
        assertEquals("November 7", Format.monthDay(d))
        assertEquals("Sat, Nov 7", Format.shortDate(d))
        assertEquals("Nov 7", Format.shortMonthDay(d))
        assertEquals("Saturday, November 7, 2026", Format.longDateYear(d))
        assertEquals("Saturday", Format.weekday(d))
        assertEquals("Sat", Format.shortWeekday(d))
        assertEquals("November", Format.month(d))
        assertEquals("Nov", Format.shortMonth(d))
        assertEquals("Nov 8–14", Format.dayRange(LocalDate.of(2026, 11, 8), LocalDate.of(2026, 11, 14)))
        assertEquals("Nov 30 – Dec 6", Format.dayRange(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 6)))
        assertEquals("Dec 29 – Jan 4", Format.dayRange(LocalDate.of(2026, 12, 29), LocalDate.of(2027, 1, 4)))
        assertEquals("Today", Format.day(d, d))
        assertEquals("Tomorrow", Format.day(d.plusDays(1), d))
        assertEquals("Monday", Format.day(d.plusDays(2), d))
        assertEquals("Sat, Nov 14", Format.day(d.plusDays(7), d))
        assertEquals("N", Format.narrowMonth(java.time.Month.NOVEMBER))
        assertEquals("S", Format.narrowWeekday(java.time.DayOfWeek.SUNDAY))
        assertEquals("M", Format.narrowWeekday(java.time.DayOfWeek.MONDAY))
    }

    /** Polish dates follow Polish order and grammar: the month's name changes after a day's number. */
    @Test
    @Config(qualifiers = "pl-rPL")
    fun polishDates() {
        val d = LocalDate.of(2026, 11, 7)
        assertEquals("Sobota, 7 listopada", Format.longDate(d))
        assertEquals("Listopad", Format.month(d))
        assertEquals("8–14 lis", Format.dayRange(LocalDate.of(2026, 11, 8), LocalDate.of(2026, 11, 14)))
    }

    @Test
    @Config(qualifiers = "de-rDE")
    fun germanDates() {
        assertEquals("Samstag, 7. November", Format.longDate(LocalDate.of(2026, 11, 7)))
    }
}
