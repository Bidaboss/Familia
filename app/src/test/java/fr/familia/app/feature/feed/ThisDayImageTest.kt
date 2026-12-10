package fr.familia.app.feature.feed

import org.junit.Assert.assertEquals
import org.junit.Test

class ThisDayImageTest {
    private val thumb = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Exemple.jpg/1280px-Exemple.jpg"

    @Test fun theServerWidthIsAskedFirstThenSmallerOnes() {
        assertEquals(thumb, thisDayImageAt(thumb, 0))
        assertEquals("https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Exemple.jpg/960px-Exemple.jpg", thisDayImageAt(thumb, 1))
        assertEquals("https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Exemple.jpg/500px-Exemple.jpg", thisDayImageAt(thumb, 2))
    }

    @Test fun anOriginalAddressIsLeftAlone() {
        val original = "https://upload.wikimedia.org/wikipedia/commons/a/ab/Exemple.jpg"
        assertEquals(original, thisDayImageAt(original, 1))
        assertEquals(null, thisDayImageAt(null, 0))
    }
}
