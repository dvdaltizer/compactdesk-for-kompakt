package app.kompakt.desk.art

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** Lines of text fitted to a box: their size, the lines, and the step from one baseline to the next. */
data class Wrapped(val size: Float, val lines: List<String>, val step: Float) {
    val height get() = if (lines.isEmpty()) 0f else step * (lines.size - 1) + size * 0.72f
}

/**
 * What every screen draws with: Mudita's Lato in five weights, black on white, and the measures the screens share.
 * Sizes are px on the Kompakt's 480 × 800 panel; [u] scales them for any other size (1 on the phone).
 */
class Kit(val thin: Typeface, val light: Typeface, val regular: Typeface, val bold: Typeface, val black: Typeface, val italic: Typeface) {

    private val bounds = Rect()

    /** A fresh text paint: anti-aliased black, [size] px. */
    fun text(size: Float, face: Typeface = regular, align: Paint.Align = Paint.Align.LEFT) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        typeface = face
        textSize = size
        textAlign = align
    }

    /** Solid black. */
    val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.FILL }
    /** Solid white, for knocking out. */
    val paper = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }

    /** A black line [width] px wide with round ends. */
    fun line(width: Float, cap: Paint.Cap = Paint.Cap.ROUND) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = width
        strokeCap = cap
        strokeJoin = Paint.Join.ROUND
    }

    /** How tall capitals and figures stand in [p]. */
    fun cap(p: Paint): Float {
        p.getTextBounds("H", 0, 1, bounds)
        return -bounds.top.toFloat()
    }

    /** The size at which [face]'s capitals stand [capPx] tall. */
    fun sizeForCap(face: Typeface, capPx: Float): Float = capPx / capShare(face)

    private val shares = HashMap<Typeface, Float>()
    private fun capShare(face: Typeface): Float = shares.getOrPut(face) { cap(text(1000f, face)) / 1000f }

    /** The largest size up to [size] at which [s] in [face] fits [width] (never under [least]). */
    fun fit(s: String, face: Typeface, width: Float, size: Float, least: Float = 8f): Float {
        val w = text(size, face).measureText(s)
        return if (w <= width) size else floor(max(least, size * width / w))
    }

    /** [s] cut to fit [width] with an ellipsis. */
    fun cut(s: String, p: Paint, width: Float): String {
        if (p.measureText(s) <= width) return s
        var n = s.length
        while (n > 0 && p.measureText(s, 0, n) + p.measureText("…") > width) n--
        return s.substring(0, n).trimEnd(' ', ',', '·') + "…"
    }

    /** [s] broken into lines no wider than [width], at most [most]; the last one ends in "…" if there's more. */
    fun wrap(s: String, p: Paint, width: Float, most: Int = Int.MAX_VALUE): List<String> {
        val words = s.split(' ').filter { it.isNotEmpty() }
        val out = ArrayList<String>()
        var line = ""
        var i = 0
        while (i < words.size) {
            val word = words[i]
            val next = if (line.isEmpty()) word else "$line $word"
            if (p.measureText(next) <= width || line.isEmpty()) {
                line = next
                i++
            } else {
                out += line
                line = ""
                if (out.size == most) break
            }
        }
        if (line.isNotEmpty() && out.size < most) out += line
        if (out.isNotEmpty() && (i < words.size || p.measureText(out.last()) > width)) {
            val rest = (listOf(out.last()) + words.drop(i)).joinToString(" ")
            out[out.lastIndex] = cut(rest, p, width)
        }
        return out
    }

    /**
     * [s] in [face] as large as it can be, up to [size], in a [width] × [height] box: wrapped onto as many lines as fit,
     * never more than [most], and never smaller than [least] (then cut short).
     */
    fun fitWrap(s: String, face: Typeface, width: Float, height: Float, size: Float, least: Float = 14f, leading: Float = 1.22f,
                most: Int = Int.MAX_VALUE): Wrapped {
        var lo = least
        var hi = size
        var best: Wrapped? = null
        repeat(14) {
            val z = floor((lo + hi) / 2)
            val p = text(z, face)
            val step = z * leading
            val lines = wrap(s, p, width, Int.MAX_VALUE)
            // Every word whole: wrap() cuts a word wider than the line ("newslet…"), and the cut line measures as fitting.
            val fits = lines.size <= most && lines.all { p.measureText(it) <= width + 0.5f } &&
                s.split(' ').all { it.isEmpty() || p.measureText(it) <= width + 0.5f } &&
                step * (lines.size - 1) + z * 0.75f <= height
            if (fits) { best = Wrapped(z, lines, step); lo = z } else hi = z
            if (hi - lo < 1) return@repeat
        }
        best?.let { return it }
        val p = text(least, face)
        val step = least * leading
        val room = max(1, minOf(most, ((height - least * 0.75f) / step).toInt() + 1))
        return Wrapped(least, wrap(s, p, width, room), step)
    }

    /** Draws [w]'s lines with the top of their capitals at [top]. */
    fun draw(c: Canvas, w: Wrapped, face: Typeface, x: Float, top: Float, align: Paint.Align = Paint.Align.LEFT) {
        val p = text(w.size, face, align)
        val capH = cap(p)
        for ((i, line) in w.lines.withIndex()) c.drawText(line, x, top + capH + i * w.step, p)
    }

    /** A thick black rule, as under Mudita's headers. */
    fun rule(c: Canvas, x1: Float, x2: Float, y: Float, thick: Float = RULE) = c.drawRect(x1, y, x2, y + thick, ink)
    fun vrule(c: Canvas, x: Float, y1: Float, y2: Float, thick: Float = RULE) = c.drawRect(x, y1, x + thick, y2, ink)

    private val dots = Paint().apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = 2f
        pathEffect = DashPathEffect(floatArrayOf(2f, 3f), 0f)
    }

    /** Mudita's fine dotted line between rows, a little heavier for a desk. */
    fun dotted(c: Canvas, x1: Float, x2: Float, y: Float) {
        val yy = floor(y) + 1f
        c.drawLine(floor(x1), yy, floor(x2), yy, dots)
    }

    /**
     * Mudita's header on a desk screen: a bold title on the left, a plain [right] word (usually the time) on the right,
     * and the thick rule. Returns where the space under it starts.
     */
    fun header(c: Canvas, title: String, right: String?, w: Int, top: Float = 0f): Float {
        val p = text(TITLE, bold)
        val r = right?.let { text(TITLE, regular, Paint.Align.RIGHT) }
        val rw = r?.measureText(right) ?: 0f
        c.drawText(cut(title, p, w - 2 * M - rw - 24f), M, top + 58f, p)
        if (r != null) c.drawText(right!!, w - M, top + 58f, r)
        rule(c, 0f, w.toFloat(), top + HEADER)
        return top + HEADER + RULE
    }

    /** A message in the middle of an empty screen: a bold line and a plain one, as Mudita's empty states. */
    fun centred(c: Canvas, headline: String, line: String?, w: Int, top: Float, bottom: Float) {
        val hp = text(34f, bold, Paint.Align.CENTER)
        val lp = text(26f, regular, Paint.Align.CENTER)
        val lines = line?.let { wrap(it, lp, w - 2 * M - 20) } ?: emptyList()
        val block = cap(hp) + if (lines.isEmpty()) 0f else 22f + lines.size * 36f
        var y = (top + bottom) / 2 - block / 2 + cap(hp)
        for (l in wrap(headline, hp, w - 2 * M)) { c.drawText(l, w / 2f, y, hp); y += 46f }
        y += -46f + 22f + cap(lp) + 4f
        for (l in lines) { c.drawText(l, w / 2f, y, lp); y += 36f }
    }

    companion object {
        /** The side margin on a desk screen. */
        const val M = 28f
        /** The header row and its thick rule, as Mudita's (64 dp and 3 dp on the phone). */
        const val HEADER = 82f
        const val RULE = 4f
        /** A header's title: Mudita's 26 sp. */
        const val TITLE = 35f

        @Volatile private var shared: Kit? = null

        /** Lato from MMD, loaded once for the desk and its previews. */
        fun of(context: Context): Kit = shared ?: synchronized(this) {
            shared ?: run {
                fun font(name: String, fallback: Typeface): Typeface = runCatching {
                    val id = context.resources.getIdentifier(name, "font", context.packageName)
                    if (id == 0) null else ResourcesCompat.getFont(context, id)
                }.getOrNull() ?: fallback
                val regular = font("lato_regular", Typeface.DEFAULT)
                Kit(font("lato_thin", regular), font("lato_light", regular), regular, font("lato_bold", Typeface.DEFAULT_BOLD),
                    font("lato_black", Typeface.DEFAULT_BOLD), font("lato_italic", regular)).also { shared = it }
            }
        }
    }
}

/** The shorter side over the phone's 480 px: 1 on the Kompakt. */
fun unit(w: Int, h: Int) = min(w, h) / 480f
