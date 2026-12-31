package com.guilherme.thoth

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.LruCache
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.guilherme.thoth.core.Detect
import com.guilherme.thoth.core.FichaTag
import com.guilherme.thoth.core.Flatten
import com.guilherme.thoth.core.Img
import com.guilherme.thoth.core.Ink
import com.guilherme.thoth.core.Method
import com.guilherme.thoth.core.Order
import com.guilherme.thoth.core.Pdf
import com.guilherme.thoth.core.PdfPage
import com.guilherme.thoth.core.Quad
import com.guilherme.thoth.core.Settings
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

/** Everything about turning a photo into a page. Results are always new files; nothing of the user's is changed. */
object Photos {
    const val PREVIEW = 1600
    const val THUMB = 360

    // ---------------------------------------------------------------- loading

    /** The photo as taken (only turned), at most maxSide pixels on the long side. */
    fun load(file: File, rotation: Int, maxSide: Int): Bitmap {
        val bmp = ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { dec, info, _ ->
            dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val w = info.size.width; val h = info.size.height
            // load a bit bigger than needed: the crop throws part of it away
            val s = (maxSide * 1.3f) / max(w, h)
            if (s < 1f) dec.setTargetSize(max(1, (w * s).toInt()), max(1, (h * s).toInt()))
        }
        val argb = if (bmp.config == Bitmap.Config.ARGB_8888) bmp else bmp.copy(Bitmap.Config.ARGB_8888, false)
        if (rotation % 360 == 0) return argb
        val m = Matrix().apply { postRotate(rotation.toFloat()) }
        return Bitmap.createBitmap(argb, 0, 0, argb.width, argb.height, m, true)
    }

    /** The page: cut out and squared (if it has a crop) and straightened (if that is on). */
    fun page(store: Store, scan: Scan, p: Page, maxSide: Int): Bitmap {
        var b = cropped(store, scan, p, maxSide)
        if (scan.flatten) bend(store, scan, p)?.let { b = straighten(b, it) }
        return b
    }

    private fun cropped(store: Store, scan: Scan, p: Page, maxSide: Int): Bitmap {
        val raw = load(store.pageFile(scan, p), p.rotation, maxSide)
        val q = p.crop
        if (q == null || Detect.isWhole(q)) return scaled(raw, maxSide)
        val px = IntArray(raw.width * raw.height); raw.getPixels(px, 0, raw.width, 0, 0, raw.width, raw.height)
        val (o, w, h) = Detect.warpArgb(px, raw.width, raw.height, q, maxSide)
        return Bitmap.createBitmap(o, w, h, Bitmap.Config.ARGB_8888)
    }

    /** Finds the sheet in the photo (used when photos come from the gallery). Null: no clear sheet. */
    fun findPage(store: Store, scan: Scan, p: Page): Quad? = runCatching {
        Detect.page(toImg(load(store.pageFile(scan, p), p.rotation, 900)))?.takeUnless { Detect.isWhole(it) }
    }.getOrNull()

    fun straighten(b: Bitmap, m: Flatten.Model): Bitmap {
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return Bitmap.createBitmap(Flatten.applyArgb(px, b.width, b.height, m), b.width, b.height, Bitmap.Config.ARGB_8888)
    }

    /** How bent the page is (measured once, kept next to the page). Null = leave it as it is. */
    fun bend(store: Store, scan: Scan, p: Page): Flatten.Model? {
        val f = File(store.dir(scan.id), "flat_${p.key}.json")
        runCatching {
            if (f.exists()) {
                val c = JSONObject(f.readText()).optJSONArray("m") ?: return null
                return Flatten.Model.fromList(List(c.length()) { c.getDouble(it) })
            }
        }
        val found = runCatching { Flatten.measure(toImg(cropped(store, scan, p, 1400))) }.getOrElse { Flatten.Found(null, 0, 0.0, "erro") }
        runCatching {
            val o = JSONObject().put("why", found.why)
            found.model?.let { o.put("m", JSONArray(it.toList())) }
            f.writeText(o.toString())
        }
        return found.model
    }

    // ---------------------------------------------------------------- look

