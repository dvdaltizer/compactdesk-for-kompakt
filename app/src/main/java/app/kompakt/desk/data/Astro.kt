package app.kompakt.desk.data

import androidx.annotation.StringRes
import app.kompakt.desk.R
import app.kompakt.desk.model.Words
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/** The eight stages the moon's month is named by, from new to new. */
enum class MoonStage(@StringRes val title: Int) {
    New(R.string.moon_phase_new), WaxingCrescent(R.string.moon_phase_waxing_crescent), FirstQuarter(R.string.moon_phase_first_quarter),
    WaxingGibbous(R.string.moon_phase_waxing_gibbous), Full(R.string.moon_phase_full), WaningGibbous(R.string.moon_phase_waning_gibbous),
    LastQuarter(R.string.moon_phase_last_quarter), WaningCrescent(R.string.moon_phase_waning_crescent)
}

/** The moon tonight: how much of it is lit, whether it's growing, and its stage. */
data class Moon(val lit: Double, val waxing: Boolean, val elongation: Double, val stage: MoonStage) {
    /** The stage's name in the phone's language: "Waxing gibbous". */
    val phase: String get() = Words.s(stage.title)
}

/** The four moments of the moon's month that have dates (the next full moon is on Thursday). */
enum class Phase(@StringRes val res: Int) {
    New(R.string.moon_phase_new), FirstQuarter(R.string.moon_phase_first_quarter), Full(R.string.moon_phase_full),
    LastQuarter(R.string.moon_phase_last_quarter);

    /** Its name in the phone's language: "Full moon". */
    val title: String get() = Words.s(res)
}

/**
 * The moon and the sun, worked out on the phone with no internet: Jean Meeus' Astronomical Algorithms (chapters 48–49)
 * for the moon's phases and how much of it is lit, and NOAA's method for sunrise and sunset. Good to a few minutes.
 */
object Astro {
    private fun rad(d: Double) = d * PI / 180
    private fun deg(r: Double) = r * 180 / PI
    private fun norm(d: Double) = ((d % 360) + 360) % 360

    private fun jd(ms: Long) = ms / 86_400_000.0 + 2_440_587.5
    private fun ms(jd: Double) = Math.round((jd - 2_440_587.5) * 86_400_000.0)

    /** The moon at [at]. */
    fun moon(at: Instant): Moon {
        val t = (jd(at.toEpochMilli()) - 2_451_545.0) / 36_525
        val d = norm(297.8501921 + 445_267.1114034 * t - 0.0018819 * t * t)
        val m = norm(357.5291092 + 35_999.0502909 * t)
        val mp = norm(134.9633964 + 477_198.8675055 * t + 0.0087414 * t * t)
        val i = 180 - d - 6.289 * sin(rad(mp)) + 2.100 * sin(rad(m)) - 1.274 * sin(rad(2 * d - mp)) - 0.658 * sin(rad(2 * d)) -
            0.214 * sin(rad(2 * mp)) - 0.110 * sin(rad(d))
        val lit = (1 + cos(rad(i))) / 2
        // The true elongation, from the phase angle: 0 new, 90 first quarter, 180 full, 270 last quarter.
        val e = norm(180 - i)
        val stage = when {
            e < 12 || e >= 348 -> MoonStage.New
            e < 78 -> MoonStage.WaxingCrescent
            e < 102 -> MoonStage.FirstQuarter
            e < 168 -> MoonStage.WaxingGibbous
            e < 192 -> MoonStage.Full
            e < 258 -> MoonStage.WaningGibbous
            e < 282 -> MoonStage.LastQuarter
            else -> MoonStage.WaningCrescent
        }
        return Moon(lit, e < 180, e, stage)
    }

    /** The next new, first quarter, full and last quarter moons after [after], soonest first. */
    fun phases(after: Instant): List<Pair<Phase, Instant>> {
        val year = after.atZone(ZoneOffset.UTC).let { it.year + (it.dayOfYear - 0.5) / 365.25 }
        val k0 = floor((year - 2000) * 12.3685) - 1
        val out = ArrayList<Pair<Phase, Instant>>()
        var k = k0
        while (out.size < 4 && k < k0 + 3) {
            for ((i, p) in Phase.entries.withIndex()) {
                val at = Instant.ofEpochMilli(ms(phase(k + i * 0.25, p)))
                if (at.isAfter(after) && out.none { it.first == p }) out += p to at
            }
            k += 1
        }
        return out.sortedBy { it.second }
    }

