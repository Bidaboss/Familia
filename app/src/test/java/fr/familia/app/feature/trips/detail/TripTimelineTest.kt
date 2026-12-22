package fr.familia.app.feature.trips.detail

import fr.familia.app.core.model.StepType
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripKind
import fr.familia.app.core.model.TripPlace
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.model.TripStep
import java.time.LocalTime
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripTimelineTest {
    private fun day(d: Int) = LocalDate.of(2027, 7, d)
    private val trip = Trip("t", "Été", day(10), day(17), emptyList(), emptyList(), "", "")
    private fun step(id: String, type: StepType, from: Int, to: Int? = null, lat: Double? = null, lng: Double? = null) =
        TripStep(id, type, id, day(from), null, to?.let(::day), null, null, lat = lat, lng = lng)

    private val car = step("car", StepType.Car, 10, lat = 48.85, lng = 2.35)
    private val bordeaux = step("bordeaux", StepType.Lodging, 10, 12, lat = 44.84, lng = -0.58)
    private val samoure = step("samoure", StepType.Lodging, 12, lat = 45.69, lng = -1.18)
    private val steps = listOf(samoure, bordeaux, car)

    @Test
    fun theLineHasTheDestinationsWithTheirNightsAndTheMovesBetween() {
        val line = tripTimeline(trip, steps)
        assertEquals(listOf("car", "bordeaux", "samoure"), line.rows.map { it.step.id })
        val (first, second) = line.destinations
        assertEquals(1, first.number)
        assertEquals(2, first.nights)
        // The last stay goes on until the return.
        assertEquals(5, second.nights)
        assertEquals(7, line.planned)
        assertEquals(7, line.total)
        assertEquals(0, line.missing)
        assertNull((line.rows.first() as TimelineRow.Move).km)
    }

    @Test
    fun theFreeNightsAreSaidAtTheirPlace() {
        val one = step("one", StepType.Lodging, 11, 12)
        val two = step("two", StepType.Lodging, 14, 15)
        val home = step("home", StepType.Car, 17)
        val gaps = nightGaps(trip, tripTimeline(trip, listOf(two, one, home)).rows)
        assertEquals(listOf(NightGap(day(10), day(11), -1), NightGap(day(12), day(14), 0), NightGap(day(15), day(17), 1)), gaps)
        assertEquals(emptyList<NightGap>(), nightGaps(trip, tripTimeline(trip, steps).rows))
    }

    @Test
    fun aMoveAfterAPlacedStepHasItsDistance() {
        val back = step("back", StepType.Car, 16, lat = 48.85, lng = 2.35)
        val move = tripTimeline(trip, steps + back).rows.last() as TimelineRow.Move
        assertTrue(move.km!! in 350..500)
    }

    @Test
    fun oneNightMoreMovesTheEndAndEveryStepAfter() {
        val change = changeNights(trip, listOf(bordeaux, samoure.copy(arriveDate = day(15))), bordeaux, 1) as NightsChange.Steps
        val byId = change.changed.associateBy { it.id }
        assertEquals(day(13), byId.getValue("bordeaux").arriveDate)
        assertEquals(day(13), byId.getValue("samoure").departDate)
        assertEquals(day(16), byId.getValue("samoure").arriveDate)
    }

    @Test
    fun aDepartureChosenOnThePageMovesByMoreThanOneNight() {
        val withEnd = listOf(bordeaux, samoure.copy(arriveDate = day(15)))
        assertEquals(day(14), latestDeparture(trip, withEnd, bordeaux))
        val two = changeNights(trip, withEnd, bordeaux, 2) as NightsChange.Steps
        assertEquals(day(14), two.changed.first { it.id == "bordeaux" }.arriveDate)
        assertEquals(day(17), two.changed.first { it.id == "samoure" }.arriveDate)
        // Not the last destination: every night is taken, the return is not just after it (retour du 29/11).
        assertEquals(NightsChange.Blocked(NightsBlock.Full), changeNights(trip, withEnd, bordeaux, 3))
        assertEquals(NightsChange.Blocked(NightsBlock.OneNight), changeNights(trip, withEnd, bordeaux, -2))
    }

    @Test
    fun neverPastTheReturnNorUnderOneNight() {
        assertEquals(NightsChange.Blocked(NightsBlock.AtReturn), changeNights(trip, steps, samoure, 1))
        val short = step("short", StepType.Lodging, 10, 11)
        assertEquals(NightsChange.Blocked(NightsBlock.OneNight), changeNights(trip, listOf(short), short, -1))
        val less = changeNights(trip, steps, bordeaux, -1) as NightsChange.Steps
        assertEquals(day(11), less.changed.first { it.id == "bordeaux" }.arriveDate)
        assertEquals(day(11), less.changed.first { it.id == "samoure" }.departDate)
    }

    @Test
    fun aRoadTripShowsTheKilometresBetweenTwoStops() {
        val stops = listOf(bordeaux, samoure)
        assertTrue(roadTripLegs(trip, tripTimeline(trip, stops).rows).isEmpty())
        val road = trip.copy(kind = TripKind.RoadTrip)
        val legs = roadTripLegs(road, tripTimeline(road, stops).rows)
        assertEquals(setOf(1), legs.keys)
        assertTrue(legs.getValue(1) in 80..140)
        // A transport between the two: its own line already gives the distance.
        val withCar = listOf(bordeaux, step("car2", StepType.Car, 12, lat = 44.9, lng = -0.9), samoure)
        assertTrue(roadTripLegs(road, tripTimeline(road, withCar).rows).isEmpty())
    }

    @Test fun theProgrammeOfADestinationPutsTheAccommodationFirstThenByTime() {
        fun place(id: String, step: String, kind: TripPlaceKind, name: String, at: LocalTime? = null) =
            TripPlace(id, step, kind, name, null, null, null, at, null)
        val byStep = placesByStep(
            listOf(
                place("r2", "s1", TripPlaceKind.Restaurant, "Le Port", LocalTime.of(20, 0)),
                place("sp", "s1", TripPlaceKind.Spot, "Phare"),
                place("r1", "s1", TripPlaceKind.Restaurant, "Chez Lou", LocalTime.of(12, 30)),
                place("h", "s1", TripPlaceKind.Lodging, "Camping"),
                place("o", "s2", TripPlaceKind.Spot, "Zoo"),
            ),
        )
        assertEquals(listOf("h", "r1", "r2", "sp"), byStep["s1"]!!.map { it.id })
        assertEquals(listOf("o"), byStep["s2"]!!.map { it.id })
    }
}
