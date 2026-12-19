package app.kompakt.desk

import app.kompakt.desk.data.Verses
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Base64
import android.util.Log
import app.kompakt.desk.model.City
import app.kompakt.desk.model.Face
import app.kompakt.desk.model.Place
import app.kompakt.desk.model.Settings
import org.json.JSONArray
import org.json.JSONObject

/**
 * Desk's settings from Slow Pixels for Mac, over the cable. Only adb can send these (the manifest asks for DUMP):
 *
 *   am broadcast -n app.kompakt.desk/.Remote -a app.kompakt.desk.CONTROL --es do get
 *   am broadcast -n app.kompakt.desk/.Remote -a app.kompakt.desk.CONTROL --es do set --es b64 <base64 of a JSON object>
 *   am broadcast -n app.kompakt.desk/.Remote -a app.kompakt.desk.CONTROL --es do show --es face <id>
 *
 * "get" answers with every setting and the list of screens as JSON; "set" changes only the keys it's given, the way
 * Settings on the phone would (an open desk follows at once). The phone's own Settings stay as they are: the Mac is a
 * second place to set the same things.
 */
class Remote : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = DeskApp.prefs
        val answer = runCatching {
            when (intent.getStringExtra("do")) {
                "set" -> {
                    val raw = intent.getStringExtra("b64") ?: error("nothing to set")
                    val j = JSONObject(String(Base64.decode(raw, Base64.DEFAULT), Charsets.UTF_8))
                    prefs.update { apply(it, j) }
                    "ok"
                }
                "show" -> {
                    val face = Face.of(intent.getStringExtra("face") ?: "") ?: error("no such screen")
                    prefs.update { it.copy(on = it.on + face.id, current = face.id) }
                    "ok"
                }
                else -> describe(prefs.now).toString()
            }
        }.getOrElse { "error: ${it.message}" }
        Log.i("DeskRemote", "${intent.getStringExtra("do")}: ${answer.take(80)}")
        resultData = answer
    }

    companion object {
        fun describe(s: Settings): JSONObject = JSONObject()
            .put("version", BuildConfig.VERSION_NAME)
            .put("faces", JSONArray(Face.entries.map {
                JSONObject().put("id", it.id).put("title", it.title).put("group", it.group.title)
            }))
            .put("on", JSONArray(Face.entries.filter { it.id in s.on }.map { it.id }))
            .put("current", s.currentFace.id)
            .put("turn", s.turn)
            .put("cycle", s.cycle)
            .put("stayOn", s.stayOn)
            .put("place", s.place?.let { JSONObject().put("name", it.name).put("detail", it.detail).put("lat", it.lat).put("lon", it.lon) } ?: JSONObject.NULL)
            .put("fahrenheit", s.fahrenheit)
            .put("hidden", JSONArray(s.hidden.toList()))
            .put("cities", JSONArray(s.cities.map { JSONObject().put("name", it.name).put("zone", it.zone) }))
            .put("countdownName", s.countdownName)
            .put("countdownDate", s.countdownDate)
            .put("photoFolderName", s.photoFolderName)
            .put("photoEvery", s.photoEvery)
            .put("photoFill", s.photoFill)
            .put("photoTime", s.photoTime)
            .put("translation", s.translation)
            .put("workStart", s.workStart)
            .put("workEnd", s.workEnd)
            .put("workBlock", s.workBlock)
            .put("workFocus", s.workFocus)
            .put("pluggedLight", s.pluggedLight)

        /** [s] with the keys in [j] changed; anything out of range is left as it was. */
        fun apply(s: Settings, j: JSONObject): Settings {
            var r = s
            if (j.has("on")) {
                val a = j.getJSONArray("on")
                val ids = (0 until a.length()).map { a.getString(it) }.filter { Face.of(it) != null }.toSet()
                if (ids.isNotEmpty()) r = r.copy(on = ids)
            }
            if (j.has("current")) Face.of(j.getString("current"))?.let { r = r.copy(current = it.id) }
            if (j.has("turn")) j.getInt("turn").takeIf { it in 0..3 }?.let { r = r.copy(turn = it) }
            if (j.has("cycle")) j.getInt("cycle").takeIf { it in 0..24 * 60 }?.let { r = r.copy(cycle = it) }
            if (j.has("stayOn")) j.getInt("stayOn").takeIf { it == Settings.ALWAYS || it == Settings.CHARGING }?.let { r = r.copy(stayOn = it) }
            if (j.has("place")) r = r.copy(place = j.optJSONObject("place")?.let {
                Place(it.optString("name"), it.optString("detail"), it.getDouble("lat"), it.getDouble("lon"))
            })
            if (j.has("fahrenheit")) r = r.copy(fahrenheit = j.getBoolean("fahrenheit"))
            if (j.has("hidden")) {
                val a = j.getJSONArray("hidden")
                r = r.copy(hidden = (0 until a.length()).map { a.getLong(it) }.toSet())
            }
            if (j.has("cities")) {
                val a = j.getJSONArray("cities")
                val c = (0 until a.length()).map { a.getJSONObject(it) }.map { City(it.getString("name"), it.getString("zone")) }
                if (c.size in 1..4) r = r.copy(cities = c)
            }
            if (j.has("countdownName")) r = r.copy(countdownName = j.getString("countdownName").take(40))
            if (j.has("countdownDate")) j.getString("countdownDate").takeIf { it.isEmpty() || Regex("""\d{4}-\d{2}-\d{2}""").matches(it) }
                ?.let { r = r.copy(countdownDate = it) }
            if (j.has("photoEvery")) j.getInt("photoEvery").takeIf { it in 1..24 * 60 }?.let { r = r.copy(photoEvery = it) }
            if (j.has("photoFill")) r = r.copy(photoFill = j.getBoolean("photoFill"))
            if (j.has("photoTime")) r = r.copy(photoTime = j.getBoolean("photoTime"))
            // "" is the Bible in the phone's language; otherwise one of the Bibles Desk carries (BSB, KJV, WEB, UBG, LUT…).
            if (j.has("translation")) j.getString("translation").takeIf { it == Verses.PHONE || it in Verses.translations(DeskApp.context).map { t -> t.abbr } }
                ?.let { r = r.copy(translation = it) }
            if (j.has("workStart") || j.has("workEnd")) {
                val a = j.optInt("workStart", r.workStart)
                val b = j.optInt("workEnd", r.workEnd)
                if (a in 0 until 24 * 60 && b in 1..24 * 60 && b > a) r = r.copy(workStart = a, workEnd = b)
            }
            if (j.has("workBlock")) j.getInt("workBlock").takeIf { it in setOf(30, 60, 90, 120) }?.let { r = r.copy(workBlock = it) }
            if (j.has("workFocus")) r = r.copy(workFocus = j.getBoolean("workFocus"))
            if (j.has("pluggedLight")) j.getInt("pluggedLight").takeIf { it in -1..100 }?.let { r = r.copy(pluggedLight = it) }
            return r
        }
    }
}
