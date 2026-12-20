package fr.familia.app.feature.feed.publish

import fr.familia.app.core.grimace.FaceScan
import fr.familia.app.core.grimace.GrimaceOutfit
import fr.familia.app.core.grimace.GrimacePick
import fr.familia.app.core.grimace.GrimaceTarget
import fr.familia.app.core.model.GazettePost

/**
 * The grimaces of one photo of « Publier » (récit 160): its faces once found, what they wear, and the
 * copy with grimaces made at the last « Terminé » ([copy], drawn from [copiedOutfit]). The original
 * stays in the publication; the copy comes just after it, as one more photo (l'admin, 20/12).
 */
data class PhotoGrimaces(
    val scan: FaceScan? = null,
    val outfit: GrimaceOutfit = GrimaceOutfit(),
    val copy: String? = null,
    val copiedOutfit: GrimaceOutfit? = null,
)

/**
 * The editor of grimaces, open over « Publier » on [photo] (an original). [undo] is what « Tout
 * enlever » took away, for its « Annuler » of 6 s; [finishing] while the copies are drawn. Without
 * a face found, a touched grimace goes « À la main » whatever [target] says.
 */
data class GrimaceEditor(
    val photo: String,
    val target: GrimaceTarget = GrimaceTarget.Everyone,
    val undo: GrimaceOutfit? = null,
    val finishing: Boolean = false,
    /** The grimace touched on the photo, to move and resize (PR 3); null: none. */
    val picked: GrimacePick? = null,
)

/** The copies with grimaces among [photos]. */
fun Map<String, PhotoGrimaces>.copies(): Set<String> = values.mapNotNull { it.copy }.toSet()

/** The photos chosen by the member, without the copies with grimaces. */
fun originalsOf(photos: List<String>, grimaces: Map<String, PhotoGrimaces>): List<String> {
    val copies = grimaces.copies()
    return photos.filter { it !in copies }
}

/** The original a photo of the sheet comes from: itself, or the photo a copy was made of. */
fun originalOf(photo: String, grimaces: Map<String, PhotoGrimaces>): String =
    grimaces.entries.firstOrNull { it.value.copy == photo }?.key ?: photo

/**
 * Whether « Terminé » can add every copy needed: the originals, one copy for each original wearing
 * grimaces, and the videos, 6 at most together (PRD 160 bis).
 */
fun roomForCopies(photos: List<String>, videos: Int, grimaces: Map<String, PhotoGrimaces>): Boolean {
    val originals = originalsOf(photos, grimaces)
    val copies = originals.count { grimaces[it]?.outfit?.isEmpty == false }
    return originals.size + copies + videos <= GazettePost.PHOTOS_MAX
}

/**
 * The photos in the order of the sheet: each of the [originals], then its copy with grimaces when it
 * has one. [originals] come from the map before the change, so a copy just replaced never passes for
 * an original.
 */
fun withCopies(originals: List<String>, grimaces: Map<String, PhotoGrimaces>): List<String> =
    originals.flatMap { original -> listOfNotNull(original, grimaces[original]?.copy) }

/** Without a face found, a touched grimace goes « À la main », whatever the target chosen. */
fun effectiveTarget(target: GrimaceTarget, faces: Int): GrimaceTarget = if (faces == 0) GrimaceTarget.ByHand else target
