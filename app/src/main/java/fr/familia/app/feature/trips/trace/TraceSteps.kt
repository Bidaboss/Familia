package fr.familia.app.feature.trips.trace

/** A stop of the day (écran E): where, from when to when, and how far from the step before. */
data class TraceStep(val lat: Double, val lng: Double, val from: Int, val to: Int, val kmBefore: Double)

/** The evening of a trace: the line's ends, its steps, its length. */
data class TraceSummary(
    val start: TracePoint,
    val end: TracePoint,
    val steps: List<TraceStep>,
    /** From the last step (or the start) to the end. */
    val kmToEnd: Double,
    val km: Double,
)

/**
 * The steps of a trace (récit 151, écran E): a stop of 15 minutes or more within about 100 m. The
 * phone keeps no point while it does not move, so a stop is the time from its first point to the
 * first point beyond 100 m. A stop at the very start is the « Départ », at the very end the
 * « Arrivée »: neither is a numbered step.
 */
object TraceSteps {
    const val STOP_RADIUS_M = 100.0
    const val STOP_MINUTES = 15

    /** A step takes the name of a place of the trip within this distance (✓ on the maquette). */
    const val PLACE_MATCH_M = 150.0

    /** The most points of a line shared: enough for a day on a phone screen (the rules allow 30 000 signs). */
    const val SHARED_POINTS = 800

    /** The most steps shared, as the rules allow. */
    const val SHARED_STEPS = 30

    fun summary(points: List<TracePoint>): TraceSummary? {
        if (points.isEmpty()) return null
        val cum = DoubleArray(points.size)
        for (k in 1 until points.size) cum[k] = cum[k - 1] + DayTrace.distanceM(points[k - 1], points[k])
        val steps = mutableListOf<TraceStep>()
        var lastIndex = 0
        var i = 0
        while (i < points.size) {
            var j = i
            while (j + 1 < points.size && DayTrace.distanceM(points[i], points[j + 1]) <= STOP_RADIUS_M) j++
            val leaves = if (j + 1 < points.size) points[j + 1].minute else points[j].minute
            val long = leaves - points[i].minute >= STOP_MINUTES
            if (long && i > 0 && j < points.size - 1) {
                val cluster = points.subList(i, j + 1)
                steps += TraceStep(
                    lat = cluster.sumOf { it.lat } / cluster.size,
                    lng = cluster.sumOf { it.lng } / cluster.size,
                    from = points[i].minute,
                    to = leaves,
                    kmBefore = (cum[i] - cum[lastIndex]) / 1000.0,
                )
                lastIndex = j
                i = j + 1
            } else {
                i++
            }
        }
        return TraceSummary(
            start = points.first(),
            end = points.last(),
            steps = steps,
            kmToEnd = (cum.last() - cum[lastIndex]) / 1000.0,
            km = cum.last() / 1000.0,
        )
    }

    /** The index of the place of the trip nearest a step within [PLACE_MATCH_M], or -1. */
    fun nearest(lat: Double, lng: Double, places: List<Pair<Double, Double>>): Int {
        val here = TracePoint(lat, lng, 0)
        var best = -1
        var bestM = PLACE_MATCH_M
        places.forEachIndexed { k, (pLat, pLng) ->
            val m = DayTrace.distanceM(here, TracePoint(pLat, pLng, 0))
            if (m <= bestM) {
                best = k
                bestM = m
            }
        }
        return best
    }

    /** The line shared: [SHARED_POINTS] at most, evenly taken, the first and the last kept. No hours. */
    fun sharedLine(points: List<TracePoint>): List<Pair<Double, Double>> {
        if (points.size <= SHARED_POINTS) return points.map { it.lat to it.lng }
        val step = (points.size - 1).toDouble() / (SHARED_POINTS - 1)
        return (0 until SHARED_POINTS).map { k -> points[Math.round(k * step).toInt().coerceAtMost(points.size - 1)] }.map { it.lat to it.lng }
    }

    /** « lat,lng;… », 5 decimals. */
    fun encodeLine(line: List<Pair<Double, Double>>): String =
        line.joinToString(";") { (lat, lng) -> String.format(java.util.Locale.ROOT, "%.5f,%.5f", lat, lng) }

    fun decodeLine(text: String?): List<Pair<Double, Double>> = text.orEmpty().split(';').mapNotNull { piece ->
        val parts = piece.split(',')
        val lat = parts.getOrNull(0)?.toDoubleOrNull() ?: return@mapNotNull null
        val lng = parts.getOrNull(1)?.toDoubleOrNull() ?: return@mapNotNull null
        if (parts.size != 2) null else lat to lng
    }
}
