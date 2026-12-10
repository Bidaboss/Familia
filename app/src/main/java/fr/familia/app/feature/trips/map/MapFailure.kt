package fr.familia.app.feature.trips.map

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import fr.familia.app.BuildConfig
import fr.familia.app.core.crash.CrashCatcher
import fr.familia.app.core.crash.PendingCrashStore
import fr.familia.app.core.crash.pendingCrash

/**
 * Why the satellite map did not show (retour d'essai du 24/11: never a silent cut). Each reason is
 * its own kind in « Plantages » (Administration), so the admin can copy it: the class name says
 * the reason, the screen field says where and the detail given by Mapbox (never a typed text).
 */
sealed class MapUnavailable(val detail: String, cause: Throwable? = null) : Exception(null, cause) {
    /** No public token in this APK (« APK de publication » without the secret MAPBOX_PUBLIC_TOKEN). */
    class NoToken : MapUnavailable("jeton absent")

    /** A token that is not a public one (pk.). */
    class BadToken : MapUnavailable("jeton non public")

    /** The phone had no network when the map gave up. */
    class NoNetwork(detail: String) : MapUnavailable(detail)

    /** Mapbox said the style could not load ([detail]: its type and message, 401 for a refused token). */
    class SdkError(detail: String) : MapUnavailable(detail)

    /** Nothing drawn in time ([detail]: the delay, and the last error Mapbox gave, if any). */
    class Timeout(detail: String) : MapUnavailable(detail)

    /** E-49: tiles refused while the map shows (imagery missing: token, quota, network); [detail] says which source. */
    class TileError(detail: String) : MapUnavailable(detail)

    /** The view of the map could not even start: its own error is the cause. */
    class ViewFailed(cause: Throwable) : MapUnavailable(viewErrorLine(cause), cause)
}

/** The view's own error, short and without any token: « IllegalStateException: … ». */
internal fun viewErrorLine(cause: Throwable): String =
    listOfNotNull(cause.javaClass.simpleName, cause.message?.replace(Regex("access_token=[^&\\s]*"), "access_token=…"))
        .joinToString(": ").take(60)

/** How long the map waits for its style before it gives up, on a slow phone too. */
const val MAP_STYLE_TIMEOUT_MS = 15_000L

/**
 * The reason of a failure, from what is known when it happens. Pure: the token, the network, the
 * last error of Mapbox ([sdkError], « STYLE: … »), the view's own error, and whether time ran out.
 */
fun mapFailureReason(token: String, online: Boolean, sdkError: String?, viewError: Throwable?, timedOut: Boolean): MapUnavailable = when {
    token.isBlank() -> MapUnavailable.NoToken()
    !token.startsWith("pk.") -> MapUnavailable.BadToken()
    viewError != null -> MapUnavailable.ViewFailed(viewError)
    !online -> MapUnavailable.NoNetwork(listOfNotNull(if (timedOut) "délai ${MAP_STYLE_TIMEOUT_MS / 1000} s" else null, sdkError).joinToString(", ").ifEmpty { "hors ligne" })
    sdkError != null && !timedOut -> MapUnavailable.SdkError(sdkError)
    else -> MapUnavailable.Timeout(listOfNotNull("délai ${MAP_STYLE_TIMEOUT_MS / 1000} s", sdkError?.let { "dernière erreur $it" }).joinToString(", "))
}

/**
 * The error of Mapbox for « Plantages »: its type and message, without any token of an address (C3 of #573), 70 characters at
 * most. The long start of a style error is shortened so the end, the reason (« HTTP status code 429 »), is not cut off
 * (retour d'essai du 10/12: « Failed to load style 'mapbox://styles/mapbo » hid it).
 */
fun mapErrorLine(type: String, message: String): String =
    "$type: ${message.replace(Regex("access_token=[^&\\s]*"), "access_token=…").replace("Failed to load style ", "style ").replace("mapbox://styles/mapbox/", "")}".take(70)

/** Whether [message] is the phone failing to reach the server (no network, no answer in time), not Mapbox refusing. */
fun isNetworkLoss(message: String): Boolean {
    val text = message.lowercase()
    return NETWORK_LOSS_MARKS.any { it in text }
}

private val NETWORK_LOSS_MARKS = listOf(
    "couldn't connect", "could not connect", "unable to resolve", "timed out", "timeout",
    "network is unreachable", "no address associated", "connection reset", "connection abort", "no route to host",
)

/**
 * E-49: the line of a refused tile or source, « SOURCE mapbox.satellite : 401 … », the token
 * hidden. Null for an error of the style itself (handled as a failure of the map).
 */
fun tileErrorLine(type: String, sourceId: String?, message: String): String? {
    if (type != "SOURCE" && type != "TILE") return null
    // The phone lost its network for a moment (un tunnel, la 4G): the map goes on, nothing to report (l'admin, 02/12).
    if (isNetworkLoss(message)) return null
    val source = sourceId?.takeIf { it.isNotBlank() } ?: "?"
    return "$type $source : ${message.replace(Regex("access_token=[^&\\s]*"), "access_token=…")}".take(60)
}

/** E-49: a refused tile or source goes to the log and, once per screen, to « Plantages ». */
fun recordTileError(context: Context, tag: String, type: String, sourceId: String?, message: String) {
    val line = tileErrorLine(type, sourceId, message) ?: return
    android.util.Log.w(tag, "tuile refusée $line")
    MapFailureLog.record(context, MapUnavailable.TileError(line))
}

/** The line of « Plantages » that says where: « Carte TripDetail : délai 15 s ». */
fun mapFailureScreen(where: String, failure: MapUnavailable): String =
    "Carte ${where.ifBlank { "?" }} : ${failure.detail}".take(80)

object MapFailureLog {
    /** Once per kind and screen while the app runs: a map retried ten times is one report. */
    private val written = HashSet<String>()

    fun online(context: Context): Boolean = runCatching {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        manager.getNetworkCapabilities(manager.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }.getOrDefault(true)

    /**
     * Keeps [failure] on the phone with the crashes: it reaches « Plantages » at the next launch.
     * A test APK has no token on purpose (no Drive folder either): that is not a failure to report.
     */
    fun record(context: Context, failure: MapUnavailable, where: String = CrashCatcher.screen) {
        if (failure is MapUnavailable.NoToken && BuildConfig.DOWNLOAD_URL.isBlank()) return
        val key = failure.javaClass.name + "|" + where
        synchronized(written) { if (!written.add(key)) return }
        runCatching { PendingCrashStore(context.applicationContext).add(pendingCrash(failure, mapFailureScreen(where, failure), System.currentTimeMillis())) }
    }
}
