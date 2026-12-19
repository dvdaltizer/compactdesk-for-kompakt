package app.kompakt.desk

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.BatteryManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.kompakt.desk.art.Arts
import app.kompakt.desk.art.Ask
import app.kompakt.desk.art.Kit
import app.kompakt.desk.data.Photos
import app.kompakt.desk.desk.BottomBar
import app.kompakt.desk.desk.FaceView
import app.kompakt.desk.desk.TopBar
import app.kompakt.desk.desk.Turner
import app.kompakt.desk.model.Face
import app.kompakt.desk.model.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * The desk: one screen at a time over the whole panel, changing once a minute at most. It stays on (always, or only
 * while charging), turns its picture to however the phone stands, and goes to the next screen on a sideways swipe or a
 * side key. A tap brings up Mudita's header (← to leave, the screen's name, settings) and the screen keys; they go
 * again by themselves.
 */
class DeskActivity : Activity(), FaceView.Listener {
    private lateinit var kit: Kit
    private lateinit var face: FaceView
    private lateinit var top: TopBar
    private lateinit var bottom: BottomBar
    private lateinit var turner: Turner
    private lateinit var stage: FrameLayout

    private val main = Handler(Looper.getMainLooper())
    private var scope: CoroutineScope? = null
    private var barsUp = false
    private var resumed = false
    private var charging = false

    private val prefs get() = DeskApp.prefs
    private val data get() = DeskApp.data

    private val hideBars = Runnable { bars(false) }
    private val cycle = Runnable { step(true, byHand = false) }
    private val rehide = Runnable { hideSystemBars() }

