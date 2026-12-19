package app.kompakt.desk.art

import android.graphics.Canvas
import android.graphics.Paint
import app.kompakt.desk.R
import app.kompakt.desk.art.Kit.Companion.M
import app.kompakt.desk.model.Format
import app.kompakt.desk.model.Words
import java.time.LocalDate
import java.time.Month
import java.time.temporal.ChronoUnit
import kotlin.math.floor
import kotlin.math.min

// ---- Year -------------------------------------------------------------------------------------------------------------

data class YearLook(val year: Int, val month: Int, val day: Int, val left: Int, val share: Int, val leap: Boolean)

/**
 * The year as dots, a column for each month (a row on its side): the days gone filled, today ringed, the days to
 * come as open circles. TRMNL's most-loved screen after the weather, drawn as a Kompakt month grid.
 */
object YearArt : Art<YearLook>() {
    override fun look(b: Board, w: Int, h: Int): YearLook {
        val d = b.today
        val length = d.lengthOfYear()
        val left = length - d.dayOfYear
        return YearLook(d.year, d.monthValue, d.dayOfMonth, left, Math.round(d.dayOfYear * 100f / length), d.isLeapYear)
    }

    private fun dot(c: Canvas, k: Kit, cx: Float, cy: Float, r: Float, past: Boolean, today: Boolean) {
        when {
            today -> { c.drawCircle(cx, cy, r * 1.25f, k.ink); c.drawCircle(cx, cy, r * 2.05f, k.line(2.5f)) }
            past -> c.drawCircle(cx, cy, r, k.ink)
            else -> c.drawCircle(cx, cy, r - 0.75f, k.line(1.5f))
        }
    }

    override fun draw(c: Canvas, k: Kit, l: YearLook, w: Int, h: Int) {
        val yp = k.text(if (h > w) 64f else 52f, k.bold)
        val sp = k.text(28f, k.regular, Paint.Align.RIGHT)
        val bp = k.text(30f, k.bold, Paint.Align.RIGHT)
        val top = if (h > w) 30f else 24f
        c.drawText("${l.year}", M, top + k.cap(yp), yp)
        val leftText = Words.p(R.plurals.year_left, l.left, l.left)
        c.drawText(leftText, w - M, top + k.cap(bp) + (k.cap(yp) - k.cap(bp) - k.cap(sp) - 14f) / 2, bp)
        c.drawText(Words.s(R.string.year_gone, l.share), w - M, top + k.cap(yp), sp)
        val gridTop = top + k.cap(yp) + 30f
        val months = Month.entries
        val ip = k.text(22f, k.bold, Paint.Align.CENTER)
        if (h > w) {
            val pitchX = (w - 2 * M) / 12
            val labels = gridTop + k.cap(ip)
            val y0 = labels + 18f
            val pitchY = floor((h - 26f - y0) / 31)
            val r = min(pitchX, pitchY) * 0.27f
            for ((mi, m) in months.withIndex()) {
                val cx = M + pitchX * (mi + 0.5f)
                c.drawText(Format.narrowMonth(m), cx, labels, ip)
                for (day in 1..m.length(l.leap)) {
                    val past = mi + 1 < l.month || (mi + 1 == l.month && day < l.day)
                    dot(c, k, cx, y0 + pitchY * (day - 0.5f), r, past, mi + 1 == l.month && day == l.day)
                }
            }
        } else {
            val labelW = 40f
            val pitchX = (w - 2 * M - labelW) / 31
            val pitchY = floor((h - 20f - gridTop) / 12)
            val r = min(pitchX, pitchY) * 0.27f
            for ((mi, m) in months.withIndex()) {
                val cy = gridTop + pitchY * (mi + 0.5f)
                c.drawText(Format.narrowMonth(m), M + 12f, cy + k.cap(ip) / 2, ip)
                for (day in 1..m.length(l.leap)) {
                    val past = mi + 1 < l.month || (mi + 1 == l.month && day < l.day)
                    dot(c, k, M + labelW + pitchX * (day - 0.5f), cy, r, past, mi + 1 == l.month && day == l.day)
                }
            }
        }
    }

    override fun say(l: YearLook) = Words.s(R.string.year_said, l.year, Words.p(R.plurals.year_said_left, l.left, l.left),
        Words.p(R.plurals.year_said_gone, l.share, l.share))
}

// ---- Countdown --------------------------------------------------------------------------------------------------------

data class CountLook(val name: String, val date: String, val days: Long)

