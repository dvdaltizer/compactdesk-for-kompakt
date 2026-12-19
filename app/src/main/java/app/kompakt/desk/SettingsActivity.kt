package app.kompakt.desk

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import app.kompakt.desk.model.Face
import app.kompakt.desk.ui.Nav
import app.kompakt.desk.ui.Page
import app.kompakt.desk.ui.SettingsApp
import com.mudita.mmd.ThemeMMD

/**
 * Desk's settings, Mudita style: a short list of rows, each opening its own screen. Opened from the desk's sliders, or
 * straight on one screen's page when a tap on that screen asks for something (choosing a town, a photo folder).
 *
 * Settings stands the way the desk does (Settings › Turning), so it reads right on the same holder; Android keeps the
 * activity upright and the picture is turned here, as on the desk. Pages with a text box stay upright, because the
 * keyboard doesn't turn.
 */
class SettingsActivity : ComponentActivity() {
    private lateinit var nav: Nav

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val face = intent.getStringExtra(FACE)?.let { Face.of(it) }
        nav = Nav(if (face != null) Page.FacePage(face) else Page.Home)
        setContent {
            ThemeMMD {
                BackHandler { if (!nav.back()) finish() }
                val s by DeskApp.prefs.values.collectAsState()
                val q = if (nav.top in TYPING) 0 else s.turn
                // Turned, the status bar would run up one side: it hides until Settings is upright again.
                LaunchedEffect(q != 0) {
                    WindowInsetsControllerCompat(window, window.decorView).apply {
                        systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        if (q != 0) hide(WindowInsetsCompat.Type.statusBars()) else show(WindowInsetsCompat.Type.statusBars())
                    }
                }
                Turned(q) { SettingsApp(nav, close = ::finish) }
            }
        }
    }

    companion object {
        /** Opens on this screen's page ([Face.id]). */
        const val FACE = "face"
        /** Pages with a text box: kept upright, where the keyboard is. */
        private val TYPING = setOf(Page.Town, Page.AddCity, Page.CountdownName)
    }
}

/**
 * [content] laid out for the phone turned [quarter] quarter-turns (wide when on its side) and drawn turned to match;
 * touches turn with it.
 */
@Composable
fun Turned(quarter: Int, content: @Composable () -> Unit) {
    Layout(content = { Box(Modifier.fillMaxSize()) { content() } }, modifier = Modifier.fillMaxSize()) { measurables, c ->
        val w = c.maxWidth
        val h = c.maxHeight
        val side = quarter % 2 == 1
        val p = measurables.first().measure(Constraints.fixed(if (side) h else w, if (side) w else h))
        layout(w, h) {
            val x = if (quarter == 1 || quarter == 2) w else 0
            val y = if (quarter == 2 || quarter == 3) h else 0
            if (quarter == 0) p.place(0, 0)
            else p.placeWithLayer(x, y) { rotationZ = quarter * 90f; transformOrigin = TransformOrigin(0f, 0f) }
        }
    }
}
