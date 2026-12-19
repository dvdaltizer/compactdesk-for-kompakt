package app.kompakt.desk.art

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import app.kompakt.desk.R
import app.kompakt.desk.art.Kit.Companion.M
import app.kompakt.desk.data.Cities
import app.kompakt.desk.model.Format
import app.kompakt.desk.model.Words
import java.time.Instant
import java.time.ZoneId
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** The date along the bottom of a clock, with AM or PM at the other end. */
private fun footer(c: Canvas, k: Kit, date: String, ampm: String, w: Int, h: Int) {
    val y = h - if (h > w) 46f else 34f
    val ap = k.text(30f, k.bold, Paint.Align.RIGHT)
    val apW = if (ampm.isEmpty()) 0f else ap.measureText(ampm) + 24f
    val dp = k.text(30f, k.regular)
    c.drawText(k.cut(date, dp, w - 2 * M - apW), M, y, dp)
    if (ampm.isNotEmpty()) c.drawText(ampm, w - M, y, ap)
}

/** Room a clock's footer takes from the bottom. */
private fun footerRoom(w: Int, h: Int) = if (h > w) 110f else 84f

/** The hands' angles at [hour]:[minute], in degrees from twelve. */
private fun angles(hour: Int, minute: Int) = ((hour % 12) + minute / 60f) * 30f to minute * 6f

// ---- Big time ---------------------------------------------------------------------------------------------------------

data class BigLook(val hours: String, val minutes: String, val ampm: String, val date: String)

/** The time as large as the panel allows, in Lato Bold: stacked when upright, in one line on its side. */
object BigTimeArt : Art<BigLook>() {
    override fun look(b: Board, w: Int, h: Int): BigLook {
        val (hh, mm) = b.hm.split(':')
        return BigLook(hh, mm, b.ampm, Format.longDate(b.today))
    }

    override fun draw(c: Canvas, k: Kit, l: BigLook, w: Int, h: Int) {
        val room = h - footerRoom(w, h)
        if (h > w) {
            val top = 64f
            val gap = 0.17f
            val byHeight = k.sizeForCap(k.bold, (room - top - 24f) / (2 + gap))
            val size = k.fit("00", k.bold, w - 2 * M, byHeight)
            val p = k.text(size, k.bold, Paint.Align.CENTER)
            val cap = k.cap(p)
            val block = cap * (2 + gap)
            val y1 = top + (room - top - block) / 2 + cap
            c.drawText(l.hours, w / 2f, y1, p)
            c.drawText(l.minutes, w / 2f, y1 + cap * (1 + gap), p)
        } else {
            val text = "${l.hours}:${l.minutes}"
            val byHeight = k.sizeForCap(k.bold, room - 64f)
            val size = k.fit("00:00", k.bold, w - 2 * M, byHeight)
            val p = k.text(size, k.bold, Paint.Align.CENTER)
            val cap = k.cap(p)
            c.drawText(text, w / 2f, (room + cap) / 2 + 8f, p)
        }
        footer(c, k, l.date, l.ampm, w, h)
    }

    override fun say(l: BigLook) = "${l.hours}:${l.minutes} ${l.ampm}, ${l.date}"
}

// ---- Dials ------------------------------------------------------------------------------------------------------------

data class DialLook(val hour: Float, val minute: Float, val weekday: String, val date: String, val small: String, val said: String)

private fun dialLook(b: Board): DialLook {
    val (ha, ma) = angles(b.now.hour, b.now.minute)
    return DialLook(ha, ma, Format.weekday(b.today), Format.monthDay(b.today), Words.s(R.string.dial_window, Format.shortWeekday(b.today), b.today.dayOfMonth),
        Format.time(b.now.toLocalTime(), b.is24) + ", " + Format.longDate(b.today))
}

/** A hand as a solid black stick with rounded ends, from just behind the middle. */
private fun stick(c: Canvas, k: Kit, cx: Float, cy: Float, r: Float, deg: Float, to: Float, width: Float, tail: Float = 0.06f) {
    c.save()
    c.rotate(deg, cx, cy)
    val hw = max(1.5f, width * r / 2)
    c.drawRoundRect(RectF(cx - hw, cy - to * r, cx + hw, cy + tail * r), hw, hw, k.ink)
    c.restore()
}

