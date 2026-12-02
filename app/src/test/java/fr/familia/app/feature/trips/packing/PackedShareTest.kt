package fr.familia.app.feature.trips.packing

import org.junit.Assert.assertEquals
import org.junit.Test

/** The bar of « Ma valise » (vague 2 A): the part already in the bag. */
class PackedShareTest {
    @Test fun nothingPacked() = assertEquals(0f, packedShare(6, 6), 0.001f)

    @Test fun twoOfSix() = assertEquals(2f / 6, packedShare(6, 4), 0.001f)

    @Test fun allPacked() = assertEquals(1f, packedShare(6, 0), 0.001f)

    @Test fun anEmptyBagIsEmpty() = assertEquals(0f, packedShare(0, 0), 0.001f)

    @Test fun neverOutOfTheBar() = assertEquals(0f, packedShare(3, 5), 0.001f)
}
