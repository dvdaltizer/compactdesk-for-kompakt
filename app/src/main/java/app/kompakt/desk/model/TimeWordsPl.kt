package app.kompakt.desk.model

import java.time.LocalTime

/**
 * Polish: "Jest dziesiąta", "Jest kwadrans po dziesiątej", "Jest wpół do jedenastej", "Jest za dwadzieścia jedenasta",
 * "Jest prawie południe", "Jest już pięć po północy".
 *
 * Grammar:
 * - Polish names the hour with a feminine ordinal ("godzina" is understood): "dziesiąta" is ten o'clock.
 * - On the hour and after "za" (to) the ordinal is in the nominative: "Jest dziesiąta", "za pięć jedenasta".
 * - After "po" (past) it is in the locative, after "wpół do" (half to) in the genitive. For these feminine ordinals the
 *   two cases are spelled the same (-ej), so one list serves both: "pięć po dziesiątej", "wpół do jedenastej".
 * - Half past ten is "wpół do jedenastej", half way to the next hour, as Poles say it.
 * - A quarter is "kwadrans": "kwadrans po dziesiątej", "za kwadrans jedenasta".
 * - Midnight is "północ": "Jest północ", "pięć po północy", "za pięć północ".
 * - Noon is "południe" only on the hour. Around it people say "dwunasta", because "po południu" means "in the
 *   afternoon": "kwadrans po dwunastej", "za pięć dwunasta".
 * - "Just after" is "już" (already) and "nearly" is "prawie": "Jest już za dwadzieścia jedenasta". The literal "tuż po"
 *   would stack two prepositions ("tuż po kwadrans po dziesiątej", "tuż po za dwadzieścia"), while "już" reads
 *   naturally before every form and is the everyday partner of "prawie".
 * - The minutes are always cardinal numbers in the nominative ("pięć", "dwadzieścia pięć"), each word its own entry.
 */
object TimeWordsPl : TimeWords {
    /** The hour as a feminine ordinal in the nominative, on the twelve-hour clock: index 0 is twelve. */
    private val nominative = listOf("dwunasta", "pierwsza", "druga", "trzecia", "czwarta", "piąta", "szósta", "siódma", "ósma",
        "dziewiąta", "dziesiąta", "jedenasta")

    /** The same in the locative (after "po") and the genitive (after "wpół do"), spelled alike for these words. */
    private val oblique = listOf("dwunastej", "pierwszej", "drugiej", "trzeciej", "czwartej", "piątej", "szóstej", "siódmej",
        "ósmej", "dziewiątej", "dziesiątej", "jedenastej")

    /** The minutes past or to the hour. */
    private val minutes = mapOf(5 to listOf("pięć"), 10 to listOf("dziesięć"), 15 to listOf("kwadrans"), 20 to listOf("dwadzieścia"),
        25 to listOf("dwadzieścia", "pięć"))

    override fun words(t: LocalTime): List<Format.Word> {
        val n = TimeWords.nearest(t)
        val lead = when {
            n.off > 0 -> listOf("Jest", "już")
            n.off < 0 -> listOf("Jest", "prawie")
            else -> listOf("Jest")
        }.map { Format.Word(it, lead = true) }
        val h = n.hour
        val m = n.minute
        val next = (h + 1) % 24
        val body: List<Format.Word> = when {
            m == 0 -> listOf(Format.Word(if (h == 0) "północ" else if (h == 12) "południe" else nominative[h % 12], hour = true))
            m < 30 -> plain(minutes.getValue(m)) + Format.Word("po") + Format.Word(if (h == 0) "północy" else oblique[h % 12], hour = true)
            m == 30 -> listOf(Format.Word("wpół"), Format.Word("do"), Format.Word(oblique[next % 12], hour = true))
            else -> listOf(Format.Word("za")) + plain(minutes.getValue(60 - m)) +
                Format.Word(if (next == 0) "północ" else nominative[next % 12], hour = true)
        }
        return lead + body
    }

    private fun plain(words: List<String>): List<Format.Word> = words.map { Format.Word(it) }
}