    /** Meeus chapter 49: the moment of one phase (Julian day, UT), [k] whole for new, + .25, .5, .75 for the others. */
    private fun phase(k: Double, p: Phase): Double {
        val t = k / 1236.85
        val t2 = t * t; val t3 = t2 * t; val t4 = t3 * t
        var jde = 2_451_550.09766 + 29.530588861 * k + 0.00015437 * t2 - 0.000000150 * t3 + 0.00000000073 * t4
        val e = 1 - 0.002516 * t - 0.0000074 * t2
        val m = rad(norm(2.5534 + 29.10535670 * k - 0.0000014 * t2 - 0.00000011 * t3))
        val mp = rad(norm(201.5643 + 385.81693528 * k + 0.0107582 * t2 + 0.00001238 * t3 - 0.000000058 * t4))
        val f = rad(norm(160.7108 + 390.67050284 * k - 0.0016118 * t2 - 0.00000227 * t3 + 0.000000011 * t4))
        val om = rad(norm(124.7746 - 1.56375588 * k + 0.0020672 * t2 + 0.00000215 * t3))
        jde += when (p) {
            Phase.New -> -0.40720 * sin(mp) + 0.17241 * e * sin(m) + 0.01608 * sin(2 * mp) + 0.01039 * sin(2 * f) +
                0.00739 * e * sin(mp - m) - 0.00514 * e * sin(mp + m) + 0.00208 * e * e * sin(2 * m) - 0.00111 * sin(mp - 2 * f) -
                0.00057 * sin(mp + 2 * f) + 0.00056 * e * sin(2 * mp + m) - 0.00042 * sin(3 * mp) + 0.00042 * e * sin(m + 2 * f) +
                0.00038 * e * sin(m - 2 * f) - 0.00024 * e * sin(2 * mp - m) - 0.00017 * sin(om)
            Phase.Full -> -0.40614 * sin(mp) + 0.17302 * e * sin(m) + 0.01614 * sin(2 * mp) + 0.01043 * sin(2 * f) +
                0.00734 * e * sin(mp - m) - 0.00515 * e * sin(mp + m) + 0.00209 * e * e * sin(2 * m) - 0.00111 * sin(mp - 2 * f) -
                0.00057 * sin(mp + 2 * f) + 0.00056 * e * sin(2 * mp + m) - 0.00042 * sin(3 * mp) + 0.00042 * e * sin(m + 2 * f) +
                0.00038 * e * sin(m - 2 * f) - 0.00024 * e * sin(2 * mp - m) - 0.00017 * sin(om)
            else -> {
                val w = 0.00306 - 0.00038 * e * cos(m) + 0.00026 * cos(mp) - 0.00002 * cos(mp - m) + 0.00002 * cos(mp + m) + 0.00002 * cos(2 * f)
                -0.62801 * sin(mp) + 0.17172 * e * sin(m) - 0.01183 * e * sin(mp + m) + 0.00862 * sin(2 * mp) + 0.00804 * sin(2 * f) +
                    0.00454 * e * sin(mp - m) + 0.00204 * e * e * sin(2 * m) - 0.00180 * sin(mp - 2 * f) - 0.00070 * sin(mp + 2 * f) -
                    0.00040 * sin(3 * mp) - 0.00034 * e * sin(2 * mp - m) + 0.00032 * e * sin(m + 2 * f) + 0.00032 * e * sin(m - 2 * f) -
                    0.00028 * e * e * sin(mp + 2 * m) + 0.00027 * e * sin(2 * mp + m) - 0.00017 * sin(om) + if (p == Phase.FirstQuarter) w else -w
            }
        }
        // Dynamical time runs about 69 s ahead of the clocks.
        return jde - 69.0 / 86_400
    }

    /** Sunrise and sunset on [date] at [lat], [lon], in [zone]; null on a day the sun doesn't rise or set. */
    fun sun(date: LocalDate, lat: Double, lon: Double, zone: ZoneId): Pair<ZonedDateTime?, ZonedDateTime?> {
        val noon = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli() + 43_200_000L - Math.round(lon / 15 * 3_600_000)
        val t = (jd(noon) - 2_451_545.0) / 36_525
        val l0 = norm(280.46646 + t * (36_000.76983 + t * 0.0003032))
        val m = 357.52911 + t * (35_999.05029 - 0.0001537 * t)
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        val c = sin(rad(m)) * (1.914602 - t * (0.004817 + 0.000014 * t)) + sin(rad(2 * m)) * (0.019993 - 0.000101 * t) + sin(rad(3 * m)) * 0.000289
        val omega = 125.04 - 1934.136 * t
        val lambda = l0 + c - 0.00569 - 0.00478 * sin(rad(omega))
        val obliq0 = 23 + (26 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60) / 60
        val obliq = obliq0 + 0.00256 * cos(rad(omega))
        val decl = asin(sin(rad(obliq)) * sin(rad(lambda)))
        val y = tan(rad(obliq / 2)).let { it * it }
        val eqt = 4 * deg(y * sin(2 * rad(l0)) - 2 * e * sin(rad(m)) + 4 * e * y * sin(rad(m)) * cos(2 * rad(l0)) -
            0.5 * y * y * sin(4 * rad(l0)) - 1.25 * e * e * sin(2 * rad(m)))
        val cosH = cos(rad(90.833)) / (cos(rad(lat)) * cos(decl)) - tan(rad(lat)) * tan(decl)
        if (cosH < -1 || cosH > 1) return null to null
        val h = deg(acos(cosH))
        val midnight = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        fun at(minutes: Double) = Instant.ofEpochMilli(midnight + Math.round(minutes * 60_000)).atZone(zone)
        return at(720 - 4 * (lon + h) - eqt) to at(720 - 4 * (lon - h) - eqt)
    }
}