/**
 * Mudita's Element dial, as in Clock's watch face: large bold numerals, a fine minute track with heavier hour ticks,
 * solid black stick hands. No seconds: the panel changes once a minute.
 */
fun elementDial(c: Canvas, k: Kit, cx: Float, cy: Float, r: Float, hour: Float, minute: Float, numerals: Boolean = true) {
    val ring = k.line(max(3f, r * 0.014f))
    c.drawCircle(cx, cy, r - ring.strokeWidth / 2, ring)
    val tick = k.line(1f, Paint.Cap.BUTT)
    for (i in 0 until 60) {
        val heavy = i % 5 == 0
        if (!numerals && !heavy) continue
        tick.strokeWidth = if (heavy) max(3f, r * 0.022f) else max(2f, r * 0.009f)
        val a = Math.toRadians(i * 6.0 - 90)
        val inner = if (heavy) 0.84f else 0.885f
        c.drawLine(cx + (r * inner * cos(a)).toFloat(), cy + (r * inner * sin(a)).toFloat(),
            cx + (r * 0.935f * cos(a)).toFloat(), cy + (r * 0.935f * sin(a)).toFloat(), tick)
    }
    if (numerals) {
        val n = k.text(r * 0.24f, k.bold, Paint.Align.CENTER)
        val cap = k.cap(n)
        for (i in 1..12) {
            val a = Math.toRadians(i * 30.0 - 90)
            val rr = r * if (i == 12 || i == 6) 0.67f else 0.69f
            c.drawText("$i", cx + (rr * cos(a)).toFloat(), cy + (rr * sin(a)).toFloat() + cap / 2f, n)
        }
    }
    stick(c, k, cx, cy, r, hour, 0.5f, 0.064f)
    stick(c, k, cx, cy, r, minute, 0.8f, 0.042f)
    c.drawCircle(cx, cy, r * 0.05f, k.ink)
}

/** The dial on top and the day under it when upright; the dial on the left and the day beside it on its side. */
object DialArt : Art<DialLook>() {
    override fun look(b: Board, w: Int, h: Int) = dialLook(b)

    override fun draw(c: Canvas, k: Kit, l: DialLook, w: Int, h: Int) {
        val wd = k.text(46f, k.bold)
        val dt = k.text(36f, k.regular)
        if (h > w) {
            val r = (w - 2 * 24f) / 2
            val text = k.cap(wd) + 26f + k.cap(dt)
            val block = 2 * r + 64f + text
            val top = (h - block) / 2
            elementDial(c, k, w / 2f, top + r, r, l.hour, l.minute)
            wd.textAlign = Paint.Align.CENTER; dt.textAlign = Paint.Align.CENTER
            val y = top + 2 * r + 64f + k.cap(wd)
            c.drawText(l.weekday, w / 2f, y, wd)
            c.drawText(l.date, w / 2f, y + 26f + k.cap(dt), dt)
        } else {
            val r = (h - 2 * 26f) / 2
            elementDial(c, k, 26f + r, h / 2f, r, l.hour, l.minute)
            val x = 2 * r + 26f + 44f
            val y = h / 2f - 8f
            c.drawText(k.cut(l.weekday, wd, w - x - M), x, y, wd)
            c.drawText(k.cut(l.date, dt, w - x - M), x, y + 26f + k.cap(dt), dt)
        }
    }

    override fun say(l: DialLook) = l.said
}

/**
 * A plainer dial: sixty dots round the edge (the hours larger, the quarters larger still), slim hands, and the day in a
 * little window at three, as a watch has. Nothing else on the screen.
 */
object DotDialArt : Art<DialLook>() {
    override fun look(b: Board, w: Int, h: Int) = dialLook(b)

