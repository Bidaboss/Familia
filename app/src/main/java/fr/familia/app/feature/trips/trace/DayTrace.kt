package fr.familia.app.feature.trips.trace

import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * « Tracer ma journée » (récit 151): the rules of a trace, pure, so they are tested without Android.
 * A trace is voluntary, off every morning, private until its author shares it; one point a minute,
 * none when the phone has not moved 20 m; it stops at 22 h, at the end of the trip and under 15 %
 * of battery. Offered to the adults who go, during the days of the trip only.
 */
object DayTrace {
    /** One point a minute (récit 151). */
    const val INTERVAL_MS = 60_000L

    /** No point when the phone has not moved more than this (fewer writes, the same line). */
    const val MIN_MOVE_M = 20.0

    /** The trace stops by itself at this hour. */
    val STOP_AT: LocalTime = LocalTime.of(22, 0)

    /** Under this battery level, unplugged, the trace stops (a notification says so). */
    const val MIN_BATTERY = 15

    /** The points go to the server in batches: after this many new points, and when it stops. */
    const val BATCH_POINTS = 10

    /** As the rules allow (firestore.rules, traces): the text of the points of one day. */
    const val MAX_POINTS_TEXT = 60_000

    /** The id of the document of a day: « {day}_{memberId} », one per person and day. */
    fun documentId(day: LocalDate, memberId: String): String = "${day}_$memberId"

    /** The switch shows on the days of the trip only, for an adult who goes. */
    fun offered(start: LocalDate, end: LocalDate, today: LocalDate, isParticipant: Boolean, isAdult: Boolean): Boolean =
        isParticipant && isAdult && !today.isBefore(start) && !today.isAfter(end)

    /** Why a trace stops now, or null while it may go on. */
    fun stopReason(now: LocalTime, today: LocalDate, traceDay: LocalDate, tripEnd: LocalDate, battery: Int?, charging: Boolean): TraceStop? = when {
        today.isAfter(tripEnd) -> TraceStop.TripEnded
        today != traceDay || !now.isBefore(STOP_AT) -> TraceStop.Evening
        battery != null && !charging && battery < MIN_BATTERY -> TraceStop.Battery
        else -> null
    }

    /** True when [next] is far enough from the last point kept to be kept too. */
    fun keeps(last: TracePoint?, next: TracePoint): Boolean = last == null || distanceM(last, next) > MIN_MOVE_M

    /** The length of the line, in km. */
    fun km(points: List<TracePoint>): Double = points.zipWithNext { a, b -> distanceM(a, b) }.sum() / 1000.0

    /** « 8,4 km » with one decimal, the French way. */
    fun kmLabel(km: Double): String = String.format(Locale.FRANCE, "%.1f", km)

    /** « 9 h 12 ». */
    fun timeLabel(minuteOfDay: Int): String {
        val h = minuteOfDay / 60
        val m = minuteOfDay % 60
        return if (m == 0) "$h h" else "$h h ${m.toString().padStart(2, '0')}"
    }

    /** The distance between two points on the Earth, in metres (haversine). */
    fun distanceM(a: TracePoint, b: TracePoint): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLng = Math.toRadians(b.lng - a.lng)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLng / 2).pow(2)
        return 2 * r * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    /**
     * The points as one text « lat,lng,minute;… » (5 decimals, about a metre): one document per day,
     * never one per minute. The minute is the minute of the day, kept for the steps of the evening
     * (lot 2) and never shown to the family.
     */
    fun encode(points: List<TracePoint>): String = points.joinToString(";") {
        String.format(Locale.ROOT, "%.5f,%.5f,%d", it.lat, it.lng, it.minute)
    }

    /** The points of a text written by [encode]; a broken piece is left out. */
    fun decode(text: String?): List<TracePoint> = text.orEmpty().split(';').mapNotNull { piece ->
        val parts = piece.split(',')
        if (parts.size != 3) return@mapNotNull null
        val lat = parts[0].toDoubleOrNull() ?: return@mapNotNull null
        val lng = parts[1].toDoubleOrNull() ?: return@mapNotNull null
        val minute = parts[2].toIntOrNull() ?: return@mapNotNull null
        TracePoint(lat, lng, minute)
    }
}

/** A point of a trace: where, and the minute of the day (0 to 1439). */
data class TracePoint(val lat: Double, val lng: Double, val minute: Int)

/** Why a trace stopped by itself. */
enum class TraceStop { Evening, TripEnded, Battery }
