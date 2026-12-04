package fr.familia.app.feature.trips.story

import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.album.shotAt
import fr.familia.app.core.data.TripStories
import fr.familia.app.core.data.TripStory
import fr.familia.app.core.model.Trip
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/*
 * La story du jour (récit 142, lot 2): what the page of the trip and the screen « Stories » need,
 * computed without Android. One story a day for the whole trip; its photos are those of the album.
 */
object StoryDay {

    /**
     * The photos [meId] added to the album on [day] (« Mes photos du jour »), in the order they were
     * taken. One just sent, without its server time yet, is of today.
     */
    fun myPhotosOf(photos: List<AlbumPhoto>, meId: String, day: LocalDate, zone: ZoneId): List<AlbumPhoto> =
        photos
            .filter { it.authorId == meId && (it.createdAt?.atZone(zone)?.toLocalDate() ?: day) == day }
            .sortedWith(compareBy<AlbumPhoto> { it.shotAt ?: Instant.MAX }.thenBy { it.slot })

    /** Of [mine], those not in [story] yet: what « Ma story » offers, all ticked. */
    fun offered(mine: List<AlbumPhoto>, story: TripStory?, meId: String): List<AlbumPhoto> {
        val already = story?.entries?.get(meId)?.photoIds.orEmpty().toSet()
        return mine.filter { it.id !in already }
    }

    /** The number of the day in the trip, from 1. */
    fun dayNumber(trip: Trip, day: LocalDate): Int = (java.time.temporal.ChronoUnit.DAYS.between(trip.startDate, day) + 1).toInt()

    /** True while the trip is under way on [today]. */
    fun isDuring(trip: Trip, today: LocalDate): Boolean = !today.isBefore(trip.startDate) && !today.isAfter(trip.endDate)

    /**
     * The orange dot on « 📷 Stories » for one who goes (spec, DESIGN-4): today has no story yet, or
     * has one this participant has not added to. Who follows only sees the stories.
     */
    fun toComplete(trip: Trip, today: LocalDate, isParticipant: Boolean, stories: List<TripStory>, meId: String): Boolean {
        if (!isParticipant || !isDuring(trip, today)) return false
        val story = stories.firstOrNull { it.day == today } ?: return true
        return meId !in story.entries
    }

    /**
     * The orange dot « à voir » (récit 142, règle 7): a story someone else added to that this phone
     * has not opened since it last grew. [seen] is [StorySeen]: each story key with its size when seen.
     */
    fun toSee(tripId: String, stories: List<TripStory>, seen: Map<String, Int>?, meId: String): Boolean =
        stories.any { story ->
            story.size > 0 && story.entries.keys.any { it != meId } &&
                !StorySeen.isSeen(seen, TripStories.threadId(tripId, story.day), story.size)
        }

    /** What the screen « Stories » lists, the most recent day first. */
    sealed interface Row {
        val day: LocalDate

        /** Today, during the trip: its story, or none yet. */
        data class Today(override val day: LocalDate, val story: TripStory?) : Row

        /** A day before with its story, readable for life. */
        data class Past(override val day: LocalDate, val story: TripStory) : Row

        /** A day still to come, greyed. */
        data class Coming(override val day: LocalDate) : Row
    }

    /**
     * The rows of « Stories »: the days to come greyed at the top, today, then the days that have a
     * story. A day gone by without a story shows nothing; a story outside the dates of the trip
     * (its dates changed since) stays readable.
     */
    fun rows(trip: Trip, today: LocalDate, stories: List<TripStory>): List<Row> {
        val byDay = stories.associateBy { it.day }
        val end = maxOf(trip.startDate, trip.endDate)
        val coming = if (today.isBefore(end)) generateSequence(maxOf(today.plusDays(1), trip.startDate)) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }.toList() else emptyList()
        val todayRow = if (isDuring(trip, today)) listOf(Row.Today(today, byDay[today])) else emptyList()
        val past = stories.filter { it.day.isBefore(today) || (!isDuring(trip, today) && it.day == today) }
            .sortedByDescending { it.day }
            .map { Row.Past(it.day, it) }
        return coming.sortedDescending().map { Row.Coming(it) } + todayRow + past
    }

    /** « 2 stories sur 3 »: the stories, out of the days of the trip already begun. */
    fun daysBegun(trip: Trip, today: LocalDate): Int = when {
        today.isBefore(trip.startDate) -> 0
        today.isAfter(trip.endDate) -> dayNumber(trip, trip.endDate)
        else -> dayNumber(trip, today)
    }

    /** The file shown for a story: the thumbnail of its first photo, else of its first video. */
    fun coverPath(tripFolder: String, tripId: String, story: TripStory): String? {
        val photo = story.entries.values.flatMap { it.photoIds }.firstOrNull()
        if (photo != null) return thumbnailOf(tripFolder, photo)
        val (memberId, entry) = story.entries.entries.firstOrNull { it.value.videos.isNotEmpty() }?.toPair() ?: return null
        return TripStories.thumbnailPath(tripId, memberId, entry.videos.first().id)
    }

    /** The thumbnail of the album photo [photoId] (« {memberId}_{slot} »). */
    fun thumbnailOf(tripFolder: String, photoId: String): String? {
        val cut = photoId.lastIndexOf('_')
        if (cut <= 0) return null
        return "$tripFolder/${photoId.substring(0, cut)}/${photoId.substring(cut + 1)}-thumb.jpg"
    }

    /** The first names of those who added to [story], its creator first. */
    fun contributors(story: TripStory): List<String> =
        (listOfNotNull(story.entries[story.authorId]?.name ?: story.authorName) + story.entries.filterKeys { it != story.authorId }.values.map { it.name })
            .filter { it.isNotBlank() }
            .distinct()

    /** A new id for a video of a story, as the rules allow (letters and digits). */
    fun newVideoId(): String = java.util.UUID.randomUUID().toString().replace("-", "").take(20)

    /** The seconds of a video as the rules count them: 1 to 90. */
    fun seconds(durationMs: Long): Int = ((durationMs + 999) / 1000).toInt().coerceIn(1, TripStories.MAX_VIDEO_SECONDS)
}
