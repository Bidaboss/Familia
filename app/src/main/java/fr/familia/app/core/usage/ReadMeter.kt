package fr.familia.app.core.usage

import android.os.SystemClock
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import java.util.concurrent.ConcurrentHashMap

/**
 * Relevé des lectures Firestore (AUDIT-13, mesure sur l'appli publiée à partir du 07/12): which
 * screen and which listener make the documents read from the server. Only numbers: the route name
 * of the screen (« EventDetailDestination ») and the place in the code (« FirestoreEventRepository:81 »),
 * never a document, an id or a name. The counts go to [sink], the [UsageTracker], which sends them
 * with the time spent, in the same document of usage/{memberId}/days/{day}: no write more.
 *
 * It is an estimate of what Google bills, from what the phone receives:
 * - a listener's first answer from the server counts every document of the answer (at least 1),
 *   unless the same query was listened to less than 30 minutes before (Firestore then resumes it
 *   and bills only the documents changed meanwhile) or another listener of the same query is live
 *   (Firestore listens once for both: nothing more);
 * - after that, each document changed on the server counts 1 (one's own writes cost no read);
 * - a get() answered by the server counts its documents (at least 1).
 * Reads made by the Cloud Functions are not seen here. Counting never throws: a mistake in it
 * loses a count, never a screen.
 */
object ReadMeter {
    /** The screen shown now, such as « EventDetailDestination ». */
    @Volatile
    var screen: String = "Demarrage"

    /** Where the counts go: (screen, source, documents read). */
    @Volatile
    var sink: ((String, String, Int) -> Unit)? = null

    private const val RESUME_MILLIS = 30 * 60 * 1000L

    /** When each query or document was last in sync with the server, to tell a resumed listener. */
    private val lastSynced = ConcurrentHashMap<Any, Long>()

    /** How many listeners of each query or document are in sync with the server right now. */
    private val liveSynced = ConcurrentHashMap<Any, Int>()

    /** The screen of a navigation route, such as « EventDetailDestination ». */
    fun show(route: String?) {
        screen = route?.substringBefore('/')?.substringBefore('?')?.substringAfterLast('.')?.takeIf { it.isNotBlank() } ?: "AucunEcran"
    }

    private fun count(source: String, screen: String, reads: () -> Int) {
        try {
            val n = reads()
            if (n > 0) sink?.invoke(screen, source, n)
        } catch (e: Exception) {
            // A count lost, never a screen.
        }
    }

    /**
     * The same events as `addSnapshotListener(changes)`, counted. Firestore is listened to with the
     * metadata changes, to see when the answer comes from the server even when nothing changed
     * (a listener taken up again after 30 minutes is billed then); the screen still only gets
     * what it asked for.
     */
    fun listen(
        query: Query,
        source: String,
        changes: MetadataChanges,
        listener: (QuerySnapshot?, FirebaseFirestoreException?) -> Unit,
    ): ListenerRegistration {
        val opened = screen
        val state = ListenState(query)
        val registration = query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (snapshot != null) {
                count(source, opened) {
                    state.reads(snapshot.metadata.isFromCache, snapshot.size()) {
                        snapshot.getDocumentChanges(MetadataChanges.EXCLUDE).count { !it.document.metadata.hasPendingWrites() }
                    }
                }
            }
            // Only what the screen asked for: without metadata changes, a change of metadata alone is not sent.
            val send = error != null || snapshot == null || changes == MetadataChanges.INCLUDE || state.first ||
                snapshot.getDocumentChanges(MetadataChanges.EXCLUDE).isNotEmpty()
            state.first = false
            if (send) listener(snapshot, error)
        }
        return ListenerRegistration {
            registration.remove()
            state.stopped()
        }
    }

    /** Same as [listen], for one document. */
    fun listen(
        doc: DocumentReference,
        source: String,
        changes: MetadataChanges,
        listener: (DocumentSnapshot?, FirebaseFirestoreException?) -> Unit,
    ): ListenerRegistration {
        val opened = screen
        val state = ListenState(doc)
        var shown: Pair<Boolean, Map<String, Any>?>? = null
        val registration = doc.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            val content = snapshot?.let { it.exists() to it.data }
            if (snapshot != null) {
                count(source, opened) {
                    state.reads(snapshot.metadata.isFromCache, 1) {
                        if (content != shown && !snapshot.metadata.hasPendingWrites()) 1 else 0
                    }
                }
            }
            val send = error != null || snapshot == null || changes == MetadataChanges.INCLUDE || state.first || content != shown
            state.first = false
            if (send) {
                shown = content
                listener(snapshot, error)
            }
        }
        return ListenerRegistration {
            registration.remove()
            state.stopped()
        }
    }

    /** A get() of documents: the same task, counted once answered by the server. */
    fun <T : Any> counted(task: Task<T>, source: String): Task<T> {
        val opened = screen
        task.addOnSuccessListener { result ->
            count(source, opened) {
                when (result) {
                    is QuerySnapshot -> if (result.metadata.isFromCache) 0 else maxOf(1, result.size())
                    is DocumentSnapshot -> if (result.metadata.isFromCache) 0 else 1
                    else -> 0
                }
            }
        }
        return task
    }

    /** One listener: whether it is in sync with the server, and whether it resumed a recent one. */
    private class ListenState(private val key: Any) {
        var first = true
        private var synced = false

        /** The documents billed for this event; [changed] counts the documents changed on the server. */
        fun reads(fromCache: Boolean, size: Int, changed: () -> Int): Int {
            val now = SystemClock.elapsedRealtime()
            if (fromCache) {
                if (synced) {
                    lastSynced[key] = now
                    leave()
                }
                synced = false
                return 0
            }
            val n = if (!synced) {
                val last = lastSynced[key]
                when {
                    // Another listener of the same query is live: Firestore listens once for both,
                    // the new one costs nothing (the first count, before 10/12, missed this).
                    (liveSynced[key] ?: 0) > 0 -> 0
                    // Taken up again less than 30 minutes after: only what changed meanwhile.
                    last != null && now - last < RESUME_MILLIS -> changed()
                    else -> maxOf(1, size)
                }
            } else {
                changed()
            }
            if (!synced) liveSynced.merge(key, 1, Int::plus)
            synced = true
            // A few hundred queries a day at most; never kept forever.
            if (lastSynced.size > 2_000) lastSynced.clear()
            lastSynced[key] = now
            return n
        }

        fun stopped() {
            if (synced) {
                lastSynced[key] = SystemClock.elapsedRealtime()
                leave()
            }
            synced = false
        }

        private fun leave() {
            liveSynced.computeIfPresent(key) { _, n -> if (n <= 1) null else n - 1 }
        }
    }
}

/** [Query.addSnapshotListener], counted (see [ReadMeter]). */
fun Query.meteredListener(
    source: String,
    changes: MetadataChanges = MetadataChanges.EXCLUDE,
    listener: (QuerySnapshot?, FirebaseFirestoreException?) -> Unit,
): ListenerRegistration = ReadMeter.listen(this, source, changes, listener)

/** [DocumentReference.addSnapshotListener], counted (see [ReadMeter]). */
fun DocumentReference.meteredListener(
    source: String,
    changes: MetadataChanges = MetadataChanges.EXCLUDE,
    listener: (DocumentSnapshot?, FirebaseFirestoreException?) -> Unit,
): ListenerRegistration = ReadMeter.listen(this, source, changes, listener)

/** A get() counted (see [ReadMeter]). */
fun <T : Any> Task<T>.metered(source: String): Task<T> = ReadMeter.counted(this, source)
