package app.kompakt.desk.ui

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas as ComposeCanvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.kompakt.desk.DeskApp
import app.kompakt.desk.R
import app.kompakt.desk.art.Arts
import app.kompakt.desk.art.CountdownArt
import app.kompakt.desk.art.Kit
import app.kompakt.desk.data.Cities
import app.kompakt.desk.data.Events
import app.kompakt.desk.data.Folder
import app.kompakt.desk.data.Photos
import app.kompakt.desk.data.Verses
import app.kompakt.desk.data.Weather
import app.kompakt.desk.model.City
import app.kompakt.desk.model.Face
import app.kompakt.desk.model.Format
import app.kompakt.desk.model.Group
import app.kompakt.desk.model.Place
import app.kompakt.desk.model.Settings
import com.mudita.mmd.components.text.TextMMD
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

sealed interface Page {
    data object Home : Page
    data object Screens : Page
    data class FacePage(val face: Face) : Page
    data object Turning : Page
    data object Cycle : Page
    data object StayOn : Page
    data object Town : Page
    data object Units : Page
    data object Calendars : Page
    data object AddCity : Page
    data object CountdownName : Page
    data object CountdownDate : Page
    data object PhotoFolder : Page
    data object PhotoEvery : Page
    data object Translation : Page
    data object WorkStart : Page
    data object WorkEnd : Page
    data object WorkBlock : Page
    data object About : Page
    data class Doc(val document: Document) : Page
    data object Coffee : Page
}

/** A plain back stack: ← and the phone's back key go back one step. */
class Nav(first: Page) {
    val stack = mutableStateListOf(first)
    val top get() = stack.last()
    fun open(p: Page) { if (top != p) stack += p }
    fun back(): Boolean = if (stack.size > 1) { stack.removeAt(stack.lastIndex); true } else false
}

private val prefs get() = DeskApp.prefs

@Composable
fun SettingsApp(nav: Nav, close: () -> Unit) {
    val back: () -> Unit = { if (!nav.back()) close() }
    when (val p = nav.top) {
        Page.Home -> HomePage(nav, back)
        Page.Screens -> ScreensPage(nav, back)
        is Page.FacePage -> FaceScreen(p.face, nav, back, close)
        Page.Turning -> Choices(R.string.turning, turnings().map { it.first to stringResource(it.second) }, prefs.now.turn, back) { v ->
            prefs.update { it.copy(turn = v) }
        }
        Page.Cycle -> Choices(R.string.cycle, cycles().map { it.first to stringResource(it.second) }, prefs.now.cycle, back) { v ->
            prefs.update { it.copy(cycle = v) }
        }
        Page.StayOn -> Choices(R.string.stay_on, listOf(Settings.ALWAYS to stringResource(R.string.stay_on_always),
            Settings.CHARGING to stringResource(R.string.stay_on_charging)), prefs.now.stayOn, back,
            note = stringResource(R.string.stay_on_note)) { v -> prefs.update { it.copy(stayOn = v) } }
        Page.Town -> TownPage(back)
        Page.Units -> Choices(R.string.temperature, listOf(1 to stringResource(R.string.temperature_f), 0 to stringResource(R.string.temperature_c)),
            if (prefs.now.fahrenheit) 1 else 0, back) { v ->
            prefs.update { it.copy(fahrenheit = v == 1) }; DeskApp.data.keepWeather(force = true)
        }
        Page.Calendars -> CalendarsPage(back)
        Page.AddCity -> AddCityPage(back)
        Page.CountdownName -> CountdownNamePage(back)
        Page.CountdownDate -> CountdownDatePage(back)
        Page.PhotoFolder -> PhotoFolderPage(back)
        Page.PhotoEvery -> Choices(R.string.photo_every, photoEveries().map { it.first to stringResource(it.second) }, prefs.now.photoEvery, back) { v ->
            prefs.update { it.copy(photoEvery = v) }
        }
        Page.Translation -> TranslationPage(back)
        // 5 AM to 11 AM: seven rows, so the list fits one page. A start saved at another hour stays listed.
        Page.WorkStart -> Choices(R.string.work_start, ((5..11).map { it * 60 } + prefs.now.workStart).distinct().sorted().map { it to hourWords(it) },
            prefs.now.workStart, back) { v -> prefs.update { it.copy(workStart = v, workEnd = maxOf(it.workEnd, v + 60)) } }
        Page.WorkEnd -> Choices(R.string.work_end, ((12..22).map { it * 60 } + prefs.now.workEnd).distinct().sorted().map { it to hourWords(it) },
            prefs.now.workEnd, back) { v -> prefs.update { it.copy(workEnd = v, workStart = minOf(it.workStart, v - 60)) } }
        Page.WorkBlock -> Choices(R.string.work_blocks, blocks().map { it.first to stringResource(it.second) }, prefs.now.workBlock, back) { v ->
            prefs.update { it.copy(workBlock = v) }
        }
        Page.About -> AboutScreen(nav)
        is Page.Doc -> DocumentScreen(nav, p.document)
        Page.Coffee -> CoffeeScreen(nav)
    }
}

