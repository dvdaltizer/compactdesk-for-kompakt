package app.kompakt.desk.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.kompakt.desk.R
import com.mudita.mmd.components.text.TextMMD

/**
 * The documents About shows in full, shipped inside the app so they read with no connection. They are in English
 * only; their row in About ([label]) and their screen's title ([title], which has to fit the header) are in the
 * phone's language.
 */
enum class Document(@StringRes val label: Int, @StringRes val title: Int, val asset: String) {
    Privacy(R.string.doc_privacy, R.string.doc_privacy_title, "docs/privacy-policy.md"),
    Terms(R.string.doc_terms, R.string.doc_terms_title, "docs/terms-of-use.md"),
    Licences(R.string.doc_licences, R.string.doc_licences_title, "licenses/NOTICES.txt"),
}

/**
 * About: what it is, who made it and how to reach them, what it does with
 * your information in a line, then the privacy policy, the terms and the licences in full, a tip, and the credits.
 * The facts are set as Mudita's own About sets them: a small bold label over each.
 */
@Composable
fun AboutScreen(nav: Nav) {
    val back: () -> Unit = { nav.back() }
    val context = LocalContext.current
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty() }
    Column(Modifier.fillMaxSize()) {
        Header(stringResource(R.string.about), onBack = { nav.back() })
        PagedColumn(Modifier.fillMaxWidth().weight(1f), expectBar = true) {
            // The app's name in Mudita's InkApps store ("Desk" stays under the icon), its maker and the address are the
            // same in every language.
            item("app") { Fact(stringResource(R.string.about_app), stringResource(R.string.store_name)) }
            item("version") { Fact(stringResource(R.string.about_version), version) }
            item("by") { Fact(stringResource(R.string.about_made_by), stringResource(R.string.made_by_value)) }
            item("questions") { Fact(stringResource(R.string.about_questions), stringResource(R.string.support_email)) }
            item("privacy") { Fact(stringResource(R.string.about_privacy), stringResource(R.string.about_privacy_value)) }
            for (document in Document.entries) item(document.name) {
                // Mudita's one-line rows (64 dp), as its Settings list, so the credits fit under them on the second page.
                ListRow(stringResource(document.label), opens = true) { nav.open(Page.Doc(document)) }
            }
            item("coffee") { ListRow(stringResource(R.string.coffee), opens = true) { nav.open(Page.Coffee) } }
            item("credits") { Credits() }
        }
    }
}

/**
 * One of [Document]s, a page at a time. It's running text, so it has no scroll bar and gets the full width; swipes and
 * a screen reader turn its pages.
 */
@Composable
fun DocumentScreen(nav: Nav, doc: Document) {
    val context = LocalContext.current
    val blocks = remember(doc) {
        Doc.parse(runCatching { context.assets.open(doc.asset).bufferedReader().use { it.readText() } }.getOrDefault(""))
    }
    // The documents are in English only. In any other language their first line says so.
    val english = LocalConfiguration.current.locales[0].language == "en"
    val onlyEnglish = stringResource(R.string.doc_in_english)
    Column(Modifier.fillMaxSize()) {
        Header(stringResource(doc.title), onBack = { nav.back() })
        PagedColumn(Modifier.fillMaxWidth().weight(1f), scrollBar = false) {
            if (!english) item("english") { DocBlock(Doc.Block.Note(onlyEnglish)) }
            for ((i, b) in blocks.withIndex()) item("b$i", heading = b is Doc.Block.Heading) { DocBlock(b) }
        }
    }
}

@Composable
private fun DocBlock(b: Doc.Block) {
    val reading = MaterialTheme.typography.bodyLarge.copy(fontSize = 19.sp, lineHeight = 25.sp, color = Color.Black)
    val text = buildAnnotatedString {
        for ((piece, bold) in Doc.spans(b.text)) if (bold) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(piece) } else append(piece)
    }
    when (b) {
        is Doc.Block.Heading -> TextMMD(b.text, style = reading, fontWeight = FontWeight.Bold, fontSize = Type.Label,
            modifier = Modifier.fillMaxWidth().padding(start = Space.Margin, end = Space.Margin, top = 18.dp, bottom = 4.dp))
        is Doc.Block.Note -> Text(text, style = reading.copy(fontStyle = FontStyle.Italic, fontSize = 17.sp, lineHeight = 22.sp),
            modifier = Modifier.fillMaxWidth().padding(start = Space.Margin, end = Space.Margin, top = 12.dp, bottom = 6.dp))
        is Doc.Block.Bullet -> Row(Modifier.fillMaxWidth().padding(start = Space.Margin, end = Space.Margin, top = 4.dp, bottom = 6.dp)) {
            TextMMD("•", style = reading, modifier = Modifier.width(18.dp))
            Text(text, style = reading)
        }
        is Doc.Block.Para -> Text(text, style = reading,
            modifier = Modifier.fillMaxWidth().padding(start = Space.Margin, end = Space.Margin, top = 4.dp, bottom = 8.dp))
    }
}

/**
 * The documents that ship inside the app, cut into blocks to show a page at a time. Written for the two kinds of text
 * they come in: short Markdown (# titles, ## sections, - bullets, **bold**, *a note in italics*) and plain licence
 * text, whose hard-wrapped lines are joined back into paragraphs so they fill the Kompakt's narrow screen. As
 * CompactButtons', CompactCamera's and App Grid's.
 */
object Doc {
    sealed class Block {
        abstract val text: String
        data class Heading(override val text: String) : Block()
        data class Para(override val text: String) : Block()
        data class Bullet(override val text: String) : Block()
        /** A line in italics, such as who made it and when it took effect. */
        data class Note(override val text: String) : Block()
    }

    fun parse(source: String): List<Block> {
        val out = mutableListOf<Block>()
        val lines = mutableListOf<String>()
        var bullet = false
        fun flush() {
            if (lines.isEmpty()) return
            val text = lines.joinToString(" ") { it.trim() }.replace(Regex("\\s+"), " ").trim()
            lines.clear()
            if (text.isEmpty()) return
            out += when {
                bullet -> Block.Bullet(text)
                text.length > 2 && text.startsWith("*") && !text.startsWith("**") && text.endsWith("*") -> Block.Note(text.trim('*').trim())
                else -> Block.Para(text)
            }
            bullet = false
        }
        for (raw in source.lines()) {
            val t = raw.trim()
            when {
                t.isEmpty() -> flush()
                // The document's own title: the screen's header says it.
                t.startsWith("# ") -> flush()
                t.startsWith("## ") -> { flush(); out += Block.Heading(t.removePrefix("## ").trim()) }
                // Licence sections, "==== Apache License 2.0 ====".
                t.startsWith("====") && t.endsWith("====") -> { flush(); out += Block.Heading(t.trim('=').trim()) }
                t.startsWith("- ") -> { flush(); bullet = true; lines += t.removePrefix("- ") }
                else -> lines += t
            }
        }
        flush()
        return out
    }

    /** [text] in pieces, each bold or not, from Markdown's **bold**. */
    fun spans(text: String): List<Pair<String, Boolean>> {
        val parts = text.split("**")
        // An odd count of ** leaves the last one as written.
        if (parts.size % 2 == 0) return listOf(text to false)
        return parts.mapIndexedNotNull { i, s -> if (s.isEmpty()) null else s to (i % 2 == 1) }
    }
}
