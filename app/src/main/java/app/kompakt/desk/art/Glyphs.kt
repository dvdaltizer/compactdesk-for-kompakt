package app.kompakt.desk.art

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import app.kompakt.desk.data.Sky
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * The desk's line drawings, in one stroke weight (about 7.5% of their size) with round ends, as Mudita's icons are
 * drawn: weather, sunrise and sunset, a place pin, and the moon.
 */
object Glyphs {
    private fun stroke(size: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.STROKE
        strokeWidth = (size * 0.075f).coerceAtLeast(2f)
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }

    /** A cloud filling a box [s] wide whose top-left is ([x], [y]), as an outline path. */
    private fun cloud(x: Float, y: Float, s: Float): Path {
        val p = Path()
        p.addCircle(x + s * 0.34f, y + s * 0.56f, s * 0.17f, Path.Direction.CW)
        p.addCircle(x + s * 0.54f, y + s * 0.46f, s * 0.22f, Path.Direction.CW)
        p.addCircle(x + s * 0.73f, y + s * 0.58f, s * 0.14f, Path.Direction.CW)
        val base = Path().apply { addRoundRect(RectF(x + s * 0.17f, y + s * 0.55f, x + s * 0.87f, y + s * 0.72f), s * 0.085f, s * 0.085f, Path.Direction.CW) }
        p.op(base, Path.Op.UNION)
        return p
    }

    private fun sun(c: Canvas, cx: Float, cy: Float, r: Float, line: Paint, rays: Boolean = true) {
        c.drawCircle(cx, cy, r, line)
        if (!rays) return
        for (i in 0 until 8) {
            val a = Math.toRadians(i * 45.0)
            c.drawLine(cx + (r * 1.45f * cos(a)).toFloat(), cy + (r * 1.45f * sin(a)).toFloat(),
                cx + (r * 1.95f * cos(a)).toFloat(), cy + (r * 1.95f * sin(a)).toFloat(), line)
        }
    }

    /** A crescent whose round side faces left, as the waxing evening moon is drawn in icons. */
    private fun crescent(cx: Float, cy: Float, r: Float): Path {
        val outer = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
        val bite = Path().apply { addCircle(cx + r * 0.62f, cy - r * 0.38f, r * 0.82f, Path.Direction.CW) }
        outer.op(bite, Path.Op.DIFFERENCE)
        return outer
    }

    /** The weather [sky] in a [size] box centred on [cx], [cy]. */
    fun weather(c: Canvas, sky: Sky, cx: Float, cy: Float, size: Float) {
        val line = stroke(size)
        val x = cx - size / 2
        val y = cy - size / 2
        when (sky) {
            Sky.Sun -> sun(c, cx, cy, size * 0.2f, line)
            Sky.Moon -> c.drawPath(crescent(cx, cy, size * 0.3f), line)
            Sky.PartSun, Sky.PartMoon -> {
                if (sky == Sky.PartSun) sun(c, x + size * 0.36f, y + size * 0.36f, size * 0.14f, line)
                else c.drawPath(crescent(x + size * 0.38f, y + size * 0.36f, size * 0.2f), line)
                val cl = cloud(x + size * 0.1f, y + size * 0.16f, size * 0.86f)
                c.drawPath(cl, white)
                c.drawPath(cl, line)
            }
            Sky.Cloud -> c.drawPath(cloud(x, y + size * 0.02f, size), line)
            Sky.Fog -> {
                c.drawPath(cloud(x + size * 0.08f, y - size * 0.08f, size * 0.84f), line)
                c.drawLine(x + size * 0.14f, y + size * 0.78f, x + size * 0.86f, y + size * 0.78f, line)
                c.drawLine(x + size * 0.26f, y + size * 0.92f, x + size * 0.74f, y + size * 0.92f, line)
            }
            else -> {
                // A cloud with what falls from it underneath.
                c.drawPath(cloud(x, y - size * 0.12f, size), line)
                val top = y + size * 0.7f
                val xs = floatArrayOf(0.32f, 0.5f, 0.68f)
                when (sky) {
                    Sky.Drizzle -> for (f in xs) c.drawPoint(x + size * f, top + size * 0.1f, line.apply { strokeWidth = size * 0.09f })
                    Sky.Rain -> for (f in xs) c.drawLine(x + size * (f + 0.04f), top, x + size * (f - 0.04f), top + size * 0.2f, line)
                    Sky.Snow -> for (f in xs) flake(c, x + size * f, top + size * 0.11f, size * 0.07f, line)
                    Sky.Sleet -> {
                        c.drawLine(x + size * 0.36f, top, x + size * 0.32f, top + size * 0.2f, line)
                        flake(c, x + size * 0.5f, top + size * 0.11f, size * 0.07f, line)
                        c.drawLine(x + size * 0.68f, top, x + size * 0.64f, top + size * 0.2f, line)
                    }
                    else -> { // Storm: a bolt
                        val bolt = Path().apply {
                            moveTo(x + size * 0.56f, top - size * 0.04f)
                            lineTo(x + size * 0.44f, top + size * 0.13f)
                            lineTo(x + size * 0.56f, top + size * 0.13f)
                            lineTo(x + size * 0.46f, top + size * 0.3f)
                        }
                        c.drawPath(bolt, line)
                    }
                }
            }
        }
    }

