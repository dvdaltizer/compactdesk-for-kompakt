package app.kompakt.desk.data

import android.content.Context
import app.kompakt.desk.R
import app.kompakt.desk.model.Place
import app.kompakt.desk.model.Words
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

/** What the sky is doing, as the desk draws it. */
enum class Sky { Sun, Moon, PartSun, PartMoon, Cloud, Fog, Drizzle, Rain, Sleet, Snow, Storm }

data class Now(val temp: Double, val feels: Double, val code: Int, val day: Boolean, val wind: Double)
data class Hour(val time: Long, val temp: Double, val code: Int, val rain: Int, val day: Boolean)
data class Day(val date: LocalDate, val hi: Double, val lo: Double, val code: Int, val rain: Int, val sunrise: Long?, val sunset: Long?)

/** A forecast from Open-Meteo, fetched at [fetched], for the place and units in [key]. */
data class Forecast(val key: String, val fetched: Long, val zone: ZoneId, val now: Now, val hours: List<Hour>, val days: List<Day>) {
    /** The coming [n] hours from [at], every [step] hours. */
    fun next(at: Long, n: Int, step: Int = 1): List<Hour> = hours.filter { it.time > at }.filterIndexed { i, _ -> i % step == 0 }.take(n)
    fun day(d: LocalDate): Day? = days.firstOrNull { it.date == d }
}

/**
 * The weather, from Open-Meteo (free, no account, no key; free for personal use). Only the town's position is sent.
 * The last forecast is kept in a file, so the desk has it straight away after a restart or with no internet.
 */
object Weather {
    /** How long a forecast is used before asking again. */
    const val FRESH_MS = 30 * 60_000L
    /** Older than this, the desk says when it's from. */
    const val STALE_MS = 3 * 3_600_000L

    fun key(p: Place, fahrenheit: Boolean) = "%.3f,%.3f,%s".format(Locale.US, p.lat, p.lon, if (fahrenheit) "F" else "C")

    private fun file(context: Context) = File(context.filesDir, "weather.json")

    /** The last forecast fetched, if it's for [key]. */
    fun cached(context: Context, key: String): Forecast? = runCatching {
        val o = JSONObject(file(context).readText())
        if (o.getString("key") != key) null else parse(o.getString("body"), key, o.getLong("fetched"))
    }.getOrNull()

    /** Asks Open-Meteo (off the main thread); keeps and returns the forecast, or null if it can't be had now. */
    fun fetch(context: Context, p: Place, fahrenheit: Boolean): Forecast? {
        val key = key(p, fahrenheit)
        val url = "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f".format(Locale.US, p.lat, p.lon) +
            "&current=temperature_2m,apparent_temperature,weather_code,is_day,wind_speed_10m" +
            "&hourly=temperature_2m,weather_code,precipitation_probability,is_day" +
            "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset" +
            "&timezone=auto&forecast_days=7&timeformat=unixtime" +
            (if (fahrenheit) "&temperature_unit=fahrenheit&wind_speed_unit=mph" else "&wind_speed_unit=kmh")
        val body = get(url) ?: return null
        val now = System.currentTimeMillis()
        val f = runCatching { parse(body, key, now) }.getOrNull() ?: return null
        save(context, JSONObject().put("key", key).put("fetched", now).put("body", body).toString())
        return f
    }

    /**
     * Towns matching [name], for choosing the place ("Boulder" → Boulder, Colorado, United States), named in
     * the phone's language ("Warszawa, Polska" on a Polish phone; Open-Meteo answers in English where it lacks one).
     * Only the typed name and the language are sent. A town already chosen keeps the name it was saved with.
     */
    fun search(name: String): List<Place>? {
        val q = name.trim()
        if (q.length < 2) return emptyList()
        val language = Locale.getDefault().language.ifEmpty { "en" }
        val body = get("https://geocoding-api.open-meteo.com/v1/search?count=10&language=$language&format=json&name=" + URLEncoder.encode(q, "UTF-8"))
            ?: return null
        return runCatching {
            val a = JSONObject(body).optJSONArray("results") ?: JSONArray()
            (0 until a.length()).map { i ->
                val r = a.getJSONObject(i)
                val detail = listOf(r.optString("admin1"), r.optString("country")).filter { it.isNotBlank() }.distinct().joinToString(", ")
                Place(r.getString("name"), detail, r.getDouble("latitude"), r.getDouble("longitude"))
            }
        }.getOrNull()
    }

