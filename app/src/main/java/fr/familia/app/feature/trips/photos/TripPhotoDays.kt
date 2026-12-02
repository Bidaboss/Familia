package fr.familia.app.feature.trips.photos

import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.album.albumPhotoOrder
import fr.familia.app.core.model.TripStep
import fr.familia.app.feature.trips.word.photoDay
import java.time.LocalDate

/** The photos of one day of a trip (photos A): [day] null for photos just sent, with no server time yet. */
data class TripPhotoDay(val day: LocalDate?, val step: TripStep?, val photos: List<AlbumPhoto>)

/**
 * The photos of a trip by day, the most recent day first and the most recent photo first in each, as
 * the album shows them (photos A). Each day carries the step most of its photos were added from.
 */
fun tripPhotoDays(photos: List<AlbumPhoto>, steps: List<TripStep>): List<TripPhotoDay> {
    val byId = steps.associateBy { it.id }
    return photos.sortedWith(albumPhotoOrder)
        .groupBy { photoDay(it) }
        .entries
        .sortedWith(compareByDescending<Map.Entry<LocalDate?, List<AlbumPhoto>>> { it.key ?: LocalDate.MAX })
        .map { (day, list) ->
            val step = list.mapNotNull { it.stepId?.let(byId::get) }.groupingBy { it.id }.eachCount().maxByOrNull { it.value }?.key?.let(byId::get)
            TripPhotoDay(day, step, list)
        }
}
