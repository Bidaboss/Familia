package fr.familia.app.feature.trips.place

import fr.familia.app.core.model.TripPlaceKind
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Récit 138: the excursions of a cruise, one more kind of moment. */
class ExcursionTest {

    @Test
    fun `a length is read in hours, hours and minutes, or minutes`() {
        assertEquals(180, parseDuration("3"))
        assertEquals(180, parseDuration("3\u00A0h"))
        assertEquals(150, parseDuration("2\u00A0h\u00A030"))
        assertEquals(150, parseDuration("2h30"))
        // The ordinary space, the one of the keyboard.
        assertEquals(180, parseDuration("3 h"))
        assertEquals(150, parseDuration("2 h 30"))
        assertEquals(150, parseDuration("2,5"))
        assertEquals(45, parseDuration("45 min"))
        assertEquals(1440, parseDuration("24\u00A0h"))
        assertNull(parseDuration(""))
        assertNull(parseDuration("0"))
        assertNull(parseDuration("25\u00A0h"))
        assertNull(parseDuration("2\u00A0h\u00A075"))
        assertNull(parseDuration("longtemps"))
    }

    @Test
    fun `a length is said in French`() {
        assertEquals("3\u00A0h", durationText(180))
        assertEquals("2\u00A0h\u00A030", durationText(150))
        assertEquals("45 min", durationText(45))
    }

    @Test
    fun `an excursion keeps its length, who organises it and where to meet, what it is and its booking, another kind does not`() {
        val form = PlaceForm(name = " Le fjord en bateau ", arriveTime = LocalTime.of(9, 0), cost = "79", day = LocalDate.of(2027, 9, 2), duration = "3\u00A0h", byShip = false, meetingPoint = " Quai 3 ", presentation = "Le fjord vu du pont.", bookingNumber = "4521")
        val excursion = form.toPlace("e1", "s1", TripPlaceKind.Excursion)
        assertEquals("Le fjord en bateau", excursion.name)
        assertEquals(180, excursion.durationMinutes)
        assertEquals(false, excursion.byShip)
        assertEquals("Quai 3", excursion.meetingPoint)
        assertEquals("Le fjord vu du pont.", excursion.presentation)
        assertEquals("4521", excursion.bookingNumber)
        assertEquals(LocalDate.of(2027, 9, 2), excursion.day)
        assertEquals(79.0, excursion.cost!!, 0.0)
        val spot = form.toPlace("p1", "s1", TripPlaceKind.Spot)
        assertNull(spot.durationMinutes)
        assertNull(spot.byShip)
        assertNull(spot.meetingPoint)
        assertNull(spot.presentation)
        assertNull(spot.bookingNumber)
        // Back in the form, as typed.
        val again = PlaceForm.from(excursion)
        assertEquals("3\u00A0h", again.duration)
        assertFalse(again.byShip)
        assertEquals("Quai 3", again.meetingPoint)
        assertEquals("4521", again.bookingNumber)
    }

    @Test
    fun `a new excursion is from the ship, and only the name is required`() {
        assertTrue(PlaceForm().byShip)
        assertEquals(emptySet<PlaceFormError>(), validate(PlaceForm(name = "Le fjord")))
        assertTrue(PlaceFormError.DurationInvalid in validate(PlaceForm(name = "Le fjord", duration = "longtemps")))
        assertTrue(PlaceFormError.MeetingPointTooLong in validate(PlaceForm(name = "Le fjord", meetingPoint = "x".repeat(201))))
        assertTrue(PlaceFormError.PresentationTooLong in validate(PlaceForm(name = "Le fjord", presentation = "x".repeat(601))))
        assertTrue(PlaceFormError.BookingTooLong in validate(PlaceForm(name = "Le fjord", bookingNumber = "x".repeat(61))))
    }

    @Test
    fun `an excursion leaves at 9 h by default`() {
        assertEquals(LocalTime.of(9, 0), defaultHour(TripPlaceKind.Excursion))
    }
}
