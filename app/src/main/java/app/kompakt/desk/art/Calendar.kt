package app.kompakt.desk.art

import android.graphics.Canvas
import android.graphics.Paint
import app.kompakt.desk.R
import app.kompakt.desk.art.Kit.Companion.M
import app.kompakt.desk.data.Ev
import app.kompakt.desk.data.Events
import app.kompakt.desk.model.Format
import app.kompakt.desk.model.Words
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/** Where a calendar screen stands: not allowed to read, nothing on, or something to show. */
enum class CalNote { NotAllowed, Empty, Ready }

/** One event as a calendar screen writes it: when, what, where. */
data class EventLine(val time: String, val title: String, val place: String?)

private fun timeOf(ms: Long, is24: Boolean) = Format.shortTime(Events.local(ms).toLocalTime(), is24)

/** "Now · until 3:30 PM", "In 25 min · 2:30 PM", "Tomorrow · 9 AM", "Thursday · All day". */
fun whenLong(e: Ev, b: Board): String {
    val now = b.ms
    return when {
        e.allDay -> Words.s(R.string.cal_when_all_day, Format.day(e.startDay, b.today))
        e.on(now) -> Words.s(R.string.cal_when_now_until, Events.local(e.end).let {
            if (it.toLocalDate() == b.today) Format.shortTime(it.toLocalTime(), b.is24)
            else Words.s(R.string.cal_day_time, Format.shortWeekday(it.toLocalDate()), Format.shortTime(it.toLocalTime(), b.is24))
        })
        e.startDay == b.today && e.begin - now < 3 * 3_600_000L -> Words.s(R.string.cal_when_in, Format.span(Duration.ofMillis(e.begin - now)), timeOf(e.begin, b.is24))
        else -> Words.s(R.string.cal_when_day_time, Format.day(e.startDay, b.today), timeOf(e.begin, b.is24))
    }
}

/** "2:30 PM" today, "Tomorrow 9 AM", "Thu 9 AM", "Nov 22" after a week; all-day events by their day alone. */
fun whenShort(e: Ev, b: Board): String {
    val days = ChronoUnit.DAYS.between(b.today, e.startDay)
    if (e.allDay) return when {
        days <= 0L -> Words.s(R.string.cal_short_today)
        days == 1L -> Words.s(R.string.cal_short_tomorrow)
        days < 7 -> Format.shortWeekday(e.startDay)
        else -> Format.shortMonthDay(e.startDay)
    }
    if (e.on(b.ms)) return Words.s(R.string.cal_short_now)
    val time = timeOf(e.begin, b.is24)
    return when {
        days <= 0L -> time
        days == 1L -> Words.s(R.string.cal_short_tomorrow_at, time)
        days < 7 -> Words.s(R.string.cal_day_time, Format.shortWeekday(e.startDay), time)
        else -> Words.s(R.string.cal_day_time, Format.shortMonthDay(e.startDay), time)
    }
}

/** The message a calendar screen shows until Desk may read the calendars. */
internal fun notAllowed(c: Canvas, k: Kit, w: Int, h: Int, top: Float) =
    k.centred(c, Words.s(R.string.cal_not_allowed_title), Words.s(R.string.cal_not_allowed_line), w, top, h.toFloat())

/** A small place line with a pin before it. */
private fun placeLine(c: Canvas, k: Kit, place: String, x: Float, y: Float, width: Float, size: Float) {
    val p = k.text(size, k.regular)
    val cap = k.cap(p)
    Glyphs.pin(c, x + size * 0.36f, y - cap / 2, size * 0.92f)
    c.drawText(k.cut(place, p, width - size * 0.95f), x + size * 0.95f, y, p)
}

// ---- Up next ----------------------------------------------------------------------------------------------------------

data class UpNextLook(val time: String, val note: CalNote, val allDay: List<String>, val main: EventLine?, val later: List<EventLine>)

