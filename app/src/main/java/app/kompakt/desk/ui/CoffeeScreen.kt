package app.kompakt.desk.ui

import androidx.compose.ui.res.stringResource
import app.kompakt.desk.R
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import com.mudita.mmd.components.text.TextMMD

/**
 * Where a tip goes: the Slow Pixels site's one address for it, which sends people on to the author's tip page. Linking
 * the site's address, never the tip service's, lets the destination change in one place (the site's _redirects).
 */
const val COFFEE_URL = "https://www.slowpixels.com/coffee"

/**
 * Buy me a coffee, from About. Desk never nags: this screen only shows when someone opens it. It has a
 * code to scan with another phone, and the address in plain words. Nothing here can be tapped: people who pressed the
 * button it once had were surprised to land in a web browser. Desk sends nothing from here and never learns whether
 * anyone tipped.
 */
@Composable
fun CoffeeScreen(nav: Nav) {
    // One page, no scroll bar: the sentence, the code and the address. The code takes the room that's left (at most
    // 225 dp), so the screen fits in every language at any text size.
    Column(Modifier.fillMaxSize()) {
        Header(stringResource(R.string.coffee), onBack = { nav.back() })
        Note(stringResource(R.string.coffee_why, stringResource(R.string.store_name)), center = true)
        val code = stringResource(R.string.coffee_code, stringResource(R.string.coffee_address))
        Box(Modifier.fillMaxWidth().weight(1f).padding(top = 14.dp), contentAlignment = Alignment.Center) {
            QrCode(COFFEE_URL, Modifier.sizeIn(maxWidth = 225.dp, maxHeight = 225.dp).fillMaxSize().semantics { contentDescription = code })
        }
        Column(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            TextMMD(stringResource(R.string.coffee_scan), style = MaterialTheme.typography.bodyLarge, fontSize = Type.Small,
                textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = Space.Margin))
            // Plain words to type elsewhere, never a link.
            TextMMD(stringResource(R.string.coffee_address), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                fontSize = Type.Label, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 2.dp, start = Space.Margin, end = Space.Margin))
        }
    }
}

/** The QR code's modules for [text], true for black, with no quiet zone. Medium error correction, as phones expect. */
fun qrModules(text: String): Array<BooleanArray> {
    val m = Encoder.encode(text, ErrorCorrectionLevel.M).matrix
    return Array(m.height) { y -> BooleanArray(m.width) { x -> m.get(x, y).toInt() == 1 } }
}

/**
 * A QR code drawn in whole pixels, black on white with a two-module quiet zone, so every module is the same size and
 * its edges are sharp on E Ink. Drawn once; it never changes.
 */
@Composable
fun QrCode(text: String, modifier: Modifier = Modifier) {
    val modules = remember(text) { qrModules(text) }
    Canvas(modifier) {
        val n = modules.size
        val quiet = 2
        val cell = kotlin.math.floor(minOf(size.width, size.height) / (n + 2 * quiet)).coerceAtLeast(1f)
        val side = cell * (n + 2 * quiet)
        val left = kotlin.math.floor((size.width - side) / 2)
        val top = kotlin.math.floor((size.height - side) / 2)
        drawRect(Color.White, Offset(left, top), Size(side, side))
        for (y in 0 until n) for (x in 0 until n) if (modules[y][x]) {
            drawRect(Color.Black, Offset(left + (x + quiet) * cell, top + (y + quiet) * cell), Size(cell, cell))
        }
    }
}
