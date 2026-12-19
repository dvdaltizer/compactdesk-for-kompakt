package app.kompakt.desk.art

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import app.kompakt.desk.R
import app.kompakt.desk.art.Kit.Companion.M
import app.kompakt.desk.data.Ev
import app.kompakt.desk.data.Events
import app.kompakt.desk.model.Format
import app.kompakt.desk.model.Words
import java.time.Duration
import java.time.LocalTime
import kotlin.math.max
import kotlin.math.min

/** One block of the work day: an hour, or hours run together when the same thing fills them. */
data class DayBlock(
    val from: Int, val to: Int, val label: String, val lines: List<String>,
    /** 0 done, 1 now, 2 still to come. */
    val state: Int,
    /** How much of a block that's now has gone, 0–1, in steps the panel can show. */
    val gone: Float,
    val left: String,
)

/** The one task (or free stretch) on now, for the one-at-a-time view: what, when, how long is left, what's next. */
data class Focus(val label: String, val title: String, val range: String, val left: String, val gone: Float, val next: String?, val free: Boolean)

data class WorkdayLook(val time: String, val note: CalNote, val head: String, val tail: String, val blocks: List<DayBlock>, val allDay: String?,
                       /** Every block in order, 0 done, 1 now, 2 to come: the strip over the one-at-a-time view. */
                       val map: List<Int>, val mapGone: Float, val focus: Focus?, val start: Int, val step: Int)

/**
 * The work day in blocks, for seeing the day at a glance: a block for each hour (or the length set) from start to end,
 * each holding what's on then (an event that fills several blocks is one tall block). Blocks done are shaded and
 * ticked, the block now fills as its time goes and says how long is left, the rest stand open. Or, with "One task at
 * a time" on, the task on now fills the screen, with the day as a strip of blocks over it and what's next under it.
 */
object WorkdayArt : Art<WorkdayLook>() {
    private fun label(minute: Int, is24: Boolean, full: Boolean): String {
        val t = LocalTime.of(minute / 60 % 24, minute % 60)
        return when {
            is24 -> if (t.minute == 0) "%02d".format(t.hour) else "%02d:%02d".format(t.hour, t.minute)
            full -> Format.shortTime(t, false)
            t.minute == 0 -> "${Format.hour12(t.hour)}"
            else -> "${Format.hour12(t.hour)}:%02d".format(t.minute)
        }
    }

    /** "1 – 2 PM", "11 AM – 1 PM", "13:00 – 14:00". */
    private fun range(a: Int, b: Int, is24: Boolean): String {
        val ta = LocalTime.of(a / 60 % 24, a % 60)
        val tb = LocalTime.of(b / 60 % 24, b % 60)
        if (is24) return Format.hm(ta, true) + " – " + Format.hm(tb, true)
        val sb = Format.shortTime(tb, false)
        // Both in the morning or both after noon: AM or PM once, at the end.
        return if (ta.hour < 12 == tb.hour < 12) label(a, false, false) + " – " + sb else Format.shortTime(ta, false) + " – " + sb
    }

    /** "1 h 20 min left". */
    private fun leftWords(minutes: Int) = Words.s(R.string.workday_left, Format.span(Duration.ofMinutes(minutes.toLong())))

