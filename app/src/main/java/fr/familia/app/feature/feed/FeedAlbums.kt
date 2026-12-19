package fr.familia.app.feature.feed

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.album.AlbumPhotoRepository
import fr.familia.app.core.data.EventRepository
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.TripRepository
import fr.familia.app.core.data.gazetteThreadId
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.concerns
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.formatTime
import fr.familia.app.feature.events.album.eventAlbumFolder
import fr.familia.app.feature.trips.photos.tripAlbumFolder
import fr.familia.app.feature.yearago.MemoryAlbum
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** An album the fil may read: an event of the Planning or a trip, and its folder of photos. */
data class FeedAlbum(val album: MemoryAlbum, val folder: String, val date: LocalDate)

/** An album whose event or trip is older than the window by more than this still gets new photos. */
const val FEED_ALBUM_MARGIN_DAYS = 30L

/** The albums the fil listens to, at most: one listener each. */
const val FEED_ALBUMS_MAX = 20

/**
 * The albums [meId] can read and the fil may show, before any photo is read (récit 67): the events
 * that concern them and the trips the whole family follows, from [since] less a margin up to
 * [today], the most recent first. A trip hidden from someone (a surprise, readerIds) never shows,
 * even to those who follow it: a phone shown around must never give it away.
 */
fun feedAlbums(trips: List<Trip>, events: List<Event>, family: Family, meId: String, since: LocalDate, today: LocalDate): List<FeedAlbum> {
    val me = family.members.firstOrNull { it.id == meId } ?: return emptyList()
    val from = since.minusDays(FEED_ALBUM_MARGIN_DAYS)
    val fromTrips = trips
        .filter { trip -> family.members.all { it.id in trip.readerIds } && !trip.startDate.isAfter(today) && !trip.endDate.isBefore(from) }
        .map { FeedAlbum(MemoryAlbum(MemoryAlbum.Kind.Trip, it.id, it.title), tripAlbumFolder(it.id), it.startDate) }
    val fromEvents = events
        .filter { !it.date.isAfter(today) && !it.date.isBefore(from) && concerns(it.target, me, family) }
        .map { FeedAlbum(MemoryAlbum(MemoryAlbum.Kind.Event, it.id, it.title), eventAlbumFolder(it.id), it.date) }
    return (fromTrips + fromEvents)
        .sortedWith(compareByDescending<FeedAlbum> { it.date }.thenBy { it.folder })
        .take(FEED_ALBUMS_MAX)
}

/**
 * The cards of the photos: one per album and per day they were added (in Paris), the photos added
 * since [since] only, newest first, [limit] cards at most. A photo just sent, with no server time
 * yet, waits for it.
 */
fun albumCards(albums: List<FeedAlbum>, photos: List<List<AlbumPhoto>>, since: Instant, limit: Int): List<AlbumFeedCard> =
    albums.zip(photos).flatMap { (album, list) ->
        list.filter { it.createdAt?.isBefore(since) == false }
            .groupBy { it.createdAt!!.atZone(FAMILY_ZONE).toLocalDate() }
            .map { (day, ofDay) -> AlbumFeedCard(album, day, ofDay.sortedByDescending { it.createdAt }) }
    }
        .sortedWith(compareByDescending<AlbumFeedCard> { it.at }.thenBy { it.key })
        .take(limit)

/**
 * « Nouvelles photos » (récit 67): the photos added to the albums of the events and of the trips,
 * grouped by album and by day. [tripsOn] and [eventsOn] follow the switches of the modules.
 */
class AlbumFeedSource(
    private val trips: TripRepository?,
    private val events: EventRepository,
    private val albums: AlbumPhotoRepository,
    private val family: Family,
    private val meId: String,
    private val today: LocalDate,
    private val tripsOn: Boolean,
    private val eventsOn: Boolean,
) : FeedSource {
    @OptIn(ExperimentalCoroutinesApi::class)
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> {
        val sinceDay = window.since.atZone(FAMILY_ZONE).toLocalDate()
        val followed = if (tripsOn && trips != null) trips.observeFollowedTrips(meId).catch { emit(emptyList()) } else flowOf(emptyList())
        val recent = if (eventsOn) {
            events.observeBetween(sinceDay.minusDays(FEED_ALBUM_MARGIN_DAYS), today).catch { emit(emptyList()) }
        } else {
            flowOf(emptyList())
        }
        return combine(followed, recent) { trs, evts -> feedAlbums(trs, evts, family, meId, sinceDay, today) }
            .distinctUntilChanged()
            .flatMapLatest { list ->
                if (list.isEmpty()) {
                    flowOf(emptyList())
                } else {
                    // An album that cannot be read counts as empty: the rest of the fil still shows.
                    combine(list.map { album -> albums.observePhotos(album.folder).catch { e -> if (e is CancellationException) throw e else emit(emptyList()) } }) { it.toList() }
                        .map { photos -> albumCards(list, photos, window.since, window.limit) }
                }
            }
    }
}

