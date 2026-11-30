package fr.familia.app.feature.albums

import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.concerns
import fr.familia.app.feature.events.album.eventAlbumFolder
import fr.familia.app.feature.trips.photos.tripAlbumFolder
import java.time.LocalDate
import java.time.YearMonth

/** One album the member can open: a trip they follow or an event that concerns them. */
data class AlbumEntry(
    val kind: Kind,
    val id: String,
    val title: String,
    /** The first day of the trip, or the day of the event. */
    val date: LocalDate,
    val photoCount: Int = 0,
    /** The thumbnail of the newest photo. */
    val coverThumb: String? = null,
    /** Who added the newest photo. */
    val coverAuthor: String? = null,
) {
    enum class Kind { Trip, Event }

    val folder: String get() = if (kind == Kind.Trip) tripAlbumFolder(id) else eventAlbumFolder(id)
}

data class AlbumsUiState(
    val loading: Boolean = true,
    /** Only the albums with photos, the most recent first. */
    val albums: List<AlbumEntry> = emptyList(),
    /** The months of these albums, newest first: each opens its diaporama of the month. */
    val months: List<YearMonth> = emptyList(),
    /** Se souvenir en un seul lieu (récit 71): the « Photos du fil » of each month, newest first. */
    val feedAlbums: List<FeedPhotoAlbum> = emptyList(),
) {
    val isEmpty: Boolean get() = albums.isEmpty() && feedAlbums.isEmpty()
}

/** How far back the screen looks, and how many albums it listens to at most. */
const val ALBUMS_MONTHS_BACK = 12L
const val ALBUMS_MAX = 40

/**
 * The albums [memberId] can see, before any photo is read: the trips they follow and the events
 * of the last year that concern them, already started, the most recent first.
 */
fun albumCandidates(
    trips: List<Trip>,
    events: List<Event>,
    family: Family,
    memberId: String,
    today: LocalDate,
    /** With the fil (récit 71), like its cards: a trip hidden from someone (a surprise) never shows. */
    hideSurprises: Boolean = false,
): List<AlbumEntry> {
    val me = family.members.firstOrNull { it.id == memberId } ?: return emptyList()
    val since = today.minusMonths(ALBUMS_MONTHS_BACK)
    val fromTrips = trips.filter { !it.startDate.isAfter(today) && !it.endDate.isBefore(since) }
        .filter { trip -> !hideSurprises || family.members.all { it.id in trip.readerIds } }
        .map { AlbumEntry(AlbumEntry.Kind.Trip, it.id, it.title, it.startDate) }
    val fromEvents = events.filter { !it.date.isAfter(today) && !it.date.isBefore(since) && concerns(it.target, me, family) }
        .map { AlbumEntry(AlbumEntry.Kind.Event, it.id, it.title, it.date) }
    return (fromTrips + fromEvents).sortedWith(compareByDescending<AlbumEntry> { it.date }.thenBy { it.title.lowercase() }).take(ALBUMS_MAX)
}

/** Keeps the albums with photos, each with its count and its newest photo, and lists their months. */
fun albumsState(candidates: List<AlbumEntry>, photos: List<List<AlbumPhoto>>): AlbumsUiState {
    val albums = candidates.zip(photos).mapNotNull { (entry, list) ->
        // The repository gives the newest first.
        list.firstOrNull()?.let { entry.copy(photoCount = list.size, coverThumb = it.thumbnailPath, coverAuthor = it.authorName) }
    }
    return AlbumsUiState(
        loading = false,
        albums = albums,
        months = albums.map { YearMonth.from(it.date) }.distinct().sortedDescending(),
    )
}
