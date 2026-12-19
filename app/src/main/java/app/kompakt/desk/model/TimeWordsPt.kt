package app.kompakt.desk.model

import java.time.LocalTime

/**
 * European Portuguese (Portugal): "São dez horas", "São dez e um quarto", "São dez e meia", "São onze menos vinte",
 * "É uma hora", "É meio-dia", "É meia-noite e meia", "São quase onze menos um quarto", "Passa pouco das onze menos vinte".
 *
 * Grammar choices:
 * - Hours are feminine ("as horas"): "uma", "duas". Noon and midnight have their own words, "meio-dia" and "meia-noite",
 *   and half past either is "e meia" (meia hora), so "meio-dia e meia".
 * - Past the half hour Portugal says either "vinte para as onze" or "onze menos vinte". This uses "menos", because the
 *   hour then always comes first and the "just after" opening ("Passa pouco das …") reads naturally before it:
 *   "Passa pouco das onze menos vinte". "Passa pouco das vinte para as onze" doesn't.
 * - The verb agrees with the hour it names: "É" for one o'clock, noon and midnight (singular), "São" for the rest.
 *   "Quase" (nearly) follows the verb: "São quase dez horas", "É quase meio-dia".
 * - "Just after" is "Passa pouco de", contracted with the hour's article: "das dez", "da uma", "do meio-dia",
 *   "da meia-noite". After it the hour stands alone, as said aloud ("Passa pouco das dez", not "… das dez horas").
 * - "Horas" (o'clock) is said on the hour, "hora" after "uma": "São dez horas", "É uma hora".
 * - "Vinte e cinco" is one number and is kept in one entry, so a line never breaks inside it
 *   ("São dez e vinte / e cinco" would read as ten twenty).
 */
object TimeWordsPt : TimeWords {
    private val numbers = listOf("doze", "uma", "duas", "três", "quatro", "cinco", "seis", "sete", "oito", "nove", "dez", "onze")
    private val minutes = mapOf(5 to listOf("cinco"), 10 to listOf("dez"), 15 to listOf("um", "quarto"), 20 to listOf("vinte"),
        25 to listOf("vinte e cinco"), 30 to listOf("meia"))

    private fun name(hour: Int): String = when (hour % 24) { 0 -> "meia-noite"; 12 -> "meio-dia"; else -> numbers[hour % 12] }

    /** "É" for a singular hour (one, noon, midnight), "São" for the plural ones. */
    private fun verb(hour: Int): String = if (hour % 12 == 1 || hour % 12 == 0) "É" else "São"

    /** "de" contracted with the hour's article: "das dez", "da uma", "do meio-dia", "da meia-noite". */
    private fun of(hour: Int): String = when {
        hour % 24 == 12 -> "do"
        hour % 24 == 0 || hour % 12 == 1 -> "da"
        else -> "das"
    }

    override fun words(t: LocalTime): List<Format.Word> {
        val n = TimeWords.nearest(t)
        val m = n.minute
        // The hour named first: this one up to half past, the next one after ("onze menos vinte").
        val h = if (m <= 30) n.hour else (n.hour + 1) % 24
        val lead = when {
            n.off > 0 -> listOf("Passa", "pouco", of(h))
            n.off < 0 -> listOf(verb(h), "quase")
            else -> listOf(verb(h))
        }.map { Format.Word(it, lead = true) }
        val hourWord = Format.Word(name(h), hour = true)
        val body: List<Format.Word> = when {
            // Noon and midnight need no "horas", nor does an hour after "Passa pouco das".
            m == 0 -> if (h % 12 == 0 || n.off > 0) listOf(hourWord) else listOf(hourWord, Format.Word(if (h % 12 == 1) "hora" else "horas"))
            m <= 30 -> listOf(hourWord, Format.Word("e")) + minutes.getValue(m).map { Format.Word(it) }
            else -> listOf(hourWord, Format.Word("menos")) + minutes.getValue(60 - m).map { Format.Word(it) }
        }
        return lead + body
    }
}