/** The next thing on, large: when, what and where, today's all-day events over it and what comes after under it. */
object UpNextArt : Art<UpNextLook>() {
    override fun look(b: Board, w: Int, h: Int): UpNextLook {
        if (!b.cal.allowed) return UpNextLook(b.headerTime, CalNote.NotAllowed, emptyList(), null, emptyList())
        val ahead = b.cal.ahead(b.ms, b.today)
        val allDay = ahead.filter { it.allDay && it.touches(b.today) }
        val rest = ahead.filter { !(it.allDay && it.touches(b.today)) }
        val main = rest.firstOrNull()?.let { EventLine(whenLong(it, b), it.title, it.place) }
        val later = rest.drop(1).take(6).map { EventLine(whenShort(it, b), it.title, null) }
        return UpNextLook(b.headerTime, if (main == null && allDay.isEmpty()) CalNote.Empty else CalNote.Ready, allDay.map { it.title }, main, later)
    }

    override fun tap(l: UpNextLook, x: Float, y: Float, w: Int, h: Int) = if (l.note == CalNote.NotAllowed && inMessage(y, h)) Ask.Calendar else null

    /** The main event, from [top] down, [width] wide. Returns where it ends. */
    private fun main(c: Canvas, k: Kit, e: EventLine, x: Float, top: Float, width: Float, room: Float, big: Float): Float {
        val wp = k.text(30f, k.bold)
        var y = top + k.cap(wp)
        c.drawText(k.cut(e.time, wp, width), x, y, wp)
        y += 26f
        val placeRoom = if (e.place != null) 56f else 0f
        val t = k.fitWrap(e.title, k.bold, width, room - (y - top) - placeRoom, big, 30f, 1.14f, most = 3)
        k.draw(c, t, k.bold, x, y)
        y += t.height + 6f
        if (e.place != null) { y += 44f; placeLine(c, k, e.place, x, y, width, 28f) }
        return y
    }

    /** Later events as rows: when in bold over what, dotted lines between. */
    private fun later(c: Canvas, k: Kit, rows: List<EventLine>, x: Float, top: Float, width: Float, bottom: Float) {
        val tp = k.text(24f, k.bold)
        val np = k.text(28f, k.regular)
        val rowH = 86f
        var y = top
        for (e in rows) {
            if (y + rowH > bottom + 2f) break
            k.dotted(c, x, x + width, y)
            c.drawText(k.cut(e.time, tp, width), x, y + 18f + k.cap(tp), tp)
            c.drawText(k.cut(e.title, np, width), x, y + 18f + k.cap(tp) + 14f + k.cap(np), np)
            y += rowH
        }
    }

    override fun draw(c: Canvas, k: Kit, l: UpNextLook, w: Int, h: Int) {
        var top = k.header(c, Words.s(R.string.face_upnext), l.time, w)
        when (l.note) {
            CalNote.NotAllowed -> { notAllowed(c, k, w, h, top); return }
            CalNote.Empty -> { k.centred(c, Words.s(R.string.upnext_empty_title), Words.s(R.string.upnext_empty_line), w, top, h.toFloat()); return }
            CalNote.Ready -> Unit
        }
        if (l.allDay.isNotEmpty()) {
            val lp = k.text(24f, k.bold)
            val tp = k.text(26f, k.regular)
            val label = Words.s(R.string.upnext_all_day) + "  "
            val y = top + 26f + k.cap(tp)
            c.drawText(label, M, y, lp)
            val lw = lp.measureText(label)
            c.drawText(k.cut(l.allDay.joinToString(" · "), tp, w - 2 * M - lw), M + lw, y, tp)
            top = y + 24f
            k.dotted(c, M, w - M, top)
        }
        val e = l.main
        if (h > w) {
            if (e == null) return
            val end = main(c, k, e, M, top + 34f, w - 2 * M, (h - top) * 0.56f, 84f)
            later(c, k, l.later, M, end + 40f, w - 2 * M, h - 12f)
        } else {
            val split = w * 0.56f
            if (e != null) main(c, k, e, M, top + 26f, split - M - 28f, h - top - 40f, 68f)
            k.vrule(c, split, top + 24f, h - 24f, 2f)
            later(c, k, l.later, split + 28f, top + 10f, w - split - 28f - M, h - 8f)
        }
    }

