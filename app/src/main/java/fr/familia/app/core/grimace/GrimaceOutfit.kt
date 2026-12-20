package fr.familia.app.core.grimace

/**
 * Who a touched grimace goes on: everyone, one face (its index, 0 for the face numbered 1), or
 * « À la main », in the middle of the photo, for a face that was not found (récit 160, PR 3).
 */
sealed interface GrimaceTarget {
    data object Everyone : GrimaceTarget
    data class Face(val index: Int) : GrimaceTarget
    data object ByHand : GrimaceTarget
}

/** One grimace drawn on the photo: worn by a face at a place, or put by hand. */
sealed interface GrimacePick {
    data class Worn(val face: Int, val place: GrimacePlace) : GrimacePick
    data class Free(val grimace: Grimace) : GrimacePick
}

/** How a grimace worn by a face was moved and resized by hand, in the pixels of the scan. */
data class Tweak(val dx: Float = 0f, val dy: Float = 0f, val scale: Float = 1f)

/** A grimace as it is drawn: which one, where, and how to touch it again. */
data class DrawnGrimace(val pick: GrimacePick, val grimace: Grimace, val placement: Placement)

/**
 * The grimaces put on one photo (récit 160): worn by the faces found, at most one per place and per
 * face, maybe moved by hand ([Tweak]), and those put by hand where no face was found ([free], one of
 * each kind). Nothing here is saved or sent: it lives only while « Publier » is open.
 */
