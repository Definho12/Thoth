package com.guilherme.thoth.core

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Four corners of the page, in fractions (0..1) of the photo: top-left, top-right, bottom-right, bottom-left. */
data class Quad(val pts: List<Float>) {
    init { require(pts.size == 8) }
    fun x(i: Int) = pts[i * 2]
    fun y(i: Int) = pts[i * 2 + 1]
    companion object {
        val FULL = Quad(listOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f))
    }
}

/**
 * Finds the sheet of paper in a photo and straightens it.
 * Paper is the big bright area; its edges are fitted with straight lines so the corners land on the real corners.
 */
object Detect {

    /** Works on any size; internally uses a ~600 px copy. Returns null when no clear page is found. */
    fun page(src: Img): Quad? {
        val s = 600f / max(src.w, src.h)
        val w = max(8, (src.w * min(1f, s)).toInt()); val h = max(8, (src.h * min(1f, s)).toInt())
        val g = Ink.box(Ink.downArea(src.luma(), src.w, src.h, w, h), w, h, 1)
        // paper = brighter than an automatic cut (Otsu) — and not just a tiny spot
        val cut = otsu(g)
        val mask = BooleanArray(w * h) { g[it] > cut }
        // close small gaps (text lines inside the page) and drop specks
        val m = open(close(mask, w, h, 4), w, h, 3)
        // biggest bright blob
        val lab = IntArray(w * h) { -1 }
        var best = -1; var bestSize = 0
        val stack = IntArray(w * h)
        var id = 0
        for (i in 0 until w * h) {
            if (!m[i] || lab[i] >= 0) continue
            var sp = 0; stack[sp++] = i; lab[i] = id; var size = 0
            while (sp > 0) {
                val p = stack[--sp]; size++
                val px = p % w; val py = p / w
                if (px > 0 && m[p - 1] && lab[p - 1] < 0) { lab[p - 1] = id; stack[sp++] = p - 1 }
                if (px < w - 1 && m[p + 1] && lab[p + 1] < 0) { lab[p + 1] = id; stack[sp++] = p + 1 }
                if (py > 0 && m[p - w] && lab[p - w] < 0) { lab[p - w] = id; stack[sp++] = p - w }
                if (py < h - 1 && m[p + w] && lab[p + w] < 0) { lab[p + w] = id; stack[sp++] = p + w }
            }
            if (size > bestSize) { bestSize = size; best = id }
            id++
        }
        if (best < 0 || bestSize < w * h * 0.12) return null

        // outline of the blob: left/right end of each row, top/bottom end of each column
        val left = IntArray(h) { -1 }; val right = IntArray(h) { -1 }
        val top = IntArray(w) { -1 }; val bottom = IntArray(w) { -1 }
        for (y in 0 until h) for (x in 0 until w) if (lab[y * w + x] == best) {
            if (left[y] < 0) left[y] = x; right[y] = x
            if (top[x] < 0) top[x] = y; bottom[x] = y
        }
        // first guess for the corners: the outline points furthest in each diagonal direction
        val outline = mutableListOf<Pair<Int, Int>>()
        for (y in 0 until h) if (left[y] >= 0) { outline += left[y] to y; outline += right[y] to y }
        val tl = outline.minByOrNull { it.first + it.second }!!
        val br = outline.maxByOrNull { it.first + it.second }!!
        val tr = outline.maxByOrNull { it.first - it.second }!!
        val bl = outline.minByOrNull { it.first - it.second }!!

        // refine: fit a straight line to each side, away from the corners
        fun sidePts(a: Pair<Int, Int>, b: Pair<Int, Int>, horizontal: Boolean, useMin: Boolean): List<Pair<Double, Double>> {
            val out = mutableListOf<Pair<Double, Double>>()
            if (horizontal) {
                val x0 = min(a.first, b.first); val x1 = max(a.first, b.first); val trim = (x1 - x0) / 8
                for (x in x0 + trim..x1 - trim) { val v = if (useMin) top[x] else bottom[x]; if (v >= 0) out += x.toDouble() to v.toDouble() }
            } else {
                val y0 = min(a.second, b.second); val y1 = max(a.second, b.second); val trim = (y1 - y0) / 8
                for (y in y0 + trim..y1 - trim) { val v = if (useMin) left[y] else right[y]; if (v >= 0) out += v.toDouble() to y.toDouble() }
            }
            return out
        }
        val lines = listOf(
            fitLine(sidePts(tl, tr, true, true), true),
            fitLine(sidePts(tr, br, false, false), false),
            fitLine(sidePts(bl, br, true, false), true),
            fitLine(sidePts(tl, bl, false, true), false),
        )
        val guess = listOf(tl, tr, br, bl).map { it.first.toDouble() to it.second.toDouble() }
        val corners = if (lines.any { it == null }) guess else {
            val c = listOf(cross(lines[3]!!, lines[0]!!), cross(lines[0]!!, lines[1]!!), cross(lines[1]!!, lines[2]!!), cross(lines[2]!!, lines[3]!!))
            // a fitted corner far from the first guess means the side was not straight: keep the guess there
            c.mapIndexed { i, p -> if (p == null || hypot(p.first - guess[i].first, p.second - guess[i].second) > max(w, h) * 0.08) guess[i] else p }
        }
        val q = Quad(corners.flatMap { (x, y) -> listOf((x / (w - 1)).toFloat().coerceIn(0f, 1f), (y / (h - 1)).toFloat().coerceIn(0f, 1f)) })
        return if (convex(q) && area(q) > 0.12f) q else null
    }