/** The ways up, named by where the charging cord is: the part you can see from across the desk. */
private fun turnings() = listOf(0 to R.string.turning_upright, 3 to R.string.turning_cord_left, 1 to R.string.turning_cord_right,
    2 to R.string.turning_upside_down)

/** The Settings row's short word for each way up. */
@StringRes private fun turningWord(turn: Int) = when (turn) {
    3 -> R.string.turning_cord_left_short; 1 -> R.string.turning_cord_right_short; 2 -> R.string.turning_upside_down; else -> R.string.turning_upright
}

private fun cycles() = listOf(0 to R.string.cycle_never, 5 to R.string.cycle_5, 15 to R.string.cycle_15, 30 to R.string.cycle_30,
    60 to R.string.cycle_60)

/** The Settings row's short word for how often the screens change. */
@StringRes private fun cycleWord(m: Int) = when (m) {
    5 -> R.string.cycle_5_short; 15 -> R.string.cycle_15_short; 30 -> R.string.cycle_30_short; 60 -> R.string.cycle_60_short; else -> R.string.cycle_never
}

private fun photoEveries() = listOf(15 to R.string.photo_every_15, 60 to R.string.photo_every_60, 180 to R.string.photo_every_180,
    1440 to R.string.photo_every_day)

@StringRes private fun photoEveryWord(m: Int) = when (m) {
    15 -> R.string.photo_every_15_short; 180 -> R.string.photo_every_180_short; 1440 -> R.string.photo_every_day_short; else -> R.string.photo_every_60_short
}

private fun blocks() = listOf(30 to R.string.work_block_30, 60 to R.string.work_block_60, 90 to R.string.work_block_90, 120 to R.string.work_block_120)

@StringRes private fun blockWord(m: Int) = when (m) {
    30 -> R.string.work_block_30_short; 90 -> R.string.work_block_90_short; 120 -> R.string.work_block_120_short; else -> R.string.work_block_60_short
}

@Composable
private fun hourWords(minute: Int): String {
    val is24 = android.text.format.DateFormat.is24HourFormat(LocalContext.current)
    return Format.shortTime(java.time.LocalTime.of(minute / 60, minute % 60), is24)
}

// ---- Home -------------------------------------------------------------------------------------------------------------

