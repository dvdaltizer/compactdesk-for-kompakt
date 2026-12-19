package app.kompakt.desk.model

import android.icu.text.DateFormatSymbols
import android.icu.text.DateIntervalFormat
import android.icu.text.DisplayContext
import android.icu.text.SimpleDateFormat
import android.icu.util.DateInterval
import android.icu.util.TimeZone
import android.icu.util.ULocale
import android.text.format.DateFormat
import app.kompakt.desk.R
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * How the desk writes times and dates: short, plain, the way people say them, in the phone's language. Dates follow
 * the language's own order and grammar (ICU's patterns: "Saturday, November 8", "sobota, 8 listopada",
 * "Samstag, 8. November"); the words come from strings_art.xml.
 */
object Format {
    private val locale get() = Locale.getDefault()

    /** "10:42" (12-hour, no leading zero) or "22:42". */
    fun hm(t: LocalTime, is24: Boolean): String =
        if (is24) "%02d:%02d".format(t.hour, t.minute) else "%d:%02d".format(hour12(t.hour), t.minute)

    fun hour12(h: Int) = (h % 12).let { if (it == 0) 12 else it }

    /** "AM" or "PM". Whether the phone uses them at all is its 24-hour setting, which the callers pass on. */
    fun ampm(h: Int) = Words.s(if (h < 12) R.string.time_am else R.string.time_pm)

    /** "10:42 AM" or "22:42". */
    fun time(t: LocalTime, is24: Boolean): String = if (is24) hm(t, true) else hm(t, false) + " " + ampm(t.hour)

    /** "9 AM" on the hour, "9:30 AM" otherwise; "09:00" in 24 hours. */
    fun shortTime(t: LocalTime, is24: Boolean): String =
        if (is24) hm(t, true) else (if (t.minute == 0) "${hour12(t.hour)}" else hm(t, false)) + " " + ampm(t.hour)

    /** The Week screen's tight form, "9a" or "6:30p"; plain "09:00" in 24 hours. */
    fun tinyTime(t: LocalTime, is24: Boolean): String =
        if (is24) hm(t, true)
        else Words.s(if (t.hour < 12) R.string.time_tiny_am else R.string.time_tiny_pm, if (t.minute == 0) "${hour12(t.hour)}" else hm(t, false))

    // ---- Dates ------------------------------------------------------------------------------------------------------

    /** ICU's best pattern for each skeleton in each language, worked out once: finding one is the slow part. */
    private val patterns = ConcurrentHashMap<String, String>()

    /**
     * [d] in [pattern] (ICU's letters), in the phone's language. Capitalised as that language capitalises a date that
     * stands alone (a title, a label): "Niedziela, 8 listopada" in Polish, "neděle 8. listopadu" in Czech.
     */
    private fun write(d: LocalDate, pattern: String): String = SimpleDateFormat(pattern, locale).apply {
        timeZone = TimeZone.GMT_ZONE
        setContext(DisplayContext.CAPITALIZATION_FOR_STANDALONE)
    }.format(utc(d))

    /** [d] by the phone's language's own pattern for [skeleton]: "EEEEMMMMd" is "Saturday, November 8" in English. */
    fun date(d: LocalDate, skeleton: String): String {
        val loc = locale
        return write(d, patterns.getOrPut("$loc|$skeleton") { DateFormat.getBestDateTimePattern(loc, skeleton) })
    }

    private fun utc(d: LocalDate) = Date(d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())

    // Names standing alone take the language's stand-alone forms (Polish "listopad", not the "listopada" of a date).
    fun weekday(d: LocalDate): String = write(d, "cccc")
    fun shortWeekday(d: LocalDate): String = write(d, "ccc")
    fun month(d: LocalDate): String = write(d, "LLLL")
    fun shortMonth(d: LocalDate): String = write(d, "LLL")

    private val narrowMonths = ConcurrentHashMap<Locale, Array<String>>()
    private val narrowWeekdays = ConcurrentHashMap<Locale, Array<String>>()

    /** A month's initial, over the Year screen's columns: "N" for November ("L" for listopad). */
    fun narrowMonth(m: Month): String = narrowMonths.getOrPut(locale) {
        DateFormatSymbols(ULocale.forLocale(locale)).getMonths(DateFormatSymbols.STANDALONE, DateFormatSymbols.NARROW)
    }[m.value - 1]