    /** The minute changing, the clock being set, the time zone or the day changing: draw again. */
    private val ticks = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != Intent.ACTION_TIME_TICK) data.loadCalendar()
            refresh()
        }
    }

    private val power = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            charging = intent.action == Intent.ACTION_POWER_CONNECTED
            keepOn()
        }
    }

    // ---- Turning ----------------------------------------------------------------------------------------------------

    /** Turns the desk to [q] quarter turns (Settings › Turning); the phone's tilt isn't used. */
    private fun turnTo(q: Int) {
        if (turner.quarter == q) return
        turner.quarter = q
        // The size changes with the turn; draw again once it's laid out (the photo is cut to the new shape first).
        face.post { refresh(always = true) }
    }

    // ---- Lifecycle --------------------------------------------------------------------------------------------------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        kit = Kit.of(this)
        face = FaceView(this, kit).apply { listener = this@DeskActivity }
        top = TopBar(this, kit, onBack = { finish() }, onSettings = { openSettings(null) })
        bottom = BottomBar(this, onPrevious = { step(false) }, onNext = { step(true) })
        stage = FrameLayout(this).apply {
            setBackgroundColor(android.graphics.Color.WHITE)
            addView(face, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            addView(this@DeskActivity.top, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, android.view.Gravity.TOP))
            addView(this@DeskActivity.bottom, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, android.view.Gravity.BOTTOM))
        }
        turner = Turner(this, stage)
        turner.quarter = prefs.now.turn
        setContentView(turner)
        // The bars wait off the screen, moved rather than added or hidden, so showing them redraws only their strips.
        top.translationY = -top.barHeight.toFloat()
        bottom.translationY = bottom.barHeight.toFloat()
        top.visibility = View.VISIBLE
        actions()
        hideSystemBars()
        // If MuditaOS brings its status bar back (a swipe from the top), it goes again after a moment.
        ViewCompat.setOnApplyWindowInsetsListener(window.decorView) { v, insets ->
            if (insets.isVisible(WindowInsetsCompat.Type.statusBars())) { main.removeCallbacks(rehide); main.postDelayed(rehide, 2_500) }
            ViewCompat.onApplyWindowInsets(v, insets)
        }
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        turner.quarter = prefs.now.turn
        ContextCompat.registerReceiver(this, ticks, IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK); addAction(Intent.ACTION_TIME_CHANGED); addAction(Intent.ACTION_TIMEZONE_CHANGED); addAction(Intent.ACTION_DATE_CHANGED)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(this, power, IntentFilter().apply { addAction(Intent.ACTION_POWER_CONNECTED); addAction(Intent.ACTION_POWER_DISCONNECTED) },
            ContextCompat.RECEIVER_NOT_EXPORTED)
        charging = (registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        keepOn()
        data.loadCalendar()
        data.keepWeather()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { sc ->
            sc.launch { data.changes.drop(1).collect { refresh() } }
            sc.launch { prefs.values.drop(1).collect { settingsChanged(it) } }
        }
        refresh(always = true)
        scheduleCycle()
        hideSystemBars()
    }

    override fun onPause() {
        resumed = false
        runCatching { unregisterReceiver(ticks) }
        runCatching { unregisterReceiver(power) }
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        scope?.cancel()
        scope = null
        main.removeCallbacks(cycle)
        main.removeCallbacks(hideBars)
        bars(false)
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemBars()
    }

    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    /** The screen stays on while the desk is in front: always, or only while the phone charges. */
    private fun keepOn() {
        val on = resumed && (prefs.now.stayOn == Settings.ALWAYS || charging)
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // The light while plugged in, when Slow Pixels for Mac set one; otherwise the phone's own.
        val light = prefs.now.pluggedLight
        val want = if (resumed && charging && light >= 0) light.coerceIn(0, 100) / 100f
                   else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        if (window.attributes.screenBrightness != want) window.attributes = window.attributes.apply { screenBrightness = want }
    }

    private fun settingsChanged(s: Settings) {
        turnTo(s.turn)
        keepOn()
        data.keepWeather()
        scheduleCycle()
        refresh()
    }

    // ---- Drawing ----------------------------------------------------------------------------------------------------

    private val current: Face get() = prefs.now.currentFace

    /** Draws the screen showing, if anything on it has changed (or [always]). */
    private fun refresh(always: Boolean = false) {
        if (!resumed) return
        val w = face.width
        val h = face.height
        if (w == 0 || h == 0) { face.post { refresh(always) }; return }
        val f = current
        data.keepCalendar()
        data.keepWeather()
        val s = prefs.now
        val now = System.currentTimeMillis()
        // A photo still being cut and dotted for this shape: keep the panel as it is until it's ready (one change, not two).
        // Only a desk that has nothing on it yet shows the waiting screen.
        if (f == Face.Photo && face.shown != null && data.photoPending(s, w, h, now)) return
        face.show(Arts.show(f, data.board(f, w, h, now, s), w, h), always)
        top.text = getString(f.title)
        val faces = s.faces
        bottom.set(faces.indexOf(f).coerceAtLeast(0), faces.size)
    }

    /** The next (or previous) screen that's on, round and round. */
    private fun step(forward: Boolean, byHand: Boolean = true) {
        val s = prefs.now
        val faces = s.faces
        if (faces.size < 2) return
        val i = faces.indexOf(s.currentFace)
        val next = faces[Math.floorMod(i + if (forward) 1 else -1, faces.size)]
        prefs.update { it.copy(current = next.id) }
        if (barsUp) holdBars()
        if (byHand) scheduleCycle()
        refresh()
    }

    /** Screens change by themselves every [Settings.cycle] minutes, counted from the last change by hand. */
    private fun scheduleCycle() {
        main.removeCallbacks(cycle)
        val m = prefs.now.cycle
        if (m > 0 && resumed) main.postDelayed(cycle, m * 60_000L)
    }

    // ---- The bars ---------------------------------------------------------------------------------------------------

    private fun bars(up: Boolean) {
        main.removeCallbacks(hideBars)
        if (up == barsUp) { if (up) holdBars(); return }
        barsUp = up
        top.translationY = if (up) 0f else -top.barHeight.toFloat()
        // The second strip lands a frame later: two far-apart changes in one frame would redraw everything between.
        main.postDelayed({ bottom.translationY = if (barsUp && prefs.now.faces.size > 1) 0f else bottom.barHeight.toFloat() }, 60)
        if (up) holdBars()
    }

    private fun holdBars() {
        main.removeCallbacks(hideBars)
        main.postDelayed(hideBars, BARS_MS)
    }

    override fun onSwipe(forward: Boolean) = step(forward)

    override fun onTap(x: Float, y: Float) {
        when (face.shown?.tap(x, y, face.width, face.height)) {
            Ask.Calendar -> requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), ASK_CALENDAR)
            Ask.Photos -> requestPermissions(arrayOf(Photos.permission), ASK_PHOTOS)
            Ask.PhotoSetup -> openSettings(Face.Photo)
            Ask.Place -> openSettings(Face.Weather)
            null -> bars(!barsUp)
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == ASK_CALENDAR && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) data.loadCalendar()
        refresh(always = true)
    }

    private fun openSettings(face: Face?) {
        bars(false)
        startActivity(Intent(this, SettingsActivity::class.java).apply { face?.let { putExtra(SettingsActivity.FACE, it.id) } })
    }

    /** The side keys turn the screens: volume down to the next, volume up back (Buttons leaves them to Desk). */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean = when (keyCode) {
        KeyEvent.KEYCODE_VOLUME_DOWN -> { if (event.repeatCount == 0) step(true); true }
        KeyEvent.KEYCODE_VOLUME_UP -> { if (event.repeatCount == 0) step(false); true }
        else -> super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean =
        keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP || super.onKeyUp(keyCode, event)

    /** Screen readers get the swipes and the bars as actions on the screen itself. */
    private fun actions() {
        face.accessibilityDelegate = object : View.AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.addAction(AccessibilityNodeInfo.AccessibilityAction(R_NEXT, getString(R.string.desk_next)))
                info.addAction(AccessibilityNodeInfo.AccessibilityAction(R_PREVIOUS, getString(R.string.desk_previous)))
                info.addAction(AccessibilityNodeInfo.AccessibilityAction(R_SETTINGS, getString(R.string.settings)))
            }

            override fun performAccessibilityAction(host: View, action: Int, args: Bundle?): Boolean = when (action) {
                R_NEXT -> { step(true); true }
                R_PREVIOUS -> { step(false); true }
                R_SETTINGS -> { openSettings(null); true }
                else -> super.performAccessibilityAction(host, action, args)
            }
        }
    }

    private companion object {
        /** The bars go this long after the last touch, with nothing counting down. */
        const val BARS_MS = 8_000L
        const val ASK_CALENDAR = 1
        const val ASK_PHOTOS = 2
        val R_NEXT = R.id.desk_next
        val R_PREVIOUS = R.id.desk_previous
        val R_SETTINGS = R.id.desk_settings
    }
}
