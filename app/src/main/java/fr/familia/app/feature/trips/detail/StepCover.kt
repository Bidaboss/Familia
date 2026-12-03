package fr.familia.app.feature.trips.detail

import fr.familia.app.core.album.AlbumPhoto

/**
 * Récit 140, the photo chosen for a step: a photo of the phone sent to
 * trips/{tripId}/stepcover/{stepId}/{memberId}/{photoId} (its .jpg and -thumb.jpg), or a photo already
 * in the album of the trip, named by its base trips/{tripId}/{authorId}/{slot}. It goes before the
 * photo found automatically, on the list of the steps and on the page of the step.
 */
object StepCover {
    /** Where a photo of the phone for [stepId] is sent, in the folder of its sender. */
    fun uploadBase(tripId: String, stepId: String, memberId: String, photoId: String): String =
        "trips/$tripId/stepcover/$stepId/$memberId/$photoId"

    /** The base of a photo of the album of the trip, as the cover names it. */
    fun albumBase(photo: AlbumPhoto): String = "${photo.folder}/${photo.authorId}/${photo.slot}"

    /**
     * Whether [base] is a file sent for the cover of [stepId] (to remove from Storage when the cover
     * changes), and not a photo of the album (which stays in the album).
     */
    fun isUpload(base: String?, tripId: String, stepId: String): Boolean =
        base != null && base.startsWith("trips/$tripId/stepcover/$stepId/")
}

/** What « Changer la photo » of a step does (récit 140). */
sealed interface StepCoverChoice {
    /** A photo of the phone, by its address (content://…), sent then named. */
    data class Gallery(val uri: String) : StepCoverChoice

    /** A photo already in the album of the trip, named as it is. */
    data class Album(val photo: AlbumPhoto) : StepCoverChoice

    /** « Remettre la photo automatique ». */
    data object Auto : StepCoverChoice
}