    /** A weekday's initial, over the Month screen's grid. */
    fun narrowWeekday(d: DayOfWeek): String = narrowWeekdays.getOrPut(locale) {
        DateFormatSymbols(ULocale.forLocale(locale)).getWeekdays(DateFormatSymbols.STANDALONE, DateFormatSymbols.NARROW)
    }[d.value % 7 + 1] // ICU counts Sunday 1 to Saturday 7

    /** "Saturday, November 8". */
    fun longDate(d: LocalDate): String = date(d, "EEEEMMMMd")
    /** "Friday, December 25, 2027", for a date in another year. */
    fun longDateYear(d: LocalDate): String = date(d, "EEEEMMMMdy")
    /** "November 8". */
    fun monthDay(d: LocalDate): String = date(d, "MMMMd")
    /** "Sat, Nov 8". */
    fun shortDate(d: LocalDate): String = date(d, "EEEMMMd")
    /** "Nov 8". */
    fun shortMonthDay(d: LocalDate): String = date(d, "MMMd")

    /** A run of figures and a dash, spaced by ICU ("8 – 14"): closed up, as the desk has always written it ("8–14"). */
    private val spacedRange = Regex("(\\d)[\\s\\u2009\\u202F]+–[\\s\\u2009\\u202F]+(\\d)")

    /**
     * The days from [from] to [to], short: "Nov 8–14", "Nov 30 – Dec 6" ("8–14 lis", "30 lis–6 gru" in Polish), by the
     * language's own way of writing a span of days. Across a new year, the two days alone ("Dec 29 – Jan 4").
     */
    fun dayRange(from: LocalDate, to: LocalDate): String {
        if (from.year != to.year) return Words.s(R.string.time_date_range, shortMonthDay(from), shortMonthDay(to))
        val f = DateIntervalFormat.getInstance("MMMd", ULocale.forLocale(locale)).apply { timeZone = TimeZone.GMT_ZONE }
        return f.format(DateInterval(utc(from).time, utc(to).time)).replace(spacedRange, "$1–$2")
    }

    /** "Today", "Tomorrow", "Thursday" within the week, then "Sat, Nov 22". */
    fun day(d: LocalDate, today: LocalDate): String {
        val n = ChronoUnit.DAYS.between(today, d)
        return when {
            n == 0L -> Words.s(R.string.time_today)
            n == 1L -> Words.s(R.string.time_tomorrow)
            n == -1L -> Words.s(R.string.time_yesterday)
            n in 2..6 -> weekday(d)
            else -> shortDate(d)
        }
    }

    // ---- Stretches of time ------------------------------------------------------------------------------------------

    /** How long [d] is, short and rounded up to the minute: "5 min", "1 h 20 min", whole hours from three on ("3 h"). */
    fun span(d: Duration): String {
        val m = ((d.toMillis() + 59_999) / 60_000).coerceAtLeast(0).toInt()
        return when {
            m < 60 -> Words.p(R.plurals.time_span_min, m, m)
            m % 60 == 0 || m >= 180 -> ((m + 30) / 60).let { Words.p(R.plurals.time_span_h, it, it) }
            else -> Words.s(R.string.time_span_h_min, m / 60, m % 60)
        }
    }

    /** "in 5 min", "in 1 h 20 min", "in 3 h". */
    fun inTime(d: Duration): String = Words.s(R.string.time_in, span(d))

    /**
     * "1 photo", "3 photos": English only, built in code. Kept for Settings until it moves to plurals; the desk's
     * screens use plurals in strings_art.xml ([Words.p]), as every language counts differently.
     */
    fun plural(n: Long, one: String, many: String = one + "s") = if (n == 1L) "1 $one" else "$n $many"

    /** A temperature with its degree sign, rounded: "52°". */
    fun temp(t: Double): String = "${Math.round(t)}°"

    // ---- The time in words ------------------------------------------------------------------------------------------

    /**
     * One word of the time in words. [hour] words are set in black (the hour itself); [lead] words are the light ones
     * the time opens with ("It's", "just after", "nearly"). The words are separate so the screen can break lines
     * between them.
     */
    data class Word(val text: String, val hour: Boolean = false, val lead: Boolean = false)

    /** The time as people say it in the phone's language, to the nearest five minutes ([TimeWords]). */
    fun words(t: LocalTime): List<Word> = TimeWords.of(Words.language).words(t)
}
