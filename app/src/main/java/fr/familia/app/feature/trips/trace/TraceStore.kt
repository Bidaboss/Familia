package fr.familia.app.feature.trips.trace

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.time.LocalDate

/** The trace that runs: what the service needs to go on, and what the switch shows. */
data class TraceSession(
    val tripId: String,
    /** The family of the trip (Plusieurs familles): the points go there, whatever is open later. */
    val familyId: String,
    val memberId: String,
    val day: LocalDate,
    val tripEnd: LocalDate,
    /** The place of the day, for the notification (« La Plage »). */
    val place: String,
    /** The minute of the day it began: « Depuis 9 h 12 ». */
    val startMinute: Int,
)

/** What the switch of the page shows while the trace runs (écran D). */
data class TraceLive(val tripId: String, val day: LocalDate, val startMinute: Int, val km: Double)

/** The trace of this phone, seen by the screens: null while none runs. */
object TraceRunning {
    private val live = MutableStateFlow<TraceLive?>(null)
    val state: StateFlow<TraceLive?> = live.asStateFlow()

    internal fun set(value: TraceLive?) {
        live.value = value
    }
}

/**
 * Kept on the phone: the trace that runs, the points of the day (one text file per day, a line
 * per point, sent in batches), and the explanations already shown once (écrans B and C).
 */
class TraceStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("day-trace", Context.MODE_PRIVATE)
    private val folder get() = File(app.filesDir, "traces")

    /** Écran B shows once, the first time. */
    var explained: Boolean
        get() = prefs.getBoolean(KEY_EXPLAINED, false)
        set(value) = prefs.edit().putBoolean(KEY_EXPLAINED, value).apply()

    /** « Approximative » chosen: the sheet says once that the exact position is needed. */
    var exactExplained: Boolean
        get() = prefs.getBoolean(KEY_EXACT, false)
        set(value) = prefs.edit().putBoolean(KEY_EXACT, value).apply()

    fun session(): TraceSession? {
        val tripId = prefs.getString("tripId", null) ?: return null
        return runCatching {
            TraceSession(
                tripId = tripId,
                familyId = prefs.getString("familyId", null)!!,
                memberId = prefs.getString("memberId", null)!!,
                day = LocalDate.parse(prefs.getString("day", null)),
                tripEnd = LocalDate.parse(prefs.getString("tripEnd", null)),
                place = prefs.getString("place", "").orEmpty(),
                startMinute = prefs.getInt("startMinute", 0),
            )
        }.getOrNull()
    }

    fun start(session: TraceSession) {
        prefs.edit()
            .putString("tripId", session.tripId)
            .putString("familyId", session.familyId)
            .putString("memberId", session.memberId)
            .putString("day", session.day.toString())
            .putString("tripEnd", session.tripEnd.toString())
            .putString("place", session.place)
            .putInt("startMinute", session.startMinute)
            .apply()
    }

    fun clear() {
        prefs.edit().remove("tripId").remove("familyId").remove("memberId").remove("day").remove("tripEnd").remove("place").remove("startMinute").apply()
    }

    /** The minute the trace of that day first began on this phone (relaunched the same day, it goes on). */
    fun firstMinute(session: TraceSession): Int? = prefs.getInt(fileName(session) + ":start", -1).takeIf { it >= 0 }

    fun keepFirstMinute(session: TraceSession) {
        if (firstMinute(session) == null) prefs.edit().putInt(fileName(session) + ":start", session.startMinute).apply()
    }

    fun points(session: TraceSession): List<TracePoint> = points(session.familyId, session.tripId, session.day, session.memberId)

    /** The points kept on this phone for that day (écran E), empty if it traced elsewhere. */
    fun points(familyId: String, tripId: String, day: LocalDate, memberId: String): List<TracePoint> {
        val file = File(folder, fileName(familyId, tripId, day, memberId))
        return if (file.exists()) DayTrace.decode(file.readLines().joinToString(";")) else emptyList()
    }

    /** « Supprimer mon tracé »: the points of that day go from the phone too. */
    fun forget(familyId: String, tripId: String, day: LocalDate, memberId: String) {
        val name = fileName(familyId, tripId, day, memberId)
        File(folder, name).delete()
        prefs.edit().remove("$name:start").apply()
    }

    fun append(session: TraceSession, point: TracePoint) {
        folder.mkdirs()
        File(folder, fileName(session)).appendText(DayTrace.encode(listOf(point)) + "\n")
    }

    /** The files of the days before go: their points are on the server (one document per day). */
    fun sweep(today: LocalDate) {
        folder.listFiles()?.forEach { file ->
            val day = DAY.find(file.name)?.value?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (day == null || day.isBefore(today.minusDays(2))) file.delete()
        }
    }

    private fun fileName(s: TraceSession) = fileName(s.familyId, s.tripId, s.day, s.memberId)

    private fun fileName(familyId: String, tripId: String, day: LocalDate, memberId: String) = "${familyId}_${tripId}_${day}_$memberId.txt"

    private companion object {
        const val KEY_EXPLAINED = "explained"
        const val KEY_EXACT = "exactExplained"
        val DAY = Regex("\\d{4}-\\d{2}-\\d{2}")
    }
}