    override fun draw(c: Canvas, k: Kit, l: DialLook, w: Int, h: Int) {
        val r = min(w, h) / 2f - 22f
        val cx = w / 2f
        val cy = h / 2f
        for (i in 0 until 60) {
            val a = Math.toRadians(i * 6.0 - 90)
            val dot = when {
                i % 15 == 0 -> r * 0.045f
                i % 5 == 0 -> r * 0.03f
                else -> r * 0.011f
            }
            c.drawCircle(cx + (r * 0.92f * cos(a)).toFloat(), cy + (r * 0.92f * sin(a)).toFloat(), max(2f, dot), k.ink)
        }
        // The day's window at three: an outlined box with the day in it. A long day ("Niedz. 8") moves in from the dot
        // at three rather than run into it, and is set smaller only if it still can't fit.
        val wp = k.text(r * 0.13f, k.bold, Paint.Align.CENTER)
        val widest = r * 0.7f
        if (wp.measureText(l.small) + r * 0.1f > widest) wp.textSize = k.fit(l.small, k.bold, widest - r * 0.1f, wp.textSize)
        val ww = wp.measureText(l.small) + r * 0.1f
        val wh = r * 0.19f
        val wx = min(cx + r * 0.62f, cx + r * 0.84f - ww / 2)
        val box = RectF(wx - ww / 2, cy - wh / 2, wx + ww / 2, cy + wh / 2)
        c.drawRoundRect(box, r * 0.02f, r * 0.02f, k.line(max(2f, r * 0.01f)))
        c.drawText(l.small, wx, cy + k.cap(wp) / 2, wp)
        stick(c, k, cx, cy, r, l.hour, 0.52f, 0.05f, tail = 0f)
        stick(c, k, cx, cy, r, l.minute, 0.84f, 0.032f, tail = 0f)
        c.drawCircle(cx, cy, r * 0.045f, k.ink)
        c.drawCircle(cx, cy, r * 0.018f, k.paper)
    }

    override fun say(l: DialLook) = l.said
}

// ---- Words ------------------------------------------------------------------------------------------------------------

data class WordsLook(val words: List<Format.Word>, val date: String)

/** The time as people say it, to the nearest five minutes, set large: "It's nearly quarter to eleven". */
object WordsArt : Art<WordsLook>() {
    override fun look(b: Board, w: Int, h: Int) = WordsLook(Format.words(b.now.toLocalTime()), Format.longDate(b.today))

    private fun face(k: Kit, i: Int, word: Format.Word, lead: Int): Typeface = when {
        word.hour -> k.black
        i < lead -> k.light
        else -> k.regular
    }

    /** Lines of words, broken where they fit at [size]. */
    private fun lines(k: Kit, l: WordsLook, size: Float, width: Float): List<List<Pair<String, Typeface>>> {
        // The light words the time opens with ("It's just after"), as the language's [app.kompakt.desk.model.TimeWords] marks them.
        val lead = l.words.indexOfFirst { !it.lead }.coerceAtLeast(0)
        val space = k.text(size, k.regular).measureText(" ")
        val out = ArrayList<MutableList<Pair<String, Typeface>>>()
        var x = 0f
        for ((i, word) in l.words.withIndex()) {
            val f = face(k, i, word, lead)
            val ww = k.text(size, f).measureText(word.text)
            // Each line starts a new phrase where it can: the lead words, then the minutes, then the hour.
            val breakHere = out.isNotEmpty() && (x + space + ww > width || (i == lead && i > 0) || (word.hour && x > 0))
            if (out.isEmpty() || breakHere) { out += mutableListOf<Pair<String, Typeface>>(); x = 0f }
            out.last() += word.text to f
            x += (if (x > 0) space else 0f) + ww
        }
        return out
    }