/** Settings' first screen: seven one-line rows, in the order a new owner needs them, all on one page. */
@Composable
private fun HomePage(nav: Nav, back: () -> Unit) {
    val s by prefs.values.collectAsState()
    val context = LocalContext.current
    val cals = remember { Events.calendars(context) }
    Column(Modifier.fillMaxSize()) {
        Header(stringResource(R.string.app_name), onBack = back)
        PagedColumn(Modifier.fillMaxWidth().weight(1f)) {
            item("screens") {
                ListRow(stringResource(R.string.screens), stringResource(R.string.screens_on_of, s.on.size, Face.entries.size), opens = true) { nav.open(Page.Screens) }
            }
            item("turn") { ListRow(stringResource(R.string.turning), stringResource(turningWord(s.turn)), opens = true) { nav.open(Page.Turning) } }
            item("cycle") { ListRow(stringResource(R.string.cycle), stringResource(cycleWord(s.cycle)), opens = true) { nav.open(Page.Cycle) } }
            item("stay") {
                ListRow(stringResource(R.string.stay_on), stringResource(if (s.stayOn == Settings.ALWAYS) R.string.stay_on_always else R.string.stay_on_charging_short),
                    opens = true) { nav.open(Page.StayOn) }
            }
            item("town") { ListRow(stringResource(R.string.town), s.place?.name ?: stringResource(R.string.not_set), opens = true) { nav.open(Page.Town) } }
            item("cals") {
                ListRow(stringResource(R.string.calendars), when {
                    !Events.allowed(context) -> stringResource(R.string.not_allowed)
                    s.hidden.isEmpty() -> stringResource(R.string.calendars_all)
                    else -> stringResource(R.string.calendars_some_of, cals.count { it.id !in s.hidden }, cals.size)
                }, opens = true) { nav.open(Page.Calendars) }
            }
            item("about") { ListRow(stringResource(R.string.about), opens = true) { nav.open(Page.About) } }
        }
    }
}

/** Every screen under its heading, each with whether it's on; the one showing now is bold. */
@Composable
private fun ScreensPage(nav: Nav, back: () -> Unit) {
    val s by prefs.values.collectAsState()
    Column(Modifier.fillMaxSize()) {
        Header(stringResource(R.string.screens), onBack = back)
        PagedColumn(Modifier.fillMaxWidth().weight(1f)) {
            for (g in Group.entries) {
                val faces = Face.entries.filter { it.group == g }
                if (g.title != 0) item("h${g.name}", heading = true) { Heading(stringResource(g.title)) }
                @Composable fun row(f: Face) = ListRow(stringResource(f.title), stringResource(if (f.id in s.on) R.string.screen_on else R.string.screen_off),
                    bold = f.id == s.currentFace.id, opens = true) { nav.open(Page.FacePage(f)) }
                // A group of two travels as one block with its heading, so a page never ends on one of them alone
                // (Photo sat by itself on a fourth page). Bigger groups page row by row.
                if (faces.size <= 2 && g.title != 0) item("g${g.name}") { Column { for (f in faces) row(f) } }
                else for (f in faces) item(f.id) { row(f) }
            }
        }
    }
}

// ---- One screen's page ------------------------------------------------------------------------------------------------

/** How many of Mudita's one-line rows [face]'s page has under its preview: Show on the desk, then its own choices. */
private fun rowsUnder(face: Face, cities: Int): Int = 1 + (if (face.usesCalendar) 1 else 0) + when (face) {
    Face.World -> cities + if (cities < 4) 1 else 0
    Face.Countdown, Face.Weather -> 2
    Face.Moon, Face.Verse -> 1
    Face.Workday -> 4
    Face.Photo -> 4
    else -> 0
}

/**
 * One screen's page: how it looks, whether it's on, and its own few choices. The preview takes the room the rows leave,
 * between 200 and 300 dp tall upright, so a screen with few choices shows them all on its first page and none is cut
 * in half; one with many (Work day, Photo) keeps a readable preview and carries its last rows to a second page, whole.
 */