/** Days to go to one date, in very large figures: Christmas, a trip, a birthday. */
object CountdownArt : Art<CountLook>() {
    /** The date counted to: the one set, or the next Christmas. */
    fun target(name: String, set: String, today: LocalDate): LocalDate {
        set.takeIf { it.isNotEmpty() }?.let { s -> runCatching { LocalDate.parse(s) }.getOrNull()?.let { return it } }
        val christmas = LocalDate.of(today.year, 12, 25)
        return if (christmas.isBefore(today)) christmas.plusYears(1) else christmas
    }

    override fun look(b: Board, w: Int, h: Int): CountLook {
        val t = target(b.s.countdownName, b.s.countdownDate, b.today)
        return CountLook(b.s.countdownName.ifBlank { Words.s(if (b.s.countdownDate.isEmpty()) R.string.countdown_christmas else R.string.face_countdown) },
            if (t.year != b.today.year) Format.longDateYear(t) else Format.longDate(t), ChronoUnit.DAYS.between(b.today, t))
    }

    /** How many days, for choosing the words' form; the figures themselves are drawn on their own, large. */
    private fun count(l: CountLook) = kotlin.math.abs(l.days).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

    /** The words under the figures: "days to go", "day ago". */
    private fun words(l: CountLook) = when {
        l.days == 0L -> Words.s(R.string.countdown_today)
        l.days > 0 -> Words.p(R.plurals.countdown_to_go, count(l))
        else -> Words.p(R.plurals.countdown_ago, count(l))
    }

    override fun draw(c: Canvas, k: Kit, l: CountLook, w: Int, h: Int) {
        val figures = if (l.days == 0L) Words.s(R.string.countdown_today) else "${kotlin.math.abs(l.days)}"
        val under = if (l.days == 0L) "" else words(l)
        if (h > w) {
            val name = k.fitWrap(l.name, k.bold, w - 2 * M, 130f, 52f, 30f, 1.12f, most = 2)
            k.draw(c, name, k.bold, M, 50f)
            val dp = k.text(28f, k.regular)
            val dateY = 50f + name.height + 26f + k.cap(dp)
            c.drawText(k.cut(l.date, dp, w - 2 * M), M, dateY, dp)
            k.rule(c, M, w - M, dateY + 30f)
            val room = h - (dateY + 34f) - 60f
            val size = k.fit(figures, k.bold, w - 2 * M, k.sizeForCap(k.bold, (room - 80f) * 0.8f))
            val fp = k.text(size, k.bold)
            val up = k.text(40f, k.regular)
            val block = k.cap(fp) + (if (under.isEmpty()) 0f else 40f + k.cap(up))
            val y = dateY + 34f + (room - block) / 2 + k.cap(fp)
            c.drawText(figures, M - size * 0.04f, y, fp)
            if (under.isNotEmpty()) c.drawText(under, M, y + 40f + k.cap(up), up)
        } else {
            val split = w * 0.5f
            val size = k.fit(figures, k.bold, split - M - 20f, k.sizeForCap(k.bold, h * 0.52f))
            val fp = k.text(size, k.bold)
            val up = k.text(36f, k.regular)
            val block = k.cap(fp) + (if (under.isEmpty()) 0f else 36f + k.cap(up))
            val y = (h - block) / 2 + k.cap(fp)
            c.drawText(figures, M - size * 0.04f, y, fp)
            if (under.isNotEmpty()) c.drawText(under, M, y + 36f + k.cap(up), up)
            k.vrule(c, split, 40f, h - 40f)
            val x = split + 30f
            val name = k.fitWrap(l.name, k.bold, w - x - M, h * 0.5f, 52f, 28f, 1.12f, most = 3)
            val dp = k.text(28f, k.regular)
            val lines = k.wrap(l.date, dp, w - x - M, 2)
            val total = name.height + 30f + lines.size * 38f
            val top = (h - total) / 2
            k.draw(c, name, k.bold, x, top)
            var yy = top + name.height + 30f + k.cap(dp)
            for (line in lines) { c.drawText(line, x, yy, dp); yy += 38f }
        }
    }

    override fun say(l: CountLook) = Words.s(R.string.countdown_said, l.name, l.date, when {
        l.days == 0L -> Words.s(R.string.countdown_said_today)
        l.days > 0 -> Words.p(R.plurals.countdown_said_to_go, count(l), count(l))
        else -> Words.p(R.plurals.countdown_said_ago, count(l), count(l))
    })
}
