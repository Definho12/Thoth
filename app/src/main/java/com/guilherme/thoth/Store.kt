package com.guilherme.thoth

import android.content.Context
import android.net.Uri
import com.guilherme.thoth.core.Quad
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** How the pages look in the document and in the PDF. */
enum class Look(val label: String) { TINTA("Recuperar tinta"), ORIGINAL("Original"), PB("Preto e branco") }

/** crop = the page's corners in the photo (null = use the whole photo). */
data class Page(val file: String, val rotation: Int = 0, val crop: Quad? = null) {
    /** Changes whenever what the page shows changes (used to name saved measurements). */
    val key get() = "${file}_${rotation}_${crop?.pts?.joinToString(",") { "%.3f".format(java.util.Locale.US, it) }.hashCode()}"
}

data class Scan(
    val id: String,
    val name: String,
    val created: Long,
    val pages: List<Page>,
    val look: Look = Look.TINTA,
    val flatten: Boolean = true,
)

/**
 * Documents live inside the app (files/scans/<id>/). Each page is the app's own copy of the photo,
 * so the user's gallery is never changed. PDFs are saved in Downloads/Thoth and never deleted by the app.
 */
class Store(private val ctx: Context) {
    private val root = File(ctx.filesDir, "scans").apply { mkdirs() }

    fun dir(id: String) = File(root, id)
    fun pageFile(s: Scan, p: Page) = File(dir(s.id), p.file)

    fun all(): List<Scan> = root.listFiles().orEmpty()
        .mapNotNull { runCatching { read(File(it, "scan.json")) }.getOrNull() }
        .sortedByDescending { it.created }

    fun nextName(): String {
        val used = all().map { it.name }.toSet()
        var n = 1
        while ("Matrícula $n" in used) n++
        return "Matrícula $n"
    }

    fun create(name: String): Scan {
        val s = Scan(UUID.randomUUID().toString().take(8), name, System.currentTimeMillis(), emptyList())
        dir(s.id).mkdirs(); save(s); return s
    }

    /** Copies pictures into the document as new pages (the user's originals are only read). */
    fun copyIn(s: Scan, uris: List<Uri>): List<Page> = uris.mapNotNull { uri ->
        val name = "p_" + UUID.randomUUID().toString().take(8) + ".jpg"
        runCatching {
            ctx.contentResolver.openInputStream(uri)!!.use { inp -> File(dir(s.id), name).outputStream().use { inp.copyTo(it) } }
            Page(name)
        }.getOrNull()
    }

    /** Removes pages from the document (only the app's own copies). */
    fun dropFiles(s: Scan, pages: List<Page>) {
        for (p in pages) {
            File(dir(s.id), p.file).delete()
            dir(s.id).listFiles()?.filter { it.name.contains(p.file) && it.name != p.file }?.forEach { it.delete() }
        }
    }

    /** Deletes whole documents (only the app's own copies; saved PDFs stay). */
    fun delete(ids: Collection<String>) { ids.forEach { dir(it).deleteRecursively() } }

    fun save(s: Scan) {
        val o = JSONObject()
            .put("id", s.id).put("name", s.name).put("created", s.created)
            .put("look", s.look.name).put("flatten", s.flatten)
            .put("pages", JSONArray().apply {
                s.pages.forEach { p ->
                    val po = JSONObject().put("file", p.file).put("rot", p.rotation)
                    p.crop?.let { c -> po.put("crop", JSONArray(c.pts.map { it.toDouble() })) }
                    put(po)
                }
            })
        val f = File(dir(s.id), "scan.json"); val tmp = File(dir(s.id), "scan.json.tmp")
        tmp.writeText(o.toString()); tmp.renameTo(f)
    }

    private fun read(f: File): Scan {
        val o = JSONObject(f.readText())
        val pa = o.getJSONArray("pages")
        // documents from versions before 1.0 kept a "method"
        val look = runCatching { Look.valueOf(o.getString("look")) }.getOrElse {
            when (o.optString("method")) { "ORIGINAL" -> Look.ORIGINAL; "COMBINADO", "CANAL" -> Look.PB; else -> Look.TINTA }
        }
        return Scan(
            o.getString("id"), o.getString("name"), o.getLong("created"),
            List(pa.length()) {
                val p = pa.getJSONObject(it)
                val c = p.optJSONArray("crop")
                Page(p.getString("file"), p.optInt("rot", 0), c?.let { a -> Quad(List(8) { i -> a.getDouble(i).toFloat() }) })
            },
            look, o.optBoolean("flatten", true),
        )
    }
}
