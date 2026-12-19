package app.kompakt.desk.model

import java.time.LocalTime

/**
 * The time in words, for the Words clock: "It's just after twenty to eleven". Each language says the time its own way,
 * so each has its own file (TimeWordsEn.kt, and a translator adds TimeWordsPl.kt, TimeWordsDe.kt…) and a line in [of].
 *
 * What every language's [words] must do:
 *
 * - Say the time as people there naturally say it aloud, not word for word from English. German says "Es ist kurz nach
 *   zwanzig vor elf", "Es ist halb elf" (half to eleven); Polish says the hour as an ordinal, "Jest za dwadzieścia
 *   jedenasta"; French "Il est onze heures moins vingt". Use the twelve-hour way people speak, with the language's own
 *   words for noon and midnight if it has them.
 * - Round to the nearest five minutes, always with [nearest], so every language changes at the same moments. The panel
 *   then only redraws every few minutes: never put the exact minute in the words.
 * - When the time is a minute or two past that five ([Nearest.off] above 0), open with the language's "just after";
 *   when it's a minute or two before ([Nearest.off] below 0), with its "nearly"; on it, with neither. English: "It's just
 *   after twenty to eleven" (10:41, 10:42), "It's nearly quarter to eleven" (10:43, 10:44), "It's twenty to eleven" (10:40).
 * - Mark the opening words ("It's", "just after", "nearly", and the like) [Format.Word.lead]: they're set light, and
 *   they must come first. Mark the word or words naming the hour [Format.Word.hour]: they're set in black. Everything
 *   else (the minutes, "past", "to", "o'clock") is plain.
 * - Give each word as its own entry, so the screen can break lines between them. Words that must never be split
 *   across lines can share one entry ("twenty-five" is one word in English).
 * - Keep it short: the screen sets the words as large as they fit, so fewer words means bigger type.
 */
interface TimeWords {
    fun words(t: LocalTime): List<Format.Word>

    /**
     * [t] rounded to the nearest five minutes: the [hour] (0–23) and [minute] (0, 5 … 55) it rounds to, and how far [t] is
     * from it, [off] minutes (−2 to 2: below 0 is "nearly", above 0 is "just after").
     */
    data class Nearest(val hour: Int, val minute: Int, val off: Int)

    companion object {
        fun nearest(t: LocalTime): Nearest {
            val total = t.hour * 60 + t.minute
            val near = Math.round(total / 5.0).toInt() * 5
            val at = Math.floorMod(near, 24 * 60)
            return Nearest(at / 60, at % 60, total - near)
        }

        /** The way [language] ("en", "pl"…) says the time; English for a language that has none yet. */
        fun of(language: String): TimeWords = when (language) {
            "pl" -> TimeWordsPl
            "de" -> TimeWordsDe
            "fr" -> TimeWordsFr
            "es" -> TimeWordsEs
            "it" -> TimeWordsIt
            "pt" -> TimeWordsPt
            "nl" -> TimeWordsNl
            "cs" -> TimeWordsCs
            else -> TimeWordsEn
        }
    }
}
