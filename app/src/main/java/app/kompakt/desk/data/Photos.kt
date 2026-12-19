package app.kompakt.desk.data

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.os.Build
import android.provider.MediaStore
import app.kompakt.desk.R
import kotlin.math.max
import kotlin.math.min

/** A folder of photos on the phone (Android's "bucket"): Camera, Download, Screenshots… */
data class Folder(val id: String, val name: String, val count: Int)

/** One photo chosen for now, by its place in the phone's photo library. */
data class Pick(val id: Long, val orientation: Int)

/**
 * Photos for the Photo screen: read from the phone's shared photos (Camera's Locked album is never there), turned to
 * pure black and white dots on the phone, so the panel shows them as they are and never re-dithers them.
 */
object Photos {
    val permission: String get() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE

    fun allowed(context: Context) = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    /** Every folder with photos in it, the biggest first. */
    fun folders(context: Context): List<Folder> = if (!allowed(context)) emptyList() else runCatching {
        val counts = LinkedHashMap<String, Pair<String, Int>>()
        val unnamed = context.getString(R.string.photo_folder_unnamed)
        context.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Images.Media.BUCKET_ID, MediaStore.Images.Media.BUCKET_DISPLAY_NAME), null, null, null)?.use { c ->
            while (c.moveToNext()) {
                val id = c.getString(0) ?: continue
                val name = c.getString(1) ?: unnamed
                counts[id] = name to ((counts[id]?.second ?: 0) + 1)
            }
        }
        counts.map { (id, v) -> Folder(id, v.first, v.second) }.sortedByDescending { it.count }
    }.getOrDefault(emptyList())

    /** How many photos [folder] has ("" = every photo). */
    fun count(context: Context, folder: String): Int = ids(context, folder).size

    private fun ids(context: Context, folder: String): List<Pick> = if (!allowed(context)) emptyList() else runCatching {
        val sel = if (folder.isEmpty()) null else "${MediaStore.Images.Media.BUCKET_ID}=?"
        val args = if (folder.isEmpty()) null else arrayOf(folder)
        context.contentResolver.query(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.Images.Media._ID, MediaStore.Images.Media.ORIENTATION), sel, args, "${MediaStore.Images.Media._ID} ASC")?.use { c ->
            buildList { while (c.moveToNext()) add(Pick(c.getLong(0), c.getInt(1))) }
        }.orEmpty()
    }.getOrDefault(emptyList())

    /**
     * The photo for the [every]-minute stretch that [now] falls in. The folder is gone through in a shuffled order that
     * stays the same, so every photo comes round before any comes again.
     */
    fun pick(context: Context, folder: String, every: Int, now: Long): Pick? {
        val all = ids(context, folder)
        if (all.isEmpty()) return null
        val order = all.sortedBy { mix(it.id) }
        val slot = now / (max(1, every) * 60_000L)
        return order[Math.floorMod(slot, order.size.toLong()).toInt()]
    }

    private fun mix(x: Long): Long {
        var z = x + -0x61c8864680b583ebL
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    /** [p] as a [w] × [h] picture of black and white dots: filling it ([fill], the edges cropped) or whole on white. */
    fun load(context: Context, p: Pick, w: Int, h: Int, fill: Boolean): Bitmap? = runCatching {
        val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, p.id)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val turned = p.orientation % 180 != 0
        val sw = if (turned) bounds.outHeight else bounds.outWidth
        val sh = if (turned) bounds.outWidth else bounds.outHeight
        val scale = if (fill) max(w.toFloat() / sw, h.toFloat() / sh) else min(w.toFloat() / sw, h.toFloat() / sh)
        // Decode at the smallest size that still has a pixel for every pixel drawn.
        var sample = 1
        while (sample * 2 * scale <= 1f && sample < 64) sample *= 2
        val src = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 })
        } ?: return null
        fit(src, p.orientation, w, h, fill).also { src.recycle() }
    }.getOrNull()
}

/** [src] turned as the camera recorded ([orientation]), scaled to fill (or fit in) [w] × [h], and dotted. */
fun fit(src: Bitmap, orientation: Int, w: Int, h: Int, fill: Boolean): Bitmap {
    val turned = orientation % 180 != 0
    val sw = if (turned) src.height else src.width
    val sh = if (turned) src.width else src.height
    val k = if (fill) max(w.toFloat() / sw, h.toFloat() / sh) else min(w.toFloat() / sw, h.toFloat() / sh)
    val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(out)
    c.drawColor(Color.WHITE)
    val m = Matrix()
    m.postTranslate(-src.width / 2f, -src.height / 2f)
    m.postRotate(orientation.toFloat())
    m.postScale(k, k)
    m.postTranslate(w / 2f, h / 2f)
    c.drawBitmap(src, m, Paint(Paint.FILTER_BITMAP_FLAG))
    Dither.atkinson(out, keepWhite = !fill)
    return out
}

/** Turns a picture into pure black and white dots. */
object Dither {
    /**
     * Atkinson's dither (the early Macintosh's): it spreads three quarters of each dot's error, so light parts stay
     * clean and dark parts stay dark on the panel. The picture is first stretched to use the whole range, a little
     * lighter in the middle, as E Ink prints dark. [keepWhite] leaves pure white margins untouched.
     */
    fun atkinson(b: Bitmap, keepWhite: Boolean = false) {
        val w = b.width
        val h = b.height
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        val lum = FloatArray(w * h)
        val hist = IntArray(256)
        for (i in px.indices) {
            val c = px[i]
            val l = (0.299f * (c shr 16 and 255) + 0.587f * (c shr 8 and 255) + 0.114f * (c and 255))
            lum[i] = l
            if (!keepWhite || c != -1) hist[l.toInt().coerceIn(0, 255)]++
        }
        val total = hist.sum().coerceAtLeast(1)
        fun cut(share: Double): Int { var n = 0; for (v in 0..255) { n += hist[v]; if (n >= total * share) return v }; return 255 }
        val lo = cut(0.01).toFloat()
        val hi = max(cut(0.99).toFloat(), lo + 32)
        for (i in lum.indices) {
            if (keepWhite && px[i] == -1) { lum[i] = 255f; continue }
            val s = ((lum[i] - lo) / (hi - lo)).coerceIn(0f, 1f)
            lum[i] = (Math.pow(s.toDouble(), 0.85) * 255).toFloat()
        }
        for (y in 0 until h) for (x in 0 until w) {
            val i = y * w + x
            val old = lum[i]
            val new = if (old < 128) 0f else 255f
            px[i] = if (new == 0f) Color.BLACK else Color.WHITE
            val err = (old - new) / 8
            if (x + 1 < w) lum[i + 1] += err
            if (x + 2 < w) lum[i + 2] += err
            if (y + 1 < h) {
                if (x > 0) lum[i + w - 1] += err
                lum[i + w] += err
                if (x + 1 < w) lum[i + w + 1] += err
            }
            if (y + 2 < h) lum[i + 2 * w] += err
        }
        b.setPixels(px, 0, w, 0, 0, w, h)
    }
}
