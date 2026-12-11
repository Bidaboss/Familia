package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * « Notre année » dans la gazette (récit 154): the server writes yearTiles/{AAAA} the 31/12 from 6 h,
 * one per family; the app only reads it.
 */
fun interface YearTileRepository {
    /** Whether the tile of [year] is written in the family; false while it is not (no tile). */
    fun observe(year: Int): Flow<Boolean>
}

/** yearTiles/{AAAA} of the family open (FamilyRoot). A failure reads as no tile, never as an error. */
class FirestoreYearTileRepository(private val db: FamilyRoot) : YearTileRepository {
    override fun observe(year: Int): Flow<Boolean> = callbackFlow {
        val registration = db.collection(COLLECTION).document(year.toString()).meteredListener("YearTileRepository:21") { d, _ ->
            trySend(d?.exists() == true)
        }
        awaitClose { registration.remove() }
    }

    companion object {
        const val COLLECTION = "yearTiles"
    }
}