    override fun draw(c: Canvas, k: Kit, l: WordsLook, w: Int, h: Int) {
        val width = w - 2 * M
        val top = if (h > w) 70f else 46f
        val room = h - footerRoom(w, h) - top - 20f
        var size = 160f
        var set = lines(k, l, size, width)
        while (size > 30f) {
            set = lines(k, l, size, width)
            val fits = set.all { line -> line.sumOf { (t, f) -> k.text(size, f).measureText(t).toDouble() } + (line.size - 1) * k.text(size).measureText(" ") <= width } &&
                size * 0.72f + (set.size - 1) * size * 1.08f <= room
            if (fits) break
            size -= 2f
        }
        val step = size * 1.08f
        val block = size * 0.72f + (set.size - 1) * step
        var y = top + (room - block) / 2 + size * 0.72f
        val space = k.text(size).measureText(" ")
        for (line in set) {
            var x = M
            for ((t, f) in line) {
                val p = k.text(size, f)
                c.drawText(t, x, y, p)
                x += p.measureText(t) + space
            }
            y += step
        }
        footer(c, k, l.date, "", w, h)
    }

    override fun say(l: WordsLook) = l.words.joinToString(" ") { it.text } + ". " + l.date
}

// ---- Flip -------------------------------------------------------------------------------------------------------------

/** Two outlined cards split across the middle, as a flip clock's, the figures bold inside. */
object FlipArt : Art<BigLook>() {
    override fun look(b: Board, w: Int, h: Int) = BigTimeArt.look(b, w, h)

    private fun card(c: Canvas, k: Kit, box: RectF, figures: String, corner: String) {
        val r = box.width() * 0.07f
        val size = k.fit("00", k.bold, box.width() * 0.8f, k.sizeForCap(k.bold, box.height() * 0.5f))
        val p = k.text(size, k.bold, Paint.Align.CENTER)
        c.drawText(figures, box.centerX(), box.centerY() + k.cap(p) / 2, p)
        // The split: a white gap through the figures with the flap's edge drawn in it, and a hinge each side.
        val mid = box.centerY()
        c.drawRect(box.left, mid - 6f, box.right, mid + 6f, k.paper)
        c.drawRect(box.left + 4f, mid - 1.5f, box.right - 4f, mid + 1.5f, k.ink)
        val outline = k.line(4f)
        c.drawRoundRect(RectF(box.left + 2f, box.top + 2f, box.right - 2f, box.bottom - 2f), r, r, outline)
        c.drawRoundRect(RectF(box.left - 3f, mid - 13f, box.left + 7f, mid + 13f), 3f, 3f, k.ink)
        c.drawRoundRect(RectF(box.right - 7f, mid - 13f, box.right + 3f, mid + 13f), 3f, 3f, k.ink)
        if (corner.isNotEmpty()) c.drawText(corner, box.left + r + 4f, box.top + r + 22f, k.text(26f, k.bold))
    }

    override fun draw(c: Canvas, k: Kit, l: BigLook, w: Int, h: Int) {
        val room = h - footerRoom(w, h)
        if (h > w) {
            val gap = 30f
            val top = 56f
            val ch = (room - top - gap - 20f) / 2
            card(c, k, RectF(M, top, w - M, top + ch), l.hours, l.ampm)
            card(c, k, RectF(M, top + ch + gap, w - M, top + 2 * ch + gap), l.minutes, "")
        } else {
            val gap = 32f
            val top = 40f
            val cw = (w - 2 * M - gap) / 2
            val ch = room - top - 18f
            card(c, k, RectF(M, top, M + cw, top + ch), l.hours, l.ampm)
            card(c, k, RectF(M + cw + gap, top, w - M, top + ch), l.minutes, "")
        }
        footer(c, k, l.date, "", w, h)
    }

    override fun say(l: BigLook) = BigTimeArt.say(l)
}

// ---- Dots -------------------------------------------------------------------------------------------------------------

/** The time in big dot-matrix figures: lit dots solid, the rest of the grid as fine points, like a station board. */
object DotsArt : Art<BigLook>() {
    override fun look(b: Board, w: Int, h: Int) = BigTimeArt.look(b, w, h).let { if (it.hours.length == 1) it.copy(hours = " " + it.hours) else it }

