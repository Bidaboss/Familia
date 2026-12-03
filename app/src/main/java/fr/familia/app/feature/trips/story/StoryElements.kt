package fr.familia.app.feature.trips.story

import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.album.shotAt
import fr.familia.app.core.data.TripStories
import fr.familia.app.core.data.TripStory
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Trip
import fr.familia.app.feature.trips.photos.tripAlbumFolder
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/*
 * La story du jour (récit 142, lot 3): what the card of the gazette and the viewer show of a story,
 * out of its record (TripStory) and of the album of the trip. Pure, so it is tested without a phone.
 */

/** One photo or one video of a story, with who added it and when it was taken. */
sealed interface StoryElement {
    val key: String
    val authorId: String
    val authorName: String
    val takenAt: Instant?

    /** What shows for it in a still: the photo, or the first image of the video. */
    val imagePath: String

    data class Photo(
        override val key: String,
        override val authorId: String,
        override val authorName: String,
        override val takenAt: Instant?,
        override val imagePath: String,
    ) : StoryElement

    data class Video(
        override val key: String,
        override val authorId: String,
        override val authorName: String,
        override val takenAt: Instant?,
        val videoPath: String,
        val thumbnailPath: String,
        val seconds: Int,
    ) : StoryElement {
        override val imagePath: String get() = thumbnailPath
    }
}

/** A story ready to be shown: its trip, its day, its caption and its elements in the order they were taken. */
data class StoryShown(
    /** « story:{tripId}:{day} », the key of its card and of its seen mark. */
    val key: String,
    val tripId: String,
    val tripTitle: String,
    val day: LocalDate,
    /** « Jour 3 »: the first day of the trip is 1. */
    val dayNumber: Int,
    /** The place of the day (« Port-Bleu »), when a step says it. */
    val place: String?,
    val caption: String,
    val authorId: String,
    val authorName: String,
    val elements: List<StoryElement>,
    /** The gazette thread of its J'aime and comments. */
    val threadId: String,
) {
    val size: Int get() = elements.size

    /** Who put something in it, each once, in the order of the elements. */
    val contributorIds: List<String> get() = elements.map { it.authorId }.distinct()
}

object StoryElements {
    /**
     * The elements of [story], ordered by the moment they were taken (a photo by its album record,
     * a video by its own), those without any after, then in the order they were written. A photo
     * is found by its id (« {memberId}_{slot} »): no wait for the album to show it.
     */
    fun of(tripId: String, story: TripStory, album: List<AlbumPhoto>): List<StoryElement> {
        val folder = tripAlbumFolder(tripId)
        val byId = album.associateBy { it.id }
        val written = story.entries.flatMap { (memberId, entry) ->
            val photos = entry.photoIds.mapNotNull { id ->
                val slot = id.substringAfterLast('_', "").toIntOrNull() ?: return@mapNotNull null
                StoryElement.Photo(
                    key = "photo:$id",
                    authorId = memberId,
                    authorName = entry.name,
                    takenAt = byId[id]?.shotAt,
                    imagePath = "$folder/$memberId/$slot.jpg",
                )
            }
            val videos = entry.videos.map { v ->
                StoryElement.Video(
                    key = "video:${v.id}",
                    authorId = memberId,
                    authorName = entry.name,
                    takenAt = v.takenAt,
                    videoPath = TripStories.videoPath(tripId, memberId, v.id),
                    thumbnailPath = TripStories.thumbnailPath(tripId, memberId, v.id),
                    seconds = v.seconds,
                )
            }
            photos + videos
        }
        // sortedWith is stable: equal moments keep the order they were written.
        return written.sortedWith(compareBy(nullsLast()) { it.takenAt })
    }

    /** « Jour 3 » of [day] in [trip]: its first day is 1. */
    fun dayNumber(trip: Trip, day: LocalDate): Int = ChronoUnit.DAYS.between(trip.startDate, day).toInt() + 1

    fun shown(trip: Trip, story: TripStory, album: List<AlbumPhoto>, place: String?): StoryShown = StoryShown(
        key = "story:${trip.id}:${story.day}",
        tripId = trip.id,
        tripTitle = trip.title,
        day = story.day,
        dayNumber = dayNumber(trip, story.day),
        place = place?.trim()?.takeIf { it.isNotEmpty() },
        caption = story.caption,
        authorId = story.authorId,
        authorName = story.authorName,
        elements = of(trip.id, story, album),
        threadId = TripStories.threadId(trip.id, story.day),
    )

    /**
     * « Avec … » of the card (l'admin, 03/12 19 h 20): EVERY participant of the trip but the
     * creator of the story, whether they added something or not, as the family knows them now.
     */
    fun companions(trip: Trip, authorId: String, family: Family): List<Member> =
        trip.participantIds.filter { it != authorId }.distinct().mapNotNull { id -> family.members.firstOrNull { it.id == id } }

    /** « Lou », « Lou et Noé », « Inès, Lou et Noé ». */
    fun names(names: List<String>, and: String = "et"): String = when (names.size) {
        0 -> ""
        1 -> names.first()
        else -> names.dropLast(1).joinToString(", ") + " $and " + names.last()
    }
}
