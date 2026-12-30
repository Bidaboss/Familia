package fr.familia.app.feature.albums

import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.model.GoodNews
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.trips.TestTrips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/** Albums by month and the « Photos du fil » (récit 71). Fictional first names only. */
class AlbumsByMonthTest {
    private fun news(id: String, at: String?, photos: List<String> = listOf("p1"), hiddenBy: List<String> = emptyList(), pending: Boolean = false) =
        GoodNews(
            id = id,
            text = "Une nouvelle",
            photoIds = photos,
            authorId = "adult1",
            authorName = "Ines",
            forMemberId = "adult1",
            householdId = "h1",
            hiddenByIds = hiddenBy,
            createdAt = at?.let(Instant::parse),
            pending = pending,
        )

    @Test
    fun `one album of the fil per month of Paris, newest first, never a hidden or undated photo`() {
        val albums = feedPhotoAlbums(
            listOf(
                news("a", "2026-11-17T10:00:00Z", photos = listOf("p1", "p2")),
                // 23 h 30 UTC on the 31st of October is the 1st of November in Paris.
                news("b", "2026-10-31T23:30:00Z"),
                news("c", "2026-10-12T10:00:00Z"),
                news("hidden", "2026-11-10T10:00:00Z", hiddenBy = listOf("kid1")),
                news("sent", null),
                news("offline", "2026-11-10T10:00:00Z", pending = true),
                news("text", "2026-11-10T10:00:00Z", photos = emptyList()),
            ),
            meId = "kid1",
        )
        assertEquals(listOf(YearMonth.of(2026, 11), YearMonth.of(2026, 10)), albums.map { it.month })
        assertEquals(listOf("a", "a", "b"), albums.first().photos.map { it.newsId })
        assertEquals(listOf("c"), albums[1].photos.map { it.newsId })
        assertEquals(listOf("Ines"), albums.first().authorNames)
    }

    private fun album(key: String, title: String, month: String, count: Int = 3, author: String? = "Ines", day: String? = null) = IndexedAlbum(
        key = key,
        kind = AlbumKind.ofKey(key)!!,
        refId = key.substringAfter(':'),
        title = title,
        date = day?.let(LocalDate::parse),
        month = YearMonth.parse(month),
        photoCount = count,
        coverAuthor = author,
    )

    private val label: (YearMonth) -> String = { "${it.month.name.lowercase()} ${it.year}" }

    @Test
    fun `each month shows Moments, the photos of the gazette, then its albums from the newest day`() {
        val trip = album("trips:t1", "Voyage", "2026-10", day = "2026-10-03")
        val party = album("events:e1", "Fête", "2026-11", day = "2026-11-08")
        val later = album("events:e2", "Repas", "2026-11", day = "2026-11-20")
        val moments = album("moments:2026-11", "", "2026-11", day = "2026-11-01")
        val empty = album("events:e3", "Vide", "2026-11", count = 0)
        val feed = feedPhotoAlbums(listOf(news("a", "2026-11-17T10:00:00Z")), "kid1")
        val sections = albumListSections(listOf(trip, party, later, moments, empty), feed, AlbumFilter.All, "", label)
        assertEquals(listOf(YearMonth.of(2026, 11), YearMonth.of(2026, 10)), sections.map { it.month })
        assertEquals(listOf("moments:2026-11", "feed-2026-11", "events:e2", "events:e1"), sections.first().tiles.map { it.key })
        assertEquals(listOf("trips:t1"), sections[1].tiles.map { it.key })
        assertTrue(albumListSections(emptyList(), emptyList(), AlbumFilter.All, "", label).isEmpty())
    }

    @Test
    fun `the tags keep one kind, Moments with the photos of the gazette`() {
        val all = listOf(
            album("trips:t1", "Voyage", "2026-10"),
            album("events:e1", "Fête", "2026-11"),
            album("moments:2026-11", "", "2026-11"),
        )
        val feed = feedPhotoAlbums(listOf(news("a", "2026-11-17T10:00:00Z")), "kid1")
        fun keys(filter: AlbumFilter) = albumListSections(all, feed, filter, "", label).flatMap { s -> s.tiles.map { it.key } }
        assertEquals(listOf("events:e1"), keys(AlbumFilter.Events))
        assertEquals(listOf("trips:t1"), keys(AlbumFilter.Trips))
        assertEquals(listOf("moments:2026-11", "feed-2026-11"), keys(AlbumFilter.Moments))
    }

    @Test
    fun `the Qui est-ce have their own tag, and under Tout show only in a search`() {
        val all = listOf(album("moments:2026-11", "", "2026-11"), album("whoisit:all", "", "2026-12", author = "Lou"))
        fun keys(filter: AlbumFilter, query: String = "") =
            albumListSections(all, emptyList(), filter, query, label, "Qui est-ce ?").flatMap { s -> s.tiles.map { it.key } }
        assertEquals(listOf("moments:2026-11"), keys(AlbumFilter.All))
        assertEquals(listOf("moments:2026-11"), keys(AlbumFilter.Moments))
        assertEquals(listOf("whoisit:all"), keys(AlbumFilter.WhoIsIt))
        assertEquals(listOf("whoisit:all"), keys(AlbumFilter.All, "qui est"))
        assertEquals(listOf("whoisit:all"), AlbumListUiState(albums = all).whoIsIt.map { it.key })
        assertTrue(AlbumListUiState(albums = all.take(1)).whoIsIt.isEmpty())
    }

    @Test
    fun `the search finds a name, a month or a person, without accents nor case`() {
        val all = listOf(
            album("events:e1", "Fête de l'été", "2026-07", author = "Noé"),
            album("trips:t1", "Corse", "2026-08", author = "Lou"),
            album("moments:2026-11", "", "2026-11", author = "Sam"),
        )
        fun keys(query: String) = albumListSections(all, emptyList(), AlbumFilter.All, query, label).flatMap { s -> s.tiles.map { it.key } }
        assertEquals(listOf("events:e1"), keys("ete"))
        assertEquals(listOf("events:e1"), keys("  NOE "))
        assertEquals(listOf("moments:2026-11"), keys("november"))
        assertEquals(listOf("trips:t1"), keys("corse lou"))
        assertTrue(keys("rien").isEmpty())
    }

    @Test
    fun `with the fil, a surprise trip never shows in Albums, even for who follows it`() {
        val today = LocalDate.of(2027, 7, 25)
        val open = TestTrips.trip("t1")
        val surprise = TestTrips.trip("t2", readers = listOf("adult1", "adult2"))
        assertEquals(listOf("t1", "t2"), albumCandidates(listOf(open, surprise), emptyList(), TestFamily.family, "adult1", today).map { it.id }.sorted())
        assertEquals(listOf("t1"), albumCandidates(listOf(open, surprise), emptyList(), TestFamily.family, "adult1", today, hideSurprises = true).map { it.id })
    }
}
