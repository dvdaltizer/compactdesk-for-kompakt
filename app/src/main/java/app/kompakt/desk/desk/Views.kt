package app.kompakt.desk.desk

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import app.kompakt.desk.R
import app.kompakt.desk.art.Kit
import app.kompakt.desk.art.Shown
import kotlin.math.abs
import kotlin.math.min

/**
 * Holds the desk and turns it a quarter at a time. Android keeps the activity upright (MuditaOS's status bar
 * misbehaves in landscape, as Catbox Go found); this lays the desk out wide when the phone is on its side and turns
 * the picture, and touches with it.
 */
class Turner(context: Context, val stage: View) : FrameLayout(context) {
    /** 0 upright; 1 the desk's top toward the phone's right edge; 2 upside down; 3 its top toward the left edge. */
    var quarter = 0
        set(v) { if (field != v) { field = v; requestLayout() } }

    init { addView(stage) }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
        val (cw, ch) = if (quarter % 2 == 1) h to w else w to h
        stage.measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY))
    }

    override fun onLayout(changed: Boolean, left: Int, top: Int, right: Int, bottom: Int) {
        val w = right - left
        val h = bottom - top
        stage.layout(0, 0, stage.measuredWidth, stage.measuredHeight)
        stage.pivotX = 0f
        stage.pivotY = 0f
        stage.rotation = quarter * 90f
        stage.translationX = if (quarter == 1 || quarter == 2) w.toFloat() else 0f
        stage.translationY = if (quarter == 2 || quarter == 3) h.toFloat() else 0f
    }
}

/**
 * The screen showing: draws one [Shown] and redraws only when what it shows has changed. A sideways swipe goes to the
 * next or previous screen; a tap shows or hides the bars (or asks for what the screen's message needs).
 */
@SuppressLint("ViewConstructor")
class FaceView(context: Context, private val kit: Kit) : View(context) {
    interface Listener {
        fun onSwipe(forward: Boolean)
        fun onTap(x: Float, y: Float)
    }

    var listener: Listener? = null
    var shown: Shown? = null
        private set

    private val slop = ViewConfiguration.get(context).scaledTouchSlop * 2f
    private val swipe = 56 * resources.displayMetrics.density
    private var downX = 0f
    private var downY = 0f
    private var moved = false

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        isFocusable = true
    }

    /** Shows [s]; draws only if it differs from what's on the panel (or [always]). */
    fun show(s: Shown, always: Boolean = false) {
        val old = shown
        shown = s
        if (always || old == null || old.face != s.face || old.look != s.look) {
            contentDescription = s.say()
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(Color.WHITE)
        shown?.draw(canvas, kit, width, height)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = e.x; downY = e.y; moved = false }
            MotionEvent.ACTION_MOVE -> if (abs(e.x - downX) > slop || abs(e.y - downY) > slop) moved = true
            MotionEvent.ACTION_UP -> {
                val dx = e.x - downX
                val dy = e.y - downY
                when {
                    abs(dx) >= swipe && abs(dx) > abs(dy) * 1.4f -> listener?.onSwipe(dx < 0)
                    !moved -> { performClick(); listener?.onTap(e.x, e.y) }
                }
            }
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }
}

/** A line glyph that acts as a button: Mudita's ←, the settings sliders, and the round ‹ › keys. */
@SuppressLint("ViewConstructor")
class GlyphButton(context: Context, private val glyph: Glyph, label: String, onClick: () -> Unit) : View(context) {
    enum class Glyph { Back, Sliders, Previous, Next }

    private val d = resources.displayMetrics.density
    private val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 2.25f * d; strokeCap = Paint.Cap.SQUARE; strokeJoin = Paint.Join.MITER
    }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.FILL }

    init {
        contentDescription = label
        isClickable = true
        isFocusable = true
        setOnClickListener { onClick() }
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        when (glyph) {
            Glyph.Back -> {
                // MuditaOS's ←: a long thin arrow, 35 × 31 px with 3 px lines, 25 px from the edge.
                val x0 = 19 * d + line.strokeWidth / 2
                val mid = h / 2
                val half = 11.5f * d
                c.drawLine(x0, mid, x0 + 26 * d - line.strokeWidth / 2, mid, line)
                c.drawLine(x0, mid, x0 + half, mid - half, line)
                c.drawLine(x0, mid, x0 + half, mid + half, line)
            }
            Glyph.Sliders -> {
                val s = 28 * d
                val x0 = (w - s) / 2
                val y0 = (h - s) / 2
                val p = Paint(line).apply { strokeWidth = s * 0.085f; strokeCap = Paint.Cap.ROUND }
                for ((y, x) in listOf(0.24f to 0.64f, 0.50f to 0.36f, 0.76f to 0.60f)) {
                    c.drawLine(x0 + s * 0.12f, y0 + s * y, x0 + s * 0.88f, y0 + s * y, p)
                    c.drawCircle(x0 + s * x, y0 + s * y, s * 0.10f, fill)
                    c.drawCircle(x0 + s * x, y0 + s * y, s * 0.10f, p)
                }
            }
            Glyph.Previous, Glyph.Next -> {
                // A round outlined key with a thin chevron, as App Layout's Preview has along its bottom.
                val r = min(w, h) / 2 - 4 * d
                c.drawCircle(w / 2, h / 2, r, line)
                val cw = 7 * d
                val ch = 14 * d
                val p = Paint(line).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
                val path = Path()
                if (glyph == Glyph.Next) { path.moveTo(w / 2 - cw / 3, h / 2 - ch / 2); path.lineTo(w / 2 + cw * 2 / 3, h / 2); path.lineTo(w / 2 - cw / 3, h / 2 + ch / 2) }
                else { path.moveTo(w / 2 + cw / 3, h / 2 - ch / 2); path.lineTo(w / 2 - cw * 2 / 3, h / 2); path.lineTo(w / 2 + cw / 3, h / 2 + ch / 2) }
                c.drawPath(path, p)
            }
        }
    }
}

