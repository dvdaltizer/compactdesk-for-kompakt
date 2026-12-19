package app.kompakt.desk.model

import java.time.LocalTime

/**
 * Dutch: "Het is tien uur", "Het is kwart over tien", "Het is net na tien over half elf", "Het is bijna kwart voor elf".
 *
 * Dutch counts round the half hour. From twenty past on, the minutes are told against the half hour before the NEXT
 * hour: "tien voor half elf" is 10:20, "half elf" is 10:30, "tien over half elf" is 10:40. So from :20 the hour named is
 * the next one. Only the quarters and the first and last ten minutes are told against a whole hour ("kwart over tien",
 * "kwart voor elf", "vijf voor elf"). "uur" follows the hour only on the hour itself ("tien uur").
 *
 * Midnight has its own word, "middernacht", used on the hour only ("Het is bijna middernacht", "Het is net na
 * middernacht"): at 0:15 people say "kwart over twaalf", not "kwart over middernacht". Noon has no word of its own
 * ("middag" is the whole afternoon), so 12:00 is "twaalf uur" like any other hour.
 *
 * "just after" is "net na", "nearly" is "bijna". "één" keeps its accents, as Dutch writes the number one in a time
 * ("half één").
 */
object TimeWordsNl : TimeWords {
    private val numbers = listOf("twaalf", "één", "twee", "drie", "vier", "vijf", "zes", "zeven", "acht", "negen", "tien", "elf")

    override fun words(t: LocalTime): List<Format.Word> {
        val n = TimeWords.nearest(t)
        val lead = when {
            n.off > 0 -> listOf("Het", "is", "net", "na")
            n.off < 0 -> listOf("Het", "is", "bijna")
            else -> listOf("Het", "is")
        }.map { Format.Word(it, lead = true) }
        val h = n.hour
        val m = n.minute
        fun hour(of: Int) = Format.Word(numbers[of % 12], hour = true)
        fun w(vararg plain: String) = plain.map { Format.Word(it) }
        val body: List<Format.Word> = when (m) {
            0 -> if (h == 0) listOf(Format.Word("middernacht", hour = true)) else listOf(hour(h)) + w("uur")
            5 -> w("vijf", "over") + hour(h)
            10 -> w("tien", "over") + hour(h)
            15 -> w("kwart", "over") + hour(h)
            20 -> w("tien", "voor", "half") + hour(h + 1)
            25 -> w("vijf", "voor", "half") + hour(h + 1)
            30 -> w("half") + hour(h + 1)
            35 -> w("vijf", "over", "half") + hour(h + 1)
            40 -> w("tien", "over", "half") + hour(h + 1)
            45 -> w("kwart", "voor") + hour(h + 1)
            50 -> w("tien", "voor") + hour(h + 1)
            else -> w("vijf", "voor") + hour(h + 1)
        }
        return lead + body
    }
}
