package fr.familia.app.feature.trips

import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.model.Trip
import fr.familia.app.feature.albums.AlbumListTile
import fr.familia.app.feature.trips.list.TripSummary
import fr.familia.app.feature.trips.list.TripsUiState
import fr.familia.app.feature.trips.list.withOtherFamilies
import fr.familia.app.feature.trips.list.withGuestTrips
import fr.familia.app.feature.trips.list.followersOf
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.feature.trips.edit.GuestChoice
import fr.familia.app.feature.trips.edit.tripGuests
import fr.familia.app.feature.trips.edit.tickedGuests
import fr.familia.app.core.model.TripGuest
import fr.familia.app.core.model.pendingGuestId
import fr.familia.app.core.data.guestFields
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import fr.familia.app.core.data.familyOfPath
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
    fun `a trip of all my families shows no mark, a trip of one of them keeps it`() {
        // DESIGN-2 (17/12): the account u-b is in both families (a shared household), u-c only in the first.
        val common = summary("t1", today.plusDays(9)).copy(followers = setOf("uid:u-b"))
        val ours = summary("t2", today.plusDays(12)).copy(followers = setOf("uid:u-c"))
        val theirs = summary("x1", today.plusDays(2)).copy(followers = setOf("uid:u-g"))
        val merged = withOtherFamilies(
            state(upcoming = listOf(common, ours)).copy(memberAccounts = setOf("uid:u-b", "uid:u-c")),
            one,
            listOf(two to state(upcoming = listOf(theirs)).copy(memberAccounts = setOf("uid:u-b", "uid:u-g"))),
        )
        assertEquals(listOf("x1" to two, "t1" to null, "t2" to one), merged.upcoming.map { it.trip.id to it.shownFamily })
        // Its family stays known, to open it and read its cover.
        assertEquals(one, merged.upcoming.first { it.trip.id == "t1" }.family)
    }

    @Test
    fun `a trip followed by a guest of my other family concerns both, never by me alone`() {
        fun member(id: String, uid: String?, email: String?) =
            Member(id, id, email, null, "h", MemberProfile.Adult, false, emptyList(), uid)
        val byId = listOf(member("me", "u-me", "moi@exemple.fr"), member("p", null, "P@Exemple.fr")).associateBy { it.id }
        val trip = summary("t1", today).trip.copy(
            participantIds = listOf("me", "p"),
            readerIds = listOf("me", "p", "gone"),
            guests = listOf(TripGuest("u-g", "", ""), TripGuest(pendingGuestId("m9"), "", "")),
        )
        assertEquals(setOf("mail:p@exemple.fr", "uid:u-g"), followersOf(trip, byId, "me"))
        // Only me on it: it concerns no other family.
        assertEquals(emptySet<String>(), followersOf(trip.copy(participantIds = listOf("me"), readerIds = listOf("me"), guests = emptyList()), byId, "me"))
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

    @Test
    fun `a trip shared with me from another family takes its place in the list, marked`() {
        val shared = summary("g1", today.plusDays(5)).copy(family = FamilyTag("f2", "Voyage partagé avec toi", 7))
        val alone = state(upcoming = listOf(summary("t1", today.plusDays(9))))
        assertSame(alone, withGuestTrips(alone, emptyList()))
        assertEquals(listOf("g1", "t1"), withGuestTrips(alone, listOf(shared)).upcoming.map { it.trip.id })
    }

    @Test
    fun `the guests of a trip, those ticked, and those this phone could not offer stay`() {
        val choices = listOf(GuestChoice("m1", "u1", "Léo", "f2"), GuestChoice("m2", "u2", "Zoé", "f2"))
        val before = listOf(TripGuest("u2", "Zoé", "f2"), TripGuest("u9", "Max", "f3"))
        assertEquals(listOf(TripGuest("u1", "Léo", "f2"), TripGuest("u9", "Max", "f3")), tripGuests(setOf("m1"), choices, before))
        assertEquals(emptyList<TripGuest>(), tripGuests(emptySet(), choices, emptyList()))
    }

    @Test
    fun `a member of another family without the app waits off the trip, then is kept as ticked`() {
        val waiting = TripGuest(pendingGuestId("m3"), "Ana", "f2")
        assertTrue(waiting.isPending)
        assertFalse(TripGuest("u1", "Léo", "f2").isPending)
        val choices = listOf(GuestChoice("m1", "u1", "Léo", "f2"), GuestChoice("m3", pendingGuestId("m3"), "Ana", "f2"))
        assertEquals(listOf(TripGuest("u1", "Léo", "f2"), waiting), tripGuests(setOf("m1", "m3"), choices, listOf(waiting)))
        assertEquals(listOf(TripGuest("u1", "Léo", "f2")), tripGuests(setOf("m1"), choices, listOf(waiting)))
        val trip = summary("t1", today).trip
        // Only real accounts on the trip: the waiting line alone gives no guestUids.
        assertEquals(listOf("u1"), guestFields(trip.copy(guests = listOf(TripGuest("u1", "Léo", "f2"), waiting)), isNew = true)["guestUids"])
        assertNull(guestFields(trip.copy(guests = listOf(waiting)), isNew = true)["guestUids"])
    }

    @Test
    fun `a member who waited and has the app since is ticked and follows by their account`() {
        // Bug 13/12: Ana waited under m-m3, then signed in; the phone now offers her account u3.
        val waiting = TripGuest(pendingGuestId("m3"), "Ana", "f2")
        val choices = listOf(GuestChoice("m1", "u1", "Léo", "f2"), GuestChoice("m3", "u3", "Ana", "f2"))
        assertEquals(setOf("m3"), tickedGuests(choices, setOf(waiting.uid)))
        // Saved: her account follows, her old waiting line does not stay apart.
        assertEquals(listOf(TripGuest("u3", "Ana", "f2")), tripGuests(setOf("m3"), choices, listOf(waiting)))
        // Unticked: nothing of her stays.
        assertEquals(emptyList<TripGuest>(), tripGuests(emptySet(), choices, listOf(waiting)))
    }

    @Test
    fun `the family of a trip read by a collection group comes from its path`() {
        assertEquals("racine", familyOfPath("trips/t1"))
        assertEquals("f2", familyOfPath("families/f2/trips/t1"))
    }

    @Test
    fun `a guest signs guest uid, with their family after their first name`() {
        val me = fr.familia.app.feature.trips.guest.guestAuthor("u1", "Léo", "Famille 2")
        assertEquals("guest:u1", me.id)
        assertEquals("Léo · Famille 2", me.firstName)
    }

    @Test
    fun `a notification of a guest trip opens its page, a plain trip its usual one`() {
        val link = fr.familia.app.feature.trips.guest.guestTripLink("f2", "t1")
        assertEquals(fr.familia.app.feature.trips.guest.GuestTripDestination("f2", "t1"), fr.familia.app.feature.trips.guest.guestTripOf(link))
        assertEquals(null, fr.familia.app.feature.trips.guest.guestTripOf("t1"))
    }
}
