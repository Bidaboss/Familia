package fr.familia.app.feature.trips.list

import org.junit.Assert.assertEquals
import org.junit.Test

/** The faces on the big card of a trip (07/12): up to 4, then « +n ». */
class HeroFacesTest {
    @Test
    fun `up to four faces, then the others counted`() {
        assertEquals(HeroFacesCount(0, 0), heroFaces(0))
        assertEquals(HeroFacesCount(3, 0), heroFaces(3))
        assertEquals(HeroFacesCount(4, 0), heroFaces(4))
        assertEquals(HeroFacesCount(4, 1), heroFaces(5))
        assertEquals(HeroFacesCount(4, 9), heroFaces(13))
    }
}
