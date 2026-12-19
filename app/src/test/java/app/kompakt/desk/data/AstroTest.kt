package app.kompakt.desk.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class AstroTest {
    /** Published UT times (USNO): Meeus's method should land within a few minutes. */
    @Test
    fun phasesMatchPublishedTimes() {
        val after = Instant.parse("2024-01-01T00:00:00Z")
        val p = Astro.phases(after).associate { it.first to it.second }
        fun near(expect: String, got: Instant?) =
            assertTrue("$expect vs $got", Duration.between(Instant.parse(expect), got!!).abs() < Duration.ofMinutes(10))
        near("2024-01-04T03:30:00Z", p[Phase.LastQuarter])
        near("2024-01-11T11:57:00Z", p[Phase.New])
        near("2024-01-18T03:53:00Z", p[Phase.FirstQuarter])
        near("2024-01-25T17:54:00Z", p[Phase.Full])
    }

    @Test
    fun litShare() {
        assertTrue(Astro.moon(Instant.parse("2024-01-25T17:54:00Z")).lit > 0.99)
        assertTrue(Astro.moon(Instant.parse("2024-01-11T11:57:00Z")).lit < 0.01)
        assertEquals(MoonStage.Full, Astro.moon(Instant.parse("2024-01-25T17:54:00Z")).stage)
        assertTrue(Astro.moon(Instant.parse("2024-01-15T00:00:00Z")).waxing)
    }

    /** Boulder on 2026-11-08: about 6:15 AM and 4:44 PM (Central). */
    @Test
    fun sunriseAndSunset() {
        val (rise, set) = Astro.sun(LocalDate.of(2026, 11, 8), 35.8456, -86.3903, ZoneId.of("America/Chicago"))
        assertTrue("$rise", rise!!.toLocalTime().let { it.hour == 6 && it.minute in 10..20 })
        assertTrue("$set", set!!.toLocalTime().let { it.hour == 16 && it.minute in 38..48 })
    }

    @Test
    fun noSunsetAtThePoleInSummer() {
        val (rise, set) = Astro.sun(LocalDate.of(2026, 6, 21), 80.0, 15.0, ZoneId.of("UTC"))
        assertEquals(null, rise)
        assertEquals(null, set)
    }
}