    override fun say(l: UpNextLook): String = Words.s(R.string.face_upnext) + ". " + when (l.note) {
        CalNote.NotAllowed -> Words.s(R.string.cal_said_not_allowed)
        CalNote.Empty -> Words.s(R.string.cal_said_nothing)
        CalNote.Ready -> (if (l.allDay.isEmpty()) "" else Words.s(R.string.upnext_said_all_day, l.allDay.joinToString(", ")) + " ") +
            (l.main?.let {
                val time = it.time.replace("·", ",")
                (if (it.place == null) Words.s(R.string.cal_said_event, time, it.title) else Words.s(R.string.upnext_said_event_at, time, it.title, it.place)) + ". "
            } ?: "") +
            l.later.joinToString(". ") { Words.s(R.string.cal_said_event, it.time, it.title) }
    }
}

// ---- Today ------------------------------------------------------------------------------------------------------------

data class DayRow(val time: String, val title: String, val place: String?, val past: Boolean, val now: Boolean)
data class TodayLook(val title: String, val time: String, val note: CalNote, val rows: List<DayRow>, val nowAt: Int, val tomorrow: String?)

/** Today's events in order, a thick line where now falls, the ones gone by in a lighter type. */
object TodayArt : Art<TodayLook>() {
    override fun look(b: Board, w: Int, h: Int): TodayLook {
        val title = Format.shortDate(b.today)
        if (!b.cal.allowed) return TodayLook(title, b.headerTime, CalNote.NotAllowed, emptyList(), -1, null)
        val on = b.cal.on(b.today)
        val rows = on.map { e ->
            DayRow(if (e.allDay) Words.s(R.string.today_all_day) else if (e.startDay.isBefore(b.today)) Words.s(R.string.today_until, timeOf(e.end, b.is24))
                else timeOf(e.begin, b.is24),
                e.title, e.place, !e.allDay && e.end <= b.ms, e.on(b.ms))
        }
        val nowAt = on.indexOfFirst { !it.allDay && it.begin > b.ms }.let { if (it < 0) on.size else it }
        val firstTomorrow = b.cal.on(b.today.plusDays(1)).firstOrNull()
        val tomorrow = firstTomorrow?.let {
            if (it.allDay) Words.s(R.string.today_next_all_day, it.title) else Words.s(R.string.today_next_at, timeOf(it.begin, b.is24), it.title)
        }
        // The line for now only means something among timed events.
        return TodayLook(title, b.headerTime, if (rows.isEmpty()) CalNote.Empty else CalNote.Ready, rows,
            if (on.any { it.title.isNotEmpty() && !it.allDay }) nowAt else -1, tomorrow)
    }

    override fun tap(l: TodayLook, x: Float, y: Float, w: Int, h: Int) = if (l.note == CalNote.NotAllowed && inMessage(y, h)) Ask.Calendar else null

    private const val ROW = 84f

    private fun row(c: Canvas, k: Kit, r: DayRow, x: Float, y: Float, width: Float) {
        val timeW = 128f
        val tp = k.text(24f, if (r.past) k.light else k.bold)
        val np = k.text(28f, when { r.now -> k.bold; r.past -> k.light; else -> k.regular })
        val base = y + (ROW - k.cap(np)) / 2 + k.cap(np) - (if (r.place != null) 12f else 0f)
        c.drawText(k.cut(r.time, tp, timeW - 10f), x, base, tp)
        c.drawText(k.cut(r.title, np, width - timeW), x + timeW, base, np)
        if (r.place != null) c.drawText(k.cut(r.place, k.text(21f, if (r.past) k.light else k.regular), width - timeW), x + timeW, base + 28f, k.text(21f, if (r.past) k.light else k.regular))
    }

