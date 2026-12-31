package com.guilherme.thoth.core

import java.text.Normalizer

/** What a page says about where it goes: its ficha number and whether it is the back (verso). */
data class FichaTag(val number: Int, val back: Boolean)

/**
 * Puts the pages of a matrícula in order by the ficha numbers printed on them ("FICHA 000002", "VERSO FICHA 11").
 * Pages with no number (a back without a header) stay right after the page they follow now.
 */
object Order {

    fun fold(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").uppercase()

    /** Reads the ficha number from the text the reader found on a page. Null if none. */
    fun tag(text: String): FichaTag? {
        val t = fold(text)
        // "VERSO FICHA 11", "VERSO DA FICHA 6"
        Regex("VERSO\\s+(?:DA\\s+)?FICHA\\s*N?[O°º.]?\\s*([0-9OUD]{1,7})").find(t)?.let { m -> num(m.groupValues[1])?.let { return FichaTag(it, true) } }
        // "FICHA 000002" (typewriter zeros are often read as O, U or D), "FICHA 006"
        Regex("FI[CG]HA\\s*N?[O°º.]?\\s*([0-9OUD]{1,7})").findAll(t).forEach { m -> num(m.groupValues[1])?.let { return FichaTag(it, false) } }
        // modern pages: "... - FICHA 007" in the title line
        return null
    }

    private fun num(s: String): Int? {
        val d = s.replace('O', '0').replace('U', '0').replace('D', '0')
        if (d.none { it in '1'..'9' }) return null
        return d.toIntOrNull()?.takeIf { it in 1..9999 }
    }

    /**
     * New order (indices into the current list), or null when the current order is already right
     * or there are too few numbered pages to be sure.
     */
    fun suggest(tags: List<FichaTag?>): List<Int>? {
        if (tags.count { it != null } < 2) return null
        // each page inherits the tag of the closest numbered page before it (a back without header follows its front)
        var last: FichaTag? = null
        var sub = 0
        val keys = tags.mapIndexed { i, t ->
            if (t != null) { last = t; sub = 0 } else sub++
            val base = last ?: FichaTag(0, false)
            Triple(base.number, if (t == null) (if (base.back) 1 else 0) else (if (t.back) 1 else 0), sub) to i
        }
        val sorted = keys.sortedWith(compareBy({ it.first.first }, { it.first.second }, { it.first.third }, { it.second })).map { it.second }
        return if (sorted == tags.indices.toList()) null else sorted
    }
}
