package app.kompakt.desk.model

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Turning is set by hand since 1.1.5; a phone that had Automatic keeps the way its desk last stood. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [31])
class TurningPrefsTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val stored get() = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    @Before
    fun clear() {
        stored.edit().clear().commit()
    }

    @Test
    fun aNewPhoneStandsUpright() {
        assertEquals(0, Prefs(context).now.turn)
    }

    @Test
    fun automaticBecomesTheWayItLastStood() {
        stored.edit().putInt("turn", -1).putInt("lastTurn", 3).commit()
        val prefs = Prefs(context)
        assertEquals(3, prefs.now.turn)
        prefs.update { it.copy(cycle = 15) }
        assertEquals(3, stored.getInt("turn", -9))
        assertFalse(stored.contains("lastTurn"))
        assertEquals(3, Prefs(context).now.turn)
    }

    @Test
    fun aWayChosenByHandStays() {
        stored.edit().putInt("turn", 1).putInt("lastTurn", 2).commit()
        assertEquals(1, Prefs(context).now.turn)
    }
}
