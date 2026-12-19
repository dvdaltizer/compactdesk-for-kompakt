package app.kompakt.desk.model

import java.time.LocalTime

/**
 * Spanish, as it's said aloud in Spain on the twelve-hour clock: "Son las diez y cuarto", "Son las once menos veinte",
 * "Es la una", "Son casi las once", "Son pasadas las diez", "Es mediodía", "Es medianoche".
 *
 * Grammar:
 * - The verb and article agree with the hour: "la una" is singular ("Es la una"), every other hour plural ("Son las
 *   dos"). Noon and midnight take no article on their own ("Es mediodía", "Es medianoche").
 * - Up to half past, the minutes follow the hour just struck with "y" ("las diez y cuarto"). After half past, Spain
 *   names the coming hour and takes the minutes off with "menos" ("las once menos veinte" at 10:40).
 * - "Mediodía" and "medianoche" are used only for the hour itself: 12:15 is "las doce y cuarto", 11:45 "las doce menos
 *   cuarto", never "mediodía y cuarto".
 * - "Nearly" is "casi", between the verb and the article: "Son casi las once", "Es casi la una", "Es casi mediodía".
 * - "Just after" is "pasadas", which agrees with the hour too: "Son pasadas las diez", "Es pasada la una", "Es pasada la
 *   medianoche", and with the masculine noon, "Es pasado el mediodía".
 * - The verb, "casi" or "pasada(s)" and the article are the light opening words (the "It's"), so they're all marked
 *   lead and always come first. The hour word is the only one marked hour.
 */
object TimeWordsEs : TimeWords {
    private val numbers = listOf("doce", "una", "dos", "tres", "cuatro", "cinco", "seis", "siete", "ocho", "nueve", "diez", "once")
    private val minutes = mapOf(5 to "cinco", 10 to "diez", 15 to "cuarto", 20 to "veinte", 25 to "veinticinco", 30 to "media")

    override fun words(t: LocalTime): List<Format.Word> {
        val n = TimeWords.nearest(t)
        val m = n.minute
        // The hour named: the one just struck up to half past, the coming one after it ("las once menos veinte").
        val h = (if (m <= 30) n.hour else n.hour + 1) % 24
        val noon = m == 0 && h == 12
        val midnight = m == 0 && h == 0
        val hourWord = when {
            noon -> "mediodía"
            midnight -> "medianoche"
            else -> numbers[h % 12]
        }
        val lead = when {
            noon -> when {
                n.off > 0 -> listOf("Es", "pasado", "el")
                n.off < 0 -> listOf("Es", "casi")
                else -> listOf("Es")
            }
            midnight -> when {
                n.off > 0 -> listOf("Es", "pasada", "la")
                n.off < 0 -> listOf("Es", "casi")
                else -> listOf("Es")
            }
            h % 12 == 1 -> when {
                n.off > 0 -> listOf("Es", "pasada", "la")
                n.off < 0 -> listOf("Es", "casi", "la")
                else -> listOf("Es", "la")
            }
            else -> when {
                n.off > 0 -> listOf("Son", "pasadas", "las")
                n.off < 0 -> listOf("Son", "casi", "las")
                else -> listOf("Son", "las")
            }
        }.map { Format.Word(it, lead = true) }
        val body = when {
            m == 0 -> listOf(Format.Word(hourWord, hour = true))
            m <= 30 -> listOf(Format.Word(hourWord, hour = true), Format.Word("y"), Format.Word(minutes.getValue(m)))
            else -> listOf(Format.Word(hourWord, hour = true), Format.Word("menos"), Format.Word(minutes.getValue(60 - m)))
        }
        return lead + body
    }
}
