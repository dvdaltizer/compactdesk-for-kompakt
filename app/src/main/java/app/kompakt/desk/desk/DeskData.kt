package app.kompakt.desk.desk

import android.content.Context
import android.database.ContentObserver
import android.graphics.Bitmap
import android.provider.CalendarContract
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.text.format.DateFormat
import app.kompakt.desk.DeskApp
import app.kompakt.desk.art.Board
import app.kompakt.desk.art.PhotoArt
import app.kompakt.desk.art.PhotoNote
import app.kompakt.desk.data.CalState
import app.kompakt.desk.data.Events
import app.kompakt.desk.data.Forecast
import app.kompakt.desk.data.Photos
import app.kompakt.desk.data.Verses
import app.kompakt.desk.data.Weather
import app.kompakt.desk.model.Face
import app.kompakt.desk.model.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.Executors

/**
 * What the screens draw from that takes time to get: the phone's calendars, the weather and the photo. Each is fetched
 * off the main thread and kept; [changes] goes up when any of them changes, so the desk draws again.
 */
class DeskData(private val context: Context) {
    private val worker = Executors.newSingleThreadExecutor { Thread(it, "desk-data").apply { isDaemon = true } }
    private val net = Executors.newSingleThreadExecutor { Thread(it, "desk-net").apply { isDaemon = true } }
    private val main = Handler(Looper.getMainLooper())

    private val changed = MutableStateFlow(0)
    val changes: StateFlow<Int> = changed.asStateFlow()
    private fun bump() = main.post { changed.value = changed.value + 1 }

    @Volatile var cal: CalState = CalState.NotAllowed
        private set
    @Volatile private var calDay: LocalDate? = null
    @Volatile private var calAt = 0L

    @Volatile var forecast: Forecast? = null
        private set
    @Volatile private var fetching = false
    @Volatile private var triedAt = 0L

    @Volatile private var photo: Bitmap? = null
    @Volatile private var photoKey = ""
    @Volatile private var photoNote = PhotoNote.Loading
    @Volatile private var loadingKey = ""

    private val settings get() = DeskApp.prefs.now

    // ---- Calendar ---------------------------------------------------------------------------------------------------

    private var watching = false
    private val reload = Runnable { loadCalendar() }

    /**
     * A change in the phone's calendars (a sync, an edit in CompactCalendar) reloads them once the burst of changes settles.
     * Android only lets an app watch calendars it may read, so this waits until it may.
     */
    private fun watch() {
        if (watching || !Events.allowed(context)) return
        watching = runCatching {
            context.contentResolver.registerContentObserver(CalendarContract.CONTENT_URI, true, object : ContentObserver(main) {
                override fun onChange(selfChange: Boolean) {
                    main.removeCallbacks(reload)
                    main.postDelayed(reload, 1_000)
                }
            })
        }.isSuccess
    }

    /** Reads the calendars again, now. */
    fun loadCalendar() {
        main.post { watch() }
        worker.execute { readCalendar() }
    }

    private fun readCalendar() {
        val today = LocalDate.now()
        cal = Events.load(context, today.minusDays(7), today.plusDays(42), settings.hidden)
        calDay = today
        calAt = System.currentTimeMillis()
        bump()
    }

    /** Reads them again if a new day has begun, or every quarter hour as a safety net. */
    fun keepCalendar() {
        val stale = calDay != LocalDate.now() || System.currentTimeMillis() - calAt > 15 * 60_000L || cal.allowed != Events.allowed(context)
        if (stale) loadCalendar()
    }

    // ---- Weather ----------------------------------------------------------------------------------------------------

    /** Fetches the weather if it's wanted and the last forecast is older than half an hour (or [force]). */
    fun keepWeather(force: Boolean = false) {
        val s = settings
        val place = s.place ?: return
        if (Face.Weather.id !in s.on && Face.Glance.id !in s.on) return
        val key = Weather.key(place, s.fahrenheit)
        if (forecast?.key != key) forecast = Weather.cached(context, key)
        val now = System.currentTimeMillis()
        val fresh = forecast?.let { now - it.fetched < Weather.FRESH_MS } == true
        if ((fresh && !force) || fetching || (!force && now - triedAt < 5 * 60_000L) || !online()) return
        fetching = true
        triedAt = now
        net.execute {
            try {
                Weather.fetch(context, place, s.fahrenheit)?.let { forecast = it; bump() }
            } finally {
                fetching = false
            }
        }
    }

    private fun online(): Boolean = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        cm.getNetworkCapabilities(cm.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }.getOrDefault(true)

    // ---- Photo ------------------------------------------------------------------------------------------------------

    /** The photo for now at [w] × [h] (the screen's size, its time strip taken off), loading it if it isn't ready. */
    private fun photoFor(s: Settings, w: Int, h: Int, now: Long): Pair<Bitmap?, PhotoNote> {
        if (!Photos.allowed(context)) return null to PhotoNote.NotAllowed
        val ph = if (s.photoTime) h - PhotoArt.stripHeight(w, h) else h
        val slot = now / (s.photoEvery.coerceAtLeast(1) * 60_000L)
        val key = "${s.photoFolder}/${s.photoEvery}/$slot/${w}x$ph/${s.photoFill}"
        if (key == photoKey) return photo to photoNote
        if (loadingKey != key) {
            loadingKey = key
            worker.execute {
                val pick = Photos.pick(context, s.photoFolder, s.photoEvery, now)
                val bmp = pick?.let { Photos.load(context, it, w, ph, s.photoFill) }
                if (loadingKey == key) {
                    photo = bmp
                    photoNote = if (pick == null) PhotoNote.Empty else if (bmp == null) PhotoNote.Empty else PhotoNote.Ready
                    photoKey = key
                    bump()
                }
            }
        }
        return photo to PhotoNote.Loading
    }

    /** True while the photo the desk wants isn't ready yet, so it can keep the screen as it is a moment longer. */
    fun photoPending(s: Settings, w: Int, h: Int, now: Long) = photoFor(s, w, h, now).second == PhotoNote.Loading

    // ---- The board --------------------------------------------------------------------------------------------------

    /** Everything a screen draws from, at [now], for a [w] × [h] screen showing [face]. */
    fun board(face: Face, w: Int, h: Int, now: Long = System.currentTimeMillis(), s: Settings = settings): Board {
        val zone = ZoneId.systemDefault()
        val at = Instant.ofEpochMilli(now).atZone(zone)
        val (bmp, note) = if (face == Face.Photo) photoFor(s, w, h, now) else null to PhotoNote.Loading
        return Board(at, DateFormat.is24HourFormat(context), s, cal, forecast, bmp, note,
            if (face == Face.Verse) Verses.of(context, at.toLocalDate(), s.translation) else null)
    }
}
