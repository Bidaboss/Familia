package fr.familia.app.feature.feed.publish

import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.PostPlace
import fr.familia.app.core.model.MonthDefi
import fr.familia.app.core.ui.PickGroup
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import java.time.LocalDate
import java.time.YearMonth

/** What « Publier dans la gazette » holds. [photos] are the content URIs chosen. */
data class PostForm(
    val text: String = "",
    val photos: List<String> = emptyList(),
    /** The videos chosen (récit 120), content URIs too: 2 at most, counted with the photos in the 20. */
    val videos: List<String> = emptyList(),
    val mentionIds: Set<String> = emptySet(),
    /** « Dire où je suis » (récit 117): the position of the moment and its town. */
    val place: PostPlace? = null,
    /** « 🏆 Défi » (récit 35 ter): the month of the défi this publication is shared for. */
    val defi: YearMonth? = null,
    /** « 🗓️ Événement » (Albums v2, Q1): the event whose album takes its photos; null: Moments. */
    val eventId: String? = null,
)

/** An event offered to « 🗓️ Événement »: one of the last days, seen by every member. */
data class PostEventOffer(val id: String, val title: String, val date: LocalDate)

/** How far back « 🗓️ Événement » looks: the photos of a party come the days after. */
const val POST_EVENT_DAYS_BACK = 7L

/** How many events « 🗓️ Événement » offers at most, the newest first. */
const val POST_EVENT_OFFERS_MAX = 8

/**
 * The events offered to a publication with photos (Q1): those of the last [POST_EVENT_DAYS_BACK]
 * days up to [today], whose album is open, never one « pour quelques membres » (a coup de main),
 * whose album the whole family does not see. The newest first.
 */
fun postEventOffers(events: List<Event>, today: LocalDate): List<PostEventOffer> =
    events.filter { !it.date.isAfter(today) && !it.date.isBefore(today.minusDays(POST_EVENT_DAYS_BACK)) && it.target !is EventTarget.ForMembers }
        .sortedWith(compareByDescending<Event> { it.date }.thenBy { it.title })
        .take(POST_EVENT_OFFERS_MAX)
        .map { PostEventOffer(it.id, it.title, it.date) }

enum class PostFormError { Empty, TextTooLong }

/** A word, a photo, a video or a position (brief §5: « Publier » is on as soon as there is one). Editing keeps the photos and the place. */
fun PostForm.validate(hasPhotos: Boolean = photos.isNotEmpty() || videos.isNotEmpty(), hasPlace: Boolean = place != null): Set<PostFormError> = buildSet {
    if (text.isBlank() && !hasPhotos && !hasPlace) add(PostFormError.Empty)
    if (text.length > GazettePost.TEXT_MAX) add(PostFormError.TextTooLong)
}

/** Adds the photos just picked, never more than twenty with the videos (PRD 119 b, récit 120). */
fun PostForm.withPhotos(picked: List<String>): PostForm =
    copy(photos = (photos + picked).distinct().take(GazettePost.PHOTOS_MAX - videos.size))

/** Adds the videos just picked: 2 at most, and never more than twenty with the photos (récit 120 b). */
fun PostForm.withVideos(picked: List<String>): PostForm =
    copy(videos = (videos + picked).distinct().take(minOf(GazettePost.VIDEOS_MAX, GazettePost.PHOTOS_MAX - photos.size)))

enum class PostFailure { PhotoUnreadable, Failed, VideoTooLong, VideoTooBig, VideoUnreadable }

/** Why « Dire où je suis » found nothing: the permission refused, or no position within 20 s. */
enum class PlaceProblem { NoPermission, NoPosition }

sealed interface PostEditUiState {
    data object Loading : PostEditUiState

    /** Removed meanwhile, or not the author's. */
    data object Unavailable : PostEditUiState

    data class Editing(
        val form: PostForm,
        /** Null for a new publication; the one whose text changes otherwise (its photos stay). */
        val existing: GazettePost?,
        val me: Member,
        /** Who can be named: the others with the app (PRD 119 c). */
        val candidates: List<Member>,
        val mentionGroups: List<PickGroup> = emptyList(),
        val errors: Set<PostFormError> = emptySet(),
        /** While sending: the photo being sent (1 to 20), or 0 once the photos are sent. */
        val sendingPhoto: Int? = null,
        /** Before the photos: the video being reduced on the phone (1 or 2), récit 120 a. */
        val preparingVideo: Int? = null,
        /** « Envoyer les vidéos seulement en Wi-Fi » (récit 120 b), shown once a video is chosen. */
        val videosWifiOnly: Boolean = false,
        val progress: Float? = null,
        val offline: Boolean = false,
        val failure: PostFailure? = null,
        /** The position is being read. */
        val locating: Boolean = false,
        val placeProblem: PlaceProblem? = null,
        /** The défi of the month in progress, offered as a chip to a new publication; null without one. */
        val defiOffer: MonthDefi? = null,
        /** « 🗓️ Événement »: the events of the last days, for a new publication with photos. */
        val eventOffers: List<PostEventOffer> = emptyList(),
        /** The grimaces of each original photo (récit 160), by its URI. */
        val grimaces: Map<String, PhotoGrimaces> = emptyMap(),
        /** The editor of grimaces, open over the sheet; null: closed. */
        val grimaceEditor: GrimaceEditor? = null,
        /** The blue edge of « Ajouter des grimaces », until the editor is opened once on this phone. */
        val grimacesHighlighted: Boolean = false,
        /** « Publier aussi la photo d'origine » (on at first): off, an original with grimaces is not sent. */
        val keepOriginals: Boolean = true,
        /** Opened by « Ajouter des grimaces » on a photo of an album: only the copy goes, no choice. */
        val fromAlbum: Boolean = false,
    ) : PostEditUiState {
        /** The photos chosen by the member, without the copies with grimaces. */
        val originalPhotos: List<String> get() = originalsOf(form.photos, grimaces)

        /** How many copies with grimaces the publication holds. */
        val grimaceCopies: Int get() = grimaces.copies().size

        /** What « Publier » sends and shows: every photo, or, without the originals, each copy in place of its original. */
        val photosToSend: List<String> get() = if (keepOriginals) form.photos else form.photos - grimaces.filterValues { it.copy != null }.keys

        /** The originals can come back only while everything fits in the 20 photos. */
        val canKeepOriginals: Boolean get() = form.photos.size + form.videos.size <= GazettePost.PHOTOS_MAX

        val isNew: Boolean get() = existing == null
        /**
         * « 🏆 Défi » can be ticked: a new publication, or an existing one that has no défi or the one in
         * progress (never one of a past month: it keeps it). Needs a défi in progress.
         */
        fun defiToggleable(): Boolean {
            val offer = defiOffer ?: return false
            val linked = existing?.defi
            return isNew || linked == null || linked == offer.month.toString()
        }
        val isSaving: Boolean get() = sendingPhoto != null || preparingVideo != null
        val canAddPhotos: Boolean get() = isNew && photosToSend.size + form.videos.size < GazettePost.PHOTOS_MAX
        val canAddVideos: Boolean get() = canAddPhotos && form.videos.size < GazettePost.VIDEOS_MAX
        val canPublish: Boolean get() = form.validate(
            hasPhotos = form.photos.isNotEmpty() || form.videos.isNotEmpty() || existing?.photoIds?.isNotEmpty() == true || existing?.videoIds?.isNotEmpty() == true,
            hasPlace = form.place != null || existing?.place != null,
        ).isEmpty()
    }

    /** Published (or queued): the screen closes. */
    data object Done : PostEditUiState
}
