package app.kompakt.desk.model

import java.time.LocalTime

/** English: "It's just after twenty to eleven", "It's nearly noon", "It's half past three", "It's three o'clock". */
object TimeWordsEn : TimeWords {
    private val numbers = listOf("twelve", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven")
    private val minutes = mapOf(5 to "five", 10 to "ten", 15 to "quarter", 20 to "twenty", 25 to "twenty-five", 30 to "half")

    override fun words(t: LocalTime): List<Format.Word> {
        val n = TimeWords.nearest(t)
        val lead = when {
            n.off > 0 -> listOf("It's", "just", "after")
            n.off < 0 -> listOf("It's", "nearly")
            else -> listOf("It's")
        }.map { Format.Word(it, lead = true) }
        val h = n.hour
        val m = n.minute
        fun name(hour: Int): String = when (hour % 24) { 0 -> "midnight"; 12 -> "noon"; else -> numbers[hour % 12] }
        val body: List<Format.Word> = when {
            m == 0 -> name(h).let { if (it == "midnight" || it == "noon") listOf(Format.Word(it, true)) else listOf(Format.Word(it, true), Format.Word("o'clock")) }
            m <= 30 -> listOf(Format.Word(minutes.getValue(m)), Format.Word("past"), Format.Word(name(h), true))
            else -> listOf(Format.Word(minutes.getValue(60 - m)), Format.Word("to"), Format.Word(name(h + 1), true))
        }
        return lead + body
    }
}
