package fr.familia.app.feature.trips.detail

import fr.familia.app.core.model.StepType
import fr.familia.app.core.model.TripPlace
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.model.TripStep
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** Page d'un voyage v1, plusieurs destinations: which open by default, and what a folded one says. */
class DestinationFoldTest {
    private fun day(d: Int) = LocalDate.of(2027, 9, d)
    private fun stay(id: String, from: Int, to: Int, number: Int) =
        TimelineRow.Destination(TripStep(id, StepType.Lodging, id, day(from), null, day(to), null, null), number, day(from), day(to))

    private val three = listOf(stay("a", 8, 9, 1), stay("b", 9, 10, 2), stay("c", 10, 12, 3))

    @Test
    fun upToTwoDestinationsAllOpen() {
        assertEquals(setOf("a", "b"), openedByDefault(three.take(2), day(1)))
    }

    @Test
    fun fromThreeOnlyTheOneUnderWayOrTheNextOpens() {
        assertEquals(setOf("a"), openedByDefault(three, day(1)))
        assertEquals(setOf("b"), openedByDefault(three, day(9)))
        assertEquals(setOf("c"), openedByDefault(three, day(11)))
        // After the trip: the last one.
        assertEquals(setOf("c"), openedByDefault(three, day(20)))
    }

    @Test
    fun aFoldedDestinationCountsItsNightsSpotsAndRestaurants() {
        fun place(id: String, kind: TripPlaceKind) = TripPlace(id, "c", kind, id, null, null, null, null, null)
        val summary = destinationSummary(three[2], listOf(place("x", TripPlaceKind.Spot), place("y", TripPlaceKind.Spot), place("z", TripPlaceKind.Restaurant), place("h", TripPlaceKind.Lodging)))
        assertEquals(DestinationSummary(nights = 2, spots = 2, restaurants = 1), summary)
    }
}