    /** The line for now: a thick rule with a dot where it starts. */
    private fun nowLine(c: Canvas, k: Kit, x: Float, y: Float, width: Float) {
        c.drawCircle(x + 6f, y, 7f, k.ink)
        k.rule(c, x + 6f, x + width, y - 2f)
    }

    override fun draw(c: Canvas, k: Kit, l: TodayLook, w: Int, h: Int) {
        val top = k.header(c, l.title, l.time, w)
        when (l.note) {
            CalNote.NotAllowed -> { notAllowed(c, k, w, h, top); return }
            CalNote.Empty -> {
                k.centred(c, Words.s(R.string.today_empty_title), l.tomorrow?.let { Words.s(R.string.today_empty_tomorrow, it) } ?: Words.s(R.string.today_empty_none),
                    w, top, h.toFloat())
                return
            }
            CalNote.Ready -> Unit
        }
        val columns = if (w > h && l.rows.size > 4) 2 else 1
        val colW = (w - 2 * M - (columns - 1) * 32f) / columns
        val perColumn = ((h - top - 20f - (if (l.tomorrow != null && columns == 1) 70f else 0f)) / ROW).toInt().coerceAtLeast(1)
        val room = perColumn * columns
        // Keep what's still to come: drop events gone by from the top first, keeping the last one.
        var from = 0
        if (l.rows.size > room) from = (l.nowAt - 1).coerceIn(0, max(0, l.rows.size - room))
        val shown = l.rows.drop(from).take(room)
        val more = l.rows.size - from - shown.size
        var col = 0
        var y = top + 10f
        for ((i, r) in shown.withIndex()) {
            val idx = from + i
            if (i > 0 && i % perColumn == 0) { col++; y = top + 10f }
            val x = M + col * (colW + 32f)
            if (idx == l.nowAt && l.nowAt > 0) nowLine(c, k, x, y + 2f, colW) else if (i % perColumn != 0) k.dotted(c, x, x + colW, y)
            row(c, k, r, x, y, colW)
            y += ROW
        }
        if (l.nowAt >= l.rows.size && l.nowAt > 0 && shown.isNotEmpty()) nowLine(c, k, M + col * (colW + 32f), y + 2f, colW)
        if (more > 0) c.drawText(Words.p(R.plurals.today_more, more, more), w - M, h - 22f, k.text(24f, k.bold, Paint.Align.RIGHT))
        else if (l.tomorrow != null && columns == 1 && l.rows.all { it.past }) {
            val tp = k.text(24f, k.bold)
            val yy = h - 40f
            val label = Words.s(R.string.today_tomorrow_label) + "  "
            c.drawText(label, M, yy, tp)
            c.drawText(k.cut(l.tomorrow, k.text(26f, k.regular), w - 2 * M - tp.measureText(label)), M + tp.measureText(label), yy, k.text(26f, k.regular))
        }
    }

    override fun say(l: TodayLook): String = when (l.note) {
        CalNote.NotAllowed -> Words.s(R.string.face_today) + ". " + Words.s(R.string.cal_said_not_allowed)
        CalNote.Empty -> Words.s(R.string.today_said_empty) + (l.tomorrow?.let { " " + Words.s(R.string.today_said_tomorrow, it) } ?: "")
        CalNote.Ready -> l.title + ". " + l.rows.joinToString(". ") {
            if (it.past) Words.s(R.string.today_said_done, it.time, it.title) else Words.s(R.string.cal_said_item, it.time, it.title)
        }
    }
}

// ---- Week -------------------------------------------------------------------------------------------------------------

data class WeekDay(val weekday: String, val date: Int, val today: Boolean, val items: List<Pair<String, String>>)
data class WeekLook(val title: String, val time: String, val note: CalNote, val days: List<WeekDay>)

