package fr.familia.app.feature.trips.list

import fr.familia.app.core.model.TravelPlace
import fr.familia.app.core.model.Trip
import fr.familia.app.feature.trips.carnet.manualGroups
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** « Souvenirs » (retour du 29/11): a trip of the carnet alone on its row, the whole width. */
class SouvenirRowsTest {
    private fun past(id: String) = SouvenirItem.Trip(
        TripSummary(Trip(id, id, LocalDate.of(2026, 2, 1), LocalDate.of(2026, 2, 5), listOf("a"), listOf("a"), "a", "Lou"), listOf("Lou")),
    )
    private val hand = SouvenirItem.HandAdded(
        manualGroups(listOf(TravelPlace(id = "p", name = "Samoure", country = "France", countryCode = "FR", lat = 45.6, lng = -1.1, date = LocalDate.of(2026, 3, 1), days = 3))).single(),
    )

    @Test
    fun aTripOfTheCarnetTakesAWholeRowBetweenTheTripsTwoByTwo() {
        val rows = souvenirRows(listOf(past("a"), hand, past("b"), past("c"), past("d")), columns = 2)
        assertEquals(listOf(listOf("past-a"), listOf("hand-p"), listOf("past-b", "past-c"), listOf("past-d")), rows.map { row -> row.map { it.key } })
    }
}