    private fun flake(c: Canvas, cx: Float, cy: Float, r: Float, line: Paint) {
        for (i in 0 until 3) {
            val a = Math.toRadians(90.0 + i * 60)
            c.drawLine(cx - (r * cos(a)).toFloat(), cy - (r * sin(a)).toFloat(), cx + (r * cos(a)).toFloat(), cy + (r * sin(a)).toFloat(), line)
        }
    }

    /** Sunrise ([rise]) or sunset: half a sun on the horizon with an arrow above. */
    fun sunrise(c: Canvas, cx: Float, cy: Float, size: Float, rise: Boolean) {
        val line = stroke(size)
        val base = cy + size * 0.22f
        val r = size * 0.2f
        c.drawArc(RectF(cx - r, base - r, cx + r, base + r), 180f, 180f, false, line)
        for (a in listOf(200.0, 250.0, 290.0, 340.0)) {
            val t = Math.toRadians(a)
            c.drawLine(cx + (r * 1.45f * cos(t)).toFloat(), base + (r * 1.45f * sin(t)).toFloat(),
                cx + (r * 1.85f * cos(t)).toFloat(), base + (r * 1.85f * sin(t)).toFloat(), line)
        }
        c.drawLine(cx - size * 0.44f, base, cx + size * 0.44f, base, line)
        // The arrow over it: up for sunrise, down for sunset.
        val top = cy - size * 0.45f
        val bottom = cy - size * 0.25f
        c.drawLine(cx, top, cx, bottom, line)
        val tip = if (rise) top else bottom
        val back = if (rise) size * 0.09f else -size * 0.09f
        c.drawLine(cx - size * 0.09f, tip + back, cx, tip, line)
        c.drawLine(cx + size * 0.09f, tip + back, cx, tip, line)
    }

    /** A place pin, [size] tall, its point at the bottom. */
    fun pin(c: Canvas, cx: Float, cy: Float, size: Float) {
        val line = stroke(size)
        val r = size * 0.3f
        val top = cy - size * 0.5f + line.strokeWidth / 2
        val p = Path().apply {
            moveTo(cx, cy + size * 0.5f - line.strokeWidth / 2)
            cubicTo(cx - r * 0.5f, cy + size * 0.16f, cx - r * 1.05f, cy - size * 0.02f, cx - r, top + r)
            arcTo(RectF(cx - r, top, cx + r, top + 2 * r), 180f, 180f)
            cubicTo(cx + r * 1.05f, cy - size * 0.02f, cx + r * 0.5f, cy + size * 0.16f, cx, cy + size * 0.5f - line.strokeWidth / 2)
        }
        c.drawPath(p, line)
        c.drawCircle(cx, top + r, r * 0.36f, line)
    }

    /** A small crescent, for "it's night there". */
    fun night(c: Canvas, cx: Float, cy: Float, size: Float) = c.drawPath(crescent(cx, cy, size * 0.42f), stroke(size).apply { strokeWidth = size * 0.11f })

