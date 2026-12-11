package fr.familia.app.core.data

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.feature.trips.trace.DayTrace
import fr.familia.app.feature.trips.trace.TracePoint
import fr.familia.app.core.usage.metered
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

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

    /** Deletes the trace of that day for good, for its author alone. */
    suspend fun delete(tripId: String, memberId: String, day: LocalDate)
}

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
        ref(tripId, memberId, day).delete().await()
    }
}
