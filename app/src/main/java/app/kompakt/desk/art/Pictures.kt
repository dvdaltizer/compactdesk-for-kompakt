package app.kompakt.desk.art

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import app.kompakt.desk.R
import app.kompakt.desk.art.Kit.Companion.M
import app.kompakt.desk.model.Format
import app.kompakt.desk.model.Words

// ---- Verse ------------------------------------------------------------------------------------------------------------

data class VerseLook(val date: String, val time: String, val ref: String, val text: String, val translation: String)

/** The verse of the day, as large as it fits, the Bible app's verse for today. */
object VerseArt : Art<VerseLook>() {
    override fun look(b: Board, w: Int, h: Int) = VerseLook(Format.longDate(b.today), b.headerTime, b.verse?.ref.orEmpty(),
        b.verse?.text.orEmpty(), b.verse?.translation.orEmpty())

    override fun draw(c: Canvas, k: Kit, l: VerseLook, w: Int, h: Int) {
        val sp = k.text(26f, k.regular)
        val tp = k.text(26f, k.regular, Paint.Align.RIGHT)
        val top = 30f + k.cap(sp)
        c.drawText(k.cut(l.date, sp, w - 2 * M - 160f), M, top, sp)
        c.drawText(l.time, w - M, top, tp)
        if (l.text.isEmpty()) { k.centred(c, Words.s(R.string.verse_none), null, w, top, h.toFloat()); return }
        val rp = k.text(32f, k.bold)
        val bottom = h - 46f
        val refBlock = 30f + 4f + 26f + k.cap(rp)
        val boxTop = top + 46f
        val box = bottom - refBlock - boxTop - 20f
        val t = k.fitWrap(l.text, k.regular, w - 2 * M, box, if (h > w) 64f else 60f, 22f, 1.28f)
        val y0 = boxTop + (box - t.height) / 2
        k.draw(c, t, k.regular, M, y0)
        val ry = y0 + t.height + 40f
        k.rule(c, M, M + 56f, ry, 3f)
        val refY = ry + 26f + k.cap(rp)
        c.drawText(l.ref, M, refY, rp)
        c.drawText(l.translation, M + rp.measureText(l.ref) + 14f, refY, k.text(24f, k.regular))
    }

    override fun say(l: VerseLook) = if (l.text.isEmpty()) Words.s(R.string.verse_said_none) else "${l.text} ${l.ref}, ${l.translation}."
}

// ---- Photo ------------------------------------------------------------------------------------------------------------

data class PhotoLook(val note: PhotoNote, val photo: Bitmap?, val strip: Boolean, val time: String, val date: String, val shortDate: String)

/** A photo from the phone in pure black and white dots, with the time in a strip under it if wanted. */
object PhotoArt : Art<PhotoLook>() {
    /** How tall the time strip under the photo is. */
    fun stripHeight(w: Int, h: Int) = if (h > w) 92 else 76

    override fun look(b: Board, w: Int, h: Int) = PhotoLook(b.photoNote, b.photo, b.s.photoTime, Format.time(b.now.toLocalTime(), b.is24),
        Format.longDate(b.today), Format.shortDate(b.today))

    override fun tap(l: PhotoLook, x: Float, y: Float, w: Int, h: Int) = when {
        !inMessage(y, h) -> null
        l.note == PhotoNote.NotAllowed -> Ask.Photos
        l.note == PhotoNote.Empty -> Ask.PhotoSetup
        else -> null
    }

    override fun draw(c: Canvas, k: Kit, l: PhotoLook, w: Int, h: Int) {
        when (l.note) {
            PhotoNote.NotAllowed -> { k.centred(c, Words.s(R.string.photo_not_allowed_title), Words.s(R.string.photo_not_allowed_line), w, 0f, h.toFloat()); return }
            PhotoNote.Empty -> { k.centred(c, Words.s(R.string.photo_empty_title), Words.s(R.string.photo_empty_line), w, 0f, h.toFloat()); return }
            PhotoNote.Loading -> if (l.photo == null) { k.centred(c, Words.s(R.string.face_photo), null, w, 0f, h.toFloat()); return }
            PhotoNote.Ready -> Unit
        }
        val p = l.photo ?: return
        c.drawBitmap(p, 0f, 0f, null)
        if (!l.strip) return
        val sh = stripHeight(w, h)
        val y = (h - sh).toFloat()
        c.drawRect(0f, y, w.toFloat(), h.toFloat(), k.paper)
        k.rule(c, 0f, w.toFloat(), y)
        val tp = k.text(38f, k.bold)
        val dp = k.text(26f, k.regular, Paint.Align.RIGHT)
        val base = y + (sh + k.cap(tp)) / 2 + 2f
        c.drawText(l.time, M, base, tp)
        // The date in full where it fits beside the time, else short ("Niedz., 8 lis") rather than cut.
        val room = w - 2 * M - tp.measureText(l.time) - 24f
        c.drawText(k.cut(if (dp.measureText(l.date) <= room) l.date else l.shortDate, dp, room), w - M, base, dp)
    }

