package fr.familia.app.feature.albums

import android.content.Context
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.album.IndexedPhoto
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.caresFor
import fr.familia.app.core.model.isOwner
import java.time.LocalDate
import java.time.YearMonth

/*
 * Ranger et supprimer les photos d'un album (spec Albums v2, « Sélection multiple et déplacement »,
 * « Déplacer : UNE seule feuille », « Droits »): who may, where a photo may go, and the three
 * albums used last. The security rules check the same thing (isAlbumPhotoRemover,
 * isAlbumMoveTarget), so hiding a button is never the only protection.
 */

/** The longest name of an album made by hand, as the rules allow (isAlbumTitle). */
const val ALBUM_TITLE_MAX = 60

/**
 * True when [me] may move or remove a photo added by [authorId]: its author, a responsible adult or
 * the chef de foyer of the child who added it, the admin principal; never the photo of another
 * adult (récit 121, DEV-ALBUMS-2).
 */
fun Family.managesAlbumPhoto(me: Member, authorId: String): Boolean =
    authorId == me.id || isOwner(me) || members.firstOrNull { it.id == authorId }?.let { caresFor(me, it) } == true

/** What [me] may do with one photo of [album]. */
data class AlbumPhotoRights(val move: Boolean, val remove: Boolean) {
    val any: Boolean get() = move || remove

    companion object {
        val None = AlbumPhotoRights(move = false, remove = false)

        fun of(manages: Boolean, album: IndexedAlbum, photo: IndexedPhoto) = AlbumPhotoRights(
            move = manages && album.movable && photo.movable,
            remove = manages && photo.source.removable,
        )
    }
}

/**
 * « Changer la couverture » (récit 136): any adult who sees [album], never a child, never a trip that
 * is a surprise for someone (no change there may give it away). The rules check the same thing.
 */
fun canChooseAlbumCover(me: Member, album: IndexedAlbum): Boolean =
    me.profile == MemberProfile.Adult && !(album.kind == AlbumKind.Trip && !album.movable)

/** The month of a photo for its Moments: when it was taken, else this month. */
fun momentsMonth(photo: IndexedPhoto?, today: LocalDate): YearMonth =
    photo?.shotAt?.let { YearMonth.from(it.atZone(FAMILY_ZONE)) } ?: YearMonth.from(today)

/** The Moments of [month], before the server made it (its first photo makes it). */
fun momentsAlbum(month: YearMonth): IndexedAlbum = IndexedAlbum(
    key = "${AlbumKind.Moments.prefix}:$month",
    kind = AlbumKind.Moments,
    refId = month.toString(),
    title = "",
    date = month.atDay(1),
    month = month,
    photoCount = 0,
)

/**
 * The albums a photo of [from] may go to: any album that takes photos (never a surprise trip nor a
 * coup de main, never an event only some see), the Moments of [month] even before it exists, never
 * [from] itself. Newest first.
 */
fun moveTargets(albums: List<IndexedAlbum>, from: IndexedAlbum?, month: YearMonth): List<IndexedAlbum> {
    val open = albums.filter { it.movable && !(it.kind == AlbumKind.Event && it.restricted) }
    val withMoments = if (open.any { it.key == momentsAlbum(month).key }) open else open + momentsAlbum(month)
    return withMoments
        .filter { it.key != from?.key }
        .sortedWith(compareByDescending<IndexedAlbum> { it.month }.thenByDescending { it.date })
}

/**
 * What the sheet « Déplacer N photos » lists: the albums found by [query] among all [targets], or,
 * without a query, the Moments of [month] then the three albums used last ([recent], newest first),
 * else the three newest.
 */
fun moveSheetAlbums(
    targets: List<IndexedAlbum>,
    recent: List<String>,
    month: YearMonth,
    query: String,
    /** « Photos de novembre », as the screen names an album. */
    titleOf: (IndexedAlbum) -> String,
): List<IndexedAlbum> {
    val words = searchable(query).split(' ').filter { it.isNotEmpty() }
    if (words.isNotEmpty()) {
        return targets.filter { album -> searchable(titleOf(album)).let { hay -> words.all { it in hay } } }
    }
    val moments = targets.firstOrNull { it.key == momentsAlbum(month).key }
    val used = recent.mapNotNull { key -> targets.firstOrNull { it.key == key } }.filter { it != moments }
    val others = (used.ifEmpty { targets.filter { it != moments } }).take(RECENT_ALBUMS)
    return listOfNotNull(moments) + others
}

/** How many « Derniers albums utilisés » the sheet shows. */
const val RECENT_ALBUMS = 3

/** The albums this phone moved photos into last, newest first (« Derniers albums utilisés »). */
class RecentAlbums(context: Context) {
    private val prefs = context.getSharedPreferences("familia_albums", Context.MODE_PRIVATE)

    fun keys(): List<String> = prefs.getString(KEY, null).orEmpty().split(',').filter { it.isNotBlank() }

    fun used(albumKey: String) {
        val keys = (listOf(albumKey) + keys().filter { it != albumKey }).take(KEPT)
        prefs.edit().putString(KEY, keys.joinToString(",")).apply()
    }

    private companion object {
        const val KEY = "recent"

        /** A few more than shown, for when one is gone. */
        const val KEPT = 6
    }
}
