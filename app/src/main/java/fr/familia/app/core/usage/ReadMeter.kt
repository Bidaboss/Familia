package fr.familia.app.core.usage

import android.content.Context
import android.os.SystemClock
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import fr.familia.app.BuildConfig
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Relevé des lectures Firestore (AUDIT-13), in the test app ONLY (debug build, « .test »): which
 * screen and which listener make the documents read from the server. Nothing is sent anywhere: the
 * counts stay in a file of the phone, shown and shared from Administration > « Suivi et coûts ».
 * In the published app, [enabled] is false and every wrapper below is the plain Firestore call.
 *
 * It is an estimate of what Google bills, from what the phone receives:
 * - a listener's first answer from the server counts every document of the answer (at least 1),
 *   unless the same query was listened to less than 30 minutes before: Firestore then resumes
 *   it and bills only the documents changed meanwhile;
 * - after that, each document changed on the server counts 1 (one's own writes cost no read);
 * - a get() answered by the server counts its documents (at least 1).
 * Reads made by the Cloud Functions are not seen here.
 */
object ReadMeter {
    /** Only the test app counts. */
    val enabled: Boolean = BuildConfig.DEBUG

    /** The screen shown now, such as « EventDetailDestination ». */
    @Volatile
    var screen: String = "Démarrage"

    /** The screen of a navigation route, such as « EventDetailDestination ». */
    fun show(route: String?) {
        if (!enabled) return
        screen = route?.substringBefore('/')?.substringBefore('?')?.substringAfterLast('.') ?: "Aucun écran"
    }

    private const val RESUME_MILLIS = 30 * 60 * 1000L
    private const val FILE = "releve-lectures.tsv"

    /** By « screen \t source »: documents read, listeners started, get() made. */
    private class Line(var reads: Long = 0, var listens: Long = 0, var gets: Long = 0)

    private val lines = ConcurrentHashMap<String, Line>()
    @Volatile private var since: Long = System.currentTimeMillis()

    /** When each query or document was last in sync with the server, to tell a resumed listener. */
    private val lastSynced = ConcurrentHashMap<Any, Long>()

    private var file: File? = null
    private val saving = AtomicBoolean(false)

    /** Reads the counts kept from the last runs of the app. */
    fun init(context: Context) {
        if (!enabled) return
        val f = File(context.filesDir, FILE)
        file = f
        runCatching {
            if (!f.exists()) return@runCatching
            f.readLines().forEach { row ->
                val cells = row.split('\t')
                if (cells.size == 2 && cells[0] == "since") {
                    since = cells[1].toLongOrNull() ?: since
                } else if (cells.size == 5) {
                    lines["${cells[0]}\t${cells[1]}"] = Line(cells[2].toLong(), cells[3].toLong(), cells[4].toLong())
                }
            }
        }
    }

    private fun line(source: String, screen: String): Line = lines.getOrPut("$screen\t$source") { Line() }

    private fun count(source: String, screen: String, reads: Int = 0, listens: Int = 0, gets: Int = 0) {
        if (reads == 0 && listens == 0 && gets == 0) return
        val l = line(source, screen)
        synchronized(l) {
            l.reads += reads
            l.listens += listens
            l.gets += gets
        }
        saveSoon()
    }

    /** Writes the file a few seconds later, once, however many reads come meanwhile. */
    private fun saveSoon() {
        val f = file ?: return
        if (!saving.compareAndSet(false, true)) return
        Thread({
            try {
                Thread.sleep(5_000)
            } catch (e: InterruptedException) {
                // Saved now.
            }
            saving.set(false)
            runCatching {
                val rows = buildList {
                    add("since\t$since")
                    lines.forEach { (key, l) -> synchronized(l) { add("$key\t${l.reads}\t${l.listens}\t${l.gets}") } }
                }
                f.writeText(rows.joinToString("\n"))
            }
        }, "familia-read-meter").apply { priority = Thread.MIN_PRIORITY }.start()
    }

    /** Starts the count again from now. */
    fun reset() {
        lines.clear()
        since = System.currentTimeMillis()
        saveSoon()
    }

    /** The counts as a text to read or share: by screen, by source, and screen and source. */
    fun report(): String {
        val all = lines.map { (key, l) -> Triple(key.substringBefore('\t'), key.substringAfter('\t'), synchronized(l) { Line(l.reads, l.listens, l.gets) }) }
        val total = all.sumOf { it.third.reads }
        val hours = ((System.currentTimeMillis() - since) / 3_600_000.0).coerceAtLeast(0.01)
        return buildString {
            appendLine("Relevé des lectures Firestore (appli de test)")
            appendLine("Depuis : ${java.text.SimpleDateFormat("dd/MM HH:mm", java.util.Locale.FRANCE).format(java.util.Date(since))} (${"%.1f".format(hours)} h)")
            appendLine("Total : $total documents lus")
            appendLine()
            appendLine("== Par écran ==")
            all.groupBy { it.first }.map { (s, rows) -> s to rows.sumOf { it.third.reads } }.sortedByDescending { it.second }
                .forEach { (s, n) -> appendLine("$n\t$s") }
            appendLine()
            appendLine("== Par source (fichier:ligne) ==")
            all.groupBy { it.second }.map { (src, rows) -> Triple(src, rows.sumOf { it.third.reads }, rows.sumOf { it.third.listens + it.third.gets }) }
                .sortedByDescending { it.second }
                .forEach { (src, n, opens) -> appendLine("$n\t$src\t($opens écoutes ou lectures)") }
            appendLine()
            appendLine("== Écran et source ==")
            all.sortedByDescending { it.third.reads }.take(60)
                .forEach { (s, src, l) -> appendLine("${l.reads}\t$s\t$src\t${l.listens} écoutes\t${l.gets} get") }
        }
    }

    /** The plain listener in the published app; in the test app, the same events, counted. */
    fun listen(
        query: Query,
        source: String,
        changes: MetadataChanges,
        listener: (QuerySnapshot?, FirebaseFirestoreException?) -> Unit,
    ): ListenerRegistration {
        if (!enabled) return query.addSnapshotListener(changes) { s, e -> listener(s, e) }
        val opened = screen
        count(source, opened, listens = 1)
        val state = ListenState(query)
        val registration = query.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            if (snapshot != null) {
                count(source, opened, reads = state.reads(snapshot.metadata.isFromCache, snapshot.size()) {
                    snapshot.getDocumentChanges(MetadataChanges.EXCLUDE).count { !it.document.metadata.hasPendingWrites() }
                })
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
        if (!enabled) return doc.addSnapshotListener(changes) { s, e -> listener(s, e) }
        val opened = screen
        count(source, opened, listens = 1)
        val state = ListenState(doc)
        var shown: Pair<Boolean, Map<String, Any>?>? = null
        val registration = doc.addSnapshotListener(MetadataChanges.INCLUDE) { snapshot, error ->
            val content = snapshot?.let { it.exists() to it.data }
            if (snapshot != null) {
                count(source, opened, reads = state.reads(snapshot.metadata.isFromCache, 1) {
                    if (content != shown && !snapshot.metadata.hasPendingWrites()) 1 else 0
                })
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
        if (!enabled) return task
        val opened = screen
        task.addOnSuccessListener { result ->
            val (fromCache, docs) = when (result) {
                is QuerySnapshot -> result.metadata.isFromCache to result.size()
                is DocumentSnapshot -> result.metadata.isFromCache to 1
                else -> return@addOnSuccessListener
            }
            count(source, opened, reads = if (fromCache) 0 else maxOf(1, docs), gets = 1)
        }
        return task
    }

    /** One listener: whether it is in sync with the server, and whether it resumed a recent one. */
    private class ListenState(private val key: Any) {
        var first = true
        private var synced = false
        private var sawCache = false

        /** The documents billed for this event; [changed] counts the documents changed on the server. */
        fun reads(fromCache: Boolean, size: Int, changed: () -> Int): Int {
            val now = SystemClock.elapsedRealtime()
            if (fromCache) {
                if (synced) lastSynced[key] = now
                synced = false
                sawCache = true
                return 0
            }
            val n = if (!synced) {
                val last = lastSynced[key]
                val resumed = sawCache && last != null && now - last < RESUME_MILLIS
                if (resumed) changed() else maxOf(1, size)
            } else {
                changed()
            }
            synced = true
            lastSynced[key] = now
            return n
        }

        fun stopped() {
            if (synced) lastSynced[key] = SystemClock.elapsedRealtime()
        }
    }
}

/** [Query.addSnapshotListener], counted in the test app (see [ReadMeter]). */
fun Query.meteredListener(
    source: String,
    changes: MetadataChanges = MetadataChanges.EXCLUDE,
    listener: (QuerySnapshot?, FirebaseFirestoreException?) -> Unit,
): ListenerRegistration = ReadMeter.listen(this, source, changes, listener)

/** [DocumentReference.addSnapshotListener], counted in the test app (see [ReadMeter]). */
fun DocumentReference.meteredListener(
    source: String,
    changes: MetadataChanges = MetadataChanges.EXCLUDE,
    listener: (DocumentSnapshot?, FirebaseFirestoreException?) -> Unit,
): ListenerRegistration = ReadMeter.listen(this, source, changes, listener)

/** A get() counted in the test app (see [ReadMeter]). */
fun <T : Any> Task<T>.metered(source: String): Task<T> = ReadMeter.counted(this, source)
