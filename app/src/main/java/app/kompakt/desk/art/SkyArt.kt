package app.kompakt.desk.art

import android.graphics.Canvas
import android.graphics.Paint
import app.kompakt.desk.R
import app.kompakt.desk.art.Kit.Companion.M
import app.kompakt.desk.data.Astro
import app.kompakt.desk.data.Forecast
import app.kompakt.desk.data.Phase
import app.kompakt.desk.data.Sky
import app.kompakt.desk.data.Weather
import app.kompakt.desk.model.Format
import app.kompakt.desk.model.Words
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.time.ZoneId
import kotlin.math.max
import kotlin.math.min

// ---- Weather ----------------------------------------------------------------------------------------------------------

enum class WeatherNote { NoPlace, Waiting, Ready }

data class HourCell(val label: String, val sky: Sky, val temp: String)
data class DayCell(val label: String, val sky: Sky, val hi: String, val lo: String, val rain: String)

/**
 * The weather now, in a few words: for Weather's top and Glance ([hiLoShort], "H 61° · L 45°", is Glance's; [hiLoTight],
 * "61° / 45°" in every language, is for when a language's words don't fit, as on Glance on its side).
 */
data class WeatherNow(val temp: String, val sky: Sky, val words: String, val feels: String, val hiLo: String, val hiLoShort: String,
                      val hiLoTight: String = "")

data class WeatherLook(val note: WeatherNote, val place: String, val time: String, val now: WeatherNow?, val hours: List<HourCell>,
                       val days: List<DayCell>, val stamp: String)

/** The forecast's "now" as Weather and Glance write it. */
fun weatherNow(f: Forecast, b: Board): WeatherNow {
    val today = f.day(b.today)
    return WeatherNow(Format.temp(f.now.temp), Weather.sky(f.now.code, f.now.day), Weather.words(f.now.code, f.now.day),
        Words.s(R.string.weather_feels_like, Format.temp(f.now.feels)),
        today?.let { Words.s(R.string.weather_high_low, Format.temp(it.hi), Format.temp(it.lo)) } ?: "",
        today?.let { Words.s(R.string.glance_high_low, Format.temp(it.hi), Format.temp(it.lo)) } ?: "",
        today?.let { "${Format.temp(it.hi)} / ${Format.temp(it.lo)}" } ?: "")
}

/** Weather for the chosen town from Open-Meteo: now, the next hours and the coming days. */
object WeatherArt : Art<WeatherLook>() {
    override fun look(b: Board, w: Int, h: Int): WeatherLook {
        val place = b.s.place ?: return WeatherLook(WeatherNote.NoPlace, Words.s(R.string.face_weather), b.headerTime, null, emptyList(), emptyList(), "")
        val f = b.weather ?: return WeatherLook(WeatherNote.Waiting, place.name, b.headerTime, null, emptyList(), emptyList(), "")
        val hours = f.next(b.ms, 6, 2).map { hr ->
            val t = Instant.ofEpochMilli(hr.time).atZone(ZoneId.systemDefault()).toLocalTime()
            HourCell(if (b.is24) "%02d:00".format(t.hour) else "${Format.hour12(t.hour)} ${Format.ampm(t.hour)}", Weather.sky(hr.code, hr.day), Format.temp(hr.temp))
        }
        // Today's high and low are already up top; the list is the days after.
        val days = f.days.filter { it.date.isAfter(b.today) }.take(5).map { d ->
            DayCell(if (d.date == b.today.plusDays(1)) Words.s(R.string.weather_tomorrow) else Format.shortWeekday(d.date), Weather.sky(d.code),
                Format.temp(d.hi), Format.temp(d.lo), if (d.rain >= 20) Words.s(R.string.weather_rain_chance, d.rain) else "")
        }
        val age = b.ms - f.fetched
        val stamp = if (age < Weather.STALE_MS) "" else Instant.ofEpochMilli(f.fetched).atZone(ZoneId.systemDefault()).let {
            if (it.toLocalDate() == b.today) Words.s(R.string.weather_from, Format.shortTime(it.toLocalTime(), b.is24))
            else Words.s(R.string.weather_from_day, Format.shortWeekday(it.toLocalDate()), Format.shortTime(it.toLocalTime(), b.is24))
        }
        return WeatherLook(WeatherNote.Ready, place.name, b.headerTime, weatherNow(f, b), hours, days, stamp)
    }

    override fun tap(l: WeatherLook, x: Float, y: Float, w: Int, h: Int) = if (l.note == WeatherNote.NoPlace && inMessage(y, h)) Ask.Place else null

