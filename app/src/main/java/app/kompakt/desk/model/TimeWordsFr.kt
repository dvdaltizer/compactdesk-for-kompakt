package app.kompakt.desk.model

import java.time.LocalTime

/**
 * French: "Il est dix heures", "Il est dix heures et quart", "Il est un peu plus de onze heures moins vingt",
 * "Il est presque onze heures moins le quart", "Il est midi et demi".
 *
 * Grammar:
 * - The hour always comes first and the minutes after it: "dix heures cinq", "dix heures vingt-cinq". Past the half
 *   hour, French names the next hour and counts back from it with "moins" (minus): "onze heures moins vingt", and the
 *   quarter to is "moins le quart" (with "le"), while the quarter past is "et quart" (without).
 * - "Heure" is feminine, so one o'clock is "une heure", with "heure" singular. Every other hour takes "heures". The
 *   number and "heure(s)" together are the hour's name in French ("onze heures" is the English "eleven"), and "heures"
 *   comes with every time, not only on the hour like "o'clock", so both words are marked [Format.Word.hour].
 * - Noon and midnight are "midi" and "minuit", with no "heures". They're masculine, so their half is "et demi", while
 *   every other hour's is "et demie", agreeing with "heure".
 * - "Just after" is "un peu plus de" (a little more than), "nearly" is "presque". Before "une", "de" elides to "d’"
 *   ("un peu plus d’une heure"), and since "d’" can't stand alone on a line it joins the hour's word in one entry,
 *   "d’une", set with the hour. Every other hour word begins with a consonant or is "onze" or "huit", which never elide.
 */
object TimeWordsFr : TimeWords {
    // Index 0 is never said: 0 and 12 are "minuit" and "midi".
    private val numbers = listOf("douze", "une", "deux", "trois", "quatre", "cinq", "six", "sept", "huit", "neuf", "dix", "onze")
    private val minutes = mapOf(5 to "cinq", 10 to "dix", 20 to "vingt", 25 to "vingt-cinq")

    override fun words(t: LocalTime): List<Format.Word> {
        val n = TimeWords.nearest(t)
        val m = n.minute
        // Past the half hour the next hour is named, and the minutes are counted back from it.
        val h = (if (m > 30) n.hour + 1 else n.hour) % 24
        val noonOrMidnight = h == 0 || h == 12
        // "un peu plus de" + "une heure" is said "un peu plus d’une heure".
        val elide = n.off > 0 && h % 12 == 1
        val hour = when (h) {
            0 -> listOf("minuit")
            12 -> listOf("midi")
            else -> listOf(if (elide) "d’une" else numbers[h % 12], if (h % 12 == 1) "heure" else "heures")
        }
        val lead = when {
            elide -> listOf("Il", "est", "un", "peu", "plus")
            n.off > 0 -> listOf("Il", "est", "un", "peu", "plus", "de")
            n.off < 0 -> listOf("Il", "est", "presque")
            else -> listOf("Il", "est")
        }
        val after = when {
            m == 0 -> emptyList<String>()
            m == 15 -> listOf("et", "quart")
            m == 30 -> listOf("et", if (noonOrMidnight) "demi" else "demie")
            m < 30 -> listOf(minutes.getValue(m))
            m == 45 -> listOf("moins", "le", "quart")
            else -> listOf("moins", minutes.getValue(60 - m))
        }
        return lead.map { Format.Word(it, lead = true) } + hour.map { Format.Word(it, hour = true) } + after.map { Format.Word(it) }
    }
}
