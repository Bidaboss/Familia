package fr.familia.app.core.album

import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

/**
 * Albums v2 (récit 130): the albums the server keeps in `albums/{albumKey}` and the photos it
 * indexes in `albumPhotos/{key}` (docs/data-model.md). A phone only reads them here; the photos
 * themselves stay where they were sent (events, trips, the gazette).
 */
enum class AlbumKind(val prefix: String) {
    Event("events"),
    Trip("trips"),
    Moments("moments"),
    Custom("custom"),
    ;

    companion object {
        fun ofKey(albumKey: String): AlbumKind? = entries.firstOrNull { albumKey.startsWith("${it.prefix}:") }
    }
}

/** One album of the list: one cover and one count, never its photos. */
data class IndexedAlbum(
    /** « events:e1 », « trips:t1 », « moments:2026-11 », « custom:a1 ». */
    val key: String,
    val kind: AlbumKind,
    /** The event, the trip, the month (AAAA-MM) or the album made by hand. */
    val refId: String,
    /** Empty for Moments: the screen names it after its month. */
    val title: String,
    /** The day of the event, the first day of the trip, the first of the month. */
    val date: LocalDate?,
    val month: YearMonth,
    val photoCount: Int,
    val coverThumb: String? = null,
    val coverAuthor: String? = null,
    /** Seen only by its readers (a trip, an event « pour quelques membres »), not by the whole family. */
    val restricted: Boolean = false,
    /** False for a trip that is a surprise for someone, or a coup de main: no photo moves in or out. */
    val movable: Boolean = true,
)

/** One photo of an album, as the server indexed it. */
data class IndexedPhoto(
    val key: String,
    val albumKey: String,
    /** The photo reduced (≈ 1600 px), for the full screen. */
    val path: String,
    /** Its thumbnail (≈ 400 px), for the grid. */
    val thumbPath: String,
    val authorId: String,
    val authorName: String,
    /** When it was taken, else when it was added: the order of the grid, newest first. */
    val shotAt: Instant?,
    /** The thread of its J'aime and comments (gazetteThreads). */
    val threadId: String,
)

/** A page of photos, and where the next one starts (null: it was the last). */
data class AlbumPhotoPage(val photos: List<IndexedPhoto>, val next: Any?)

/** How many photos a page of the grid loads (spec, Performance n° 2). */
const val ALBUM_PAGE_SIZE = 30

interface AlbumIndexRepository {
    /** Every album [memberId] sees, live: those of the whole family, and those they are a reader of. */
    fun observeAlbums(memberId: String): Flow<List<IndexedAlbum>>

    /** The album [albumKey], live; null once it is gone or never was. */
    fun observeAlbum(albumKey: String): Flow<IndexedAlbum?>

    /**
     * One page of the photos of [album], newest first, after [after] (null: the first page). An
     * album only some see is read with [memberId], as the rules ask.
     */
    suspend fun photoPage(album: IndexedAlbum, memberId: String, after: Any?, size: Int = ALBUM_PAGE_SIZE): AlbumPhotoPage
}
