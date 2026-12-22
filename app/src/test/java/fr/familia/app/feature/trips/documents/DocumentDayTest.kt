package fr.familia.app.feature.trips.documents

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** « Ajouté par … · 2 déc. » on a document (vague 2 C). */
class DocumentDayTest {
    private val paris = ZoneId.of("Europe/Paris")

    @Test fun theDayInFrench() = assertEquals("2\u00A0déc.", documentDay(Instant.parse("2026-12-02T09:00:00Z"), paris))

    @Test fun theDayOfThePhone() = assertEquals("3\u00A0déc.", documentDay(Instant.parse("2026-12-02T23:30:00Z"), paris))

    @Test fun notKnownYet() = assertNull(documentDay(null, paris))
}
