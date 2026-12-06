package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import com.google.firebase.firestore.FirebaseFirestore
import fr.familia.app.core.model.ThisDay
import fr.familia.app.core.model.thisDayOf
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.time.LocalDate

/** « L'image du jour » and « Ce jour-là » (récit 139): read only, the server writes them. */
fun interface ThisDayRepository {
    /** The day of [day], null while the server has none (no card that day). */
    fun observe(day: LocalDate): Flow<ThisDay?>
}

/** thisDay/{AAAA-MM-JJ}: one document a day. A failure reads as no card, never as an error. */
class FirestoreThisDayRepository(private val db: FamilyRoot) : ThisDayRepository {
    override fun observe(day: LocalDate): Flow<ThisDay?> = callbackFlow {
        val registration = db.collection(COLLECTION).document(day.toString()).meteredListener("ThisDayRepository:21") { d, _ ->
            trySend(d?.data?.let { thisDayOf(day, it) })
        }
        awaitClose { registration.remove() }
    }

    companion object {
        const val COLLECTION = "thisDay"
    }
}
