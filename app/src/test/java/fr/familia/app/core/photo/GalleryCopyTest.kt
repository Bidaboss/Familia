package fr.familia.app.core.photo

import fr.familia.app.core.album.AlbumIndexRepository
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.AlbumPhotoPage
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.album.IndexedPhoto
import fr.familia.app.core.album.PhotoSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/** Récit 148: the photos of the others go in the gallery by themselves. Fictional members. */
class GalleryCopyTest {

    private val since = Instant.parse("2026-12-06T20:00:00Z")
    private fun at(minutes: Long): Instant = since.plusSeconds(minutes * 60)

    private fun album(key: String, updatedAt: Instant?, count: Int = 3) = IndexedAlbum(
        key = key, kind = AlbumKind.Moments, refId = key, title = "", date = LocalDate.of(2026, 12, 1),
        month = YearMonth.of(2026, 12), photoCount = count, updatedAt = updatedAt,
    )

    private fun photo(
        key: String,
        author: String = "adult2",
        createdAt: Instant? = at(10),
        source: PhotoSource = PhotoSource.Post,
        videoMs: Long? = null,
        album: String = "moments:2026-12",
    ) = IndexedPhoto(
        key = key, albumKey = album, path = "p/$key.jpg", thumbPath = "p/$key-thumb.jpg", authorId = author,
        authorName = author, shotAt = createdAt, threadId = "t", source = source, videoMs = videoMs, createdAt = createdAt,
    )

    @Test
    fun `only the albums the server read again since the last look`() {
        val albums = listOf(album("a", at(5)), album("b", at(-5)), album("c", null), album("d", at(6), count = 0))
        assertEquals(listOf("a"), albumsToRead(albums, since).map { it.key })
    }

    @Test
    fun `the photos of the others, arrived since it is on, never copied, never a video nor a Qui est-ce`() {
        val photos = listOf(
            photo("new"),
            photo("mine", author = "adult1"),
            photo("before", createdAt = at(-1)),
            photo("old line", createdAt = null),
            photo("film", videoMs = 30_000),
            photo("guess", source = PhotoSource.WhoIsIt),
            photo("done"),
            photo("trip", source = PhotoSource.Trip),
            photo("new"),
        )
        assertEquals(listOf("new", "trip"), photosToCopy(photos, me = "adult1", since = since, copied = setOf("done")).map { it.key })
    }

    @Test
    fun `the next look starts after what was read, never past an album that failed`() {
        assertEquals(at(9), nextLastCheck(since, done = listOf(at(3), at(9)), failed = emptyList()))
        assertEquals(at(5).minusMillis(1), nextLastCheck(since, done = listOf(at(3), at(9)), failed = listOf(at(5), at(7))))
        // Nothing new: where it was.
        assertEquals(since, nextLastCheck(since, done = emptyList(), failed = emptyList()))
        assertEquals(since, nextLastCheck(since, done = emptyList(), failed = listOf(since.plusMillis(1))))
    }

    @Test
    fun `the name in the gallery keeps letters and digits only`() {
        assertEquals("familia-events-e1-photos-m1_3.jpg", galleryPhotoName("events/e1/photos/m1_3"))
    }

    @Test
    fun `a look copies each new photo once, even moved to another album, and skips a failed album next time`() = runTest {
        val moments = album("moments:2026-12", at(10))
        val trip = album("trips:t1", at(20))
        val repo = FakeIndex(
            listOf(moments, trip),
            mapOf(
                moments.key to listOf(photo("p1"), photo("p2", author = "adult1")),
                // p1 moved here too: one copy only.
                trip.key to listOf(photo("p1", album = trip.key), photo("p3", album = trip.key, source = PhotoSource.Trip)),
            ),
        )
        val saved = mutableListOf<String>()
        val copier = GalleryCopier(repo, FakeBytes(missing = setOf("p/p3.jpg"))) { p, _ -> saved += p.key; true }
        val (copied, next) = copier.run("adult1", GalleryCopyState(since, since, null), emptySet())
        assertEquals(listOf("p1"), copied)
        assertEquals(listOf("p1"), saved)
        // The trip failed (p3 unreadable): the next look starts before it, so it is read again.
        assertEquals(at(10), next)
        assertTrue(next.isBefore(at(20)))
    }

    private class FakeIndex(private val albums: List<IndexedAlbum>, private val photos: Map<String, List<IndexedPhoto>>) : AlbumIndexRepository {
        override fun observeAlbums(memberId: String): Flow<List<IndexedAlbum>> = flowOf(albums)
        override fun observeAlbum(albumKey: String): Flow<IndexedAlbum?> = flowOf(albums.firstOrNull { it.key == albumKey })
        override suspend fun photoPage(album: IndexedAlbum, memberId: String, after: Any?, size: Int) =
            AlbumPhotoPage(photos[album.key].orEmpty(), null)
        override suspend fun movePhotos(moves: Map<String, String>, memberId: String) = Unit
        override suspend fun createAlbum(title: String, memberId: String, today: LocalDate) = ""
        override suspend fun renameAlbum(albumKey: String, title: String) = Unit
        override suspend fun deleteAlbum(albumKey: String) = Unit
        override suspend fun deletePhotos(photos: List<IndexedPhoto>) = Unit
    }

    private class FakeBytes(private val missing: Set<String>) : PhotoStorage {
        override suspend fun upload(path: String, jpeg: ByteArray) = Unit
        override suspend fun downloadUrl(path: String) = path
        override suspend fun delete(path: String) = Unit
        override suspend fun bytes(path: String, maxBytes: Long): ByteArray? = if (path in missing) null else byteArrayOf(1)
    }
}
