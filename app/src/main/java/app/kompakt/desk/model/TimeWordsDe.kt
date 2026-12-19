package app.kompakt.desk.model

import java.time.LocalTime

/**
 * German: "Es ist zehn Uhr", "Es ist Viertel nach zehn", "Es ist halb elf", "Es ist kurz nach zwanzig vor elf",
 * "Es ist gleich Mitternacht".
 *
 * Grammar choices, picked so they're understood the same way in Germany, Austria and Switzerland:
 * - Quarters are "Viertel nach zehn" and "Viertel vor elf", never the regional "viertel elf" and "dreiviertel elf".
 * - :20 is "zwanzig nach" and :40 "zwanzig vor", never the regional "zehn vor halb" and "zehn nach halb".
 * - A half hour is named after the hour it leads to, as in all German: 10:30 is "halb elf". So :25 is "fünf vor halb
 *   elf" and :35 "fünf nach halb elf", the forms used everywhere.
 * - On the hour the number takes "Uhr", and one is then "ein" ("Es ist ein Uhr"). Everywhere else it's "eins"
 *   ("Viertel nach eins", "halb eins", "fünf vor eins").
 * - "Mittag" and "Mitternacht" only on the hour itself ("Es ist Mittag", "Es ist kurz nach Mitternacht"). Before or
 *   after it the hour is "zwölf", as people say it: "Viertel nach zwölf", "halb zwölf", "fünf vor zwölf". German has no
 *   "halb Mitternacht".
 * - "just after" is "kurz nach". "nearly" is "gleich" ("Es ist gleich halb elf"): "kurz vor" would put two "vor" side
 *   by side ("kurz vor fünf vor elf").
 * - "Viertel", "Mittag" and "Mitternacht" are nouns, so they're capitalised.
 */
object TimeWordsDe : TimeWords {
    private val numbers = listOf("zwölf", "eins", "zwei", "drei", "vier", "fünf", "sechs", "sieben", "acht", "neun", "zehn", "elf")
    private val minutes = mapOf(5 to "fünf", 10 to "zehn", 15 to "Viertel", 20 to "zwanzig")

    override fun words(t: LocalTime): List<Format.Word> {
        val n = TimeWords.nearest(t)
        val lead = when {
            n.off > 0 -> listOf("Es", "ist", "kurz", "nach")
            n.off < 0 -> listOf("Es", "ist", "gleich")
            else -> listOf("Es", "ist")
        }.map { Format.Word(it, lead = true) }
        val h = n.hour
        val m = n.minute
        fun hour(x: Int) = Format.Word(numbers[x % 12], hour = true)
        fun plain(vararg w: String) = w.map { Format.Word(it) }
        val body: List<Format.Word> = when (m) {
            0 -> when (h) {
                0 -> listOf(Format.Word("Mitternacht", hour = true))
                12 -> listOf(Format.Word("Mittag", hour = true))
                // "ein Uhr", not "eins Uhr".
                else -> listOf(Format.Word(if (h % 12 == 1) "ein" else numbers[h % 12], hour = true), Format.Word("Uhr"))
            }
            5, 10, 15, 20 -> plain(minutes.getValue(m), "nach") + hour(h)
            25 -> plain("fünf", "vor", "halb") + hour(h + 1)
            30 -> plain("halb") + hour(h + 1)
            35 -> plain("fünf", "nach", "halb") + hour(h + 1)
            else -> plain(minutes.getValue(60 - m), "vor") + hour(h + 1)
        }
        return lead + body
    }
}