/**
 * Mudita's header over the desk while the bars show: ← (leave the desk), the screen's name, the settings sliders,
 * and the thick rule. Drawn on white, so it covers the top of the screen under it.
 */
@SuppressLint("ViewConstructor")
class TopBar(context: Context, kit: Kit, onBack: () -> Unit, onSettings: () -> Unit) : ViewGroup(context) {
    private val d = resources.displayMetrics.density
    private val back = GlyphButton(context, GlyphButton.Glyph.Back, context.getString(R.string.bar_leave), onBack)
    private val sliders = GlyphButton(context, GlyphButton.Glyph.Sliders, context.getString(R.string.bar_settings), onSettings)
    private val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; typeface = kit.bold; textSize = 26 * resources.displayMetrics.scaledDensity }
    private val ink = Paint().apply { color = Color.BLACK }
    private val kit = kit
    var text: String = ""
        set(v) { if (field != v) { field = v; contentDescription = v; invalidate() } }

    init {
        setWillNotDraw(false)
        setBackgroundColor(Color.WHITE)
        addView(back)
        addView(sliders)
        isClickable = true
    }

    val barHeight get() = (64 * d + 3 * d).toInt()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val row = (64 * d).toInt()
        back.measure(MeasureSpec.makeMeasureSpec(row, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(row, MeasureSpec.EXACTLY))
        sliders.measure(MeasureSpec.makeMeasureSpec((56 * d).toInt(), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(row, MeasureSpec.EXACTLY))
        setMeasuredDimension(w, barHeight)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val top = (3 * d).toInt()
        back.layout(0, top, back.measuredWidth, top + back.measuredHeight)
        sliders.layout(r - l - sliders.measuredWidth - (8 * d).toInt(), top, r - l - (8 * d).toInt(), top + sliders.measuredHeight)
    }

    override fun onDraw(c: Canvas) {
        val row = 64 * d
        val x = 64 * d
        val base = 3 * d + row / 2 + kit.cap(title) / 2
        c.drawText(kit.cut(text, title, width - x - 72 * d), x, base, title)
        c.drawRect(0f, row, width.toFloat(), row + 3 * d, ink)
    }
}

/** Along the bottom while the bars show: round ‹ and › keys with a dot for each screen between, the one showing filled. */
@SuppressLint("ViewConstructor")
class BottomBar(context: Context, onPrevious: () -> Unit, onNext: () -> Unit) : ViewGroup(context) {
    private val d = resources.displayMetrics.density
    private val prev = GlyphButton(context, GlyphButton.Glyph.Previous, context.getString(R.string.bar_previous), onPrevious)
    private val next = GlyphButton(context, GlyphButton.Glyph.Next, context.getString(R.string.bar_next), onNext)
    private val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.STROKE; strokeWidth = 1.5f * d }
    private var count = 1
    private var at = 0

    init {
        setWillNotDraw(false)
        setBackgroundColor(Color.WHITE)
        addView(prev)
        addView(next)
        isClickable = true
    }

    fun set(index: Int, total: Int) {
        if (index == at && total == count) return
        at = index; count = total
        contentDescription = context.getString(R.string.bar_screen_of, index + 1, total)
        invalidate()
    }

    val barHeight get() = (3 * d + 76 * d).toInt()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val key = (60 * d).toInt()
        prev.measure(MeasureSpec.makeMeasureSpec(key, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(key, MeasureSpec.EXACTLY))
        next.measure(MeasureSpec.makeMeasureSpec(key, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(key, MeasureSpec.EXACTLY))
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), barHeight)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val y = (3 * d + (76 * d - prev.measuredHeight) / 2).toInt()
        val side = (10 * d).toInt()
        prev.layout(side, y, side + prev.measuredWidth, y + prev.measuredHeight)
        next.layout(r - l - side - next.measuredWidth, y, r - l - side, y + next.measuredHeight)
    }

    override fun onDraw(c: Canvas) {
        c.drawRect(0f, 0f, width.toFloat(), 3 * d, ink)
        val room = width - 2 * (10 * d + 60 * d) - 24 * d
        val step = min(16 * d, room / count.coerceAtLeast(1))
        val x0 = width / 2f - step * (count - 1) / 2
        val cy = 3 * d + 38 * d
        for (i in 0 until count) {
            val x = x0 + i * step
            if (i == at) c.drawCircle(x, cy, 4.5f * d, ink) else c.drawCircle(x, cy, 3.2f * d, ring)
        }
    }
}
