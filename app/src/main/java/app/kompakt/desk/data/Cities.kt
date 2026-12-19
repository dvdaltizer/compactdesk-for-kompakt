package app.kompakt.desk.data

import android.icu.text.TimeZoneNames
import android.icu.util.ULocale
import app.kompakt.desk.model.City
import java.text.Collator
import java.text.Normalizer
import java.time.ZoneId
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * A city the world clocks can show, with its country for telling namesakes apart (from Clock's list). [name] is its
 * English name, the one saved in Settings; [label] is the name to show, in the phone's language where Android knows it
 * ("Londyn" in Polish), else the English one.
 */
data class CityChoice(val name: String, val zone: String, val country: String = "", val label: String = name)

/** Every city the world clocks can add: one for each of the phone's time zones, and well-known cities that share one. */
object Cities {
    private val regions = setOf("Africa", "America", "Antarctica", "Asia", "Atlantic", "Australia", "Europe", "Indian", "Pacific")

    /** Big cities whose zone is named after a neighbour (Nashville keeps Chicago's time). */
    private val extra = listOf(
        "Atlanta" to "America/New_York", "Austin" to "America/Chicago", "Baltimore" to "America/New_York",
        "Boston" to "America/New_York", "Charlotte" to "America/New_York", "Cleveland" to "America/New_York",
        "Dallas" to "America/Chicago", "Houston" to "America/Chicago", "Kansas City" to "America/Chicago",
        "Las Vegas" to "America/Los_Angeles", "Memphis" to "America/Chicago", "Miami" to "America/New_York",
        "Minneapolis" to "America/Chicago", "Nashville" to "America/Chicago", "New Orleans" to "America/Chicago",
        "Orlando" to "America/New_York", "Philadelphia" to "America/New_York", "Pittsburgh" to "America/New_York",
        "Portland" to "America/Los_Angeles", "Salt Lake City" to "America/Denver", "San Antonio" to "America/Chicago",
        "San Diego" to "America/Los_Angeles", "San Francisco" to "America/Los_Angeles", "Seattle" to "America/Los_Angeles",
        "St. Louis" to "America/Chicago", "Washington, D.C." to "America/New_York", "Ottawa" to "America/Toronto",
        "Quebec City" to "America/Toronto", "Calgary" to "America/Edmonton", "Rio de Janeiro" to "America/Sao_Paulo",
        "Brasília" to "America/Sao_Paulo", "Guadalajara" to "America/Mexico_City", "Barcelona" to "Europe/Madrid",
        "Edinburgh" to "Europe/London", "Manchester" to "Europe/London", "Birmingham" to "Europe/London",
        "Munich" to "Europe/Berlin", "Frankfurt" to "Europe/Berlin", "Hamburg" to "Europe/Berlin",
        "Milan" to "Europe/Rome", "Florence" to "Europe/Rome", "Venice" to "Europe/Rome", "Naples" to "Europe/Rome",
        "Geneva" to "Europe/Zurich", "Kraków" to "Europe/Warsaw", "Gdańsk" to "Europe/Warsaw",
        "St. Petersburg" to "Europe/Moscow", "Porto" to "Europe/Lisbon", "Nice" to "Europe/Paris",
        "Lyon" to "Europe/Paris", "Marseille" to "Europe/Paris", "Rotterdam" to "Europe/Amsterdam",
        "Antwerp" to "Europe/Brussels", "Cape Town" to "Africa/Johannesburg", "Abu Dhabi" to "Asia/Dubai",
        "Doha" to "Asia/Qatar", "Mumbai" to "Asia/Kolkata", "New Delhi" to "Asia/Kolkata", "Bengaluru" to "Asia/Kolkata",
        "Chennai" to "Asia/Kolkata", "Beijing" to "Asia/Shanghai", "Shenzhen" to "Asia/Shanghai",
        "Guangzhou" to "Asia/Shanghai", "Osaka" to "Asia/Tokyo", "Kyoto" to "Asia/Tokyo", "Busan" to "Asia/Seoul",
        "Hanoi" to "Asia/Bangkok", "Canberra" to "Australia/Sydney", "Gold Coast" to "Australia/Brisbane",
        "Wellington" to "Pacific/Auckland", "Jerusalem" to "Asia/Jerusalem", "Mecca" to "Asia/Riyadh",
    )

    /** Old names that are regions, not places people would look for. */
    private val notCities = setOf("America/Argentina/ComodRivadavia", "Australia/North", "Australia/South", "Australia/West",
        "Australia/Yancowinna", "America/Knox_IN", "Antarctica/South_Pole")

    /** The list for the phone's language, built again if the language changes while the app runs. */
    @Volatile private var built: Pair<Locale, List<CityChoice>>? = null

    val all: List<CityChoice>
        get() {
            val loc = Locale.getDefault()
            built?.takeIf { it.first == loc }?.let { return it.second }
            return build(loc).also { built = loc to it }
        }

    /** Cities whose English name or shown name (or country) starts with [text], or has a word that does. */
    fun search(text: String): List<CityChoice> {
        val q = text.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) return all
        fun names(c: CityChoice) = listOf(c.name, c.label).map { it.lowercase(Locale.ROOT) }.distinct()
        val starts = all.filter { c -> names(c).any { it.startsWith(q) } }
        val words = all.filter { c -> c !in starts && names(c).any { n -> n.split(' ', '-').any { it.startsWith(q) } } }
        val country = all.filter { c -> c !in starts && c !in words && c.country.lowercase(Locale.ROOT).startsWith(q) }
        return starts + words + country
    }

    /** The name to show for a saved world clock, in the phone's language: Settings' rows and the World clocks screen. */
    fun shown(city: City): String = shown(city.name, city.zone)

    private val shownNames = ConcurrentHashMap<String, String>()

    /**
     * How [name] (an English name, as saved) in [zone] is shown in the phone's language. A city that is its zone's own
     * city (London for Europe/London) takes Android's name for it in that language ("Londyn"); any other city keeps its
     * name (Nashville, in Chicago's zone). In English the saved name is shown as it is.
     */
    fun shown(name: String, zone: String): String {
        val loc = Locale.getDefault()
        return shownNames.getOrPut("$loc|$zone|$name") {
            val english = exemplar(ULocale.ENGLISH, zone)
            val local = exemplar(ULocale.forLocale(loc), zone)
            if (english == null || local == null || local == english || key(english) != key(name)) name else local
        }
    }

    private fun exemplar(locale: ULocale, zone: String): String? =
        runCatching { TimeZoneNames.getInstance(locale).getExemplarLocationName(zone) }.getOrNull()?.takeIf { it.isNotBlank() }

    /** A name boiled down for comparing: no accents, no stops or apostrophes, lower case ("St. John’s" is "st johns"). */
    private fun key(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")
        .lowercase(Locale.ROOT).replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()

    private fun build(loc: Locale): List<CityChoice> {
        val known = ZoneId.getAvailableZoneIds()
        val fromZones = known.filter { id -> id.substringBefore('/') in regions && '/' in id && id !in notCities && !id.substringAfterLast('/').all { it.isUpperCase() } }
            .map { id -> CityChoice(id.substringAfterLast('/').replace('_', ' ').replace("St ", "St. "), id, country(id)) }
            // Old names of the same place (Asia/Calcutta beside Asia/Kolkata) would list a city twice.
            .distinctBy { it.name to it.country }
        val extras = extra.filter { it.second in known }.map { (name, zone) -> CityChoice(name, zone, country(zone)) }
        val cities = (fromZones + extras).distinctBy { it.name to it.country }.map { it.copy(label = shown(it.name, it.zone)) }
        // In order of the names shown, as the language sorts them; English as it always has been.
        return if (loc.language == "en") cities.sortedBy { it.name.lowercase(Locale.ROOT) }
        else Collator.getInstance(loc).let { col -> cities.sortedWith { a, b -> col.compare(a.label, b.label) } }
    }

    /** The zone's country in the phone's language ("Wielka Brytania" in Polish). */
    private fun country(zone: String): String = runCatching {
        val region = android.icu.util.TimeZone.getRegion(zone)
        if (region == "001" || region.isNullOrEmpty()) "" else Locale("", region).displayCountry
    }.getOrDefault("")
}