    override fun say(l: PhotoLook) = when (l.note) {
        PhotoNote.NotAllowed -> Words.s(R.string.face_photo) + ". " + Words.s(R.string.photo_said_not_allowed)
        PhotoNote.Empty -> Words.s(R.string.face_photo) + ". " + Words.s(R.string.photo_said_empty)
        else -> Words.s(R.string.photo_said) + " " + if (l.strip) "${l.time}, ${l.date}." else ""
    }
}

// ---- Glance -----------------------------------------------------------------------------------------------------------

data class GlanceLook(val hm: String, val ampm: String, val date: String, val note: CalNote, val event: EventLine?, val later: List<EventLine>,
                      val weather: WeatherNow?, val moon: String, val moonLit: Int, val moonWaxing: Boolean)

/**
 * The desk at a glance: the time large, the date, what's next on the calendar and what comes after, and the weather
 * (or tonight's moon when there's no weather to show).
 */
object GlanceArt : Art<GlanceLook>() {
    override fun look(b: Board, w: Int, h: Int): GlanceLook {
        val up = UpNextArt.look(b, w, h)
        val moon = app.kompakt.desk.data.Astro.moon(java.time.Instant.ofEpochMilli(b.ms))
        val main = up.main ?: up.allDay.firstOrNull()?.let { EventLine(Words.s(R.string.cal_when_all_day, Format.day(b.today, b.today)), it, null) }
        val later = if (up.main != null) up.later.take(3) else emptyList()
        return GlanceLook(b.hm, b.ampm, Format.longDate(b.today), up.note, main, later, b.weather?.let { weatherNow(it, b) },
            moon.phase, Math.round(moon.lit * 100).toInt(), moon.waxing)
    }

    override fun tap(l: GlanceLook, x: Float, y: Float, w: Int, h: Int) = if (l.note == CalNote.NotAllowed && y > h * 0.3f && y < h * 0.8f) Ask.Calendar else null

    /** The time, as wide as [width] allows, AM or PM small at its shoulder; returns its baseline. */
    private fun time(c: Canvas, k: Kit, l: GlanceLook, x: Float, width: Float, top: Float, maxSize: Float, centre: Boolean): Float {
        val share = 0.21f
        val probe = k.text(100f, k.bold)
        val em = probe.measureText(l.hm) / 100f + if (l.ampm.isEmpty()) 0f else 0.06f + k.text(100f * share, k.bold).measureText(l.ampm) / 100f
        val size = kotlin.math.floor(minOf(maxSize, width / em))
        val p = k.text(size, k.bold)
        val ap = k.text(size * share, k.bold)
        val tw = p.measureText(l.hm)
        val aw = if (l.ampm.isEmpty()) 0f else ap.measureText(l.ampm) + size * 0.06f
        val x0 = if (centre) x + (width - tw - aw) / 2 else x - size * 0.03f
        val base = top + k.cap(p)
        c.drawText(l.hm, x0, base, p)
        if (l.ampm.isNotEmpty()) c.drawText(l.ampm, x0 + tw + size * 0.06f, base - k.cap(p) + k.cap(ap), ap)
        return base
    }