@Composable
private fun FaceScreen(face: Face, nav: Nav, back: () -> Unit, close: () -> Unit) {
    val context = LocalContext.current
    val s by prefs.values.collectAsState()
    val changes by DeskApp.data.changes.collectAsState()
    var sideways by remember { mutableStateOf(s.turn % 2 == 1) }
    var asked by remember { mutableIntStateOf(0) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { asked++; DeskApp.data.loadCalendar() }
    val preview = remember(face, s, changes, sideways, asked) { preview(context, face, sideways) }
    LaunchedEffect(face) { DeskApp.data.keepCalendar(); DeskApp.data.keepWeather() }
    val title = stringResource(face.title)
    val looks = stringResource(R.string.face_preview, title)
    // The city a tap asked to take off the world clocks: Mudita's sheet over the whole screen, not inside the list.
    var removing by remember { mutableStateOf<City?>(null) }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize()) {
        Header(title, onBack = back) {
            HeaderButton(stringResource(R.string.face_show)) {
                prefs.update { it.copy(on = it.on + face.id, current = face.id) }
                close()
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val room = maxHeight - TabsHeight - PreviewPad * 2 - RowRoom * rowsUnder(face, s.cities.size) - 8.dp
            val tall: Dp = room.coerceIn(200.dp, 300.dp)
            // The sideways preview is 180 dp tall where there's room; with Settings itself on its side (the desk turned, as
            // on a holder) it shrinks so at least the first row fits beside it on the first page.
            val wide: Dp = (maxHeight - TabsHeight - PreviewPad * 2 - RowRoom - 8.dp).coerceIn(120.dp, 180.dp)
            PagedColumn(Modifier.fillMaxSize()) {
                item("tabs") {
                    Column(Modifier.height(TabsHeight).padding(top = 4.dp)) {
                        Tabs(listOf(stringResource(R.string.face_upright), stringResource(R.string.face_sideways)), if (sideways) 1 else 0) { sideways = it == 1 }
                    }
                }
                item("preview") {
                    Box(Modifier.fillMaxWidth().padding(vertical = PreviewPad), contentAlignment = Alignment.Center) {
                        val w = if (sideways) wide * 5f / 3f else tall * 0.6f
                        val h = if (sideways) wide else tall
                        Image(preview.asImageBitmap(), contentDescription = looks, filterQuality = FilterQuality.High,
                            modifier = Modifier.width(w).height(h).border(1.5.dp, Color.Black))
                    }
                }
                item("on") {
                    SwitchRow(stringResource(R.string.face_show_on_desk), face.id in s.on) { on ->
                        prefs.update { it.copy(on = if (on) it.on + face.id else (it.on - face.id).ifEmpty { setOf(Face.Glance.id) }) }
                    }
                }
                if (face.usesCalendar) item("cals") {
                    if (!Events.allowed(context)) ListRow(stringResource(R.string.calendars), stringResource(R.string.not_allowed)) {
                        ask.launch(Manifest.permission.READ_CALENDAR)
                    }
                    else ListRow(stringResource(R.string.calendars), stringResource(if (s.hidden.isEmpty()) R.string.calendars_all else R.string.calendars_some),
                        opens = true) { nav.open(Page.Calendars) }
                }
                when (face) {
                    Face.World -> {
                        for (c in s.cities) item("city${c.name}${c.zone}") { CityRow(c) { removing = c } }
                        if (s.cities.size < 4) item("add") { ListRow(stringResource(R.string.world_add), opens = true) { nav.open(Page.AddCity) } }
                    }
                    Face.Countdown -> {
                        item("name") {
                            ListRow(stringResource(R.string.countdown_name),
                                s.countdownName.ifBlank { stringResource(if (s.countdownDate.isEmpty()) R.string.countdown_christmas else R.string.face_countdown) }, opens = true) {
                                nav.open(Page.CountdownName)
                            }
                        }
                        item("date") {
                            val t = CountdownArt.target(s.countdownName, s.countdownDate, LocalDate.now())
                            ListRow(stringResource(R.string.countdown_date), Format.shortDate(t) + if (t.year != LocalDate.now().year) " ${t.year}" else "",
                                opens = true) { nav.open(Page.CountdownDate) }
                        }
                    }
                    Face.Weather, Face.Moon -> {
                        item("town") { ListRow(stringResource(R.string.town), s.place?.name ?: stringResource(R.string.not_set), opens = true) { nav.open(Page.Town) } }
                        if (face == Face.Weather) item("units") {
                            ListRow(stringResource(R.string.temperature), if (s.fahrenheit) "°F" else "°C", opens = true) { nav.open(Page.Units) }
                        }
                    }
                    Face.Workday -> {
                        item("focus") { SwitchRow(stringResource(R.string.work_focus), s.workFocus) { v -> prefs.update { it.copy(workFocus = v) } } }
                        item("start") { ListRow(stringResource(R.string.work_start), hourWords(s.workStart), opens = true) { nav.open(Page.WorkStart) } }
                        item("end") { ListRow(stringResource(R.string.work_end), hourWords(s.workEnd), opens = true) { nav.open(Page.WorkEnd) } }
                        item("block") { ListRow(stringResource(R.string.work_blocks), stringResource(blockWord(s.workBlock)), opens = true) { nav.open(Page.WorkBlock) } }
                    }
                    Face.Verse -> item("tr") {
                        ListRow(stringResource(R.string.verse_translation), Verses.resolve(context, s.translation), opens = true) { nav.open(Page.Translation) }
                    }
                    Face.Photo -> {
                        item("folder") {
                            if (!Photos.allowed(context)) ListRow(stringResource(R.string.photo_folder), stringResource(R.string.not_allowed)) {
                                ask.launch(Photos.permission)
                            }
                            else ListRow(stringResource(R.string.photo_folder), s.photoFolderName.ifEmpty { stringResource(R.string.photo_all) }, opens = true) {
                                nav.open(Page.PhotoFolder)
                            }
                        }
                        item("every") { ListRow(stringResource(R.string.photo_every), stringResource(photoEveryWord(s.photoEvery)), opens = true) { nav.open(Page.PhotoEvery) } }
                        item("fill") { SwitchRow(stringResource(R.string.photo_fill), s.photoFill) { v -> prefs.update { it.copy(photoFill = v) } } }
                        item("strip") { SwitchRow(stringResource(R.string.photo_time), s.photoTime) { v -> prefs.update { it.copy(photoTime = v) } } }
                    }
                    else -> Unit
                }
            }
        }
    }
    removing?.let { c ->
        val shown = Cities.shown(c)
        ConfirmSheet(stringResource(R.string.world_remove_title, shown), null, stringResource(R.string.world_remove), onAction = {
            prefs.update { it.copy(cities = it.cities - c) }; removing = null
        }, onBack = { removing = null })
    }
    }
}