    override fun look(b: Board, w: Int, h: Int): WorkdayLook {
        val start = b.s.workStart
        val step = b.s.workBlock.coerceIn(15, 240)
        val end = max(b.s.workEnd, start + step)
        val now = b.now.hour * 60 + b.now.minute
        val today = b.cal.on(b.today)
        val timed = today.filter { !it.allDay }
        fun minuteOf(ms: Long) = Events.local(ms).let { if (it.toLocalDate().isBefore(b.today)) 0 else if (it.toLocalDate().isAfter(b.today)) 24 * 60 else it.hour * 60 + it.minute }
        // The day cut into blocks; the last one ends with the day.
        val units = generateSequence(start) { it + step }.takeWhile { it < end }.map { it to min(it + step, end) }.toList()
        // Blocks with the same things in them run together into one.
        val spans = ArrayList<Triple<Int, Int, List<Ev>>>()
        for ((from, to) in units) {
            val evs = timed.filter { minuteOf(it.begin) < to && minuteOf(it.end) > from }
            val last = spans.lastOrNull()
            if (last != null && evs.isNotEmpty() && evs == last.third) spans[spans.lastIndex] = Triple(last.first, to, evs)
            else spans += Triple(from, to, evs)
        }
        val blocks = spans.mapIndexed { i, (from, to, evs) ->
            val state = when { now >= to -> 0; now >= from -> 1; else -> 2 }
            val lines = evs.sortedBy { it.begin }.map { e ->
                val m = minuteOf(e.begin)
                if (m > from && m < to) Words.s(R.string.workday_block_at, label(m, b.is24, false), e.title) else e.title
            }
            val gone = if (state == 1) ((now - from).toFloat() / (to - from)).coerceIn(0f, 1f) else if (state == 0) 1f else 0f
            DayBlock(from, to, label(from, b.is24, i == 0 || (from == 12 * 60 && !b.is24)), lines, state, Math.round(gone * 40) / 40f,
                if (state == 1) leftWords(to - now) else "")
        }
        val total = units.size
        val done = units.count { it.second <= now }
        val (head, tail) = when {
            now < start -> Words.s(R.string.workday_starts_at, label(start, b.is24, true)) to Words.p(R.plurals.workday_blocks, total, total)
            now >= end -> Words.s(R.string.workday_done) to Words.s(R.string.workday_all_of, total, total)
            else -> Words.s(R.string.workday_progress, Words.p(R.plurals.workday_done_count, done, done),
                Words.p(R.plurals.workday_to_go_count, total - done, total - done)) to Words.s(R.string.workday_ends_at, label(end, b.is24, true))
        }
        val allDay = today.filter { it.allDay }.takeIf { it.isNotEmpty() }?.joinToString(" · ") { it.title }
        val map = units.map { (from, to) -> when { now >= to -> 0; now >= from -> 1; else -> 2 } }
        val mapGone = units.firstOrNull { now in it.first until it.second }?.let { (now - it.first).toFloat() / (it.second - it.first) } ?: 0f
        val focus = if (b.s.workFocus) focus(timed, ::minuteOf, now, start, end, b.is24) else null
        return WorkdayLook(b.headerTime, if (b.cal.allowed) CalNote.Ready else CalNote.NotAllowed, head, tail, blocks, allDay, map,
            Math.round(mapGone * 20) / 20f, focus, start, step)
    }

    /** What's on now, as the one-at-a-time view shows it. */
    private fun focus(timed: List<Ev>, minuteOf: (Long) -> Int, now: Int, start: Int, end: Int, is24: Boolean): Focus {
        val spans = timed.map { Triple(it, minuteOf(it.begin), minuteOf(it.end)) }.filter { it.third > it.second }.sortedBy { it.second }
        fun nextAfter(m: Int) = spans.firstOrNull { it.second >= m && it.second < end }?.let { Words.s(R.string.workday_next_item, label(it.second, is24, true), it.first.title) }
        return when {
            now < start -> {
                val first = spans.firstOrNull { it.second >= start && it.second < end }
                Focus(Words.s(R.string.workday_focus_first), first?.first?.title ?: Words.s(R.string.workday_focus_day),
                    first?.let { range(it.second, it.third, is24) } ?: range(start, end, is24),
                    Words.s(R.string.workday_starts_in, Format.span(Duration.ofMinutes((start - now).toLong()))), 0f,
                    first?.let { nextAfter(it.third) }, first == null)
            }
            now >= end -> Focus("", Words.s(R.string.workday_done), range(start, end, is24), "", 1f, null, false)
            else -> {
                // The task on now that ends soonest; between tasks, the free stretch until the next one.
                val on = spans.filter { now >= it.second && now < it.third }.minByOrNull { it.third }
                if (on != null) {
                    val (e, a, z) = on
                    Focus(Words.s(R.string.workday_focus_now), e.title, range(a, z, is24), leftWords(z - now), ((now - a).toFloat() / (z - a)).coerceIn(0f, 1f),
                        nextAfter(z), false)
                } else {
                    val from = max(start, spans.filter { it.third <= now }.maxOfOrNull { it.third } ?: start)
                    val to = min(end, spans.firstOrNull { it.second > now }?.second ?: end)
                    Focus(Words.s(R.string.workday_focus_now), Words.s(R.string.workday_free_time), range(from, to, is24), leftWords(to - now),
                        ((now - from).toFloat() / max(1, to - from)).coerceIn(0f, 1f),
                        nextAfter(now + 1), true)
                }
            }
        }.let { it.copy(gone = Math.round(it.gone * 40) / 40f) }
    }

