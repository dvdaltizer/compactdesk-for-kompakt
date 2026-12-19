package app.kompakt.desk.model

import java.time.LocalTime

/**
 * Czech: "Je deset hodin", "Je pět minut po desáté", "Je čtvrt na jedenáct", "Je půl jedenácté",
 * "Je tři čtvrtě na jedenáct", "Je za pět minut jedenáct", "Je poledne", "Je skoro půlnoc",
 * "Právě bylo deset minut po půl jedenácté".
 *
 * How Czech says the time aloud, twelve-hour:
 * - The quarters count toward the coming hour: "čtvrt na jedenáct" (10:15), "půl jedenácté" (10:30, half of the
 *   eleventh), "tři čtvrtě na jedenáct" (10:45).
 * - Five and ten minutes are said from the nearest whole or half hour, the way people say it: "pět minut po desáté"
 *   (10:05), "deset minut po desáté" (10:10), "za deset minut půl jedenácté" (10:20), "za pět minut půl jedenácté"
 *   (10:25), "pět minut po půl jedenácté" (10:35), "deset minut po půl jedenácté" (10:40), "za deset minut jedenáct"
 *   (10:50), "za pět minut jedenáct" (10:55). "za" (in) points forward to the hour, "po" (after) back to it.
 * - Noon and midnight have their own words: "poledne" and "půlnoc", "pět minut po poledni", "za pět minut půlnoc".
 *   The quarters still name the number ("čtvrt na dvanáct", "půl jedné"), as people say them.
 * - "Just after" is "Právě bylo" (it has just been), the past tense of "Je", as Czech radio gives the time.
 *   "Nearly" is "Je skoro" (it's almost). Czech's own "krátce po" (shortly after) can't be used: "po" would change
 *   the case of the words after it ("po pěti minutách po desáté").
 * - The verb agrees with the whole hour: "Je jedna hodina", "Jsou dvě hodiny" (two to four), "Je pět hodin".
 *   In the past "Právě byla jedna hodina", "Právě byly dvě hodiny", "Právě bylo pět hodin", "Právě byla půlnoc"
 *   (půlnoc is feminine), "Právě bylo poledne". Every other time takes "Je" and "bylo".
 */
object TimeWordsCs : TimeWords {
    /** The hour as a plain number, after "Je" and "za … minut": "Je deset hodin", "za pět minut jedenáct". 0 is twelve. */
    private val cardinal = listOf("dvanáct", "jedna", "dvě", "tři", "čtyři", "pět", "šest", "sedm", "osm", "devět", "deset", "jedenáct")

    /** After "čtvrt na" and "tři čtvrtě na" the hour is in the accusative: only one changes, "čtvrt na jednu". */
    private val accusative = cardinal.mapIndexed { i, s -> if (i == 1) "jednu" else s }

    /**
     * After "půl" (genitive) and "po" (locative) the hour is a feminine ordinal, the same in both cases: "půl jedenácté",
     * "pět minut po desáté". One is "jedné" (of "jedna"), not "první": "půl jedné", "po jedné".
     */
    private val ordinal = listOf("dvanácté", "jedné", "druhé", "třetí", "čtvrté", "páté", "šesté", "sedmé", "osmé", "deváté", "desáté", "jedenácté")

    private val minutes = mapOf(5 to "pět", 10 to "deset")

    /** How the verb agrees with what the sentence says it is. */
    private enum class Kind { Neuter, Feminine, Plural }

    override fun words(t: LocalTime): List<Format.Word> {
        val n = TimeWords.nearest(t)
        val h = n.hour
        val m = n.minute
        val next = (h + 1) % 24
        fun hour(text: String) = Format.Word(text, hour = true)
        fun plain(vararg text: String) = text.map { Format.Word(it) }
        // The hour just gone, after "po": "po desáté", "po poledni", "po půlnoci".
        fun after(at: Int) = hour(when (at) { 0 -> "půlnoci"; 12 -> "poledni"; else -> ordinal[at % 12] })
        // The hour to come, after "za … minut": "za pět minut jedenáct", "za pět minut poledne".
        fun before(at: Int) = hour(when (at) { 0 -> "půlnoc"; 12 -> "poledne"; else -> cardinal[at % 12] })

        var kind = Kind.Neuter
        val body: List<Format.Word> = when (m) {
            0 -> when (h) {
                0 -> { kind = Kind.Feminine; listOf(hour("půlnoc")) }
                12 -> listOf(hour("poledne"))
                else -> {
                    val number = h % 12
                    kind = when (number) { 1 -> Kind.Feminine; 2, 3, 4 -> Kind.Plural; else -> Kind.Neuter }
                    // "hodina" agrees with the number as nouns do in Czech: 1 hodina, 2 to 4 hodiny, 5 and more hodin.
                    listOf(hour(cardinal[number])) + plain(when (kind) { Kind.Feminine -> "hodina"; Kind.Plural -> "hodiny"; else -> "hodin" })
                }
            }
            5, 10 -> plain(minutes.getValue(m), "minut", "po") + after(h)
            15 -> plain("čtvrt", "na") + hour(accusative[next % 12])
            20, 25 -> plain("za", minutes.getValue(30 - m), "minut", "půl") + hour(ordinal[next % 12])
            30 -> plain("půl") + hour(ordinal[next % 12])
            35, 40 -> plain(minutes.getValue(m - 30), "minut", "po", "půl") + hour(ordinal[next % 12])
            45 -> plain("tři", "čtvrtě", "na") + hour(accusative[next % 12])
            else -> plain("za", minutes.getValue(60 - m), "minut") + before(next)
        }

        val now = if (kind == Kind.Plural) "Jsou" else "Je"
        val was = when (kind) { Kind.Feminine -> "byla"; Kind.Plural -> "byly"; Kind.Neuter -> "bylo" }
        val lead = when {
            n.off > 0 -> listOf("Právě", was)
            n.off < 0 -> listOf(now, "skoro")
            else -> listOf(now)
        }.map { Format.Word(it, lead = true) }
        return lead + body
    }
}