    private fun hourStrip(c: Canvas, k: Kit, hours: List<HourCell>, x: Float, y: Float, width: Float) {
        if (hours.isEmpty()) return
        val colW = width / hours.size
        val lp = k.text(21f, k.regular, Paint.Align.CENTER)
        val tp = k.text(27f, k.bold, Paint.Align.CENTER)
        for ((i, hr) in hours.withIndex()) {
            val cx = x + colW * (i + 0.5f)
            c.drawText(hr.label, cx, y + k.cap(lp), lp)
            Glyphs.weather(c, hr.sky, cx, y + k.cap(lp) + 42f, 52f)
            c.drawText(hr.temp, cx + 4f, y + k.cap(lp) + 84f + k.cap(tp), tp)
        }
    }

    private fun dayRows(c: Canvas, k: Kit, days: List<DayCell>, x: Float, top: Float, width: Float, rowH: Float) {
        val lp = k.text(26f, k.bold)
        val hp = k.text(28f, k.bold, Paint.Align.RIGHT)
        val lo = k.text(28f, k.regular, Paint.Align.RIGHT)
        val rp = k.text(22f, k.regular, Paint.Align.RIGHT)
        // Columns by measure: the day, its sky, the chance of rain, then high and low at the right edge.
        val labelW = (days.maxOfOrNull { lp.measureText(it.label) } ?: 0f) + 20f
        val glyph = min(50f, rowH * 0.86f)
        val gx = x + labelW + glyph / 2
        val loX = x + width
        val hiX = loX - 72f
        val rainX = hiX - 74f
        for ((i, d) in days.withIndex()) {
            val y = top + i * rowH
            if (i > 0) k.dotted(c, x, x + width, y)
            val base = y + rowH / 2 + k.cap(lp) / 2
            c.drawText(d.label, x, base, lp)
            Glyphs.weather(c, d.sky, gx, y + rowH / 2, glyph)
            if (d.rain.isNotEmpty() && rainX - rp.measureText(d.rain) > gx + glyph / 2 + 6f) c.drawText(d.rain, rainX, base, rp)
            c.drawText(d.lo, loX, base, lo)
            c.drawText(d.hi, hiX, base, hp)
        }
    }

    override fun draw(c: Canvas, k: Kit, l: WeatherLook, w: Int, h: Int) {
        val top = k.header(c, l.place, l.time, w)
        when (l.note) {
            WeatherNote.NoPlace -> { k.centred(c, Words.s(R.string.weather_no_place_title), Words.s(R.string.weather_no_place_line), w, top, h.toFloat()); return }
            WeatherNote.Waiting -> { k.centred(c, Words.s(R.string.weather_waiting_title), Words.s(R.string.weather_waiting_line), w, top, h.toFloat()); return }
            WeatherNote.Ready -> Unit
        }
        val n = l.now ?: return
        if (h > w) {
            Glyphs.weather(c, n.sky, M + 72f, top + 100f, 144f)
            val tp = k.text(k.fit(n.temp, k.bold, w - M - 190f, 140f), k.bold, Paint.Align.RIGHT)
            c.drawText(n.temp, w - M + 6f, top + 36f + k.cap(tp), tp)
            val wp = k.text(36f, k.bold)
            var y = top + 206f + k.cap(wp)
            c.drawText(k.cut(n.words, wp, w - 2 * M), M, y, wp)
            val sp = k.text(26f, k.regular)
            y += 22f + k.cap(sp)
            c.drawText(k.cut(listOf(n.feels, n.hiLo).filter { it.isNotEmpty() }.joinToString(" · "), sp, w - 2 * M), M, y, sp)
            y += 30f
            k.dotted(c, M, w - M, y)
            hourStrip(c, k, l.hours, M - 8f, y + 20f, w - 2 * M + 16f)
            y += 160f
            k.dotted(c, M, w - M, y)
            val rows = l.days.take(4)
            val rowH = min(66f, (h - y - 22f) / max(1, rows.size))
            dayRows(c, k, rows, M, y, w - 2 * M, rowH)
        } else {
            val split = w * 0.52f
            Glyphs.weather(c, n.sky, M + 66f, top + 84f, 128f)
            val tp = k.text(k.fit(n.temp, k.bold, split - M - 170f, 120f), k.bold, Paint.Align.RIGHT)
            c.drawText(n.temp, split - 24f, top + 30f + k.cap(tp), tp)
            val wp = k.text(32f, k.bold)
            var y = top + 180f + k.cap(wp)
            c.drawText(k.cut(n.words, wp, split - M - 24f), M, y, wp)
            val sp = k.text(23f, k.regular)
            y += 18f + k.cap(sp)
            c.drawText(k.cut(n.feels + " · " + n.hiLo, sp, split - M - 24f), M, y, sp)
            hourStrip(c, k, l.hours.take(4), M - 8f, y + 26f, split - M - 8f)
            k.vrule(c, split, top + 20f, h - 20f, 2f)
            val rowH = (h - top - 30f) / max(1, l.days.size)
            dayRows(c, k, l.days, split + 26f, top + 10f, w - split - 26f - M, min(rowH, 76f))
        }
        if (l.stamp.isNotEmpty()) c.drawText(l.stamp, w - M, h - 14f, k.text(20f, k.regular, Paint.Align.RIGHT))
    }

