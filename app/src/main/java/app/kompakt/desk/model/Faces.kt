package app.kompakt.desk.model

import androidx.annotation.StringRes
import app.kompakt.desk.R

/** The headings the screens are listed under in Settings; Glance stands alone, with none ([title] 0). */
enum class Group(@StringRes val title: Int) {
    Glance(0), Clocks(R.string.group_clocks), Calendar(R.string.group_calendar), Days(R.string.group_days), Sky(R.string.group_sky),
    Pictures(R.string.group_pictures)
}

/**
 * Every screen the desk can show, in the order a swipe goes through them. [id] is what's saved; it never changes, so a
 * new title doesn't lose anyone's choices.
 */
enum class Face(val id: String, @StringRes val title: Int, val group: Group) {
    Glance("glance", R.string.face_glance, Group.Glance),
    BigTime("bigtime", R.string.face_bigtime, Group.Clocks),
    Dial("dial", R.string.face_dial, Group.Clocks),
    DotDial("dotdial", R.string.face_dotdial, Group.Clocks),
    Words("words", R.string.face_words, Group.Clocks),
    Flip("flip", R.string.face_flip, Group.Clocks),
    Dots("dots", R.string.face_dots, Group.Clocks),
    World("world", R.string.face_world, Group.Clocks),
    UpNext("upnext", R.string.face_upnext, Group.Calendar),
    Today("today", R.string.face_today, Group.Calendar),
    Workday("workday", R.string.face_workday, Group.Calendar),
    Week("week", R.string.face_week, Group.Calendar),
    Month("month", R.string.face_month, Group.Calendar),
    Year("year", R.string.face_year, Group.Days),
    Countdown("countdown", R.string.face_countdown, Group.Days),
    Weather("weather", R.string.face_weather, Group.Sky),
    Moon("moon", R.string.face_moon, Group.Sky),
    Verse("verse", R.string.face_verse, Group.Pictures),
    Photo("photo", R.string.face_photo, Group.Pictures);

    /** Reads the phone's calendars. */
    val usesCalendar get() = this == Glance || group == Group.Calendar

    companion object {
        fun of(id: String): Face? = entries.firstOrNull { it.id == id }
    }
}
