package app.kompakt.desk.art

import android.graphics.Bitmap
import android.graphics.Canvas
import app.kompakt.desk.data.CalState
import app.kompakt.desk.data.Forecast
import app.kompakt.desk.data.Verse
import app.kompakt.desk.data.Weather
import app.kompakt.desk.model.Face
import app.kompakt.desk.model.Format
import app.kompakt.desk.model.Settings
import java.time.LocalDate
import java.time.ZonedDateTime

/** Where the Photo screen stands. */
enum class PhotoNote { Ready, NotAllowed, Empty, Loading }

/** What a tap on a screen's message asks for. */
enum class Ask { Calendar, Photos, PhotoSetup, Place }

/**
 * Everything the screens draw from, read once a minute (or when something changes): the time, the settings, the
 * phone's calendars, the weather, the photo and the verse.
 */
class Board(
    val now: ZonedDateTime,
    val is24: Boolean,
    val s: Settings,
    val cal: CalState,
    val forecast: Forecast?,
    val photo: Bitmap?,
    val photoNote: PhotoNote,
    val verse: Verse?,
) {
    val today: LocalDate get() = now.toLocalDate()
    val ms: Long get() = now.toInstant().toEpochMilli()
    val hm: String get() = Format.hm(now.toLocalTime(), is24)
    val ampm: String get() = if (is24) "" else Format.ampm(now.hour)
    /** The time for a header's right side: "10:42 AM", or "22:42". */
    val headerTime: String get() = Format.time(now.toLocalTime(), is24)
    /** The forecast, if there's a place and it's for the place and units chosen. */
    val weather: Forecast? get() = s.place?.let { p -> forecast?.takeIf { it.key == Weather.key(p, s.fahrenheit) } }
}

/**
 * One screen's drawing. [look] boils the board down to exactly what the screen shows, so the desk can tell when
 * nothing has changed and leave the panel alone; [draw] draws a look at any size (wider than tall is the phone on
 * its side); [say] reads it out for a screen reader.
 */
abstract class Art<L : Any> {
    abstract fun look(b: Board, w: Int, h: Int): L
    abstract fun draw(c: Canvas, k: Kit, l: L, w: Int, h: Int)
    abstract fun say(l: L): String
    /** What a tap at [x], [y] asks for, if the screen shows a message that needs something. */
    open fun tap(l: L, x: Float, y: Float, w: Int, h: Int): Ask? = null
}

/** A screen's art, ready to draw: the art and the look it was given. */
class Shown(val face: Face, val art: Art<Any>, val look: Any) {
    fun draw(c: Canvas, k: Kit, w: Int, h: Int) = art.draw(c, k, look, w, h)
    fun say() = art.say(look)
    fun tap(x: Float, y: Float, w: Int, h: Int) = art.tap(look, x, y, w, h)
}

object Arts {
    @Suppress("UNCHECKED_CAST")
    fun of(face: Face): Art<Any> = when (face) {
        Face.Glance -> GlanceArt
        Face.BigTime -> BigTimeArt
        Face.Dial -> DialArt
        Face.DotDial -> DotDialArt
        Face.Words -> WordsArt
        Face.Flip -> FlipArt
        Face.Dots -> DotsArt
        Face.World -> WorldArt
        Face.UpNext -> UpNextArt
        Face.Today -> TodayArt
        Face.Workday -> WorkdayArt
        Face.Week -> WeekArt
        Face.Month -> MonthArt
        Face.Year -> YearArt
        Face.Countdown -> CountdownArt
        Face.Weather -> WeatherArt
        Face.Moon -> MoonArt
        Face.Verse -> VerseArt
        Face.Photo -> PhotoArt
    } as Art<Any>

    /** [face] on [b] at [w] × [h]. */
    fun show(face: Face, b: Board, w: Int, h: Int): Shown = of(face).let { Shown(face, it, it.look(b, w, h)) }
}

/** The middle of the screen, where a message sits: a tap there is a tap on the message. */
fun inMessage(y: Float, h: Int) = y > h * 0.25f && y < h * 0.8f
