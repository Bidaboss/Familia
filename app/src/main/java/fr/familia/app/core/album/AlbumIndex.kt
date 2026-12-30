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

    /** The one album of every « Qui est-ce ? » (« whoisit:all », l'admin, 30/12). */
    WhoIsIt("whoisit"),
    Custom("custom"),
    ;

    companion object {
        fun ofKey(albumKey: String): AlbumKind? = entries.firstOrNull { albumKey.startsWith("${it.prefix}:") }
    }
}

/** One album of the list: one cover and one count, never its photos. */
data class IndexedAlbum(
    /** « events:e1 », « trips:t1 », « moments:2026-11 », « whoisit:all », « custom:a1 ». */
    val key: String,
    val kind: AlbumKind,
    /** The event, the trip, the month (AAAA-MM) or the album made by hand. */
    val refId: String,
    /** Empty for Moments and the « Qui est-ce ? »: the screen names them. */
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
    /** Who made an album by hand (« ＋ Nouvel album »): they rename and remove it. Null otherwise. */
    val creatorId: String? = null,
    /** « Changer la couverture » (récit 136): the line of the photo chosen; null, the newest (automatic). */
    val coverPhotoKey: String? = null,
    /** When the server last read it again (a photo added, moved or removed): récit 148. */
    val updatedAt: Instant? = null,
    /** Plusieurs familles (récit 145): the family of the album, for a member of several; null otherwise. */
    val family: fr.familia.app.core.family.FamilyTag? = null,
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
    val source: PhotoSource = PhotoSource.Event,
    /** Its record of origin: « events/e1/photos/m1_3 », « gazettePosts/p1 », « whoIsIt/w1 ». */
    val sourcePath: String = "",
    /** False in or from an album only some see: it never moves. */
    val movable: Boolean = true,
    /**
     * A video of an event or a trip (récit 120): its length; [path] is then its MP4. Null for a photo,
     * and for a video of the gazette, whose publication keeps no length.
     */
    val videoMs: Long? = null,
    /** When its line was written, so when it arrived in the albums (récit 148); null for an old line. */
    val createdAt: Instant? = null,
) {
    /** A video: of an album (with its length), or of a publication of the gazette (its .mp4 only, bug 20/12). */
    val isVideo: Boolean get() = videoMs != null || path.endsWith(".mp4")
}

/** Where a photo of an album was sent from. */
enum class PhotoSource(val code: String) {
    Event("event"),
    Trip("trip"),
    Post("post"),
    WhoIsIt("whoisit"),
    ;

    /** Removed from Albums: an event's or a trip's with its record, a publication's by its line; never a devinette's. */
    val removable: Boolean get() = this != WhoIsIt

    companion object {
        fun of(code: String?): PhotoSource = entries.firstOrNull { it.code == code } ?: Event
    }
}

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

    /**
     * Moves each photo of [moves] (its key → the album it goes to) in one write (spec, Performance
     * n° 7), signed by [memberId]: only the album of each line changes, never a file.
     */
    suspend fun movePhotos(moves: Map<String, String>, memberId: String)

    /**
     * « ＋ Nouvel album » named [title] (Q3), dated [today]; returns its key at once, the album
     * already in the phone's copy (offline it waits in the queue, before the moves that follow).
     */
    suspend fun createAlbum(title: String, memberId: String, today: LocalDate): String

    suspend fun renameAlbum(albumKey: String, title: String)

    suspend fun deleteAlbum(albumKey: String)

    /** « Mettre en couverture » [photoKey], or back to the automatic cover with null (récit 136). */
    suspend fun setCover(albumKey: String, photoKey: String?) {}

    /**
     * Removes [photos] in one write: a photo of an event or a trip with its record (the server then
     * removes its files), a photo of a publication by its line (Q4: the server takes it out of the
     * publication). A photo of « Qui est-ce ? » is never removed here.
     */
    suspend fun deletePhotos(photos: List<IndexedPhoto>)
}