/** The tabs' row (their words, the 3 dp mark under the chosen one and the line under both), so the preview can be sized from what's left. */
private val TabsHeight = 58.dp
/** A row with its dotted line, and a little to spare: dp and px don't round alike, and a row 1 px too tall starts a page of its own. */
private val RowRoom = Space.Row + 3.dp
/** White above and below the preview. */
private val PreviewPad = 12.dp

/** A world clock's city: a tap (or a hold) asks whether to take it off, in Mudita's sheet ([remove]). */
@Composable
private fun CityRow(c: City, remove: () -> Unit) {
    ListRow(Cities.shown(c), longClickLabel = stringResource(R.string.world_remove), onLongClick = remove, onClick = remove)
}

/** [face] drawn as the desk would draw it now, upright or [sideways]. */
private fun preview(context: android.content.Context, face: Face, sideways: Boolean): Bitmap {
    val w = if (sideways) 800 else 480
    val h = if (sideways) 480 else 800
    val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(b)
    c.drawColor(android.graphics.Color.WHITE)
    runCatching { Arts.show(face, DeskApp.data.board(face, w, h), w, h).draw(c, Kit.of(context), w, h) }
    return b
}

// ---- Choices ----------------------------------------------------------------------------------------------------------

/** A screen of radio rows for one setting; choosing goes back. A [note] that must stay goes in Mudita's info box. */
@Composable
private fun Choices(@StringRes title: Int, options: List<Pair<Int, String>>, chosen: Int, back: () -> Unit, note: String? = null, choose: (Int) -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Header(stringResource(title), onBack = back)
        PagedColumn(Modifier.fillMaxWidth().weight(1f)) {
            for ((v, label) in options) item("o$v") { RadioRow(label, v == chosen) { choose(v); back() } }
            if (note != null) item("note") { Info(note) }
        }
    }
}

