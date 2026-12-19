package app.kompakt.desk.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events as E
import android.provider.CalendarContract.Instances
import app.kompakt.desk.R
import app.kompakt.desk.model.Words
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.JulianFields

/** One time something happens. Days are counted in the phone's time zone; an all-day event's [end] is exclusive. */
data class Ev(
    val title: String, val begin: Long, val end: Long, val allDay: Boolean, val place: String?, val startDay: LocalDate,
    val endDay: LocalDate, val calendarId: Long,
) {
    /** Happening at [now] (timed events only). */
    fun on(now: Long) = !allDay && begin <= now && now < end
    /** On [day] at all. */
    fun touches(day: LocalDate) = !day.isBefore(startDay) && !day.isAfter(endDay)
}

/** A calendar on the phone, for choosing which show: CompactCalendar's, DAVx⁵'s, Mudita's. */
data class Cal(val id: Long, val name: String, val account: String, val type: String) {
    /** Who keeps the calendar, as Settings heads its group. App names stay as they are in every language. */
    val keeper: String get() = when (type) {
        "app.kompakt.calendar" -> "CompactCalendar"
        "bitfire.at.davdroid", "at.bitfire.davdroid" -> "DAVx⁵"
        CalendarContract.ACCOUNT_TYPE_LOCAL -> Words.s(R.string.cal_on_this_phone)
        else -> type.substringAfterLast('.').replaceFirstChar { it.titlecase() }
    }
}

/** The desk's view of the calendar: whether it may look, and what's on from a week ago to six weeks on. */
data class CalState(val allowed: Boolean, val events: List<Ev>, val from: LocalDate) {
    /** Timed events still to start or still going, and all-day events from today, in order. */
    fun ahead(now: Long, today: LocalDate): List<Ev> = events.filter { if (it.allDay) !it.endDay.isBefore(today) else it.end > now }

    /** Everything on [day]: all-day first, then by start. */
    fun on(day: LocalDate): List<Ev> = events.filter { it.touches(day) }.sortedWith(compareBy({ !it.allDay }, { it.begin }, { it.title }))

    companion object {
        val NotAllowed = CalState(false, emptyList(), LocalDate.MIN)
    }
}

object Events {
    fun allowed(context: Context) = context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun calendars(context: Context): List<Cal> = if (!allowed(context)) emptyList() else runCatching {
        context.contentResolver.query(Calendars.CONTENT_URI, arrayOf(Calendars._ID, Calendars.CALENDAR_DISPLAY_NAME, Calendars.ACCOUNT_NAME,
            Calendars.ACCOUNT_TYPE), null, null, null)?.use { c ->
            buildList { while (c.moveToNext()) add(Cal(c.getLong(0), c.getString(1) ?: c.getString(2).orEmpty(), c.getString(2).orEmpty(), c.getString(3).orEmpty())) }
        }.orEmpty()
    }.getOrDefault(emptyList()).sortedWith(compareBy({ it.keeper }, { it.account.lowercase() }, { it.name.lowercase() }))

    /** What's on from [from] to [to] (days, inclusive) in every calendar but [hidden]: not cancelled, not declined. */
    fun load(context: Context, from: LocalDate, to: LocalDate, hidden: Set<Long>): CalState {
        if (!allowed(context)) return CalState.NotAllowed
        val uri = Instances.CONTENT_BY_DAY_URI.buildUpon().appendPath(julian(from).toString()).appendPath(julian(to).toString()).build()
        val where = buildString {
            append("(${Instances.STATUS} IS NULL OR ${Instances.STATUS}!=${E.STATUS_CANCELED})")
            append(" AND (${Instances.SELF_ATTENDEE_STATUS} IS NULL OR ${Instances.SELF_ATTENDEE_STATUS}!=${Attendees.ATTENDEE_STATUS_DECLINED})")
            if (hidden.isNotEmpty()) append(" AND ${Instances.CALENDAR_ID} NOT IN (${hidden.joinToString(",")})")
        }
        val untitled = context.getString(R.string.cal_no_title)
        val events = runCatching {
            context.contentResolver.query(uri, arrayOf(Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY, Instances.EVENT_LOCATION,
                Instances.START_DAY, Instances.END_DAY, Instances.CALENDAR_ID), where, null, "${Instances.BEGIN} ASC")?.use { c ->
                buildList {
                    while (c.moveToNext()) {
                        val allDay = c.getInt(3) != 0
                        // The provider's END_DAY is already the last day (an all-day event's midnight end counts as the day before).
                        add(Ev(c.getString(0)?.trim().orEmpty().ifEmpty { untitled }, c.getLong(1), c.getLong(2), allDay,
                            c.getString(4)?.trim()?.takeIf { it.isNotEmpty() }, day(c.getInt(5)), day(c.getInt(6)), c.getLong(7)))
                    }
                }
            }.orEmpty()
        }.getOrDefault(emptyList())
        return CalState(true, events.distinctBy { Triple(it.title, it.begin, it.allDay) }, from)
    }

    fun julian(d: LocalDate): Int = d.getLong(JulianFields.JULIAN_DAY).toInt()
    fun day(julian: Int): LocalDate = LocalDate.MIN.with(JulianFields.JULIAN_DAY, julian.toLong())

    /** A timed event's start as a local date-time. */
    fun local(ms: Long, zone: ZoneId = ZoneId.systemDefault()) = Instant.ofEpochMilli(ms).atZone(zone)
}
