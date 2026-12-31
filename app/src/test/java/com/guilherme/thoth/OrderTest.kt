package com.guilherme.thoth

import com.guilherme.thoth.core.FichaTag
import com.guilherme.thoth.core.Order
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OrderTest {
    @Test fun readsFichaNumbers() {
        assertEquals(FichaTag(2, false), Order.tag("REGISTRO DE IMÓVEIS  FICHA\n000002 nº 322"))
        assertEquals(FichaTag(2, false), Order.tag("FICHA 0OOUU2"))
        assertEquals(FichaTag(6, false), Order.tag("MATRÍCULA Nº 136, Fls.322 - DATA: 26/04/2019 - FICHA 006"))
        assertEquals(FichaTag(11, true), Order.tag("VERSO FICHA 11\nde 2020. Eu, Tamires"))
        assertNull(Order.tag("Proprietários: José Inácio de Souza"))
    }

    /** The Matrícula 136 case: fichas 2, 3 and 4 had ended up after the 2020 pages. */
    @Test fun putsFichasInOrder() {
        val t = listOf(
            FichaTag(1, false), null,                    // ficha 1 + its back (no header)
            FichaTag(5, false), null,                    // ficha 5 + back
            FichaTag(6, false), FichaTag(6, true),       // modern ficha 6 + "VERSO FICHA 6"
            FichaTag(2, false), null,
            FichaTag(3, false), null,
            FichaTag(4, false), null,
        )
        assertEquals(listOf(0, 1, 6, 7, 8, 9, 10, 11, 2, 3, 4, 5), Order.suggest(t))
    }

    @Test fun alreadyRightGivesNothing() {
        assertNull(Order.suggest(listOf(FichaTag(1, false), null, FichaTag(2, false), FichaTag(2, true))))
        assertNull(Order.suggest(listOf(null, FichaTag(3, false), null)))
    }
}