/** The Bible the verse is read in: the phone's language's own first, then the three English ones. */
@Composable
private fun TranslationPage(back: () -> Unit) {
    val context = LocalContext.current
    val s by prefs.values.collectAsState()
    val offered = remember { Verses.offered(context) }
    val chosen = Verses.resolve(context, s.translation)
    Column(Modifier.fillMaxSize()) {
        Header(stringResource(R.string.verse_translation), onBack = back)
        PagedColumn(Modifier.fillMaxWidth().weight(1f)) {
            for (t in offered) item(t.abbr) {
                RadioRow("${t.name} (${t.abbr})", t.abbr == chosen) { prefs.update { it.copy(translation = t.abbr) }; back() }
            }
        }
    }
}

// ---- Town -------------------------------------------------------------------------------------------------------------

@Composable
private fun TownPage(back: () -> Unit) {
    var q by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<Place>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    val s by prefs.values.collectAsState()
    val looking = stringResource(R.string.town_looking)
    val offline = stringResource(R.string.town_offline)
    val none = stringResource(R.string.town_none)
    LaunchedEffect(q) {
        if (q.trim().length < 2) { found = emptyList(); status = ""; return@LaunchedEffect }
        delay(500)
        status = looking
        val r = withContext(Dispatchers.IO) { Weather.search(q) }
        found = r.orEmpty()
        status = when { r == null -> offline; r.isEmpty() -> none; else -> "" }
    }
    Column(Modifier.fillMaxSize()) {
        SearchHeader(q, { q = it }, stringResource(R.string.town_hint), onBack = back)
        StatusLine(status)
        // No scroll bar under a text box: the keyboard leaves the list too short for one (pages still turn).
        PagedColumn(Modifier.fillMaxWidth().weight(1f), scrollBar = false) {
            if (q.isBlank()) {
                s.place?.let { p -> item("now") { ChoiceRow(p.name, p.detail, true) { back() } } }
                item("note") { Info(stringResource(R.string.town_note)) }
            }
            for ((i, p) in found.withIndex()) item("p$i") {
                ChoiceRow(p.name, p.detail, s.place?.let { it.lat == p.lat && it.lon == p.lon } == true) {
                    prefs.update { it.copy(place = p) }
                    DeskApp.data.keepWeather(force = true)
                    back()
                }
            }
        }
    }
}

// ---- Calendars --------------------------------------------------------------------------------------------------------

@Composable
private fun CalendarsPage(back: () -> Unit) {
    val context = LocalContext.current
    val s by prefs.values.collectAsState()
    var asked by remember { mutableIntStateOf(0) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { asked++; DeskApp.data.loadCalendar() }
    val cals = remember(asked) { Events.calendars(context) }
    val shownWord = stringResource(R.string.calendar_shown)
    val hiddenWord = stringResource(R.string.calendar_hidden)
    Column(Modifier.fillMaxSize()) {
        Header(stringResource(R.string.calendars), onBack = back)
        if (context.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            Centered(stringResource(R.string.calendars_not_allowed), listOf(stringResource(R.string.calendars_only_reads))) { CalendarGlyph() }
            BigButton(stringResource(R.string.allow), filled = true, modifier = Modifier.padding(horizontal = 12.dp)) { ask.launch(Manifest.permission.READ_CALENDAR) }
            return@Column
        }
        if (cals.isEmpty()) {
            Centered(stringResource(R.string.calendars_none), listOf(stringResource(R.string.calendars_none_line))) { CalendarGlyph() }
            return@Column
        }
        PagedColumn(Modifier.fillMaxWidth().weight(1f)) {
            for ((keeper, list) in cals.groupBy { it.keeper }) {
                item("h$keeper", heading = true) { Heading(keeper) }
                for (c in list) item("c${c.id}") {
                    val shown = c.id !in s.hidden
                    ListRow(c.name, subtitle = c.account.takeIf { it.isNotBlank() && it != c.name }, state = if (shown) shownWord else hiddenWord,
                        picture = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Checkbox(shown) } }) {
                        prefs.update { it.copy(hidden = if (shown) it.hidden + c.id else it.hidden - c.id) }
                        DeskApp.data.loadCalendar()
                    }
                }
            }
        }
    }
}

