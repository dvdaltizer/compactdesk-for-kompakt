package app.kompakt.desk.model

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.ZoneId
import java.util.Locale

/** A place in the world clocks: the name people know it by, and the time zone it keeps. */
data class City(val name: String, val zone: String)

/** Where the weather and the sun's times are for: a town looked up by name, or where the phone was. */
data class Place(val name: String, val detail: String, val lat: Double, val lon: Double)

data class Settings(
    /** The screens that are on, by [Face.id]; they show in [Face]'s order. */
    val on: Set<String> = Face.entries.map { it.id }.toSet(),
    /** The screen showing, by [Face.id]. */
    val current: String = Face.Glance.id,
    /**
     * Which way up the desk stands, as a quarter turn of the picture: 0 upright, 3 on its side with the cord on the left,
     * 1 on its side with the cord on the right, 2 upside down. Set by hand: the Kompakt's tilt sensor can't be trusted
     * on a magnetic holder (it reads a quarter turn off), so Desk no longer turns by itself.
     */
    val turn: Int = 0,
    /** Minutes between screens changing by themselves; 0 = they don't. */
    val cycle: Int = 0,
    /** [ALWAYS], or [CHARGING]: the screen is kept on only while the phone charges. */
    val stayOn: Int = ALWAYS,
    val place: Place? = null,
    val fahrenheit: Boolean = defaultFahrenheit(),
    /** Calendars left off the desk (Desk's own choice; CompactCalendar and Mudita's Calendar aren't changed). */
    val hidden: Set<Long> = emptySet(),
    val cities: List<City> = defaultCities(),
    /** What the countdown counts to; "" is Christmas (with no date set) in the phone's language. */
    val countdownName: String = "",
    /** "2026-12-25", or "" for the next Christmas. */
    val countdownDate: String = "",
    /** A photo folder (MediaStore bucket), or "" for every photo on the phone. */
    val photoFolder: String = "",
    val photoFolderName: String = "",
    /** Minutes each photo stays. */
    val photoEvery: Int = 60,
    /** Fill the screen (cropping the edges), or show the whole photo with white round it. */
    val photoFill: Boolean = true,
    /** The time and date in a strip under the photo. */
    val photoTime: Boolean = true,
    /** The Bible the verse is read in ("BSB", "LUT"…), or "" for the one in the phone's language (see [app.kompakt.desk.data.Verses]). */
    val translation: String = "",
    /** The working day, minutes from midnight, and how long each block is. */
    val workStart: Int = 9 * 60,
    val workEnd: Int = 17 * 60,
    val workBlock: Int = 60,
    /** Work day shows one task at a time, full screen, instead of the whole day in blocks. */
    val workFocus: Boolean = false,
    /**
     * The light while the phone is plugged in, 0 (off) to 100; -1 leaves it to the phone. Set from Slow Pixels for Mac,
     * which uses the desk as what the Kompakt shows while it's plugged in (the user's ask, 2026-11-28).
     */
    val pluggedLight: Int = -1,
    /** Every screen this phone has heard of; a screen added in an update starts out on. */
    val known: Set<String> = Face.entries.map { it.id }.toSet(),
) {
    val faces: List<Face> get() = Face.entries.filter { it.id in on }
    val currentFace: Face get() = Face.of(current)?.takeIf { it.id in on } ?: faces.firstOrNull() ?: Face.Glance

    companion object {
        const val ALWAYS = 0
        const val CHARGING = 1

        /** Fahrenheit where people use it (the US and a few others); Celsius elsewhere. */
        fun defaultFahrenheit(locale: Locale = Locale.getDefault()) = locale.country in setOf("US", "LR", "MM", "BS", "BZ", "KY", "PW")

        /** Here, then three places most people know the time of. */
        fun defaultCities(): List<City> {
            val here = ZoneId.systemDefault().id
            val name = here.substringAfterLast('/').replace('_', ' ')
            return listOf(City(name, here), City("New York", "America/New_York"), City("London", "Europe/London"), City("Tokyo", "Asia/Tokyo"))
                .distinctBy { it.zone }.take(4)
        }
    }
}

/** Desk's settings, kept in the app's own preferences; [values] tells the desk and Settings when they change. */
class Prefs(context: Context) {
    private val p = context.getSharedPreferences("settings", Context.MODE_PRIVATE)
    private val flow = MutableStateFlow(read())
    val values: StateFlow<Settings> = flow.asStateFlow()
    val now: Settings get() = flow.value

