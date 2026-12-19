package app.kompakt.desk.data

import app.kompakt.desk.model.City
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** City names in the phone's language, while what's saved stays English. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class CitiesTest {
    @Test
    fun englishShowsWhatIsSaved() {
        assertEquals("London", Cities.shown(City("London", "Europe/London")))
        assertEquals("St. Johns", Cities.shown(City("St. Johns", "America/St_Johns")))
        assertEquals("Nashville", Cities.shown(City("Nashville", "America/Chicago")))
    }

    @Test
    @Config(qualifiers = "pl-rPL")
    fun polishNamesTheZonesOwnCities() {
        assertEquals("Londyn", Cities.shown(City("London", "Europe/London")))
        assertEquals("Nowy Jork", Cities.shown(City("New York", "America/New_York")))
        // Not its zone's own city: kept as saved.
        assertEquals("Nashville", Cities.shown(City("Nashville", "America/Chicago")))
        assertEquals("Smithville", Cities.shown(City("Smithville", "America/Chicago")))
        val london = Cities.search("lond").first { it.zone == "Europe/London" }
        assertEquals("London", london.name)
        assertEquals("Londyn", london.label)
        // Found by either name.
        assertTrue(Cities.search("londyn").any { it.zone == "Europe/London" && it.name == "London" })
        assertTrue(Cities.search("warsz").any { it.zone == "Europe/Warsaw" })
        assertTrue(Cities.search("warsaw").any { it.zone == "Europe/Warsaw" })
    }
}
