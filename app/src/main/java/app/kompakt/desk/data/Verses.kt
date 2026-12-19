package app.kompakt.desk.data

import android.content.Context
import org.json.JSONObject
import java.time.LocalDate

/** A verse for the day, where it's from (in the Bible's own language), and which Bible it's from. */
data class Verse(val ref: String, val text: String, val translation: String)

/** One of the Bibles the verse can be read in: its short name, its language ("en", "pl"…), its name and licence. */
data class Translation(val abbr: String, val language: String, val name: String, val licence: String)

/**
 * The verse of the day: the same list and the same day as the Bible app's Today (assets/verses.json, made by
 * scripts/verses.py). In English it's the Berean Standard Bible, the King James Version or the World English Bible.
 * In each of the Kompakt's other languages it's one Bible in that language, the same ones the Bible app reads its daily
 * passages in: all public domain but the Polish (Uwspółcześniona Biblia Gdańska, CC BY-ND 4.0, shown word for word
 * with its credit in the licences). Until someone chooses, Desk reads the Bible in the phone's language.
 */
object Verses {
    /** What's saved before anyone chooses: the Bible in the phone's language. */
    const val PHONE = ""

    @Volatile private var all: JSONObject? = null

    private fun load(context: Context): JSONObject = all ?: synchronized(this) {
        all ?: JSONObject(context.assets.open("verses.json").bufferedReader().readText()).also { all = it }
    }

    private fun language(context: Context) = context.resources.configuration.locales[0].language

    /** Every Bible in the file, English first. */
    fun translations(context: Context): List<Translation> = runCatching {
        val a = load(context).getJSONArray("translations")
        List(a.length()) { i -> a.getJSONObject(i).let { Translation(it.getString("abbr"), it.getString("lang"), it.getString("name"), it.getString("licence")) } }
    }.getOrDefault(emptyList())

    /** The Bibles worth offering on a phone in [language]: that language's own first, then the English ones. */
    fun offered(context: Context, language: String = language(context)): List<Translation> {
        val all = translations(context)
        return all.filter { it.language == language && language != "en" } + all.filter { it.language == "en" }
    }

    /** The Bible [chosen] stands for: itself if it's in the file, else the phone's language's own, else the BSB. */
    fun resolve(context: Context, chosen: String, language: String = language(context)): String {
        val all = translations(context)
        if (chosen != PHONE && all.any { it.abbr == chosen }) return chosen
        return all.firstOrNull { it.language == language && language != "en" }?.abbr ?: "BSB"
    }

    fun of(context: Context, date: LocalDate, chosen: String, language: String = language(context)): Verse? = runCatching {
        val o = load(context)
        val t = resolve(context, chosen, language)
        val refs = o.optJSONArray("refs_$t") ?: o.getJSONArray("refs")
        val i = (date.dayOfYear - 1) % refs.length()
        Verse(refs.getString(i), o.getJSONArray(t).getString(i), t)
    }.getOrNull()
}
