package fr.familia.app.feature.albums

import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.data.GazetteLastComment
import fr.familia.app.core.data.GazetteThread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/** Les commentaires dans les albums (récit 130, PR 5): les fils des cartes de la gazette. Fictional first names only. */
class AlbumCommentsTest {
    private fun photo(at: String?, slot: Int = 1) = AlbumPhoto("events/e1", "a", "Ines", slot, at?.let(Instant::parse))

    private fun album(key: String) = IndexedAlbum(key, AlbumKind.ofKey(key)!!, key.substringAfter(':'), "", LocalDate.of(2026, 11, 21), YearMonth.of(2026, 11), 3)

    @Test
    fun `one thread a day of Paris on which photos came, the newest first, as the cards of the gazette`() {
        val threads = albumCommentThreads(
            "events/e1",
            listOf(
                photo("2026-11-21T10:00:00Z"),
                photo("2026-11-21T18:00:00Z", 2),
                // 23 h 30 UTC on the 21st is the 22nd in Paris.
                photo("2026-11-21T23:30:00Z", 3),
                photo(null, 4),
            ),
        )
        assertEquals(listOf("album:events:e1:2026-11-22", "album:events:e1:2026-11-21"), threads.map { it.threadId })
        assertEquals(LocalDate.of(2026, 11, 22), threads.first().day)
    }

    @Test
    fun `an event and a trip have their folder, Moments and an album made by hand none`() {
        assertEquals("events/e1", albumFolder(album("events:e1")))
        assertEquals("trips/t1", albumFolder(album("trips:t1")))
        assertNull(albumFolder(album("moments:2026-11")))
        assertNull(albumFolder(album("custom:a1")))
    }

    @Test
    fun `the count adds up the days, the 2 latest comments come from any of them, oldest of the two first`() {
        fun last(id: String, at: String) = GazetteLastComment(id, "a", "Ines", id, Instant.parse(at))
        val (count, latest) = mergedComments(
            listOf(
                GazetteThread(commentCount = 3, last = listOf(last("c2", "2026-11-22T09:00:00Z"), last("c3", "2026-11-22T11:00:00Z"))),
                GazetteThread(commentCount = 2, last = listOf(last("c1", "2026-11-22T10:00:00Z"))),
            ),
        )
        assertEquals(5, count)
        assertEquals(listOf("c1", "c3"), latest.map { it.id })
    }
}
