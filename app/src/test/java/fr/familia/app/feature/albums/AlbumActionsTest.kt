package fr.familia.app.feature.albums

import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.album.IndexedPhoto
import fr.familia.app.core.album.PhotoSource
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/** Ranger et supprimer les photos d'Albums v2 (récit 130, PR 4b). Fictional first names only. */
class AlbumActionsTest {
    private fun member(id: String, household: String, profile: MemberProfile = MemberProfile.Adult, chef: Boolean = false, parents: List<String> = emptyList()) =
        Member(id, id, null, null, household, profile, chef, parents, null)

    private val ines = member("ines", "h1")
    private val chef = member("chef", "h1", chef = true)
    private val other = member("other", "h2")
    private val kid = member("kid", "h1", MemberProfile.ChildWithApp, parents = listOf("ines"))
    private val owner = member("owner", "h3")
    private val family = Family(emptyList(), listOf(ines, chef, other, kid, owner), ownerId = "owner")

    private fun album(key: String, month: String = "2026-11", day: String? = null, movable: Boolean = true, restricted: Boolean = false) = IndexedAlbum(
        key = key,
        kind = AlbumKind.ofKey(key)!!,
        refId = key.substringAfter(':'),
        title = key.substringAfter(':'),
        date = day?.let(LocalDate::parse),
        month = YearMonth.parse(month),
        photoCount = 2,
        movable = movable,
        restricted = restricted,
    )

    private fun photo(author: String, source: PhotoSource = PhotoSource.Event, movable: Boolean = true, shotAt: String? = null) =
        IndexedPhoto("k-$author", "events:e1", "p.jpg", "t.jpg", author, author, shotAt?.let(Instant::parse), "t", source, movable = movable)

    @Test
    fun `my photos, my child's, all for the admin principal, never another adult's`() {
        assertTrue(family.managesAlbumPhoto(ines, "ines"))
        assertTrue(family.managesAlbumPhoto(ines, "kid"))
        assertTrue(family.managesAlbumPhoto(chef, "kid"))
        assertFalse(family.managesAlbumPhoto(ines, "chef"))
        assertFalse(family.managesAlbumPhoto(other, "kid"))
        assertTrue(family.managesAlbumPhoto(owner, "other"))
    }

    @Test
    fun `a photo moves only from and to an album that takes photos, a devinette is never removed`() {
        val open = album("events:e1")
        assertEquals(AlbumPhotoRights(move = true, remove = true), AlbumPhotoRights.of(true, open, photo("ines")))
        assertEquals(AlbumPhotoRights(move = false, remove = true), AlbumPhotoRights.of(true, album("trips:t1", movable = false), photo("ines")))
        assertEquals(AlbumPhotoRights(move = false, remove = true), AlbumPhotoRights.of(true, open, photo("ines", movable = false)))
        assertEquals(AlbumPhotoRights(move = true, remove = false), AlbumPhotoRights.of(true, open, photo("ines", PhotoSource.WhoIsIt)))
        assertEquals(AlbumPhotoRights.None, AlbumPhotoRights.of(false, open, photo("chef")))
    }

    @Test
    fun `targets leave out the album itself, a surprise, a coup de main, and add the Moments of the month`() {
        val from = album("events:e1", day = "2026-11-04")
        val targets = moveTargets(
            listOf(
                from,
                album("events:e2", day = "2026-11-20"),
                album("events:help", movable = false, restricted = true),
                album("trips:surprise", movable = false, restricted = true),
                album("trips:t1", month = "2026-08", day = "2026-08-02", restricted = true),
                album("custom:a1", month = "2026-10", day = "2026-10-01"),
            ),
            from,
            YearMonth.of(2026, 11),
        )
        assertEquals(listOf("events:e2", "moments:2026-11", "custom:a1", "trips:t1"), targets.map { it.key })
    }

    @Test
    fun `the Moments of the month is not doubled once the server made it`() {
        val targets = moveTargets(listOf(album("moments:2026-11", day = "2026-11-01")), album("events:e1"), YearMonth.of(2026, 11))
        assertEquals(listOf("moments:2026-11"), targets.map { it.key })
    }

    @Test
    fun `the sheet shows the Moments then the three used last, or what a search finds`() {
        val targets = listOf(album("moments:2026-11"), album("events:e2"), album("events:e3"), album("custom:a1"), album("trips:t1"))
        val month = YearMonth.of(2026, 11)
        val title: (IndexedAlbum) -> String = { if (it.kind == AlbumKind.Moments) "Photos de novembre 2026" else "Été ${it.refId}" }
        assertEquals(
            listOf("moments:2026-11", "trips:t1", "events:e2", "custom:a1"),
            moveSheetAlbums(targets, listOf("trips:t1", "gone:x", "events:e2", "custom:a1", "events:e3"), month, "", title).map { it.key },
        )
        // Nothing used yet: the newest three.
        assertEquals(listOf("moments:2026-11", "events:e2", "events:e3", "custom:a1"), moveSheetAlbums(targets, emptyList(), month, "", title).map { it.key })
        assertEquals(listOf("trips:t1"), moveSheetAlbums(targets, emptyList(), month, " ete T1 ", title).map { it.key })
    }