    fun render(b: Bitmap, look: Look): Bitmap = when (look) {
        Look.ORIGINAL -> b
        Look.TINTA -> toBitmap(Ink.cleanStains(Ink.process(toImg(b), Method.FUNDO, Settings.defaultFor(Method.FUNDO)).img))
        Look.PB -> toBitmap(Ink.process(toImg(b), Method.COMBINADO, Settings.defaultFor(Method.COMBINADO)).img)
    }

    private val cache = object : LruCache<String, Bitmap>(64 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    /** Finished page (cut, straightened, with its look), kept in memory while the app is open. */
    fun shown(store: Store, scan: Scan, p: Page, side: Int, look: Look = scan.look): Bitmap {
        val k = "${scan.id}/${p.key}/${scan.flatten}/$look/$side"
        cache.get(k)?.let { return it }
        return render(page(store, scan, p, side), look).also { cache.put(k, it) }
    }

    fun toImg(b: Bitmap): Img {
        val p = IntArray(b.width * b.height)
        b.getPixels(p, 0, b.width, 0, 0, b.width, b.height)
        return Img.fromArgb(p, b.width, b.height)
    }

    fun toBitmap(img: Img): Bitmap = Bitmap.createBitmap(img.toArgb(), img.w, img.h, Bitmap.Config.ARGB_8888)

    fun scaled(b: Bitmap, maxSide: Int): Bitmap {
        val s = maxSide.toFloat() / max(b.width, b.height)
        if (s >= 1f) return b
        return Bitmap.createScaledBitmap(b, max(1, (b.width * s).toInt()), max(1, (b.height * s).toInt()), true)
    }

    // ---------------------------------------------------------------- ficha numbers (for the order)

    private val reader by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    /** Reads "FICHA 000002" / "VERSO FICHA 6" on the page (once; kept next to the page). Off the main thread. */
    fun ficha(store: Store, scan: Scan, p: Page): FichaTag? {
        val f = File(store.dir(scan.id), "ficha_${p.key}.txt")
        runCatching {
            if (f.exists()) {
                val t = f.readText().trim()
                if (t == "-") return null
                val (n, b) = t.split(","); return FichaTag(n.toInt(), b == "1")
            }
        }
        val tag = runCatching {
            val b = cropped(store, scan, p, 1800)
            // the number sits at the top; reading only the top third is faster and avoids numbers in the text
            val top = Bitmap.createBitmap(b, 0, 0, b.width, max(1, b.height / 3))
            Order.tag(Tasks.await(reader.process(InputImage.fromBitmap(top, 0))).text)
        }.getOrNull()
        runCatching { f.writeText(if (tag == null) "-" else "${tag.number},${if (tag.back) 1 else 0}") }
        return tag
    }

    // ---------------------------------------------------------------- PDF

    enum class Size(val label: String, val side: Int, val quality: Int) {
        NORMAL("Normal", 2000, 80), MAX("Máxima", 2800, 90)
    }

    /** Builds the PDF and saves it as a new file in Downloads/Thoth. */
    fun exportPdf(ctx: Context, store: Store, scan: Scan, look: Look, size: Size, progress: (Int) -> Unit): Uri {
        val pages = scan.pages.mapIndexed { i, p ->
            progress(i + 1)
            fun at(side: Int): PdfPage {
                val out = render(page(store, scan, p, side), look)
                val bytes = ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.JPEG, size.quality, it) }.toByteArray()
                return PdfPage(bytes, out.width, out.height)
            }
            try { at(size.side) } catch (e: OutOfMemoryError) { System.gc(); at(1600) }
        }
        return exportFile(ctx, safeName(scan.name) + ".pdf", "application/pdf") { Pdf.write(it, pages, scan.name, dpi = if (size == Size.MAX) 250f else 180f) }
    }

    /** Saves a new file in Downloads/Thoth (never overwrites: Android adds " (1)" if the name exists). */
    fun exportFile(ctx: Context, fileName: String, mime: String, write: (java.io.OutputStream) -> Unit): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mime)
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Thoth")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val r = ctx.contentResolver
        val uri = r.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("não consegui criar o arquivo")
        r.openOutputStream(uri)!!.use(write)
        values.clear(); values.put(MediaStore.Downloads.IS_PENDING, 0)
        r.update(uri, values, null, null)
        return uri
    }

    private fun safeName(s: String) = s.replace(Regex("[\\\\/:*?\"<>|]"), "-").trim().ifEmpty { "Documento" }
}