data class GrimaceOutfit(
    private val worn: Map<Int, Map<GrimacePlace, Grimace>> = emptyMap(),
    private val tweaks: Map<GrimacePick.Worn, Tweak> = emptyMap(),
    val free: Map<Grimace, Placement> = emptyMap(),
) {

    val isEmpty: Boolean get() = worn.values.all { it.isEmpty() } && free.isEmpty()

    /** The grimaces of face [index], in the order of their places (nose, mouth, eyes, head). */
    fun grimacesOf(index: Int): List<Grimace> =
        worn[index].orEmpty().toSortedMap().values.toList()

    fun wears(index: Int, grimace: Grimace): Boolean = worn[index]?.get(grimace.place) == grimace

    /** The faces that wear at least one grimace. */
    val dressedFaces: Set<Int> get() = worn.filterValues { it.isNotEmpty() }.keys

    /**
     * Whether the tile of [grimace] is ticked for [target]: worn by that face, or, for everyone, worn
     * by each of the [faceCount] faces, or put by hand.
     */
    fun isTicked(grimace: Grimace, target: GrimaceTarget, faceCount: Int): Boolean = when (target) {
        GrimaceTarget.Everyone -> faceCount > 0 && (0 until faceCount).all { wears(it, grimace) }
        is GrimaceTarget.Face -> wears(target.index, grimace)
        GrimaceTarget.ByHand -> grimace in free
    }

    /**
     * Touching a tile: a ticked grimace leaves the [target], an unticked one goes on it, replacing
     * what the faces wore at the same place. By hand, it arrives at [handPlacement].
     */
    fun toggled(grimace: Grimace, target: GrimaceTarget, faceCount: Int, handPlacement: Placement? = null): GrimaceOutfit {
        if (target == GrimaceTarget.ByHand) {
            return when {
                grimace in free -> copy(free = free - grimace)
                handPlacement != null -> copy(free = free + (grimace to handPlacement))
                else -> this
            }
        }
        val faces = when (target) {
            is GrimaceTarget.Face -> listOf(target.index)
            else -> (0 until faceCount).toList()
        }
        val remove = isTicked(grimace, target, faceCount)
        val next = worn.toMutableMap()
        val nextTweaks = tweaks.toMutableMap()
        for (face in faces) {
            val places = next[face].orEmpty().toMutableMap()
            if (remove) {
                if (places[grimace.place] == grimace) places.remove(grimace.place)
            } else {
                places[grimace.place] = grimace
            }
            // A new grimace at a place starts where the face puts it.
            nextTweaks.remove(GrimacePick.Worn(face, grimace.place))
            if (places.isEmpty()) next.remove(face) else next[face] = places
        }
        return GrimaceOutfit(next, nextTweaks, free)
    }

    /** « Retirer les grimaces du visage n ». */
    fun withoutFace(index: Int): GrimaceOutfit =
        GrimaceOutfit(worn - index, tweaks.filterKeys { it.face != index }, free)

    /** « Tout enlever ». */
    fun cleared(): GrimaceOutfit = GrimaceOutfit()

    /** The grimace behind [pick], if it is still on the photo. */
    fun grimaceOf(pick: GrimacePick): Grimace? = when (pick) {
        is GrimacePick.Worn -> worn[pick.face]?.get(pick.place)
        is GrimacePick.Free -> pick.grimace.takeIf { it in free }
    }

    /** « Retirer nez rouge »: the grimace behind [pick] leaves the photo. */
    fun without(pick: GrimacePick): GrimaceOutfit = when (pick) {
        is GrimacePick.Worn -> {
            val places = worn[pick.face].orEmpty() - pick.place
            GrimaceOutfit(if (places.isEmpty()) worn - pick.face else worn + (pick.face to places), tweaks - pick, free)
        }
        is GrimacePick.Free -> copy(free = free - pick.grimace)
    }

    /**
     * The grimace behind [pick] moved by ([dx], [dy]) and its size times [scale], in the pixels of the
     * scan; never smaller than [MIN_SCALE] nor bigger than [MAX_SCALE] times where it started.
     */
    fun adjusted(pick: GrimacePick, dx: Float, dy: Float, scale: Float): GrimaceOutfit = when (pick) {
        is GrimacePick.Worn -> {
            if (grimaceOf(pick) == null) {
                this
            } else {
                val t = tweaks[pick] ?: Tweak()
                copy(tweaks = tweaks + (pick to Tweak(t.dx + dx, t.dy + dy, (t.scale * scale).coerceIn(MIN_SCALE, MAX_SCALE))))
            }
        }
        is GrimacePick.Free -> {
            val at = free[pick.grimace]
            if (at == null) {
                this
            } else {
                copy(free = free + (pick.grimace to at.copy(centerX = at.centerX + dx, centerY = at.centerY + dy, size = (at.size * scale).coerceIn(MIN_FREE_SIZE, MAX_FREE_SIZE))))
            }
        }
    }

    /**
     * Every grimace drawn on [scan], the head first and the nose last (a red nose over the glasses),
     * those put by hand on top.
     */
    fun drawn(scan: FaceScan): List<DrawnGrimace> {
        val onFaces = scan.faces.flatMapIndexed { index, face ->
            grimacesOf(index).sortedBy { DRAW_ORDER.indexOf(it.place) }.map { grimace ->
                val pick = GrimacePick.Worn(index, grimace.place)
                val base = GrimacePlacement.place(grimace, face)
                val t = tweaks[pick]
                val at = if (t == null) base else base.copy(centerX = base.centerX + t.dx, centerY = base.centerY + t.dy, size = base.size * t.scale)
                DrawnGrimace(pick, grimace, at)
            }
        }
        val byHand = Grimace.entries.filter { it in free }.map { DrawnGrimace(GrimacePick.Free(it), it, free.getValue(it)) }
        return onFaces + byHand
    }

    companion object {
        const val MIN_SCALE = 0.3f
        const val MAX_SCALE = 4f
        const val MIN_FREE_SIZE = 16f
        const val MAX_FREE_SIZE = 4_000f

        private val DRAW_ORDER = listOf(GrimacePlace.HEAD, GrimacePlace.EYES, GrimacePlace.MOUTH, GrimacePlace.NOSE)

        /** Where a grimace put by hand arrives: in the middle, a quarter of the shorter side. */
        fun handPlacement(scan: FaceScan): Placement =
            Placement(scan.width / 2f, scan.height / 2f, minOf(scan.width, scan.height) / 4f, 0f)
    }
}
