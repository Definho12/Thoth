package com.guilherme.thoth

import com.guilherme.thoth.core.Detect
import com.guilherme.thoth.core.Img
import com.guilherme.thoth.core.Ink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetectTest {
    /** A light sheet in perspective on a dark table, with a few dark "text" lines on it. */
    private fun photo(): Pair<Img, List<Float>> {
        val w = 900; val h = 700
        val c = listOf(120f, 90f, 800f, 60f, 840f, 640f, 70f, 600f)
        fun inside(x: Float, y: Float): Boolean {
            for (i in 0..3) {
                val ax = c[i * 2]; val ay = c[i * 2 + 1]; val bx = c[(i + 1) % 4 * 2]; val by = c[(i + 1) % 4 * 2 + 1]
                if ((bx - ax) * (y - ay) - (by - ay) * (x - ax) < 0) return false
            }
            return true
        }
        val v = FloatArray(w * h) { i ->
            val x = (i % w).toFloat(); val y = (i / w).toFloat()
            if (!inside(x, y)) 0.25f + 0.05f * ((i / w) % 9) / 9f
            else if ((y.toInt() / 14) % 3 == 0 && x > 200 && x < 700 && y > 150 && y < 550) 0.2f else 0.92f
        }
        return Img.gray(v, w, h) to c.mapIndexed { i, p -> p / (if (i % 2 == 0) w - 1 else h - 1) }
    }

    @Test fun findsTheSheetCorners() {
        val (img, truth) = photo()
        val q = Detect.page(img)
        assertNotNull(q)
        println("achado: ${q!!.pts}")
        for (i in 0 until 8) assertEquals("canto $i", truth[i], q.pts[i], 0.015f)
    }

    @Test fun straightenedPageHasPageProportions() {
        val (img, _) = photo()
        val q = Detect.page(img)!!
        val (_, w, h) = Detect.warpArgb(img.toArgb(), img.w, img.h, q)
        assertTrue("largura $w e altura $h", w > h && w in 680..800 && h in 500..600)
    }

    @Test fun stainsGoInkStays() {
        // pixels: yellow stain, faded blue ink, red ink, green highlighter, black type, bright orange marker
        val r = floatArrayOf(0.93f, 0.55f, 0.80f, 0.62f, 0.15f, 0.98f)
        val g = floatArrayOf(0.86f, 0.62f, 0.30f, 0.90f, 0.15f, 0.62f)
        val b = floatArrayOf(0.70f, 0.88f, 0.32f, 0.55f, 0.16f, 0.30f)
        val out = Ink.cleanStains(Img(6, 1, r, g, b))
        assertTrue("mancha clareia", out.b[0] > 0.9f)
        for (i in 1..5) {
            assertEquals("cor $i fica", r[i], out.r[i], 0.03f)
            assertEquals("cor $i fica", b[i], out.b[i], 0.03f)
        }
    }
}
