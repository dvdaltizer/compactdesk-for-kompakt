package app.kompakt.desk.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** The scroll bar's tap-to-page (Clearcast's, Dec 4, 2026): a tap on the track goes to the page whose thumb is nearest. */
class PagingTest {
    @Test fun aTapOnTheTrackGoesToTheNearestPage() {
        // Four pages on a 400 px track: the thumb is 100 px and travels 300.
        val thumb = thumbHeight(400f, 0.25f, 20f)
        assertEquals(100f, thumb)
        assertEquals(0, pageAt(0f, 400f, thumb, 4))
        assertEquals(0, pageAt(60f, 400f, thumb, 4))
        assertEquals(1, pageAt(150f, 400f, thumb, 4))
        assertEquals(2, pageAt(250f, 400f, thumb, 4))
        assertEquals(3, pageAt(399f, 400f, thumb, 4))
        // Past the ends of the track: the first and last pages.
        assertEquals(0, pageAt(-30f, 400f, thumb, 4))
        assertEquals(3, pageAt(480f, 400f, thumb, 4))
    }

    @Test fun oneShortThumbStillCountsEveryPage() {
        // Forty pages: the thumb is drawn 20 px, never thinner, and the track still reaches every page.
        val thumb = thumbHeight(400f, 1f / 40, 20f)
        assertEquals(20f, thumb)
        assertEquals(0, pageAt(10f, 400f, thumb, 40))
        assertEquals(39, pageAt(390f, 400f, thumb, 40))
        // Where page 20's thumb is centred: 10 px plus 20/39 of the 380 px it travels.
        assertEquals(20, pageAt(10f + 380f * 20f / 39f, 400f, thumb, 40))
    }

    @Test fun oneOrNoPagesStayPut() {
        assertEquals(0, pageAt(200f, 400f, 400f, 1))
        assertEquals(0, pageAt(200f, 400f, 100f, 0))
    }
}