    @Test
    fun `any adult changes the cover, never a child, never a surprise trip`() {
        assertTrue(canChooseAlbumCover(ines, album("events:e1")))
        assertTrue(canChooseAlbumCover(other, album("moments:2026-11")))
        assertTrue(canChooseAlbumCover(ines, album("trips:t1", restricted = true)))
        assertTrue(canChooseAlbumCover(ines, album("events:help", movable = false, restricted = true)))
        assertFalse(canChooseAlbumCover(ines, album("trips:surprise", movable = false, restricted = true)))
        assertFalse(canChooseAlbumCover(kid, album("events:e1")))
    }

    @Test
    fun `a photo goes to the Moments of the month it was taken, in Paris`() {
        val today = LocalDate.of(2026, 11, 30)
        assertEquals(YearMonth.of(2026, 11), momentsMonth(photo("ines", shotAt = "2026-10-31T23:30:00Z"), today))
        assertEquals(YearMonth.of(2026, 11), momentsMonth(photo("ines"), today))
        assertEquals("moments:2026-11", momentsAlbum(YearMonth.of(2026, 11)).key)
    }

    private val today = LocalDate.of(2026, 12, 26)

    private fun event(id: String, day: String, title: String = id, target: EventTarget = EventTarget.ForFamily) =
        Event(id, title, LocalDate.parse(day), null, null, null, target, "ines", "ines")

    @Test
    fun `an event of today or before gives an empty album, never one to come, one I do not see, a coup de main`() {
        val albums = pastEventAlbums(
            listOf(
                event("noel", "2026-12-25"),
                event("today", "2026-12-26"),
                event("tomorrow", "2026-12-27"),
                event("hidden", "2026-12-20"),
                event("help", "2026-12-20", target = EventTarget.ForMembers(listOf("ines"))),
            ),
            today,
        ) { it.id != "hidden" }
        assertEquals(listOf("events:noel", "events:today"), albums.map { it.key })
        assertEquals(0, albums.first().photoCount)
        assertEquals(LocalDate.of(2026, 12, 25), albums.first().date)
        assertEquals(YearMonth.of(2026, 12), albums.first().month)
    }

    @Test
    fun `a past event without photos is a target, one that has an album is not doubled`() {
        val from = album("moments:2026-12", month = "2026-12", day = "2026-12-01")
        val targets = moveTargets(
            listOf(from, album("events:e1", month = "2026-12", day = "2026-12-20"), album("events:help", movable = false, restricted = true)),
            from,
            YearMonth.of(2026, 12),
            pastEventAlbums(listOf(event("e1", "2026-12-20"), event("help", "2026-11-20"), event("noel", "2026-12-25")), today) { true },
        )
        assertEquals(listOf("events:noel", "events:e1"), targets.map { it.key })
        assertEquals(2, targets.last().photoCount)
    }

    @Test
    fun `without a search, past events without photos have their own list, a weekly one once, none twice`() {
        val month = YearMonth.of(2026, 12)
        val empty = pastEventAlbums(
            listOf(
                event("judo1", "2026-12-23", "Judo"), event("judo2", "2026-12-16", "Judo"), event("noel", "2026-12-25", "Noël"),
                event("marche", "2026-12-12", "Marché"), event("ecole", "2026-12-10", "École"), event("cirque", "2026-12-05", "Cirque"),
            ),
            today,
        ) { true }
        val targets = moveTargets(listOf(album("custom:a1", month = "2026-10", day = "2026-10-01")), null, month, empty)
        val title: (IndexedAlbum) -> String = { it.title }
        // Never among the albums « used last » when nothing was used yet.
        val shown = moveSheetAlbums(targets, emptyList(), month, "", title)
        assertEquals(listOf("moments:2026-12", "custom:a1"), shown.map { it.key })
        assertEquals(listOf("events:noel", "events:judo1", "events:marche"), moveSheetEmptyEvents(targets, shown, "").map { it.key })
        // Used once then emptied (« Annuler »): among the last used, not a second time below.
        val used = moveSheetAlbums(targets, listOf("events:noel"), month, "", title)
        assertEquals(listOf("moments:2026-12", "events:noel"), used.map { it.key })
        assertEquals(listOf("events:judo1", "events:marche", "events:ecole"), moveSheetEmptyEvents(targets, used, "").map { it.key })
        // A search finds them all, in one list.
        val found = moveSheetAlbums(targets, emptyList(), month, "judo", title)
        assertEquals(listOf("events:judo1", "events:judo2"), found.map { it.key })
        assertEquals(emptyList<IndexedAlbum>(), moveSheetEmptyEvents(targets, found, "judo"))
    }
}