    /** What's next, large, then what comes after as rows, down to [bottom]. */
    private fun events(c: Canvas, k: Kit, l: GlanceLook, x: Float, top: Float, width: Float, bottom: Float, big: Float) {
        when {
            l.note == CalNote.NotAllowed -> {
                k.draw(c, k.fitWrap(Words.s(R.string.cal_not_allowed_short), k.regular, width, bottom - top, 30f, 20f), k.regular, x, top + 8f)
                return
            }
            l.event == null -> { c.drawText(Words.s(R.string.cal_nothing_coming_up), x, top + 40f, k.text(30f, k.regular)); return }
        }
        val e = l.event!!
        val wp = k.text(28f, k.bold)
        var y = top + k.cap(wp)
        c.drawText(k.cut(e.time, wp, width), x, y, wp)
        y += 26f
        val placeRoom = if (e.place != null) 52f else 0f
        val laterRoom = if (l.later.isNotEmpty()) 80f else 0f
        val t = k.fitWrap(e.title, k.bold, width, bottom - y - placeRoom - laterRoom, big, 30f, 1.12f, most = 3)
        k.draw(c, t, k.bold, x, y)
        y += t.height
        if (e.place != null) {
            y += 44f
            val p = k.text(26f, k.regular)
            Glyphs.pin(c, x + 9f, y - k.cap(p) / 2, 24f)
            c.drawText(k.cut(e.place, p, width - 30f), x + 30f, y, p)
        }
        y += 30f
        val tp = k.text(22f, k.bold)
        val np = k.text(26f, k.regular)
        for (a in l.later) {
            if (y + 72f > bottom + 4f) break
            k.dotted(c, x, x + width, y)
            c.drawText(k.cut(a.time, tp, width), x, y + 14f + k.cap(tp), tp)
            c.drawText(k.cut(a.title, np, width), x, y + 14f + k.cap(tp) + 12f + k.cap(np), np)
            y += 76f
        }
    }

    /** The weather in one line, or tonight's moon. */
    private fun sky(c: Canvas, k: Kit, l: GlanceLook, x: Float, cy: Float, width: Float) {
        val n = l.weather
        val wp = k.text(28f, k.bold)
        val sp = k.text(24f, k.regular)
        if (n != null) {
            Glyphs.weather(c, n.sky, x + 42f, cy, 84f)
            val tp = k.text(62f, k.bold)
            c.drawText(n.temp, x + 100f, cy + k.cap(tp) / 2, tp)
            val tx = x + 100f + tp.measureText(n.temp) + 22f
            c.drawText(k.cut(n.words, wp, x + width - tx), tx, cy - 5f, wp)
            val hiLo = if (sp.measureText(n.hiLoShort) <= x + width - tx || n.hiLoTight.isEmpty()) n.hiLoShort else n.hiLoTight
            c.drawText(k.cut(hiLo, sp, x + width - tx), tx, cy + 7f + k.cap(sp), sp)
        } else {
            val d = 72
            c.drawBitmap(Glyphs.moon(d, l.moonLit / 100.0, l.moonWaxing, false), x + 6f, cy - d / 2f, null)
            c.drawText(k.cut(l.moon, wp, width - 100f), x + 100f, cy - 5f, wp)
            c.drawText(Words.s(R.string.moon_lit, l.moonLit), x + 100f, cy + 7f + k.cap(sp), sp)
        }
    }

    override fun draw(c: Canvas, k: Kit, l: GlanceLook, w: Int, h: Int) {
        if (h > w) {
            val base = time(c, k, l, M, w - 2 * M, 50f, 200f, true)
            val dp = k.text(32f, k.regular, Paint.Align.CENTER)
            val dateY = base + 34f + k.cap(dp)
            c.drawText(k.cut(l.date, dp, w - 2 * M), w / 2f, dateY, dp)
            k.rule(c, M, w - M, dateY + 32f)
            val skyTop = h - 132f
            events(c, k, l, M, dateY + 32f + 36f, w - 2 * M, skyTop - 14f, 62f)
            k.dotted(c, M, w - M, skyTop)
            sky(c, k, l, M, skyTop + 68f, w - 2 * M)
        } else {
            val split = w * 0.55f
            val base = time(c, k, l, M, split - M - 30f, 46f, 170f, false)
            val dp = k.text(30f, k.regular)
            c.drawText(k.cut(l.date, dp, split - M - 30f), M, base + 32f + k.cap(dp), dp)
            k.dotted(c, M, split - 30f, h - 148f)
            sky(c, k, l, M, h - 76f, split - M - 30f)
            k.vrule(c, split, 36f, h - 36f)
            events(c, k, l, split + 30f, 44f, w - split - 30f - M, h - 24f, 52f)
        }
    }

    override fun say(l: GlanceLook) = "${l.hm} ${l.ampm}, ${l.date}. " + when {
        l.note == CalNote.NotAllowed -> Words.s(R.string.cal_said_not_allowed_short) + " "
        l.event == null -> Words.s(R.string.cal_said_nothing) + " "
        else -> Words.s(R.string.cal_said_event, l.event.time.replace("·", ","), l.event.title) + ". " +
            l.later.joinToString(" ") { Words.s(R.string.cal_said_event, it.time, it.title) + "." } + " "
    } + (l.weather?.let { "${it.temp}, ${it.words}." } ?: "${l.moon}.")
}
