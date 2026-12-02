package fr.familia.app.feature.trips.detail

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The bar ‹ › of the page of a destination (vague 2). */
class DestinationBarTest {
    private val stays = listOf("a", "b", "c")

    @Test fun theFirstHasNoneBefore() = assertEquals(BarPlace(null, 1, 3, "b"), barPlace(stays) { it == "a" })

    @Test fun theMiddleHasBoth() = assertEquals(BarPlace("a", 2, 3, "c"), barPlace(stays) { it == "b" })

    @Test fun theLastHasNoneAfter() = assertEquals(BarPlace("b", 3, 3, null), barPlace(stays) { it == "c" })

    @Test fun anUnknownStayHasNoBar() = assertNull(barPlace(stays) { it == "z" })
}