/** The next seven days from today: a row each when upright, a column each on its side. */
object WeekArt : Art<WeekLook>() {
    override fun look(b: Board, w: Int, h: Int): WeekLook {
        val end = b.today.plusDays(6)
        val title = Format.dayRange(b.today, end)
        if (!b.cal.allowed) return WeekLook(title, b.headerTime, CalNote.NotAllowed, emptyList())
        val days = (0L until 7L).map { i ->
            val d = b.today.plusDays(i)
            WeekDay(Format.shortWeekday(d), d.dayOfMonth, i == 0L, b.cal.on(d).filter { !(i == 0L && !it.allDay && it.end <= b.ms) }.map { e ->
                (if (e.allDay) "" else Format.tinyTime(Events.local(e.begin).toLocalTime(), b.is24)) to e.title
            })
        }
        return WeekLook(title, b.headerTime, CalNote.Ready, days)
    }

    override fun tap(l: WeekLook, x: Float, y: Float, w: Int, h: Int) = if (l.note == CalNote.NotAllowed && inMessage(y, h)) Ask.Calendar else null

    /** The day's number, in a black disc for today as in CompactCalendar's month. */
    private fun dateNumber(c: Canvas, k: Kit, d: WeekDay, cx: Float, cy: Float, size: Float) {
        val p = k.text(size, k.bold, Paint.Align.CENTER)
        if (d.today) {
            c.drawCircle(cx, cy, size * 0.82f, k.ink)
            p.color = android.graphics.Color.WHITE
        }
        c.drawText("${d.date}", cx, cy + k.cap(p) / 2, p)
    }

    override fun draw(c: Canvas, k: Kit, l: WeekLook, w: Int, h: Int) {
        val top = k.header(c, l.title, l.time, w)
        if (l.note == CalNote.NotAllowed) { notAllowed(c, k, w, h, top); return }
        if (h > w) {
            val rowH = (h - top - 8f) / 7
            for ((i, d) in l.days.withIndex()) {
                val y = top + i * rowH
                if (i > 0) k.dotted(c, M, w - M, y)
                val wp = k.text(22f, k.bold, Paint.Align.CENTER)
                c.drawText(d.weekday, M + 34f, y + 12f + k.cap(wp), wp)
                dateNumber(c, k, d, M + 34f, y + rowH * 0.62f, 30f)
                val x = M + 92f
                val width = w - M - x
                val lines = max(1, ((rowH - 8f) / 29f).toInt())
                val tp = k.text(22f, k.bold)
                val np = k.text(24f, k.regular)
                val items = d.items
                val show = if (items.size > lines) items.take(lines - 1) else items
                var yy = y + (rowH - (show.size + if (items.size > show.size) 1 else 0) * 29f) / 2 + 22f
                for ((t, title) in show) {
                    val tw = if (t.isEmpty()) 0f else tp.measureText(t) + 10f
                    if (t.isNotEmpty()) c.drawText(t, x, yy, tp)
                    c.drawText(k.cut(title, np, width - tw), x + tw, yy, np)
                    yy += 29f
                }
                if (items.size > show.size) (items.size - show.size).let { c.drawText(Words.p(R.plurals.week_more, it, it), x, yy, k.text(22f, k.regular)) }
            }
        } else {
            val colW = (w - 2 * 12f) / 7
            for ((i, d) in l.days.withIndex()) {
                val x = 12f + i * colW
                if (i > 0) c.drawLine(x, top + 12f, x, h - 12f, android.graphics.Paint().apply {
                    style = Paint.Style.STROKE; strokeWidth = 2f; pathEffect = android.graphics.DashPathEffect(floatArrayOf(2f, 3f), 0f)
                })
                val wp = k.text(21f, k.bold, Paint.Align.CENTER)
                c.drawText(d.weekday, x + colW / 2, top + 14f + k.cap(wp), wp)
                dateNumber(c, k, d, x + colW / 2, top + 72f, 26f)
                var yy = top + 120f
                val tp = k.text(18f, k.bold)
                val np = k.text(20f, k.regular)
                var n = 0
                for ((t, title) in d.items) {
                    val lines = k.wrap(title, np, colW - 14f, 2)
                    val need = (if (t.isEmpty()) 0f else 24f) + lines.size * 24f + 10f
                    if (yy + need > h - 30f) break
                    if (t.isNotEmpty()) { c.drawText(t, x + 8f, yy, tp); yy += 24f }
                    for (line in lines) { c.drawText(line, x + 8f, yy, np); yy += 24f }
                    yy += 10f
                    n++
                }
                if (n < d.items.size) c.drawText("+${d.items.size - n}", x + 8f, h - 18f, k.text(20f, k.bold))
            }
        }
    }

