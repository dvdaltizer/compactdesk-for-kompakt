package app.kompakt.desk.model

import java.time.LocalTime

/**
 * Italian: "Sono le dieci", "Sono le dieci e un quarto", "Sono le dieci e mezza", "Sono le undici meno venti",
 * "È l’una", "È mezzogiorno", "Sono appena passate le undici meno venti", "Sono quasi le undici meno un quarto".
 *
 * Grammar, in short:
 * - The hours from two to eleven are feminine plural with "le" ("le dieci", short for "le ore dieci"), so the verb is
 *   "Sono". One o'clock is singular, "l’una" (elided, so one entry that never splits), and so are "mezzogiorno" (noon,
 *   masculine) and "mezzanotte" (midnight, feminine), which take no article: the verb is "È".
 * - Up to half past, the minutes follow the hour with "e" ("le dieci e venti"); from :35 on, the next hour comes first
 *   and the minutes are taken away with "meno" ("le undici meno venticinque"), the way people say it aloud.
 *   A quarter is "un quarto", half is "mezza".
 * - "Just after" is "appena passate/passata/passato", agreeing with the hour named ("Sono appena passate le dieci",
 *   "È appena passata l’una", "È appena passato mezzogiorno"). "Nearly" is "quasi" ("Sono quasi le dieci").
 * - The article "le" is plain: only the hour's own word is set in black. "l’una" is black whole, being one word.
 */
object TimeWordsIt : TimeWords {
    /** The hours one to eleven; twelve is always "mezzogiorno" or "mezzanotte". */
    private val numbers = listOf("", "l’una", "due", "tre", "quattro", "cinque", "sei", "sette", "otto", "nove", "dieci", "undici")
    private val minutes = mapOf(
        5 to listOf("cinque"), 10 to listOf("dieci"), 15 to listOf("un", "quarto"),
        20 to listOf("venti"), 25 to listOf("venticinque"), 30 to listOf("mezza"),
    )

    override fun words(t: LocalTime): List<Format.Word> {
        val n = TimeWords.nearest(t)
        val m = n.minute
        // The hour that's named: from :35 on, the coming one ("le undici meno venti" at 10:40).
        val named = Math.floorMod(if (m <= 30) n.hour else n.hour + 1, 24)
        val twelve = named % 12
        val plural = twelve >= 2
        val hourWords = when {
            named == 0 -> listOf(Format.Word("mezzanotte", hour = true))
            named == 12 -> listOf(Format.Word("mezzogiorno", hour = true))
            twelve == 1 -> listOf(Format.Word(numbers[1], hour = true))
            else -> listOf(Format.Word("le"), Format.Word(numbers[twelve], hour = true))
        }
        // "passato" agrees with the hour: feminine plural for "le dieci", feminine for "l’una" and "mezzanotte",
        // masculine for "mezzogiorno".
        val passed = when {
            plural -> "passate"
            named == 12 -> "passato"
            else -> "passata"
        }
        val verb = if (plural) "Sono" else "È"
        val lead = when {
            n.off > 0 -> listOf(verb, "appena", passed)
            n.off < 0 -> listOf(verb, "quasi")
            else -> listOf(verb)
        }.map { Format.Word(it, lead = true) }
        val rest = when {
            m == 0 -> emptyList()
            m <= 30 -> listOf("e") + minutes.getValue(m)
            else -> listOf("meno") + minutes.getValue(60 - m)
        }.map { Format.Word(it) }
        return lead + hourWords + rest
    }
}
