package fr.familia.app.feature.tales

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class TaleDayLabelTest {

    @Test
    fun `the day of the reveal is never cut across two lines`() {
        // « dim. 27 / déc. » in the bookmark tile (audit design 21/12): the spaces are unbreakable.
        assertEquals("dim.\u00A027\u00A0déc.", taleDayLabel(Instant.parse("2026-12-27T09:00:00Z")))
    }
}