    private fun get(url: String): String? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 15_000
        c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "Desk for Mudita Kompakt")
        try {
            if (c.responseCode != 200) null else c.inputStream.bufferedReader().readText()
        } finally {
            c.disconnect()
        }
    }.getOrNull()

    /** Writes the file whole or not at all: a full phone leaves the last forecast as it was. */
    private fun save(context: Context, text: String) {
        runCatching {
            val f = file(context)
            val tmp = File(f.parentFile, f.name + ".tmp")
            tmp.writeText(text)
            if (!tmp.renameTo(f)) tmp.delete()
        }
    }

    fun parse(body: String, key: String, fetched: Long): Forecast {
        val o = JSONObject(body)
        val zone = runCatching { ZoneId.of(o.getString("timezone")) }.getOrElse { ZoneOffset.ofTotalSeconds(o.optInt("utc_offset_seconds")) }
        val c = o.getJSONObject("current")
        val now = Now(c.getDouble("temperature_2m"), c.optDouble("apparent_temperature", c.getDouble("temperature_2m")), c.getInt("weather_code"),
            c.optInt("is_day", 1) == 1, c.optDouble("wind_speed_10m", 0.0))
        val h = o.getJSONObject("hourly")
        val ht = h.getJSONArray("time")
        val hours = (0 until ht.length()).mapNotNull { i ->
            val temp = h.getJSONArray("temperature_2m").optDouble(i)
            if (temp.isNaN()) null else Hour(ht.getLong(i) * 1000, temp, h.getJSONArray("weather_code").optInt(i),
                h.optJSONArray("precipitation_probability")?.optInt(i) ?: 0, h.optJSONArray("is_day")?.optInt(i, 1) != 0)
        }
        val d = o.getJSONObject("daily")
        val dt = d.getJSONArray("time")
        val days = (0 until dt.length()).mapNotNull { i ->
            val hi = d.getJSONArray("temperature_2m_max").optDouble(i)
            val lo = d.getJSONArray("temperature_2m_min").optDouble(i)
            if (hi.isNaN() || lo.isNaN()) null else Day(Instant.ofEpochSecond(dt.getLong(i)).atZone(zone).toLocalDate(), hi, lo,
                d.getJSONArray("weather_code").optInt(i), d.optJSONArray("precipitation_probability_max")?.optInt(i) ?: 0,
                d.optJSONArray("sunrise")?.optLong(i)?.takeIf { it > 0 }?.times(1000), d.optJSONArray("sunset")?.optLong(i)?.takeIf { it > 0 }?.times(1000))
        }
        return Forecast(key, fetched, zone, now, hours, days)
    }

    /** WMO's weather codes, as the desk draws them. */
    fun sky(code: Int, day: Boolean = true): Sky = when (code) {
        0 -> if (day) Sky.Sun else Sky.Moon
        1, 2 -> if (day) Sky.PartSun else Sky.PartMoon
        3 -> Sky.Cloud
        45, 48 -> Sky.Fog
        51, 53, 55 -> Sky.Drizzle
        56, 57, 66, 67 -> Sky.Sleet
        61, 63, 65, 80, 81, 82 -> Sky.Rain
        71, 73, 75, 77, 85, 86 -> Sky.Snow
        95, 96, 99 -> Sky.Storm
        else -> Sky.Cloud
    }

    /** WMO's weather codes in a word or two, in the phone's language: "Mostly sunny". */
    fun words(code: Int, day: Boolean = true): String = Words.s(when (code) {
        0 -> if (day) R.string.weather_sunny else R.string.weather_clear
        1 -> if (day) R.string.weather_mostly_sunny else R.string.weather_mostly_clear
        2 -> R.string.weather_partly_cloudy
        3 -> R.string.weather_cloudy
        45, 48 -> R.string.weather_fog
        51, 53, 55 -> R.string.weather_drizzle
        56, 57 -> R.string.weather_freezing_drizzle
        61 -> R.string.weather_light_rain
        63 -> R.string.weather_rain
        65 -> R.string.weather_heavy_rain
        66, 67 -> R.string.weather_freezing_rain
        71 -> R.string.weather_light_snow
        73 -> R.string.weather_snow
        75 -> R.string.weather_heavy_snow
        77 -> R.string.weather_snow_grains
        80, 81 -> R.string.weather_showers
        82 -> R.string.weather_heavy_showers
        85, 86 -> R.string.weather_snow_showers
        95 -> R.string.weather_thunderstorms
        96, 99 -> R.string.weather_storms_hail
        else -> R.string.weather_cloudy
    })
}