    private fun figure(c: Canvas, k: Kit, ch: Char, x: Float, y: Float, pitch: Float) {
        val rows = Glyphs.figures[ch] ?: return
        for (r in 0 until 7) for (col in 0 until 5) {
            val cx = x + col * pitch + pitch / 2
            val cy = y + r * pitch + pitch / 2
            if (rows[r][col] == '1') c.drawCircle(cx, cy, pitch * 0.41f, k.ink)
            else c.drawCircle(cx, cy, max(2f, pitch * 0.07f), k.ink)
        }
    }

    private fun colon(c: Canvas, k: Kit, x: Float, y: Float, pitch: Float) {
        for (r in 0 until 7) {
            val on = r == 2 || r == 4
            c.drawCircle(x + pitch / 2, y + r * pitch + pitch / 2, if (on) pitch * 0.41f else max(2f, pitch * 0.07f), k.ink)
        }
    }

    override fun draw(c: Canvas, k: Kit, l: BigLook, w: Int, h: Int) {
        val room = h - footerRoom(w, h)
        if (h > w) {
            val pitch = kotlin.math.floor(min((w - 2 * M) / 11f, (room - 60f) / 16f))
            val gridW = 11 * pitch
            val x0 = (w - gridW) / 2
            val y0 = 40f + (room - 40f - 16 * pitch) / 2
            figure(c, k, l.hours[0], x0, y0, pitch)
            figure(c, k, l.hours[1], x0 + 6 * pitch, y0, pitch)
            figure(c, k, l.minutes[0], x0, y0 + 9 * pitch, pitch)
            figure(c, k, l.minutes[1], x0 + 6 * pitch, y0 + 9 * pitch, pitch)
        } else {
            val pitch = kotlin.math.floor(min((w - 2 * M) / 25f, (room - 50f) / 7f))
            val x0 = (w - 25 * pitch) / 2
            val y0 = 30f + (room - 30f - 7 * pitch) / 2
            figure(c, k, l.hours[0], x0, y0, pitch)
            figure(c, k, l.hours[1], x0 + 6 * pitch, y0, pitch)
            colon(c, k, x0 + 12 * pitch, y0, pitch)
            figure(c, k, l.minutes[0], x0 + 14 * pitch, y0, pitch)
            figure(c, k, l.minutes[1], x0 + 20 * pitch, y0, pitch)
        }
        footer(c, k, l.date, l.ampm, w, h)
    }

    override fun say(l: BigLook) = BigTimeArt.say(l.copy(hours = l.hours.trim()))
}

// ---- World clocks -----------------------------------------------------------------------------------------------------

data class CityLook(val name: String, val time: String, val ampm: String, val note: String, val hour: Float, val minute: Float, val night: Boolean)
data class WorldLook(val cities: List<CityLook>)

/** Up to four cities, each with a small dial, its time and how its day stands against yours. */
object WorldArt : Art<WorldLook>() {
    override fun look(b: Board, w: Int, h: Int): WorldLook {
        val instant = Instant.ofEpochMilli(b.ms)
        val here = b.now.offset.totalSeconds
        val home = ZoneId.systemDefault().id
        val homeName = home.substringAfterLast('/').replace('_', ' ')
        return WorldLook(b.s.cities.take(4).mapNotNull { c ->
            // Here, still under its time zone's name ("Chicago"), takes the town's name once one is set. Other cities show
            // in the phone's language where Android knows their name ("Londyn"); what's saved stays English.
            val name = if (c.zone == home && c.name == homeName && b.s.place != null) b.s.place.name else Cities.shown(c)
            val zone = runCatching { ZoneId.of(c.zone) }.getOrNull() ?: return@mapNotNull null
            val t = instant.atZone(zone)
            val diff = (t.offset.totalSeconds - here) / 60
            val day = t.toLocalDate()
            val dayWord = Words.s(when { day == b.today -> R.string.world_today; day.isAfter(b.today) -> R.string.world_tomorrow; else -> R.string.world_yesterday })
            // Hours ahead or behind, with a true minus sign: "+1 h", "−6 h", "+5:30", "−0:30".
            val sign = if (diff < 0) "−" else "+"
            val offset = when {
                diff == 0 -> ""
                diff % 60 == 0 -> Words.s(R.string.world_offset_hours, sign + kotlin.math.abs(diff / 60))
                else -> sign + "%d:%02d".format(kotlin.math.abs(diff) / 60, kotlin.math.abs(diff) % 60)
            }
            val (ha, ma) = angles(t.hour, t.minute)
            CityLook(name, Format.hm(t.toLocalTime(), b.is24), if (b.is24) "" else Format.ampm(t.hour),
                if (offset.isEmpty()) dayWord else Words.s(R.string.world_note, dayWord, offset), ha, ma,
                t.hour < 6 || t.hour >= 18)
        })
    }

