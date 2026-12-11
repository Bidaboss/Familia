package fr.familia.app.feature.trips.trace

import fr.familia.app.core.model.StepType
import fr.familia.app.core.model.TripArrival
import fr.familia.app.core.model.TripPlace
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.model.TripStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

class DayTraceTest {
    private val start = LocalDate.of(2027, 4, 11)
    private val end = LocalDate.of(2027, 4, 15)
    private val day = LocalDate.of(2027, 4, 13)

    @Test
    fun `offered to an adult who goes, on the days of the trip only`() {
        assertTrue(DayTrace.offered(start, end, day, isParticipant = true, isAdult = true))
        assertTrue(DayTrace.offered(start, end, start, isParticipant = true, isAdult = true))
        assertTrue(DayTrace.offered(start, end, end, isParticipant = true, isAdult = true))
        assertFalse(DayTrace.offered(start, end, start.minusDays(1), isParticipant = true, isAdult = true))
        assertFalse(DayTrace.offered(start, end, end.plusDays(1), isParticipant = true, isAdult = true))
        assertFalse(DayTrace.offered(start, end, day, isParticipant = false, isAdult = true))
        assertFalse(DayTrace.offered(start, end, day, isParticipant = true, isAdult = false))
    }

    @Test
    fun `stops at 22 h, the next day, after the trip, and under 15 percent unplugged`() {
        assertNull(DayTrace.stopReason(LocalTime.of(21, 59), day, day, end, 80, false))
        assertEquals(TraceStop.Evening, DayTrace.stopReason(LocalTime.of(22, 0), day, day, end, 80, false))
        assertEquals(TraceStop.Evening, DayTrace.stopReason(LocalTime.of(8, 0), day.plusDays(1), day, end, 80, false))
        assertEquals(TraceStop.TripEnded, DayTrace.stopReason(LocalTime.of(8, 0), end.plusDays(1), end, end, 80, false))
        assertEquals(TraceStop.Battery, DayTrace.stopReason(LocalTime.of(12, 0), day, day, end, 14, false))
        assertNull(DayTrace.stopReason(LocalTime.of(12, 0), day, day, end, 14, true))
        assertNull(DayTrace.stopReason(LocalTime.of(12, 0), day, day, end, 15, false))
        assertNull(DayTrace.stopReason(LocalTime.of(12, 0), day, day, end, null, false))
    }

    @Test
    fun `no point when the phone has not moved more than 20 m`() {
        val a = TracePoint(46.0, -1.0, 600)
        assertTrue(DayTrace.keeps(null, a))
        assertFalse(DayTrace.keeps(a, TracePoint(46.0001, -1.0, 601)))
        assertTrue(DayTrace.keeps(a, TracePoint(46.0003, -1.0, 601)))
    }

    @Test
    fun `distance and labels`() {
        val km = DayTrace.km(listOf(TracePoint(46.0, -1.0, 0), TracePoint(46.1, -1.0, 1)))
        assertEquals(11.12, km, 0.05)
        assertEquals("11,1", DayTrace.kmLabel(km))
        assertEquals("9 h 12", DayTrace.timeLabel(9 * 60 + 12))
        assertEquals("9 h 05", DayTrace.timeLabel(9 * 60 + 5))
        assertEquals("22 h", DayTrace.timeLabel(22 * 60))
    }

    @Test
    fun `points go as one text and come back, a broken piece left out`() {
        val points = listOf(TracePoint(46.10000, -1.20000, 552), TracePoint(46.10123, -1.20456, 553))
        val text = DayTrace.encode(points)
        assertEquals("46.10000,-1.20000,552;46.10123,-1.20456,553", text)
        assertEquals(points, DayTrace.decode(text))
        assertEquals(points.take(1), DayTrace.decode("46.10000,-1.20000,552;oops;1,2"))
        assertEquals(emptyList<TracePoint>(), DayTrace.decode(null))
    }

    @Test
    fun `a day of points a minute fits the rules`() {
        val day = (0 until 14 * 60).map { TracePoint(46.123456 + it * 0.001, -1.123456, 480 + it) }
        assertTrue(DayTrace.encode(day).length <= DayTrace.MAX_POINTS_TEXT)
    }

    @Test
    fun `document id is the day and the member`() {
        assertEquals("2027-04-13_m1", DayTrace.documentId(day, "m1"))
    }

    @Test
    fun `today shows the accommodation of the night first, then the places of the day by hour`() {
        val step = TripStep(
            id = "s1", type = StepType.Lodging, place = "Océan", departDate = start, departTime = null,
            arriveDate = end, arriveTime = null, note = null,
            arrival = TripArrival(Instant.EPOCH, "m1", "Un"),
        )
        val places = listOf(
            place("r", TripPlaceKind.Restaurant, "La Cabane", LocalTime.of(12, 30), day = day),
            place("p", TripPlaceKind.Spot, "Le Phare", LocalTime.of(10, 0), day = day),
            place("x", TripPlaceKind.Spot, "Demain", null, day = day.plusDays(1)),
            place("l", TripPlaceKind.Lodging, "Camping des Pins", null, checkIn = start, checkOut = end),
            place("o", TripPlaceKind.Lodging, "Hôtel parti", null, checkIn = start, checkOut = day),
        )
        val today = TodayPlaces.of(places, listOf(step), day)
        assertEquals(listOf("l", "p", "r"), today.map { it.id })
        assertTrue(today.first().arrived)
        assertFalse(today[1].arrived)
    }

    private fun place(id: String, kind: TripPlaceKind, name: String, time: LocalTime?, day: LocalDate? = null, checkIn: LocalDate? = null, checkOut: LocalDate? = null) =
        TripPlace(id = id, stepId = "s1", kind = kind, name = name, address = null, lat = null, lng = null, arriveTime = time, note = null, day = day, checkIn = checkIn, checkOut = checkOut)
}