/** A calendar page drawn in Mudita's line style, for the "not allowed" and "none yet" states. */
@Composable
private fun CalendarGlyph() {
    ComposeCanvas(Modifier.size(64.dp)) {
        val w = size.width
        val line = androidx.compose.ui.graphics.drawscope.Stroke(w * 0.06f)
        drawRoundRect(Color.Black, topLeft = androidx.compose.ui.geometry.Offset(w * 0.1f, w * 0.18f),
            size = androidx.compose.ui.geometry.Size(w * 0.8f, w * 0.72f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.1f), style = line)
        drawLine(Color.Black, androidx.compose.ui.geometry.Offset(w * 0.1f, w * 0.38f), androidx.compose.ui.geometry.Offset(w * 0.9f, w * 0.38f), w * 0.06f)
        drawLine(Color.Black, androidx.compose.ui.geometry.Offset(w * 0.32f, w * 0.1f), androidx.compose.ui.geometry.Offset(w * 0.32f, w * 0.26f), w * 0.06f)
        drawLine(Color.Black, androidx.compose.ui.geometry.Offset(w * 0.68f, w * 0.1f), androidx.compose.ui.geometry.Offset(w * 0.68f, w * 0.26f), w * 0.06f)
    }
}

// ---- World clocks -----------------------------------------------------------------------------------------------------

@Composable
private fun AddCityPage(back: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val found = remember(q) { Cities.search(q).take(80) }
    Column(Modifier.fillMaxSize()) {
        SearchHeader(q, { q = it }, stringResource(R.string.world_city_hint), onBack = back)
        PagedColumn(Modifier.fillMaxWidth().weight(1f), scrollBar = false) {
            for (c in found) item("${c.name}/${c.zone}") {
                ListRow(c.label, subtitle = c.country.ifEmpty { null }) {
                    prefs.update { s -> if (s.cities.size >= 4 || s.cities.any { it.zone == c.zone && it.name == c.name }) s else s.copy(cities = s.cities + City(c.name, c.zone)) }
                    back()
                }
            }
        }
    }
}

// ---- Countdown --------------------------------------------------------------------------------------------------------

@Composable
private fun CountdownNamePage(back: () -> Unit) {
    var name by remember { mutableStateOf(prefs.now.countdownName) }
    val save = { if (name.isNotBlank()) prefs.update { it.copy(countdownName = name.trim()) }; back() }
    Column(Modifier.fillMaxSize()) {
        Header(stringResource(R.string.countdown_name), onBack = back) { TopButton(stringResource(R.string.save), filled = true, enabled = name.isNotBlank()) { save() } }
        val focus = remember { androidx.compose.ui.focus.FocusRequester() }
        LaunchedEffect(Unit) { focus.requestFocus() }
        InputField(name, { name = it.take(40) }, stringResource(R.string.countdown_name_hint), caps = KeyboardCapitalization.Words, focus = focus,
            ime = ImeAction.Done, onDone = { save() })
    }
}

/** The countdown's date: month, day and year, each stepped with ▲ and ▼, or the next Christmas. */
@Composable
private fun CountdownDatePage(back: () -> Unit) {
    val today = LocalDate.now()
    var d by remember { mutableStateOf(CountdownArt.target(prefs.now.countdownName, prefs.now.countdownDate, today)) }
    Column(Modifier.fillMaxSize()) {
        Header(stringResource(R.string.countdown_date), onBack = back) {
            TopButton(stringResource(R.string.save), filled = true) { prefs.update { it.copy(countdownDate = d.toString()) }; back() }
        }
        Column(Modifier.fillMaxWidth().padding(top = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Stepper(stringResource(R.string.countdown_month), d.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault())
                .replaceFirstChar { it.titlecase(Locale.getDefault()) }, { d = d.plusMonths(-1) }, { d = d.plusMonths(1) })
            Stepper(stringResource(R.string.countdown_day), "${d.dayOfMonth}", { d = d.plusDays(-1) }, { d = d.plusDays(1) })
            Stepper(stringResource(R.string.countdown_year), "${d.year}", { d = d.plusYears(-1) }, { d = d.plusYears(1) })
        }
        TextMMD(Format.longDate(d), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontSize = Type.Label,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 24.dp))
        Box(Modifier.height(24.dp))
        ListRow(stringResource(R.string.countdown_next_christmas)) {
            // A name left blank then reads "Christmas" in the phone's language.
            prefs.update { it.copy(countdownDate = "") }
            back()
        }
    }
}