    /** A small sun, for "it's day there". */
    fun day(c: Canvas, cx: Float, cy: Float, size: Float) = sun(c, cx, cy, size * 0.2f, stroke(size).apply { strokeWidth = size * 0.1f })

    // ---- The moon ---------------------------------------------------------------------------------------------------

    private val moons = LinkedHashMap<String, Bitmap>()

    /**
     * The moon [d] px across, [lit] (0–1) of it lit on the right while [waxing] (the left in the south), drawn in pure
     * black and white dots: a firm outline, the shadowed part in a fine even stipple, and the seas faintly dotted on the
     * lit part. Fixed dots, so the panel never re-dithers it.
     */
    fun moon(d: Int, lit: Double, waxing: Boolean, south: Boolean): Bitmap {
        val key = "$d/${Math.round(lit * 200)}/$waxing/$south"
        moons[key]?.let { return it }
        val b = Bitmap.createBitmap(d, d, Bitmap.Config.ARGB_8888)
        val px = IntArray(d * d) { Color.WHITE }
        val r = d / 2f - 1
        val c = d / 2f
        val ring = (d * 0.012f).coerceAtLeast(2.5f)
        val seas = listOf(
            floatArrayOf(-0.52f, -0.02f, 0.26f, 0.44f), floatArrayOf(-0.27f, -0.45f, 0.24f, 0.19f), floatArrayOf(0.12f, -0.38f, 0.15f, 0.14f),
            floatArrayOf(0.27f, -0.08f, 0.2f, 0.17f), floatArrayOf(0.62f, -0.3f, 0.1f, 0.09f), floatArrayOf(0.5f, 0.16f, 0.12f, 0.19f),
            floatArrayOf(-0.18f, 0.36f, 0.18f, 0.13f), floatArrayOf(0.2f, 0.32f, 0.12f, 0.1f),
        )
        for (y in 0 until d) for (x in 0 until d) {
            val dx = x + 0.5f - c
            val dy = y + 0.5f - c
            val dist = sqrt(dx * dx + dy * dy)
            if (dist > r) continue
            if (dist > r - ring) { px[y * d + x] = Color.BLACK; continue }
            // Where the lit part ends on this row: the terminator, half an ellipse.
            val half = sqrt((r * r - dy * dy).coerceAtLeast(0f))
            val term = half * (1 - 2 * lit).toFloat()
            val right = if (south) !waxing else waxing
            val litHere = if (right) dx >= term else -dx >= term
            val black = if (!litHere) {
                // The shadow: one dot in four, offset row by row so it reads as an even tone.
                x % 2 == 0 && (y % 2 == 0)
            } else {
                val fx = (if (south) -dx else dx) / r
                val fy = (if (south) -dy else dy) / r
                val sea = seas.any { s -> val ex = (fx - s[0]) / s[2]; val ey = (fy - s[1]) / s[3]; ex * ex + ey * ey <= 1f }
                sea && (x + (y / 2 % 2) * 2) % 4 == 0 && y % 2 == 0
            }
            if (black) px[y * d + x] = Color.BLACK
        }
        b.setPixels(px, 0, d, 0, 0, d, d)
        if (moons.size > 6) moons.remove(moons.keys.first())
        moons[key] = b
        return b
    }

    // ---- Dot-matrix figures -----------------------------------------------------------------------------------------

    /** Five-by-seven dot figures, drawn for the desk (no slashed zero). */
    val figures: Map<Char, Array<String>> = mapOf(
        '0' to arrayOf("01110", "10001", "10001", "10001", "10001", "10001", "01110"),
        '1' to arrayOf("00100", "01100", "10100", "00100", "00100", "00100", "11111"),
        '2' to arrayOf("01110", "10001", "00001", "00110", "01000", "10000", "11111"),
        '3' to arrayOf("01110", "10001", "00001", "00110", "00001", "10001", "01110"),
        '4' to arrayOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
        '5' to arrayOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
        '6' to arrayOf("01110", "10000", "10000", "11110", "10001", "10001", "01110"),
        '7' to arrayOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
        '8' to arrayOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
        '9' to arrayOf("01110", "10001", "10001", "01111", "00001", "00001", "01110"),
        ' ' to arrayOf("00000", "00000", "00000", "00000", "00000", "00000", "00000"),
    )
}
