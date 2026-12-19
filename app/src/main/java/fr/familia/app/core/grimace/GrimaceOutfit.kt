package fr.familia.app.core.grimace

/** Who a touched grimace goes on: everyone, or one face (its index, 0 for the face numbered 1). */
sealed interface GrimaceTarget {
    data object Everyone : GrimaceTarget
    data class Face(val index: Int) : GrimaceTarget
}

/**
 * The grimaces put on the faces of one photo (récit 160). A face wears at most one grimace per
 * place. Nothing here is saved or sent: it lives only while « Publier » is open.
 */
data class GrimaceOutfit(private val worn: Map<Int, Map<GrimacePlace, Grimace>> = emptyMap()) {

    val isEmpty: Boolean get() = worn.values.all { it.isEmpty() }

    /** The grimaces of face [index], in the order of their places (nose, mouth, eyes, head). */
    fun grimacesOf(index: Int): List<Grimace> =
        worn[index].orEmpty().toSortedMap().values.toList()

    fun wears(index: Int, grimace: Grimace): Boolean = worn[index]?.get(grimace.place) == grimace

    /** The faces that wear at least one grimace. */
    val dressedFaces: Set<Int> get() = worn.filterValues { it.isNotEmpty() }.keys

    /**
     * Whether the tile of [grimace] is ticked for [target]: worn by that face, or, for everyone, worn
     * by each of the [faceCount] faces.
     */
    fun isTicked(grimace: Grimace, target: GrimaceTarget, faceCount: Int): Boolean = when (target) {
        GrimaceTarget.Everyone -> faceCount > 0 && (0 until faceCount).all { wears(it, grimace) }
        is GrimaceTarget.Face -> wears(target.index, grimace)
    }

    /**
     * Touching a tile: a ticked grimace leaves the [target], an unticked one goes on it, replacing
     * what the faces wore at the same place.
     */
    fun toggled(grimace: Grimace, target: GrimaceTarget, faceCount: Int): GrimaceOutfit {
        val faces = when (target) {
            GrimaceTarget.Everyone -> (0 until faceCount).toList()
            is GrimaceTarget.Face -> listOf(target.index)
        }
        val remove = isTicked(grimace, target, faceCount)
        val next = worn.toMutableMap()
        for (face in faces) {
            val places = next[face].orEmpty().toMutableMap()
            if (remove) {
                if (places[grimace.place] == grimace) places.remove(grimace.place)
            } else {
                places[grimace.place] = grimace
            }
            if (places.isEmpty()) next.remove(face) else next[face] = places
        }
        return GrimaceOutfit(next)
    }

    /** « Retirer les grimaces du visage n ». */
    fun withoutFace(index: Int): GrimaceOutfit = GrimaceOutfit(worn - index)

    /** « Tout enlever ». */
    fun cleared(): GrimaceOutfit = GrimaceOutfit()
}