@Composable
private fun Stepper(label: String, value: String, down: () -> Unit, up: () -> Unit) {
    val earlier = stringResource(R.string.step_earlier, label)
    val later = stringResource(R.string.step_later, label)
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.Margin), verticalAlignment = Alignment.CenterVertically) {
        TextMMD(label, style = MaterialTheme.typography.titleMedium, fontSize = Type.Label, modifier = Modifier.width(96.dp))
        StepKey(up = false, enabled = true, description = earlier, onClick = down)
        TextMMD(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, fontSize = Type.Label, textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f).semantics { contentDescription = "$label $value" })
        StepKey(up = true, enabled = true, description = later, onClick = up)
    }
}

// ---- Photo ------------------------------------------------------------------------------------------------------------

@Composable
private fun PhotoFolderPage(back: () -> Unit) {
    val context = LocalContext.current
    val s by prefs.values.collectAsState()
    var folders by remember { mutableStateOf<List<Folder>?>(null) }
    LaunchedEffect(Unit) { folders = withContext(Dispatchers.IO) { Photos.folders(context) } }
    Column(Modifier.fillMaxSize()) {
        Header(stringResource(R.string.photo_folder), onBack = back)
        val list = folders
        if (list != null && list.isEmpty()) {
            Centered(stringResource(R.string.photo_none), listOf(stringResource(R.string.photo_none_line))) { PhotoGlyph() }
            return@Column
        }
        PagedColumn(Modifier.fillMaxWidth().weight(1f)) {
            if (list == null) return@PagedColumn
            item("all") {
                val n = list.sumOf { it.count }
                ChoiceRow(stringResource(R.string.photo_all), pluralStringResource(R.plurals.photos, n, n), s.photoFolder.isEmpty()) {
                    prefs.update { it.copy(photoFolder = "", photoFolderName = "") }; back()
                }
            }
            for (f in list) item(f.id) {
                ChoiceRow(f.name, pluralStringResource(R.plurals.photos, f.count, f.count), s.photoFolder == f.id) {
                    prefs.update { it.copy(photoFolder = f.id, photoFolderName = f.name) }; back()
                }
            }
        }
    }
}

/** A photo drawn in Mudita's line style (a frame with a hill and a sun), for "No photos yet". */
@Composable
private fun PhotoGlyph() {
    ComposeCanvas(Modifier.size(64.dp)) {
        val w = size.width
        val line = w * 0.06f
        drawRoundRect(Color.Black, topLeft = androidx.compose.ui.geometry.Offset(w * 0.1f, w * 0.18f),
            size = androidx.compose.ui.geometry.Size(w * 0.8f, w * 0.64f), cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.08f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(line))
        drawCircle(Color.Black, radius = w * 0.07f, center = androidx.compose.ui.geometry.Offset(w * 0.68f, w * 0.36f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(line))
        val hill = androidx.compose.ui.graphics.Path().apply {
            moveTo(w * 0.14f, w * 0.74f); lineTo(w * 0.38f, w * 0.46f); lineTo(w * 0.56f, w * 0.64f); lineTo(w * 0.66f, w * 0.56f); lineTo(w * 0.86f, w * 0.76f)
        }
        drawPath(hill, Color.Black, style = androidx.compose.ui.graphics.drawscope.Stroke(line, join = androidx.compose.ui.graphics.StrokeJoin.Round))
    }
}