    override fun say(l: WeekLook) = if (l.note == CalNote.NotAllowed) Words.s(R.string.face_week) + ". " + Words.s(R.string.cal_said_not_allowed) else
        Words.s(R.string.week_said, l.title) + " " + l.days.joinToString(". ") { d ->
            Words.s(R.string.week_said_day, d.weekday, d.date,
                if (d.items.isEmpty()) Words.s(R.string.week_said_nothing) else d.items.joinToString(", ") { "${it.first} ${it.second}".trim() })
        }
}

// ---- Month ------------------------------------------------------------------------------------------------------------

data class Cell(val day: Int, val today: Boolean, val events: Int)
data class MonthLook(val month: String, val year: String, val time: String, val date: String, val weekdays: List<String>, val cells: List<Cell?>,
                     val note: CalNote, val next: List<EventLine>)

/** The month as CompactCalendar draws it (today a black disc, a dot under a day for each event), what's next beside it. */
object MonthArt : Art<MonthLook>() {
    override fun look(b: Board, w: Int, h: Int): MonthLook {
        val ym = YearMonth.from(b.today)
        val first = WeekFields.of(Locale.getDefault()).firstDayOfWeek
        val offset = (ym.atDay(1).dayOfWeek.value - first.value + 7) % 7
        val counts = HashMap<LocalDate, Int>()
        if (b.cal.allowed) for (e in b.cal.events) {
            var d = maxOf(e.startDay, ym.atDay(1))
            while (!d.isAfter(e.endDay) && !d.isAfter(ym.atEndOfMonth())) { counts[d] = (counts[d] ?: 0) + 1; d = d.plusDays(1) }
        }
        val cells = (0 until 42).map { i ->
            val n = i - offset + 1
            if (n < 1 || n > ym.lengthOfMonth()) null else Cell(n, n == b.today.dayOfMonth, counts[ym.atDay(n)] ?: 0)
        }.let { all -> all.take(((offset + ym.lengthOfMonth() + 6) / 7) * 7) }
        val weekdays = (0 until 7).map { Format.narrowWeekday(first.plus(it.toLong())) }
        val next = if (!b.cal.allowed) emptyList() else b.cal.ahead(b.ms, b.today).filter { !(it.allDay && it.startDay.isBefore(b.today)) }.take(4)
            .map { EventLine(whenShort(it, b), it.title, null) }
        return MonthLook(Format.month(b.today), "${b.today.year}", b.headerTime, Format.longDate(b.today), weekdays, cells,
            if (b.cal.allowed) CalNote.Ready else CalNote.NotAllowed, next)
    }

    override fun tap(l: MonthLook, x: Float, y: Float, w: Int, h: Int) =
        if (l.note == CalNote.NotAllowed && y > h * 0.6f) Ask.Calendar else null

    private fun grid(c: Canvas, k: Kit, l: MonthLook, x0: Float, y0: Float, cellW: Float, cellH: Float) {
        val wp = k.text(22f, k.bold, Paint.Align.CENTER)
        for ((i, d) in l.weekdays.withIndex()) c.drawText(d, x0 + cellW * (i + 0.5f), y0 + k.cap(wp), wp)
        val top = y0 + k.cap(wp) + 18f
        val np = k.text(min(28f, cellH * 0.42f), k.regular, Paint.Align.CENTER)
        val bp = k.text(np.textSize, k.bold, Paint.Align.CENTER).apply { color = android.graphics.Color.WHITE }
        val cap = k.cap(np)
        for ((i, cell) in l.cells.withIndex()) {
            if (cell == null) continue
            val cx = x0 + cellW * (i % 7 + 0.5f)
            val cy = top + cellH * (i / 7) + cellH * 0.42f
            if (cell.today) {
                c.drawCircle(cx, cy, min(cellW, cellH) * 0.4f, k.ink)
                c.drawText("${cell.day}", cx, cy + cap / 2, bp)
            } else c.drawText("${cell.day}", cx, cy + cap / 2, np)
            val dots = min(cell.events, 3)
            for (j in 0 until dots) c.drawCircle(cx + (j - (dots - 1) / 2f) * 9f, cy + min(cellW, cellH) * 0.4f + 7f, 3f, k.ink)
        }
    }