    /** Is the quad almost the whole photo? Then there is nothing to cut. */
    fun isWhole(q: Quad) = area(q) > 0.97f

    fun area(q: Quad): Float {
        var a = 0f
        for (i in 0..3) { val j = (i + 1) % 4; a += q.x(i) * q.y(j) - q.x(j) * q.y(i) }
        return abs(a) / 2
    }

    fun convex(q: Quad): Boolean {
        var sign = 0
        for (i in 0..3) {
            val a = i; val b = (i + 1) % 4; val c = (i + 2) % 4
            val z = (q.x(b) - q.x(a)) * (q.y(c) - q.y(b)) - (q.y(b) - q.y(a)) * (q.x(c) - q.x(b))
            val s = if (z > 0) 1 else if (z < 0) -1 else 0
            if (s == 0) return false
            if (sign == 0) sign = s else if (s != sign) return false
        }
        return true
    }

    // ------------------------------------------------------------------ straighten

    /** Output size (in pixels of a photo w×h) that keeps the page's real proportions. */
    fun outSize(q: Quad, w: Int, h: Int): Pair<Int, Int> {
        fun d(i: Int, j: Int) = hypot(((q.x(i) - q.x(j)) * w).toDouble(), ((q.y(i) - q.y(j)) * h).toDouble())
        val ow = max(d(0, 1), d(3, 2)); val oh = max(d(0, 3), d(1, 2))
        return max(16, ow.roundToInt()) to max(16, oh.roundToInt())
    }

    /** Cuts out the page and makes it rectangular (perspective correction), straight on the photo's pixels. */
    fun warpArgb(px: IntArray, w: Int, h: Int, q: Quad, maxSide: Int = Int.MAX_VALUE): Triple<IntArray, Int, Int> {
        var (ow, oh) = outSize(q, w, h)
        val s = min(1.0, maxSide.toDouble() / max(ow, oh))
        ow = max(16, (ow * s).roundToInt()); oh = max(16, (oh * s).roundToInt())
        // homography from the output rectangle to the quad in the photo
        val hm = homography(
            doubleArrayOf(0.0, 0.0, ow - 1.0, 0.0, ow - 1.0, oh - 1.0, 0.0, oh - 1.0),
            DoubleArray(8) { i -> q.pts[i].toDouble() * (if (i % 2 == 0) w - 1 else h - 1) },
        ) ?: return Triple(px, w, h)
        val out = IntArray(ow * oh)
        for (y in 0 until oh) for (x in 0 until ow) {
            val d = hm[6] * x + hm[7] * y + 1.0
            val sx = (hm[0] * x + hm[1] * y + hm[2]) / d
            val sy = (hm[3] * x + hm[4] * y + hm[5]) / d
            out[y * ow + x] = sample(px, w, h, sx, sy)
        }
        return Triple(out, ow, oh)
    }

