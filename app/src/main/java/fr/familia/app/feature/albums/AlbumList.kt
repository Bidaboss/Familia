package fr.familia.app.feature.albums

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.album.AlbumIndexRepository
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.GoodNewsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

/** The thin tags on top of Albums (spec Albums v2, « comme dans la gazette »). */
enum class AlbumFilter { All, Events, Trips, Moments, WhoIsIt }

/** A tile of the list: an album the server keeps, or the « Photos de la gazette » of a month (Bonnes nouvelles). */
sealed interface AlbumListTile {
    val key: String

    data class Indexed(val album: IndexedAlbum) : AlbumListTile {
        override val key: String get() = album.family?.let { "${it.id}/${album.key}" } ?: album.key
    }

    data class Feed(val album: FeedPhotoAlbum) : AlbumListTile {
        override val key: String get() = "feed-${album.month}"
    }
}

/** One month of Albums, its tiles in a grid of 2. */
data class AlbumListSection(val month: YearMonth, val tiles: List<AlbumListTile>)

data class AlbumListUiState(
    val loading: Boolean = true,
    val albums: List<IndexedAlbum> = emptyList(),
    /** The photos of the Bonnes nouvelles of each month (récit 71), which the index does not hold. */
    val feed: List<FeedPhotoAlbum> = emptyList(),
    val filter: AlbumFilter = AlbumFilter.All,
    val query: String = "",
    /** The albums could not be read (REG-15): with nothing to show, the error, not « aucun album ». */
    val failed: Boolean = false,
) {
    val isEmpty: Boolean get() = albums.none { it.photoCount > 0 || it.kind == AlbumKind.Custom } && feed.isEmpty()

    /** The albums of the « Qui est-ce ? »: one per family that has some. Their tag shows only with one. */
    val whoIsIt: List<IndexedAlbum> get() = albums.filter { it.kind == AlbumKind.WhoIsIt && it.photoCount > 0 }

    /** The month of the diaporama: the current one if it has an album of an event or a trip, else the newest. */
    fun slideshowMonth(today: LocalDate): YearMonth? {
        val months = albums.filter { it.kind == AlbumKind.Event || it.kind == AlbumKind.Trip }.map { it.month }.distinct().sortedDescending()
        return months.firstOrNull { it == YearMonth.from(today) } ?: months.firstOrNull()
    }
}

/** Lower case, without accents: « Été » finds « ete ». */
fun searchable(text: String): String =
    Normalizer.normalize(text.trim().lowercase(Locale.FRENCH), Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "")

/**
 * The albums and the « Photos de la gazette » by month, newest month first, kept by [filter] and
 * [query] (an album's name, the month of a Moments, who added its newest photo or published in
 * the gazette). In a month: Moments, the photos of the gazette, then the albums from the newest day.
 * The « Qui est-ce ? » have their own tag: under « Tout », their album shows only in a search.
 * An album without any photo is left out, but an album made by hand (still empty) shows.
 */
fun albumListSections(
    albums: List<IndexedAlbum>,
    feed: List<FeedPhotoAlbum>,
    filter: AlbumFilter,
    query: String,
    /** « novembre 2026 », as the screen names a month. */
    monthLabel: (YearMonth) -> String,
    /** « Qui est-ce ? », as the screen names their album. */
    whoIsItTitle: String = "",
): List<AlbumListSection> {
    val words = searchable(query).split(' ').filter { it.isNotEmpty() }
    fun found(vararg texts: String?): Boolean {
        val hay = searchable(texts.filterNotNull().joinToString(" "))
        return words.all { it in hay }
    }
    val kept = albums
        .filter { it.photoCount > 0 || it.kind == AlbumKind.Custom }
        .filter {
            when (filter) {
                AlbumFilter.All -> it.kind != AlbumKind.WhoIsIt || words.isNotEmpty()
                AlbumFilter.Events -> it.kind == AlbumKind.Event
                AlbumFilter.Trips -> it.kind == AlbumKind.Trip
                AlbumFilter.Moments -> it.kind == AlbumKind.Moments
                AlbumFilter.WhoIsIt -> it.kind == AlbumKind.WhoIsIt
            }
        }
        .filter { found(if (it.kind == AlbumKind.WhoIsIt) whoIsItTitle else it.title, monthLabel(it.month), it.coverAuthor) }
    val keptFeed = feed
        .filter { filter == AlbumFilter.All || filter == AlbumFilter.Moments }
        .filter { found(monthLabel(it.month), *it.authorNames.toTypedArray()) }
    val byMonth = kept.groupBy { it.month }
    val feedByMonth = keptFeed.associateBy { it.month }
    val order = compareBy<IndexedAlbum> { if (it.kind == AlbumKind.Moments) 0 else 1 }
        .thenByDescending { it.date }
        .thenBy { it.title.lowercase(Locale.FRENCH) }
    return (byMonth.keys + feedByMonth.keys).distinct().sortedDescending().map { month ->
        val albumsOfMonth = byMonth[month].orEmpty().sortedWith(order)
        val moments = albumsOfMonth.filter { it.kind == AlbumKind.Moments }.map { AlbumListTile.Indexed(it) }
        val others = albumsOfMonth.filter { it.kind != AlbumKind.Moments }.map { AlbumListTile.Indexed(it) }
        AlbumListSection(month, moments + listOfNotNull(feedByMonth[month]?.let { AlbumListTile.Feed(it) }) + others)
    }
}

