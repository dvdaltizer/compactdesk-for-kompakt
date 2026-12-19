package app.kompakt.desk.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Robolectric, for the weather's words in strings_art.xml. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class WeatherTest {
    private val body = javaClass.classLoader!!.getResource("forecast.json")!!.readText()

    @Test
    fun readsOpenMeteo() {
        val f = Weather.parse(body, "k", 0L)
        assertEquals("America/Chicago", f.zone.id)
        assertEquals(7, f.days.size)
        assertTrue(f.hours.size >= 24 * 7)
        assertTrue(f.now.temp in -40.0..130.0)
        assertTrue(f.days.all { it.hi >= it.lo })
        assertTrue(f.days.first().sunrise != null && f.days.first().sunset != null)
    }

    @Test
    fun nextHoursStartAfterNow() {
        val f = Weather.parse(body, "k", 0L)
        val now = f.hours[10].time + 1
        val next = f.next(now, 6, 2)
        assertEquals(6, next.size)
        assertEquals(f.hours[11].time, next.first().time)
        assertEquals(2 * 3_600_000L, next[1].time - next[0].time)
    }

    @Test
    fun codesHaveWordsAndPictures() {
        for (code in listOf(0, 1, 2, 3, 45, 51, 56, 61, 63, 65, 66, 71, 73, 75, 77, 80, 82, 85, 95, 99)) {
            assertTrue(Weather.words(code).isNotBlank())
            Weather.sky(code)
        }
        assertEquals(Sky.Moon, Weather.sky(0, day = false))
        assertEquals("Clear", Weather.words(0, day = false))
    }
}