    private fun sample(px: IntArray, w: Int, h: Int, x: Double, y: Double): Int {
        val cx = x.coerceIn(0.0, w - 1.001); val cy = y.coerceIn(0.0, h - 1.001)
        val x0 = cx.toInt(); val y0 = cy.toInt()
        val fx = ((cx - x0) * 256).toInt(); val fy = ((cy - y0) * 256).toInt()
        val a = px[y0 * w + x0]; val b = px[y0 * w + x0 + 1]; val c = px[(y0 + 1) * w + x0]; val d = px[(y0 + 1) * w + x0 + 1]
        fun ch(s: Int): Int {
            val top = ((a shr s) and 255) * (256 - fx) + ((b shr s) and 255) * fx
            val bot = ((c shr s) and 255) * (256 - fx) + ((d shr s) and 255) * fx
            return (top * (256 - fy) + bot * fy) shr 16
        }
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** 3×3 homography (h33 = 1) mapping src points to dst points (4 pairs). */
    fun homography(src: DoubleArray, dst: DoubleArray): DoubleArray? {
        val a = Array(8) { DoubleArray(9) }
        for (i in 0..3) {
            val x = src[i * 2]; val y = src[i * 2 + 1]; val u = dst[i * 2]; val v = dst[i * 2 + 1]
            a[i * 2] = doubleArrayOf(x, y, 1.0, 0.0, 0.0, 0.0, -u * x, -u * y, u)
            a[i * 2 + 1] = doubleArrayOf(0.0, 0.0, 0.0, x, y, 1.0, -v * x, -v * y, v)
        }
        for (col in 0 until 8) {
            var piv = col
            for (r in col + 1 until 8) if (abs(a[r][col]) > abs(a[piv][col])) piv = r
            if (abs(a[piv][col]) < 1e-12) return null
            val t = a[col]; a[col] = a[piv]; a[piv] = t
            for (r in 0 until 8) if (r != col) {
                val f = a[r][col] / a[col][col]
                for (k in col..8) a[r][k] -= f * a[col][k]
            }
        }
        return DoubleArray(8) { a[it][8] / a[it][it] }
    }

    // ------------------------------------------------------------------ helpers

    /** Line a·x + b·y = c fitted to points, robust to a few stray ones. */
    private fun fitLine(p: List<Pair<Double, Double>>, horizontal: Boolean): Triple<Double, Double, Double>? {
        if (p.size < 10) return null
        var pts = p
        repeat(3) {
            // horizontal side: y = m·x + k ; vertical side: x = m·y + k
            val n = pts.size.toDouble()
            val us = pts.map { if (horizontal) it.first else it.second }; val vs = pts.map { if (horizontal) it.second else it.first }
            val mu = us.sum() / n; val mv = vs.sum() / n
            var sxx = 0.0; var sxy = 0.0
            for (i in pts.indices) { sxx += (us[i] - mu) * (us[i] - mu); sxy += (us[i] - mu) * (vs[i] - mv) }
            if (sxx < 1e-9) return null
            val m = sxy / sxx; val k = mv - m * mu
            val res = pts.map { val u = if (horizontal) it.first else it.second; val v = if (horizontal) it.second else it.first; abs(v - (m * u + k)) }
            val lim = max(2.0, res.sorted()[res.size * 3 / 4] * 2)
            val kept = pts.filterIndexed { i, _ -> res[i] <= lim }
            if (kept.size == pts.size || kept.size < 10) {
                return if (horizontal) Triple(-m, 1.0, k) else Triple(1.0, -m, k)
            }
            pts = kept
        }
        return null
    }

    private fun cross(l1: Triple<Double, Double, Double>, l2: Triple<Double, Double, Double>): Pair<Double, Double>? {
        val det = l1.first * l2.second - l2.first * l1.second
        if (abs(det) < 1e-9) return null
        return ((l1.third * l2.second - l2.third * l1.second) / det) to ((l1.first * l2.third - l2.first * l1.third) / det)
    }

    fun otsu(v: FloatArray): Float {
        val hist = IntArray(256)
        for (x in v) hist[(x.coerceIn(0f, 1f) * 255).toInt()]++
        val total = v.size.toDouble()
        var sum = 0.0; for (i in 0..255) sum += i * hist[i].toDouble()
        var sumB = 0.0; var wB = 0.0; var best = 0.0; var cut = 128
        for (t in 0..255) {
            wB += hist[t]; if (wB == 0.0) continue
            val wF = total - wB; if (wF == 0.0) break
            sumB += t * hist[t].toDouble()
            val mB = sumB / wB; val mF = (sum - sumB) / wF
            val between = wB * wF * (mB - mF) * (mB - mF)
            if (between > best) { best = between; cut = t }
        }
        return cut / 255f
    }

    private fun dilate(m: BooleanArray, w: Int, h: Int, r: Int, value: Boolean): BooleanArray {
        // separable: a pixel becomes `value` if any neighbour within r is `value`
        val t = BooleanArray(m.size); val out = BooleanArray(m.size)
        for (y in 0 until h) {
            var last = -1_000_000
            for (x in 0 until w) { if (m[y * w + x] == value) last = x; t[y * w + x] = x - last <= r }
            last = 1_000_000
            for (x in w - 1 downTo 0) { if (m[y * w + x] == value) last = x; if (last - x <= r) t[y * w + x] = true }
        }
        for (x in 0 until w) {
            var last = -1_000_000
            for (y in 0 until h) { if (t[y * w + x]) last = y; out[y * w + x] = y - last <= r }
            last = 1_000_000
            for (y in h - 1 downTo 0) { if (t[y * w + x]) last = y; if (last - y <= r) out[y * w + x] = true }
        }
        return if (value) out else BooleanArray(m.size) { !out[it] }
    }

    private fun close(m: BooleanArray, w: Int, h: Int, r: Int) = dilate(dilate(m, w, h, r, true), w, h, r, false)
    private fun open(m: BooleanArray, w: Int, h: Int, r: Int) = dilate(dilate(m, w, h, r, false), w, h, r, true)

    @Suppress("unused") private fun dist(a: Pair<Double, Double>, b: Pair<Double, Double>) = sqrt((a.first - b.first) * (a.first - b.first) + (a.second - b.second) * (a.second - b.second))
}
