package fr.familia.app.feature.trips.photos

import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.feature.trips.TestTrips
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class TripPhotoDaysTest {
    private fun photo(slot: Int, at: String?, stepId: String? = null) =
        AlbumPhoto("trips/t1", "adult1", "Adult1", slot, at?.let(Instant::parse), stepId = stepId)

    @Test fun thePhotosComeByDayTheMostRecentFirst() {
        val steps = listOf(TestTrips.step("s1"), TestTrips.step("s2"))
        val photos = listOf(
            photo(1, "2027-07-10T08:00:00Z", "s1"),
            photo(2, "2027-07-11T09:00:00Z", "s2"),
            photo(3, "2027-07-10T18:00:00Z", "s1"),
            photo(4, "2027-07-11T10:00:00Z"),
            photo(5, null),
        )
        val days = tripPhotoDays(photos, steps)
        // Just sent, without a server time: on top, with no day.
        assertEquals(listOf(null, LocalDate.of(2027, 7, 11), LocalDate.of(2027, 7, 10)), days.map { it.day })
        assertEquals(listOf(listOf(5), listOf(4, 2), listOf(3, 1)), days.map { day -> day.photos.map { it.slot } })
        assertEquals(listOf(null, "s2", "s1"), days.map { it.step?.id })
    }

    @Test fun aDayTakesTheStepOfMostOfItsPhotos() {
        val steps = listOf(TestTrips.step("s1"), TestTrips.step("s2"))
        val photos = listOf(
            photo(1, "2027-07-12T08:00:00Z", "s1"),
            photo(2, "2027-07-12T09:00:00Z", "s2"),
            photo(3, "2027-07-12T10:00:00Z", "s2"),
            photo(4, "2027-07-12T11:00:00Z", "gone"),
        )
        assertEquals("s2", tripPhotoDays(photos, steps).single().step?.id)
    }
}