    override fun say(l: WeatherLook): String = when (l.note) {
        WeatherNote.NoPlace -> Words.s(R.string.weather_said_no_place)
        WeatherNote.Waiting -> Words.s(R.string.weather_said_waiting, l.place)
        WeatherNote.Ready -> l.now!!.let { Words.s(R.string.weather_said, l.place, it.temp, it.words) + " ${it.feels}. ${it.hiLo.replace("·", ",")}." } +
            l.days.joinToString(" ") { " ${it.label}: ${it.hi}, ${it.lo}." } + if (l.stamp.isNotEmpty()) " ${l.stamp}." else ""
    }
}

// ---- Moon -------------------------------------------------------------------------------------------------------------

data class MoonLook(val time: String, val name: String, val lit: Int, val waxing: Boolean, val south: Boolean,
                    val next: List<Pair<String, String>>, val sunrise: String?, val sunset: String?)

/** Tonight's moon drawn in fixed dots, its phase, the next full and new moons, and the sun's times when the town is set. */
object MoonArt : Art<MoonLook>() {
    override fun look(b: Board, w: Int, h: Int): MoonLook {
        val at = Instant.ofEpochMilli(b.ms)
        val m = Astro.moon(at)
        val next = Astro.phases(at).filter { it.first == Phase.Full || it.first == Phase.New }.map { (p, t) ->
            val d = t.atZone(ZoneId.systemDefault()).toLocalDate()
            // "Today" or "Tomorrow", else the date (a weekday alone would be ambiguous this far ahead).
            p.title to if (ChronoUnit.DAYS.between(b.today, d) in 0L..1L) Format.day(d, b.today) else Format.shortDate(d)
        }
        val place = b.s.place
        val sun = place?.let { Astro.sun(b.today, it.lat, it.lon, ZoneId.systemDefault()) }
        return MoonLook(b.headerTime, m.phase, Math.round(m.lit * 100).toInt(), m.waxing, (place?.lat ?: 1.0) < 0, next,
            sun?.first?.let { Format.shortTime(it.toLocalTime(), b.is24) }, sun?.second?.let { Format.shortTime(it.toLocalTime(), b.is24) })
    }

    private fun facts(c: Canvas, k: Kit, l: MoonLook, x: Float, top: Float, width: Float, center: Boolean) {
        val np = k.text(40f, k.bold, if (center) Paint.Align.CENTER else Paint.Align.LEFT)
        val lp = k.text(28f, k.regular, if (center) Paint.Align.CENTER else Paint.Align.LEFT)
        val ax = if (center) x + width / 2 else x
        var y = top + k.cap(np)
        c.drawText(k.cut(l.name, np, width), ax, y, np)
        y += 20f + k.cap(lp)
        c.drawText(Words.s(R.string.moon_lit, l.lit), ax, y, lp)
        y += 28f
        val bp = k.text(25f, k.bold)
        val vp = k.text(26f, k.regular, Paint.Align.RIGHT)
        for ((name, date) in l.next) {
            k.dotted(c, x, x + width, y)
            y += 16f + k.cap(bp)
            c.drawText(name, x, y, bp)
            c.drawText(date, x + width, y, vp)
            y += 22f
        }
        if (l.sunrise != null && l.sunset != null) {
            k.dotted(c, x, x + width, y)
            y += 14f
            val sp = k.text(28f, k.bold)
            val gy = y + 26f
            Glyphs.sunrise(c, x + 24f, gy, 48f, true)
            c.drawText(l.sunrise, x + 58f, gy + k.cap(sp) / 2 + 4f, sp)
            Glyphs.sunrise(c, x + width / 2 + 24f, gy, 48f, false)
            c.drawText(l.sunset, x + width / 2 + 58f, gy + k.cap(sp) / 2 + 4f, sp)
        }
    }

    override fun draw(c: Canvas, k: Kit, l: MoonLook, w: Int, h: Int) {
        val top = k.header(c, Words.s(R.string.face_moon), l.time, w)
        if (h > w) {
            val d = 310
            c.drawBitmap(Glyphs.moon(d, l.lit / 100.0, l.waxing, l.south), (w - d) / 2f, top + 30f, null)
            facts(c, k, l, M, top + 30f + d + 34f, w - 2 * M, true)
        } else {
            val d = min(h - top.toInt() - 40, 340)
            c.drawBitmap(Glyphs.moon(d, l.lit / 100.0, l.waxing, l.south), M + 10f, top + (h - top - d) / 2, null)
            val x = M + d + 50f
            facts(c, k, l, x, top + 34f, w - x - M, false)
        }
    }

    override fun say(l: MoonLook) = Words.p(R.plurals.moon_said_lit, l.lit, l.name, l.lit) + " " + l.next.joinToString(". ") { "${it.first}: ${it.second}" } +
        (if (l.sunrise != null) ". " + Words.s(R.string.moon_said_sun, l.sunrise, l.sunset.orEmpty()) else ".")
}
