package app.kompakt.desk.ui

import com.google.zxing.BinaryBitmap
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoffeeCodeTest {
    /** The code on the Buy me a coffee screen reads back as the site's tip address, drawn as the screen draws it. */
    @Test fun codeReadsBackAsTheTipAddress() {
        val modules = qrModules(COFFEE_URL)
        val n = modules.size
        val quiet = 2
        val cell = 7   // smaller than the Kompakt draws it
        val side = (n + 2 * quiet) * cell
        val pixels = IntArray(side * side) { i ->
            val x = (i % side) / cell - quiet
            val y = (i / side) / cell - quiet
            if (x in 0 until n && y in 0 until n && modules[y][x]) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        }
        val result = QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(side, side, pixels))))
        assertEquals(COFFEE_URL, result.text)
    }

    /** Small enough that each module stays several pixels wide on the 480 px screen. */
    @Test fun codeIsSmall() {
        assertTrue("size ${qrModules(COFFEE_URL).size}", qrModules(COFFEE_URL).size <= 29)
    }

    /** The site's one tip address, never the tip service's own, so it can change in one place. */
    @Test fun linksTheSitesAddress() {
        assertEquals("https://www.slowpixels.com/coffee", COFFEE_URL)
    }
}
