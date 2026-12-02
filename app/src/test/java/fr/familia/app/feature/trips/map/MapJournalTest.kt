package fr.familia.app.feature.trips.map

import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The journal of the map (retour d'essai du 01/12): timed lines, the last ones kept, within a report. */
class MapJournalTest {
    @Test
    fun eachLineSaysItsTime() {
        val journal = MapJournalLines()
        journal.add(LocalTime.of(23, 34, 5), "style demandé : satellite-streets-v12 (Satellite)")
        journal.add(LocalTime.of(23, 34, 7), "style chargé : standard (réglage Satellite), inclinaison 0°")
        assertEquals(
            "Journal de la carte TripDetail\n" +
                "23:34:05 style demandé : satellite-streets-v12 (Satellite)\n" +
                "23:34:07 style chargé : standard (réglage Satellite), inclinaison 0°",
            journal.report("TripDetail"),
        )
    }

    @Test
    fun onlyTheLastLinesAreKept() {
        val journal = MapJournalLines(max = 3)
        (1..5).forEach { journal.add(LocalTime.of(10, 0, it), "ligne $it") }
        assertEquals(3, journal.size)
        assertEquals(listOf("10:00:03 ligne 3", "10:00:04 ligne 4", "10:00:05 ligne 5"), journal.report("").lines().drop(1))
    }

    @Test
    fun aReportFitsInWhatPlantagesKeepsWithItsLastLines() {
        val journal = MapJournalLines(max = 500)
        (1..500).forEach { journal.add(LocalTime.NOON, "erreur Mapbox TILE mapbox.satellite : ".padEnd(100, 'x') + it) }
        val report = journal.report("TripDetail")
        assertTrue(report.length <= MapJournalLines.REPORT_MAX)
        assertTrue(report.endsWith("500"))
        assertTrue(report.startsWith("…"))
    }

    @Test
    fun aLongLineIsCut() {
        val journal = MapJournalLines()
        journal.add(LocalTime.NOON, "x".repeat(500))
        assertEquals(9 + MapJournalLines.LINE_MAX, journal.report("").lines()[1].length)
    }

    @Test
    fun theStyleIsSaidByItsShortName() {
        assertEquals("satellite-streets-v12", styleName("mapbox://styles/mapbox/satellite-streets-v12"))
        assertEquals("aucun", styleName(null))
        assertEquals("aucun", styleName(""))
    }

    @Test
    fun aMapThatOnlyLostTheNetworkIsNotReported() {
        val journal = MapJournalLines()
        journal.add(LocalTime.NOON, "style chargé : standard (réglage Streets), inclinaison 45°")
        journal.add(LocalTime.NOON, "erreur Mapbox TILE mapbox-dem : Failed to load tile: Couldn't connect to ser")
        assertFalse(journal.hasProblem())
        assertNull(tileErrorLine("TILE", "mapbox-dem", "Failed to load tile: Couldn't connect to server"))
    }

    @Test
    fun aRefusedTileOrAWrongStyleIsReported() {
        val journal = MapJournalLines()
        journal.add(LocalTime.NOON, "erreur Mapbox TILE mapbox-satellite : Failed to load tile: HTTP status code 429")
        assertTrue(journal.hasProblem())
        val other = MapJournalLines()
        other.add(LocalTime.NOON, "style différent du réglage : nouvelle demande 1/2")
        assertTrue(other.hasProblem())
        val tile = MapJournalLines()
        tile.add(LocalTime.NOON, "erreur Mapbox TILE mapbox-satellite : HTTP status code 403")
        assertTrue(tile.hasProblem())
    }
}
