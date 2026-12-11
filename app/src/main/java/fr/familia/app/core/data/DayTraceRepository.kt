package fr.familia.app.core.data

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.SetOptions
import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.metered
import fr.familia.app.core.usage.meteredListener
import fr.familia.app.feature.trips.trace.DayTrace
import fr.familia.app.feature.trips.trace.TracePoint
import fr.familia.app.feature.trips.trace.TraceSteps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/*
 * Tracer ma journée (récit 151): trips/{tripId}/traces/{day}_{memberId}, ONE document per person and
 * day. The points are kept on the phone and sent here in batches, the whole day each time (never a
 * document a minute). Private: the rules let its author alone read, write and delete it.
 */
interface DayTraceRepository {
    /** Writes the whole day of [memberId]; queued by Firestore while offline. */
    suspend fun save(tripId: String, memberId: String, day: LocalDate, points: List<TracePoint>, startMinute: Int)

    /** The points already sent for that day (a trace begun on another phone, or before a reinstall). */
    suspend fun load(tripId: String, memberId: String, day: LocalDate): List<TracePoint>

    /** Deletes the trace of that day for good, for its author alone, and its shared copy. */
    suspend fun delete(tripId: String, memberId: String, day: LocalDate)

    /** « Partager mon tracé » (écran F): a copy without the hour of each point, for the followers of the trip. */
    suspend fun share(tripId: String, trace: SharedTrace)

    /** « Retirer le partage »: the copy goes, the trace is private again. */
    suspend fun unshare(tripId: String, memberId: String, day: LocalDate)

    /** Every trace shared of the trip, for its followers: the whole route at the end (DESIGN-2). */
    fun observeShared(tripId: String): Flow<List<SharedTrace>>

    /** The traces shared of [day] only (the card « Aujourd'hui », the story of the day): a few documents. */
    fun observeSharedDay(tripId: String, day: LocalDate): Flow<List<SharedTrace>>
}

/** A trace shared (écran F): the line and the steps, the hours it began and ended, never the hour of each point. */
data class SharedTrace(
    val memberId: String,
    val name: String,
    val day: LocalDate,
    val line: List<Pair<Double, Double>>,
    val km: Double,
    val fromMinute: Int,
    val toMinute: Int,
    val stops: List<SharedStop>,
)

data class SharedStop(val name: String, val lat: Double, val lng: Double)

class FirestoreDayTraceRepository(private val db: FamilyRoot) : DayTraceRepository {

    private fun ref(tripId: String, memberId: String, day: LocalDate) =
        db.collection("trips").document(tripId).collection("traces").document(DayTrace.documentId(day, memberId))

    override suspend fun save(tripId: String, memberId: String, day: LocalDate, points: List<TracePoint>, startMinute: Int) {
        // The oldest points go first if a day ever passes the limit of the rules (never at one a minute).
        var text = DayTrace.encode(points)
        var kept = points
        while (text.length > DayTrace.MAX_POINTS_TEXT && kept.size > 1) {
            kept = kept.drop(kept.size / 10 + 1)
            text = DayTrace.encode(kept)
        }
        val data = mapOf(
            "memberId" to memberId,
            "day" to day.toString(),
            "points" to text,
            "km" to DayTrace.km(kept),
            "startMinute" to startMinute.toLong(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        // Not awaited past the local write: offline, Firestore sends it when the network is back.
        ref(tripId, memberId, day).set(data, SetOptions.merge())
    }

    override suspend fun load(tripId: String, memberId: String, day: LocalDate): List<TracePoint> =
        runCatching { DayTrace.decode(ref(tripId, memberId, day).get().metered("DayTraceRepository:load").await().getString("points")) }.getOrDefault(emptyList())

    override suspend fun delete(tripId: String, memberId: String, day: LocalDate) {
        shared(tripId).document(DayTrace.documentId(day, memberId)).delete().await()
        ref(tripId, memberId, day).delete().await()
    }

    private fun shared(tripId: String) = db.collection("trips").document(tripId).collection("sharedTraces")

    override suspend fun share(tripId: String, trace: SharedTrace) {
        val data = mapOf(
            "memberId" to trace.memberId,
            "name" to trace.name,
            "day" to trace.day.toString(),
            "line" to TraceSteps.encodeLine(trace.line),
            "km" to trace.km,
            "fromMinute" to trace.fromMinute.toLong(),
            "toMinute" to trace.toMinute.toLong(),
            "stops" to trace.stops.take(TraceSteps.SHARED_STEPS).map { mapOf("name" to it.name.take(80), "lat" to it.lat, "lng" to it.lng) },
            "sharedAt" to FieldValue.serverTimestamp(),
        )
        shared(tripId).document(DayTrace.documentId(trace.day, trace.memberId)).set(data).await()
    }

    override suspend fun unshare(tripId: String, memberId: String, day: LocalDate) {
        shared(tripId).document(DayTrace.documentId(day, memberId)).delete().await()
    }

    /*
     * Audit technique 11/12: one listener per trip (or per trip and day), shared by every screen that
     * shows it (page of the trip, story, gazette) and kept a minute after the last one left. A query on
     * one field needs no composite index.
     */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sharedAll = ConcurrentHashMap<String, Flow<List<SharedTrace>>>()
    private val sharedDays = ConcurrentHashMap<String, Flow<List<SharedTrace>>>()

    override fun observeShared(tripId: String): Flow<List<SharedTrace>> =
        sharedAll.getOrPut("${db.familyId}/$tripId") { listen(shared(tripId), "DayTraceRepository:shared").sharedWhileUsed(scope) }

    override fun observeSharedDay(tripId: String, day: LocalDate): Flow<List<SharedTrace>> =
        sharedDays.getOrPut("${db.familyId}/$tripId/$day") {
            listen(shared(tripId).whereEqualTo("day", day.toString()), "DayTraceRepository:sharedDay").sharedWhileUsed(scope)
        }

    private fun listen(query: Query, label: String): Flow<List<SharedTrace>> = callbackFlow {
        val registration = query.meteredListener(label) { snapshot, error ->
            if (error != null) {
                if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    trySend(emptyList())
                    close()
                } else {
                    close(error)
                }
                return@meteredListener
            }
            trySend(
                snapshot?.documents.orEmpty().mapNotNull { doc ->
                    SharedTrace(
                        memberId = doc.getString("memberId") ?: return@mapNotNull null,
                        name = doc.getString("name").orEmpty(),
                        day = runCatching { LocalDate.parse(doc.getString("day")) }.getOrNull() ?: return@mapNotNull null,
                        line = TraceSteps.decodeLine(doc.getString("line")),
                        km = doc.getDouble("km") ?: 0.0,
                        fromMinute = doc.getLong("fromMinute")?.toInt() ?: 0,
                        toMinute = doc.getLong("toMinute")?.toInt() ?: 0,
                        stops = (doc.get("stops") as? List<*>).orEmpty().mapNotNull { raw ->
                            val m = raw as? Map<*, *> ?: return@mapNotNull null
                            SharedStop(
                                name = m["name"] as? String ?: return@mapNotNull null,
                                lat = (m["lat"] as? Number)?.toDouble() ?: return@mapNotNull null,
                                lng = (m["lng"] as? Number)?.toDouble() ?: return@mapNotNull null,
                            )
                        },
                    )
                },
            )
        }
        awaitClose { registration.remove() }
    }
}