class AlbumFeedCard(
    val album: FeedAlbum,
    val day: LocalDate,
    /** Newest first, never empty. */
    val photos: List<AlbumPhoto>,
) : FeedCard {
    override val key: String = "album:${album.folder}:$day"

    /** J'aime and comments on its thread (récit 115). */
    override val social: FeedSocial = FeedSocial(gazetteThreadId(key), title = R.string.feed_detail_photos, dark = true)
    override val at: Instant = photos.first().createdAt ?: Instant.EPOCH
    override val authorId: String = photos.first().authorId

    /** Who added them, the newest first, each once. */
    val authorNames: List<String> get() = photos.map { it.authorName }.distinct()

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val tone = FeedTone.Green
        val newest = photos.first()
        val names = authorNames
        val openAlbum = { navigation.onOpenAlbumPhoto(album.album, newest.id) }
        val dark = LocalFeedDetailDark.current
        val header: @Composable () -> Unit = {
            FeedHeader(
                member = context.member(newest.authorId),
                name = if (names.size == 1) names.first() else pluralStringResource(R.plurals.feed_album_authors, names.size - 1, names.first(), names.size - 1),
                action = pluralStringResource(
                    if (names.size == 1) R.plurals.feed_action_album_one else R.plurals.feed_action_album_many,
                    photos.size,
                    photos.size,
                ),
                emoji = "📷",
                time = formatTime(at.atZone(FAMILY_ZONE).toLocalTime()),
            )
        }
        if (!dark) {
            // The black detail on a touch.
            val name = if (names.size == 1) names.first() else pluralStringResource(R.plurals.feed_album_authors, names.size - 1, names.first(), names.size - 1)
            // The « ticket » v2 (spec-tuiles-gazette-v2, 04/12) with the thin band (AUDIT-2, 19/12): « a ajouté 23 photos
            // à l'album · 14 h 30 » in the band, the name of the album written once, in serif 20 under it, then the mosaic.
            val action = pluralStringResource(
                if (names.size == 1) R.plurals.gazette_band_album_one else R.plurals.gazette_band_album_many,
                photos.size,
                photos.size,
            )
            GazetteMemberTicket(
                member = context.member(newest.authorId),
                name = name,
                subtitle = action + " · " + formatTime(at.atZone(FAMILY_ZONE).toLocalTime()),
                emoji = "📷",
                onOpen = LocalFeedCardDetail.current ?: openAlbum,
                photos = { GazetteMosaic(photos.map { it.photoPath }) },
            ) {
                album.album.title.trim().takeIf { it.isNotEmpty() }?.let { title ->
                    Text(
                        title,
                        style = GazettePostStyle.copy(fontWeight = FontWeight.Bold),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Text(
                    pluralStringResource(R.plurals.gazette_album_added, photos.size, photos.size),
                    color = LocalGazettePalette.current.softText,
                    fontSize = FamSize.Note,
                    fontWeight = FontWeight.Bold,
                )
            }
            return
        }
        // In the black detail: the photos large, then who, the album, and the button to the whole album.
        FeedCardShell(
            tag = FeedTag.Photos,
            tone = tone,
            onOpen = if (dark) openAlbum else LocalFeedCardDetail.current ?: openAlbum,
            header = if (dark) null else header,
        ) {
            if (!dark) AlbumCaption(album.album.title)
            FeedPhotos(photos.map { it.photoPath })
            if (dark) {
                header()
                AlbumCaption(album.album.title)
                // From the publication, the whole album (spec-mosaique-v1, l'admin 30/11), on its newest photo.
                Button(
                    onClick = openAlbum,
                    shape = FamRadius.Circle,
                    colors = ButtonDefaults.buttonColors(containerColor = AlbumButtonCream, contentColor = AlbumButtonBrown),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) {
                    Text(
                        pluralStringResource(R.plurals.feed_album_open_all, photos.size, photos.size),
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** The button « Voir l'album complet », cream with a dark brown text on the black of the detail. */
private val AlbumButtonCream = Color(0xF2FFFAF2)
private val AlbumButtonBrown = Fam.Ink

/**
 * « Album · Anniversaire », the name of the event or of the trip as the text of a publication, said to
 * be an album (retour d'essai du 30/11): « Album » in bold, on the same line, so the card does not grow.
 */
@Composable
private fun AlbumCaption(title: String) {
    val label = stringResource(R.string.feed_album_label)
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(label) }
            append(albumCaptionSeparator(title))
        },
        style = MaterialTheme.typography.bodyLarge,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
}

/** What follows « Album »: « · » and the title, or nothing for an album without a name. */
internal fun albumCaptionSeparator(title: String): String = title.trim().takeIf { it.isNotEmpty() }?.let { " · $it" }.orEmpty()