/** Another family of a member of several (récit 145): its albums, and who the member is there. */
class AlbumsSource(val tag: fr.familia.app.core.family.FamilyTag, val index: AlbumIndexRepository, val meId: String)

/**
 * Plusieurs familles (récit 145): the albums of each family, marked with it; those of another family
 * show without their cover (its photos are read once that family is open). Nothing changes for a
 * member of one family.
 */
internal fun withOtherFamilies(
    mine: List<IndexedAlbum>,
    openTag: fr.familia.app.core.family.FamilyTag?,
    extra: List<IndexedAlbum>,
): List<IndexedAlbum> = if (openTag == null || extra.isEmpty()) mine else mine.map { it.copy(family = openTag) } + extra

/** « Albums » v2 (récit 130): the albums the server keeps, read live, a cover and a count each. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AlbumListViewModel(
    private val index: AlbumIndexRepository?,
    goodNews: GoodNewsRepository?,
    private val memberId: String,
    private val today: LocalDate,
    now: Instant = Instant.now(),
) : ViewModel() {
    private val filter = MutableStateFlow(AlbumFilter.All)
    private val query = MutableStateFlow("")
    private val tries = MutableStateFlow(0)

    /** Plusieurs familles (récit 145): the open family's mark and the member's other families. */
    private val others = MutableStateFlow<Pair<fr.familia.app.core.family.FamilyTag?, List<AlbumsSource>>>(null to emptyList())

    /** The other families of a member of several, found once signed in; never for a member of one. */
    fun setOtherFamilies(open: fr.familia.app.core.family.FamilyTag, sources: List<AlbumsSource>) {
        others.value = open to sources
    }

    val uiState: StateFlow<AlbumListUiState> = if (index == null) {
        MutableStateFlow(AlbumListUiState(loading = false)) // Firebase not configured (previews).
    } else {
        // « Réessayer » opens the listener again; a failure is kept apart from « aucun album ».
        val own = tries.flatMapLatest {
            index.observeAlbums(memberId).map { it to false }
                .catch { e -> if (e is CancellationException) throw e else emit(emptyList<IndexedAlbum>() to true) }
        }
        val albums = combine(own, others.flatMapLatest { (openTag, sources) ->
            if (sources.isEmpty()) {
                flowOf(openTag to emptyList())
            } else {
                combine(
                    sources.map { source ->
                        source.index.observeAlbums(source.meId)
                            .map { list -> list.map { it.copy(family = source.tag) } }
                            .catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
                    },
                ) { parts -> openTag to parts.flatMap { it } }
            }
        }) { (mine, failed), (openTag, extra) -> withOtherFamilies(mine, openTag, extra) to failed }
        val fromFeed = goodNews?.observeBetween(
            today.minusMonths(FEED_MONTHS_BACK).withDayOfMonth(1).atStartOfDay(FAMILY_ZONE).toInstant(),
            now.plusSeconds(DAY_SECONDS),
        )?.map { feedPhotoAlbums(it, memberId) }
            ?.catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
            ?: flowOf(emptyList())
        combine(albums, fromFeed, filter, query) { (a, failed), f, fi, q -> AlbumListUiState(false, a, f, fi, q, failed) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AlbumListUiState())
    }

    /** « Réessayer » after the albums failed to load. */
    fun retry() {
        tries.value++
    }

    fun setFilter(value: AlbumFilter) {
        filter.value = value
    }

    fun setQuery(value: String) {
        query.value = value
    }

    /**
     * « ＋ Nouvel album » named [title] (Q3 de PRODUIT): seen by the whole family, empty at first.
     * [onCreated] opens it at once, even offline (the album then waits in the queue).
     */
    fun createAlbum(title: String, onCreated: (String) -> Unit, onFailed: () -> Unit) {
        val repository = index ?: return
        viewModelScope.launch {
            val key = try {
                repository.createAlbum(title, memberId, today)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            if (key != null) onCreated(key) else onFailed()
        }
    }

    private companion object {
        /** A photo dated a little ahead by the server clock still shows. */
        const val DAY_SECONDS = 86_400L
        const val FEED_MONTHS_BACK = 12L
    }
}