    private fun nextList(c: Canvas, k: Kit, l: MonthLook, x: Float, top: Float, width: Float, bottom: Float) {
        if (l.note == CalNote.NotAllowed) {
            k.draw(c, k.fitWrap(Words.s(R.string.cal_not_allowed_short), k.regular, width, bottom - top, 26f, 20f), k.regular, x, top + 16f)
            return
        }
        if (l.next.isEmpty()) { c.drawText(Words.s(R.string.cal_nothing_coming_up), x, top + 40f, k.text(26f, k.regular)); return }
        val tp = k.text(22f, k.bold)
        val np = k.text(26f, k.regular)
        var y = top
        for ((i, e) in l.next.withIndex()) {
            if (y + 74f > bottom) break
            if (i > 0) k.dotted(c, x, x + width, y)
            c.drawText(k.cut(e.time, tp, width), x, y + 14f + k.cap(tp), tp)
            c.drawText(k.cut(e.title, np, width), x, y + 14f + k.cap(tp) + 12f + k.cap(np), np)
            y += 76f
        }
    }

    override fun draw(c: Canvas, k: Kit, l: MonthLook, w: Int, h: Int) {
        val rows = l.cells.size / 7
        if (h > w) {
            val top = k.header(c, l.month, l.time, w)
            val cellW = (w - 2 * 16f) / 7
            val cellH = 62f
            grid(c, k, l, 16f, top + 22f, cellW, cellH)
            val gridEnd = top + 22f + 40f + rows * cellH + 8f
            k.rule(c, M, w - M, gridEnd, 2f)
            nextList(c, k, l, M, gridEnd + 6f, w - 2 * M, h - 10f)
        } else {
            val tp = k.text(42f, k.bold)
            c.drawText(l.month, M, 26f + k.cap(tp), tp)
            c.drawText(l.year, M + tp.measureText(l.month) + 14f, 26f + k.cap(tp), k.text(34f, k.regular))
            val cellW = 62f
            val cellH = (h - 26f - k.cap(tp) - 30f - 40f - 16f) / rows
            grid(c, k, l, M - 12f, 26f + k.cap(tp) + 30f, cellW, cellH)
            val x = M - 12f + 7 * cellW + 30f
            k.vrule(c, x - 16f, 28f, h - 28f, 2f)
            val big = k.text(56f, k.bold)
            c.drawText(l.time, x + 12f, 26f + k.cap(big), big.apply { textSize = k.fit(l.time, k.bold, w - x - 12f - M, 56f) })
            val dp = k.text(26f, k.regular)
            c.drawText(k.cut(l.date, dp, w - x - 12f - M), x + 12f, 26f + k.cap(big) + 22f + k.cap(dp), dp)
            nextList(c, k, l, x + 12f, 26f + k.cap(big) + 22f + k.cap(dp) + 24f, w - x - 12f - M, h - 8f)
        }
    }

    override fun say(l: MonthLook) = Words.s(R.string.month_said, l.month, l.year, l.date) + " " + when (l.note) {
        CalNote.NotAllowed -> Words.s(R.string.cal_said_not_allowed)
        else -> if (l.next.isEmpty()) Words.s(R.string.cal_said_nothing)
        else Words.s(R.string.month_said_next, l.next.joinToString(". ") { Words.s(R.string.cal_said_item, it.time, it.title) })
    }
}