    override fun tap(l: WorkdayLook, x: Float, y: Float, w: Int, h: Int) = if (l.note == CalNote.NotAllowed && inMessage(y, h)) Ask.Calendar else null

    /** Fixed dots, one pixel in eight: a shade the panel shows as it is and never re-dithers as it grows. */
    private val shade: Paint by lazy {
        val tile = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.WHITE)
            for ((x, y) in listOf(0 to 0, 2 to 2)) setPixel(x, y, Color.BLACK)
        }
        Paint().apply { shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT) }
    }

    /** Words over the shade: a white edge round each letter keeps them readable. */
    private fun halo(c: Canvas, k: Kit, s: String, x: Float, y: Float, p: Paint, shaded: Boolean) {
        if (shaded) c.drawText(s, x, y, Paint(p).apply { style = Paint.Style.STROKE; strokeWidth = 5f; color = Color.WHITE; strokeJoin = Paint.Join.ROUND })
        c.drawText(s, x, y, p)
    }

    private fun tick(c: Canvas, k: Kit, cx: Float, cy: Float, s: Float) {
        c.drawCircle(cx, cy, s * 0.62f, k.paper)
        c.drawCircle(cx, cy, s * 0.62f, k.line(3f))
        val p = Path().apply { moveTo(cx - s * 0.28f, cy + s * 0.02f); lineTo(cx - s * 0.06f, cy + s * 0.24f); lineTo(cx + s * 0.32f, cy - s * 0.22f) }
        c.drawPath(p, k.line(3.5f))
    }

    /** One block in [r]: its shade, outline, words, and the tick or the time left. */
    /**
     * One block in [r]: its shade, outline, words, and the tick or the time left. [inLabel] puts the block's time inside
     * it (the sideways grid); [mark] is false on the second part of a block that wraps onto the next row, which shows
     * neither the tick nor the time left again.
     */
    private fun block(c: Canvas, k: Kit, bl: DayBlock, r: RectF, inLabel: Boolean, mark: Boolean = true) {
        val corner = 12f
        if (bl.state == 0) c.drawRoundRect(r, corner, corner, shade)
        if (bl.state == 1 && bl.gone > 0f) {
            c.save()
            c.clipRect(r.left, r.top, r.left + (r.width() * bl.gone).toInt(), r.bottom)
            c.drawRoundRect(r, corner, corner, shade)
            c.restore()
        }
        c.drawRoundRect(RectF(r.left + 1.5f, r.top + 1.5f, r.right - 1.5f, r.bottom - 1.5f), corner, corner, k.line(if (bl.state == 1) 5f else 2.5f))
        val shaded = bl.state != 2
        val x = r.left + 16f
        var top = r.top
        val leftP = k.text(22f, k.bold, Paint.Align.RIGHT)
        val showLeft = mark && bl.state == 1
        val showTick = mark && bl.state == 0
        if (inLabel) {
            val lp = k.text(20f, k.bold)
            halo(c, k, bl.label, x, r.top + 12f + k.cap(lp), lp, shaded)
            top = r.top + 12f + k.cap(lp)
            // Too narrow for the time and the time left on one row: the time left goes on a row of its own under it.
            if (showLeft && lp.measureText(bl.label) + leftP.measureText(bl.left) + 40f > r.width()) {
                top += 10f + k.cap(leftP)
                halo(c, k, bl.left, x, top, Paint(leftP).apply { textAlign = Paint.Align.LEFT }, false)
            }
        }
        // A tall block keeps its tick or time left in the top corner and gives the words the full width under it.
        val tall = r.height() > 110f && !inLabel
        if (tall && (showLeft || showTick)) top = r.top + 40f
        // The tick sits in the top corner on its side too (beside the hour), so the words keep clear of it there as well:
        // "9:15 Plan the week" ran under it.
        val rightRoom = if (tall) 0f else if (showTick) 44f else if (inLabel) 0f else if (showLeft) leftP.measureText(bl.left) + 24f else 0f
        // Every event in the block, as large as fits (25 down to 19), a name wrapping onto two lines where the block is
        // narrow; if they still don't fit, one line joined by dots. Measured to the last line's descenders.
        val face = if (bl.state == 1) k.bold else k.regular
        val room = r.bottom - top - if (inLabel) 22f else 12f
        val width = r.width() - 32f - rightRoom
        fun set(size: Float) = k.text(size, face).let { p -> bl.lines.flatMap { if (inLabel) k.wrap(it, p, width, 2) else listOf(it) } }
        fun need(n: Int, size: Float) = size * 0.72f + (n - 1) * size * 1.18f + size * 0.24f
        var size = 25f
        while (size > 19f && need(set(size).size, size) > room) size -= 1f
        val lineH = size * 1.18f
        val wrapped = set(size)
        val shown = if (need(wrapped.size, size) <= room) wrapped else listOf(bl.lines.joinToString(" · "))
        val np = k.text(size, face)
        val block = (shown.size - 1) * lineH + k.cap(np)
        var y = if (inLabel) top + 12f + k.cap(np) else top + max(6f, (r.bottom - top - block) / 2) + k.cap(np)
        for (line in shown) {
            if (y > r.bottom - 4f) break
            halo(c, k, k.cut(line, np, width), x, y, np, shaded)
            y += lineH
        }
        when {
            showTick -> tick(c, k, r.right - 26f, if (tall || inLabel) r.top + 26f else r.centerY(), 30f)
            showLeft && !(inLabel && top > r.top + 40f) -> {
                val by = (if (tall || inLabel) r.top + 26f else r.centerY()) + k.cap(leftP) / 2
                halo(c, k, bl.left, r.right - 14f, by, leftP, false)
            }
        }
    }

    override fun draw(c: Canvas, k: Kit, l: WorkdayLook, w: Int, h: Int) {
        val top = k.header(c, Words.s(R.string.face_workday), l.time, w)
        if (l.note == CalNote.NotAllowed) { notAllowed(c, k, w, h, top); return }
        if (l.focus != null) { focus(c, k, l, l.focus, w, h, top); return }
        val hp = k.text(28f, k.bold)
        val tp = k.text(26f, k.regular, Paint.Align.RIGHT)
        var y = top + 22f + k.cap(hp)
        c.drawText(l.head, M, y, hp)
        c.drawText(l.tail, w - M, y, tp)
        if (l.allDay != null) {
            y += 34f
            val ap = k.text(22f, k.bold)
            val label = Words.s(R.string.workday_all_day) + "  "
            c.drawText(label, M, y, ap)
            c.drawText(k.cut(l.allDay, k.text(23f, k.regular), w - 2 * M - ap.measureText(label)), M + ap.measureText(label), y, k.text(23f, k.regular))
        }
        val gridTop = y + 22f
        val gap = 8f
        val total = l.map.size
        val end = l.blocks.last().to
        if (h > w) {
            // A column of blocks, labelled on the left like a timetable.
            val labelW = 70f
            val perMinute = (h - 14f - gridTop) / (end - l.start)
            val lp = k.text(if (total > 12) 20f else 24f, k.bold, Paint.Align.RIGHT)
            for (bl in l.blocks) {
                val r = RectF(M + labelW - 12f, gridTop + (bl.from - l.start) * perMinute, w - M, gridTop + (bl.to - l.start) * perMinute - gap * 0.75f)
                c.drawText(bl.label, M + labelW - 22f, r.top + min(8f + k.cap(lp), r.height() / 2 + k.cap(lp) / 2), lp)
                block(c, k, bl, r, false)
            }
        } else {
            // Rows of four, read like a page: with hour blocks, mornings on top and afternoons under them.
            val cols = min(4, total)
            val rows = (total + cols - 1) / cols
            val cw = (w - 2 * M - (cols - 1) * gap) / cols
            val rh = (h - 14f - gridTop - (rows - 1) * gap) / rows
            for (bl in l.blocks) {
                var i = (bl.from - l.start) / l.step
                val last = (bl.to - 1 - l.start) / l.step
                while (i <= last) {
                    val row = i / cols
                    val runEnd = min(last, (row + 1) * cols - 1)
                    val col = i % cols
                    val span = runEnd - i + 1
                    val r = RectF(M + col * (cw + gap), gridTop + row * (rh + gap), M + col * (cw + gap) + span * cw + (span - 1) * gap, gridTop + row * (rh + gap) + rh)
                    val from = l.start + i * l.step
                    val to = min(bl.to, l.start + (runEnd + 1) * l.step)
                    // Each part shades as far as now has got through it; the time left shows on the part now is in.
                    val now = bl.from + bl.gone * (bl.to - bl.from)
                    val gone = if (bl.state == 1) ((now - from) / (to - from)).coerceIn(0f, 1f) else bl.gone
                    val mark = if (bl.state == 1) now >= from && now < to else to == bl.to
                    block(c, k, bl.copy(label = if (from == bl.from) bl.label else label(from, false, false), gone = gone), r, true, mark)
                    i = runEnd + 1
                }
            }
        }
    }

    /** The day as a strip of small blocks: done shaded, now outlined heavy and filling, the rest open. */
    private fun strip(c: Canvas, k: Kit, l: WorkdayLook, x: Float, y: Float, width: Float, height: Float) {
        val n = l.map.size
        val gap = if (n > 12) 4f else 6f
        val bw = (width - (n - 1) * gap) / n
        for ((i, st) in l.map.withIndex()) {
            val r = RectF(x + i * (bw + gap), y, x + i * (bw + gap) + bw, y + height)
            val corner = 6f
            if (st == 0) c.drawRoundRect(r, corner, corner, shade)
            if (st == 1 && l.mapGone > 0f) { c.save(); c.clipRect(r.left, r.top, r.left + (r.width() * l.mapGone).toInt(), r.bottom); c.drawRoundRect(r, corner, corner, shade); c.restore() }
            c.drawRoundRect(RectF(r.left + 1f, r.top + 1f, r.right - 1f, r.bottom - 1f), corner, corner, k.line(if (st == 1) 4f else 2f))
        }
    }

    /** One task at a time: the day's strip, the task large, the time left over a bar that fills, and what's next. */
    private fun focus(c: Canvas, k: Kit, l: WorkdayLook, f: Focus, w: Int, h: Int, top: Float) {
        val upright = h > w
        strip(c, k, l, M, top + 20f, w - 2 * M, if (upright) 34f else 28f)
        val sp = k.text(24f, k.bold)
        val tp = k.text(23f, k.regular, Paint.Align.RIGHT)
        val y0 = top + 20f + (if (upright) 34f else 28f) + 16f + k.cap(sp)
        c.drawText(l.head, M, y0, sp)
        c.drawText(l.tail, w - M, y0, tp)
        val nextH = if (f.next != null) (if (upright) 92f else 72f) else 0f
        val bottom = h - 18f - nextH - (if (nextH > 0) 16f else 0f)
        val face = if (f.free) k.light else k.bold
        if (upright) {
            var y = y0 + 40f
            val lp = k.text(28f, k.bold)
            if (f.label.isNotEmpty()) { c.drawText(f.label, M, y + k.cap(lp), lp); y += k.cap(lp) + 22f }
            val barH = 64f
            val leftH = if (f.left.isNotEmpty()) 92f else 0f
            val room = bottom - y - 44f - leftH - barH - 30f
            val t = k.fitWrap(f.title, face, w - 2 * M, room, 92f, 36f, 1.1f, most = 3)
            k.draw(c, t, face, M, y)
            y += t.height + 22f + t.size * 0.22f
            val rp = k.text(30f, k.regular)
            c.drawText(f.range, M, y + k.cap(rp), rp)
            val barTop = bottom - barH
            if (f.left.isNotEmpty()) {
                val big = k.text(k.fit(f.left, k.bold, w - 2 * M, 64f), k.bold)
                c.drawText(f.left, M, barTop - 26f, big)
            }
            bar(c, k, RectF(M, barTop, w - M, barTop + barH), f.gone)
        } else {
            val split = w * 0.58f
            var y = y0 + 34f
            val lp = k.text(26f, k.bold)
            if (f.label.isNotEmpty()) { c.drawText(f.label, M, y + k.cap(lp), lp); y += k.cap(lp) + 18f }
            val rp = k.text(28f, k.regular)
            val t = k.fitWrap(f.title, face, split - M - 24f, bottom - y - 50f, 76f, 30f, 1.1f, most = 3)
            k.draw(c, t, face, M, y)
            c.drawText(f.range, M, y + t.height + 20f + t.size * 0.22f + k.cap(rp), rp)
            val x = split + 6f
            val barH = 56f
            val barTop = bottom - barH
            if (f.left.isNotEmpty()) {
                val big = k.text(k.fit(f.left, k.bold, w - M - x, 56f), k.bold)
                c.drawText(f.left, x, barTop - 24f, big)
            }
            bar(c, k, RectF(x, barTop, w - M, barTop + barH), f.gone)
        }
        val next = f.next ?: return
        val r = RectF(M, h - 18f - nextH, w - M, h - 18f)
        c.drawRoundRect(RectF(r.left + 1.25f, r.top + 1.25f, r.right - 1.25f, r.bottom - 1.25f), 12f, 12f, k.line(2.5f))
        val np = k.text(22f, k.bold)
        val vp = k.text(if (upright) 27f else 25f, k.regular)
        val label = Words.s(R.string.workday_next_label) + "  "
        val base = r.centerY() + k.cap(vp) / 2
        c.drawText(label, r.left + 16f, base, np)
        c.drawText(k.cut(next, vp, r.width() - 32f - np.measureText(label)), r.left + 16f + np.measureText(label), base, vp)
    }

    /** A wide bar that fills with the fixed shade as the task's time goes. */
    private fun bar(c: Canvas, k: Kit, r: RectF, gone: Float) {
        val corner = 14f
        if (gone > 0f) { c.save(); c.clipRect(r.left, r.top, r.left + (r.width() * gone).toInt(), r.bottom); c.drawRoundRect(r, corner, corner, shade); c.restore() }
        c.drawRoundRect(RectF(r.left + 2f, r.top + 2f, r.right - 2f, r.bottom - 2f), corner, corner, k.line(4f))
    }

    override fun say(l: WorkdayLook): String {
        val title = Words.s(R.string.face_workday)
        return if (l.note == CalNote.NotAllowed) "$title. " + Words.s(R.string.cal_said_not_allowed_short) else if (l.focus != null)
            "$title. " + Words.s(R.string.workday_said_focus, l.focus.label, l.focus.title, l.focus.range) + " ${l.focus.left}." +
                (l.focus.next?.let { " " + Words.s(R.string.workday_said_next, it.replace("·", ",")) } ?: "") + " ${l.head}."
        else
            "$title. ${l.head}. ${l.tail}. " + l.blocks.joinToString(". ") { b ->
                val what = if (b.lines.isEmpty()) Words.s(R.string.workday_said_free) else b.lines.joinToString(", ")
                when (b.state) {
                    0 -> Words.s(R.string.workday_said_block_done, b.label, what)
                    1 -> Words.s(R.string.workday_said_block_now, b.label, what, b.left)
                    else -> Words.s(R.string.workday_said_block, b.label, what)
                }
            }
    }
}