    override fun draw(c: Canvas, k: Kit, l: WorldLook, w: Int, h: Int) {
        val n = l.cities.size
        if (n == 0) { k.centred(c, Words.s(R.string.world_empty_title), Words.s(R.string.world_empty_line), w, 0f, h.toFloat()); return }
        if (h > w) {
            val rowH = (h - 40f) / n
            for ((i, city) in l.cities.withIndex()) {
                val top = 20f + i * rowH
                val r = min(rowH - 44f, 150f) / 2
                elementDial(c, k, M + r, top + rowH / 2, r, city.hour, city.minute, numerals = false)
                val x = M + 2 * r + 30f
                val np = k.text(32f, k.bold)
                val tp = k.text(min(64f, rowH * 0.36f), k.bold)
                val sp = k.text(24f, k.regular)
                val block = k.cap(np) + 18f + k.cap(tp) + 18f + k.cap(sp)
                var y = top + (rowH - block) / 2 + k.cap(np)
                c.drawText(k.cut(city.name, np, w - x - M), x, y, np)
                y += 18f + k.cap(tp)
                c.drawText(city.time, x, y, tp)
                val tw = tp.measureText(city.time)
                if (city.ampm.isNotEmpty()) c.drawText(city.ampm, x + tw + 10f, y, k.text(28f, k.bold))
                y += 18f + k.cap(sp)
                if (city.night) Glyphs.night(c, x + 12f, y - k.cap(sp) / 2, 24f) else Glyphs.day(c, x + 12f, y - k.cap(sp) / 2, 24f)
                c.drawText(k.cut(city.note, sp, w - x - M - 34f), x + 34f, y, sp)
                if (i < n - 1) k.dotted(c, M, w - M, top + rowH)
            }
        } else {
            val colW = (w - 2 * 16f) / n
            for ((i, city) in l.cities.withIndex()) {
                val left = 16f + i * colW
                val cx = left + colW / 2
                val r = min(colW - 40f, h * 0.42f) / 2
                val dialTop = 34f
                elementDial(c, k, cx, dialTop + r, r, city.hour, city.minute, numerals = false)
                val np = k.text(28f, k.bold, Paint.Align.CENTER)
                val tp = k.text(min(44f, colW * 0.2f), k.bold, Paint.Align.CENTER)
                val sp = k.text(20f, k.regular, Paint.Align.CENTER)
                var y = dialTop + 2 * r + 30f + k.cap(np)
                c.drawText(k.cut(city.name, np, colW - 16f), cx, y, np)
                y += 16f + k.cap(tp)
                c.drawText(city.time + if (city.ampm.isEmpty()) "" else " " + city.ampm, cx, y, tp.apply {
                    textSize = k.fit(city.time + " " + city.ampm, k.bold, colW - 16f, textSize)
                })
                y += 16f + k.cap(sp)
                c.drawText(k.cut(city.note, sp, colW - 12f), cx, y, sp)
                if (i < n - 1) c.drawLine(left + colW, 40f, left + colW, h - 40f, android.graphics.Paint().apply {
                    style = Paint.Style.STROKE; strokeWidth = 2f; pathEffect = android.graphics.DashPathEffect(floatArrayOf(2f, 3f), 0f)
                })
            }
        }
    }

    override fun say(l: WorldLook) = l.cities.joinToString(". ") { "${it.name}, ${it.time} ${it.ampm}, ${it.note.replace("·", ",")}" }
}