    private fun read(): Settings {
        val d = Settings()
        val known = p.getStringSet("known", null)?.toSet() ?: if (p.contains("on")) Face.entries.filter { it != Face.Workday }.map { it.id }.toSet() else d.known
        val fresh = Face.entries.map { it.id }.filter { it !in known }.toSet()
        return Settings(
            on = (p.getStringSet("on", null)?.toSet() ?: d.on) + fresh,
            current = p.getString("current", d.current) ?: d.current,
            // Up to 1.1.4 Turning could be Automatic (-1); it becomes the way the desk last stood.
            turn = p.getInt("turn", d.turn).let { if (it in 0..3) it else p.getInt("lastTurn", 0).coerceIn(0, 3) },
            cycle = p.getInt("cycle", d.cycle),
            stayOn = p.getInt("stayOn", d.stayOn),
            place = p.getString("place", null)?.let { runCatching { JSONObject(it) }.getOrNull() }?.let {
                Place(it.optString("name"), it.optString("detail"), it.optDouble("lat"), it.optDouble("lon"))
            },
            fahrenheit = p.getBoolean("fahrenheit", d.fahrenheit),
            hidden = p.getStringSet("hidden", emptySet())!!.mapNotNull { it.toLongOrNull() }.toSet(),
            cities = p.getString("cities", null)?.let { runCatching { JSONArray(it) }.getOrNull() }?.let { a ->
                (0 until a.length()).map { i -> a.getJSONObject(i).let { City(it.getString("name"), it.getString("zone")) } }
            } ?: d.cities,
            // Up to 1.2.0 the name started out as the English "Christmas": with no date of its own that's the default,
            // shown in the phone's language from 1.3.0.
            countdownName = (p.getString("countdownName", d.countdownName) ?: d.countdownName).let {
                if (it == "Christmas" && p.getString("countdownDate", "").isNullOrEmpty()) "" else it
            },
            countdownDate = p.getString("countdownDate", d.countdownDate) ?: d.countdownDate,
            photoFolder = p.getString("photoFolder", d.photoFolder) ?: d.photoFolder,
            photoFolderName = p.getString("photoFolderName", d.photoFolderName) ?: d.photoFolderName,
            photoEvery = p.getInt("photoEvery", d.photoEvery),
            photoFill = p.getBoolean("photoFill", d.photoFill),
            photoTime = p.getBoolean("photoTime", d.photoTime),
            translation = p.getString("translation", d.translation) ?: d.translation,
            workStart = p.getInt("workStart", d.workStart),
            workEnd = p.getInt("workEnd", d.workEnd),
            workBlock = p.getInt("workBlock", d.workBlock),
            workFocus = p.getBoolean("workFocus", d.workFocus),
            pluggedLight = p.getInt("pluggedLight", d.pluggedLight),
            known = d.known,
        )
    }

    fun update(change: (Settings) -> Settings) {
        val s = change(flow.value)
        if (s == flow.value) return
        p.edit()
            .putStringSet("on", s.on).putString("current", s.current).putInt("turn", s.turn).putInt("cycle", s.cycle)
            .putInt("stayOn", s.stayOn)
            .putString("place", s.place?.let { JSONObject().put("name", it.name).put("detail", it.detail).put("lat", it.lat).put("lon", it.lon).toString() })
            .putBoolean("fahrenheit", s.fahrenheit).putStringSet("hidden", s.hidden.map { it.toString() }.toSet())
            .putString("cities", JSONArray(s.cities.map { JSONObject().put("name", it.name).put("zone", it.zone) }).toString())
            .putString("countdownName", s.countdownName).putString("countdownDate", s.countdownDate)
            .putString("photoFolder", s.photoFolder).putString("photoFolderName", s.photoFolderName).putInt("photoEvery", s.photoEvery)
            .putBoolean("photoFill", s.photoFill).putBoolean("photoTime", s.photoTime).putString("translation", s.translation)
            .remove("lastTurn")
            .putInt("workStart", s.workStart).putInt("workEnd", s.workEnd).putInt("workBlock", s.workBlock).putBoolean("workFocus", s.workFocus)
            .putInt("pluggedLight", s.pluggedLight)
            .putStringSet("known", s.known)
            .apply()
        flow.value = s
    }
}
