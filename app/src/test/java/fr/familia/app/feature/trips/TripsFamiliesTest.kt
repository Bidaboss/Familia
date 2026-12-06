package fr.familia.app.feature.trips

import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.model.Trip
import fr.familia.app.feature.albums.AlbumListTile
import fr.familia.app.feature.trips.list.TripSummary
import fr.familia.app.feature.trips.list.TripsUiState
import fr.familia.app.feature.trips.list.withOtherFamilies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

/** Plusieurs familles (récit 145): the trips and albums of a member of several families. */
class TripsFamiliesTest {
    private val today = LocalDate.of(2026, 12, 6)
    private val one = FamilyTag("racine", "Famille 1", 0)
    private val two = FamilyTag("f2", "Famille 2", 5)

    private fun summary(id: String, start: LocalDate) =
        TripSummary(Trip(id, "Voyage $id", start, start.plusDays(3), listOf("a"), listOf("a"), "a", "A"), listOf("A"))

    private fun state(upcoming: List<TripSummary> = emptyList(), past: List<TripSummary> = emptyList()) =
        TripsUiState.Success(emptyList(), upcoming, past, today)

    @Test
    fun `a member of one family sees exactly their trips`() {
        val alone = state(upcoming = listOf(summary("t1", today.plusDays(9))))
        assertSame(alone, withOtherFamilies(alone, one, emptyList()))
        assertSame(alone, withOtherFamilies(alone, null, emptyList()))
    }

    @Test
    fun `the trips of both families, marked, by date`() {
        val merged = withOtherFamilies(
            state(upcoming = listOf(summary("t1", today.plusDays(9))), past = listOf(summary("t0", today.minusDays(40)))),
            one,
            listOf(two to state(upcoming = listOf(summary("x1", today.plusDays(2))), past = listOf(summary("x0", today.minusDays(10))))),
        )
        assertEquals(listOf("x1" to two, "t1" to one), merged.upcoming.map { it.trip.id to it.family })
        assertEquals(listOf("x0", "t0"), merged.past.map { it.trip.id })
    }

    @Test
    fun `an album of the other family is marked, without its cover, and keeps its own place in the list`() {
        fun album(key: String) = IndexedAlbum(key, AlbumKind.Event, key.substringAfter(':'), "Repas", today, YearMonth.from(today), 3, coverThumb = "albums/x.jpg")
        val mine = listOf(album("events:e1"))
        assertSame(mine, fr.familia.app.feature.albums.withOtherFamilies(mine, one, emptyList()))
        val theirs = album("events:e1").copy(family = two, coverThumb = null)
        val merged = fr.familia.app.feature.albums.withOtherFamilies(mine, one, listOf(theirs))
        assertEquals(listOf(one, two), merged.map { it.family })
        assertNotEquals(AlbumListTile.Indexed(merged[0]).key, AlbumListTile.Indexed(merged[1]).key)
    }
}
