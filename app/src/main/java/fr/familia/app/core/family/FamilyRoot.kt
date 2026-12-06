package fr.familia.app.core.family

import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Transaction
import com.google.firebase.firestore.WriteBatch

/**
 * Plusieurs familles (récit 145): where the data of the open family lives. The family of today
 * stays at the root of Firestore, exactly as before; every other family keeps the same collections
 * under `families/{fid}` (docs/data-model.md). The repositories reach Firestore through this
 * class only, so the whole app reads and writes the open family and never another one.
 *
 * The open family is read at each call: null (or [ROOT_FAMILY]) for the family of today. A change of
 * family restarts the screens ([OpenFamily]), so no listener stays on the family left.
 */
class FamilyRoot(
    val db: FirebaseFirestore,
    private val open: OpenFamily? = null,
    /** A root bound to one family whatever is open (another family of a member of several). */
    private val fixed: String? = null,
) {
    /** The open family, [ROOT_FAMILY] for the family of today. */
    val familyId: String get() = fixed ?: open?.familyId?.takeIf { it != ROOT_FAMILY } ?: ROOT_FAMILY

    /** Opens another family: only before the screens start (sign-in), or followed by their restart. */
    fun openFamily(familyId: String?) {
        open?.open(familyId)
    }

    /** The folder of the open family, "" for the family of today, "families/{fid}/" otherwise. */
    val prefix: String get() = familyId.let { if (it == ROOT_FAMILY) "" else "$FAMILIES/$it/" }

    /** A collection of the open family; the few collections common to all stay at the root. */
    fun collection(name: String): CollectionReference =
        if (name in GLOBAL || prefix.isEmpty()) db.collection(name) else db.collection(prefix + name)

    /**
     * A document of the open family by its path from the family folder ("events/e1"). A path that
     * already starts in a family folder (read from a reference) is taken as it is.
     */
    fun document(path: String): DocumentReference {
        val clean = path.trimStart('/')
        return if (prefix.isEmpty() || clean.startsWith("$FAMILIES/") || clean.substringBefore('/') in GLOBAL) {
            db.document(clean)
        } else {
            db.document(prefix + clean)
        }
    }

    fun batch(): WriteBatch = db.batch()

    fun <T> runTransaction(function: Transaction.Function<T>): Task<T> = db.runTransaction(function)

    /** Spans every family: only the admin principal's export uses it, and keeps its own family. */
    fun collectionGroup(collectionId: String): Query = db.collectionGroup(collectionId)

    fun waitForPendingWrites(): Task<Void> = db.waitForPendingWrites()

    companion object {
        /** The id of the family of today: its card is families/racine, its data at the root. */
        const val ROOT_FAMILY = "racine"
        const val FAMILIES = "families"

        /** Collections common to all families, always at the root (firestore.rules). */
        val GLOBAL = setOf("config", "consumption", FAMILIES, "familyAccess")
    }
}
