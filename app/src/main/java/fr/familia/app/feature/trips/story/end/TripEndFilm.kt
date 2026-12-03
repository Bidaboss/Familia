package fr.familia.app.feature.trips.story.end

import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.album.FILM_MIN_PHOTOS
import fr.familia.app.core.album.shotAt
import fr.familia.app.core.data.StoryVideo
import fr.familia.app.core.data.TripStories
import fr.familia.app.core.data.TripStory
import fr.familia.app.core.model.Trip
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.feature.trips.photos.FilmAiSequence
import fr.familia.app.feature.trips.photos.FilmAiSubject
import fr.familia.app.feature.trips.photos.TRIP_FILM_MIN_SECONDS
import fr.familia.app.feature.trips.photos.TripFilmPlan
import fr.familia.app.feature.trips.photos.TripFilmShot
import fr.familia.app.feature.trips.photos.thin
import fr.familia.app.feature.trips.word.STEP_FILM_SECONDS
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.floor

/*
 * La fin du voyage (récit 142, règle 10, écrans F et G): plus de film par journée. Le lendemain du
 * retour, le film du voyage se fait avec toutes les stories, dans l'ordre des jours, 1 min 40 au
 * plus; le créateur du voyage le regarde puis le publie dans la gazette. « Faire un vrai film avec
 * une IA » reste tel quel, ses séquences devenant les stories (une par journée, la légende du jour
 * pour le mot de l'étape).
 */

/** The film of the trip lasts this long at most (spec, règle 10). */
const val STORY_FILM_MAX_SECONDS = 100.0

/** The film of the trip shows from the day after the return. */
fun isTripOver(trip: Trip, today: LocalDate): Boolean = today.isAfter(trip.endDate)

/** One element of a story: a photo of the album, or a video by its thumbnail. */
sealed interface StoryElement {
    val at: Instant?

    data class Photo(val photo: AlbumPhoto) : StoryElement {
        override val at: Instant? get() = photo.shotAt
    }

    data class Video(val memberId: String, val video: StoryVideo, val thumbnailPath: String) : StoryElement {
        override val at: Instant? get() = video.takenAt
    }
}

/**
 * The elements of [story] in the order they were taken (règle 5); a photo no longer in the album
 * (removed since) is left out. Those without a time go last, in the order they were added.
 */
fun storyElements(tripId: String, story: TripStory, album: Map<String, AlbumPhoto>): List<StoryElement> {
    val all = story.entries.flatMap { (memberId, entry) ->
        entry.photoIds.mapNotNull { id -> album[id]?.let { StoryElement.Photo(it) } } +
            entry.videos.map { v -> StoryElement.Video(memberId, v, TripStories.thumbnailPath(tripId, memberId, v.id)) }
    }
    return all.withIndex().sortedWith(compareBy<IndexedValue<StoryElement>> { it.value.at ?: Instant.MAX }.thenBy { it.index }).map { it.value }
}

/** « Lun. 11 avril », as the prompt of the prototype writes a day. */
fun storyDayLabel(day: LocalDate): String = frenchDate(day, "EEE d MMMM").replaceFirstChar { it.titlecase(Locale.FRANCE) }

/** The number of [day] in the trip: 1 on its first day. */
fun tripDayNumber(trip: Trip, day: LocalDate): Int = (ChronoUnit.DAYS.between(trip.startDate, day) + 1).toInt().coerceAtLeast(1)

/** The stories with at least one element left, the first day first. */
fun filmStories(tripId: String, stories: List<TripStory>, album: Map<String, AlbumPhoto>): List<Pair<TripStory, List<StoryElement>>> =
    stories.sortedBy { it.day }.map { it to storyElements(tripId, it, album) }.filter { it.second.isNotEmpty() }

/**
 * The film of the trip made of its stories: for each day, its card (« Jour 3 », the date), then its
 * photos and the images of its videos, as taken. 2,5 s an image, less so that it stays under
 * 1 min 40; past 1,2 s, the elements of each day are thinned out evenly, never under one a day.
 * Null when the stories hold fewer than 2 elements.
 */
fun storyFilmPlan(trip: Trip, stories: List<TripStory>, album: Map<String, AlbumPhoto>): TripFilmPlan? {
    val days = filmStories(trip.id, stories, album)
    val total = days.sumOf { it.second.size }
    if (total < FILM_MIN_PHOTOS) return null
    val maxShots = floor(STORY_FILM_MAX_SECONDS / TRIP_FILM_MIN_SECONDS).toInt()
    val room = (maxShots - days.size).coerceAtLeast(days.size)
    val kept = if (days.size + total <= maxShots) {
        days
    } else {
        days.map { (story, list) -> story to thin(list, (list.size.toDouble() * room / total).toInt().coerceIn(1, list.size)) }
    }
    val shots = kept.flatMap { (story, list) ->
        listOf(TripFilmShot.Title(storyDayLabel(story.day), tripDayNumber(trip, story.day), byDay = true)) +
            list.map { e ->
                when (e) {
                    is StoryElement.Photo -> TripFilmShot.Photo(e.photo)
                    is StoryElement.Video -> TripFilmShot.Image(e.thumbnailPath)
                }
            }
    }
    val seconds = (STORY_FILM_MAX_SECONDS / shots.size).coerceIn(TRIP_FILM_MIN_SECONDS, STEP_FILM_SECONDS)
    return TripFilmPlan(shots, seconds)
}

/** The first image of the film, for its cover: a photo's thumbnail, or a video's. */
fun TripFilmPlan.coverPath(): String? = shots.firstNotNullOfOrNull {
    when (it) {
        is TripFilmShot.Photo -> it.photo.thumbnailPath
        is TripFilmShot.Image -> it.path
        is TripFilmShot.Title -> null
    }
}

/** How many stories the film is made of (« fait avec 9 stories »). */
fun TripFilmPlan.storyCount(): Int = shots.count { it is TripFilmShot.Title }

/**
 * « Faire un vrai film avec une IA » from the stories (règle 10, écran G): one sequence per story,
 * in the order of the days, named by its date, with its photos, the images of its videos and its
 * caption. No first name goes in it.
 */
fun storyAiSubject(trip: Trip, stories: List<TripStory>, album: Map<String, AlbumPhoto>): FilmAiSubject {
    val sequences = filmStories(trip.id, stories, album).map { (story, elements) ->
        FilmAiSequence(
            place = storyDayLabel(story.day),
            photos = elements.filterIsInstance<StoryElement.Photo>().map { it.photo },
            comment = story.caption.takeIf { it.isNotBlank() },
            videoThumbnails = elements.filterIsInstance<StoryElement.Video>().map { it.thumbnailPath },
        )
    }
    return FilmAiSubject(isTrip = true, name = trip.title, sequences = sequences, byDay = true)
}

/** Who put something in the stories, the first to share first: the faces under the film. */
fun storyContributors(stories: List<TripStory>): List<String> =
    stories.sortedBy { it.day }.flatMap { s -> listOf(s.authorId) + s.entries.keys }.distinct()
        .filter { id -> stories.any { (it.entries[id]?.size ?: 0) > 0 } }

/** The creator of the trip publishes its film once the trip is over, once (DESIGN-3, validé par l'admin le 03/12). */
fun canPublishEndFilm(trip: Trip, meId: String, today: LocalDate, published: Boolean): Boolean =
    !published && isTripOver(trip, today) && trip.creatorId == meId
