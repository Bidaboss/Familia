package fr.familia.app.core.place

import fr.familia.app.core.model.TripPlaceKind
import java.io.IOException
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.UnknownHostException
import javax.net.ssl.SSLException
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A place found around a destination (récit 103, règle 20): its name, its kind in French, its address when known, its point. */
data class FoundPlace(val name: String, val genre: String, val address: String?, val lat: Double, val lng: Double, val meters: Int)

/** Why OpenStreetMap gave no places (retour E-45): said in the message, so a failure on Wi-Fi is understood. */
enum class SearchFailure {
    /** The phone could not reach the server: no network, or a network that filters it. */
    Offline,

    /** Too many questions at once (code 429), or the server overloaded (502, 503, 504). */
    Busy,

    /** No answer in time. */
    Slow,

    /** Another refusal, or an answer that cannot be read. */
    Other,
}

/** What a search gives: the places (empty when none), or why there are none. */
sealed interface PlaceSearchAnswer {
    data class Found(val places: List<FoundPlace>) : PlaceSearchAnswer
    data class Failed(val cause: SearchFailure) : PlaceSearchAnswer
}

/**
 * The search of an accommodation, a restaurant or a spot around a destination (règle 20), from
 * OpenStreetMap (© les contributeurs d'OpenStreetMap). Only the point of the destination and the
 * typed words leave the phone; nothing is stored.
 */
interface PlaceSearch {
    /**
     * Up to [PLACE_SEARCH_MAX] places within [PLACE_SEARCH_RADIUS] m, nearest first; empty when none, or why
     * the service did not answer. [onNear] gets the few found close by at once, while the search goes on
     * further (VOB-104).
     */
    suspend fun search(lat: Double, lng: Double, kind: TripPlaceKind, text: String, onNear: (List<FoundPlace>) -> Unit = {}): PlaceSearchAnswer
}

/**
 * Overpass, as for « Autour de l'étape »: other servers when the first is busy. The question is
 * really stopped when a newer one replaces it (a key typed): before, each key left its question
 * running, and the main server answers 429 past two at once from the same phone (retour E-45).
 */
class OverpassPlaceSearch(private val now: () -> Long = System::currentTimeMillis) : PlaceSearch {
    /** The answers of the last day (VOB-02): back on the search, the list shows at once. */
    private val cache = PlaceSearchCache(now)

    override suspend fun search(lat: Double, lng: Double, kind: TripPlaceKind, text: String, onNear: (List<FoundPlace>) -> Unit): PlaceSearchAnswer {
        cache.get(lat, lng, kind, text)?.let { return PlaceSearchAnswer.Found(it) }
        // 2 km first (VOB-03): a light question, and really the nearest; 10 km only when that is too few.
        val near = askAny(placeSearchQuery(kind, lat, lng, text, PLACE_SEARCH_NEAR), lat, lng, kind)
        val answer = if (near is PlaceSearchAnswer.Found && near.places.size < PLACE_SEARCH_MAX) {
            if (near.places.isNotEmpty()) onNear(near.places)
            val wide = askAny(placeSearchQuery(kind, lat, lng, text, PLACE_SEARCH_RADIUS), lat, lng, kind)
            if (wide is PlaceSearchAnswer.Found) PlaceSearchAnswer.Found(mergeFound(near.places, wide.places)) else near
        } else {
            near
        }
        if (answer is PlaceSearchAnswer.Found) cache.put(lat, lng, kind, text, answer.places)
        return answer
    }

    /**
     * The main server [FIRST_MS] at most, then the two others at once (VOB-02): the first that finds
     * wins, the other is stopped. Before, each server was tried in turn, 12 s each.
     */
    private suspend fun askAny(query: String, lat: Double, lng: Double, kind: TripPlaceKind): PlaceSearchAnswer {
        val main = withTimeoutOrNull(FIRST_MS) { runInterruptible(Dispatchers.IO) { ask(SERVERS.first(), query, lat, lng, kind) } }
            ?: PlaceSearchAnswer.Failed(SearchFailure.Slow)
        if (main is PlaceSearchAnswer.Found) return main
        val helped = coroutineScope {
            val answers = Channel<PlaceSearchAnswer>(SERVERS.size)
            val asks = SERVERS.drop(1).map { server ->
                launch {
                    answers.send(
                        withTimeoutOrNull(TIMEOUT_MS) { runInterruptible(Dispatchers.IO) { ask(server, query, lat, lng, kind) } }
                            ?: PlaceSearchAnswer.Failed(SearchFailure.Slow),
                    )
                }
            }
            var found: PlaceSearchAnswer? = null
            for (i in asks.indices) {
                val answer = answers.receive()
                if (answer is PlaceSearchAnswer.Found) {
                    found = answer
                    // The other one is stopped, its answer no longer awaited.
                    asks.forEach { it.cancel() }
                    break
                }
            }
            found
        }
        // The cause of the main server is the one said: the others are only a help.
        return helped ?: main
    }

    private fun ask(server: String, query: String, lat: Double, lng: Double, kind: TripPlaceKind): PlaceSearchAnswer = try {
        val connection = URL(server + "?data=" + URLEncoder.encode(query, "UTF-8")).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 6_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("User-Agent", "Familia/1.0 (application familiale)")
            val code = connection.responseCode
            if (code != 200) {
                PlaceSearchAnswer.Failed(failureOfCode(code))
            } else {
                parseFoundPlaces(connection.inputStream.bufferedReader().readText(), lat, lng, kind)?.let { PlaceSearchAnswer.Found(it) }
                    ?: PlaceSearchAnswer.Failed(SearchFailure.Other)
            }
        } finally {
            connection.disconnect()
        }
    } catch (e: InterruptedIOException) {
        // Stopped by a newer question, or no answer in time (SocketTimeoutException is one too).
        PlaceSearchAnswer.Failed(SearchFailure.Slow)
    } catch (e: UnknownHostException) {
        PlaceSearchAnswer.Failed(SearchFailure.Offline)
    } catch (e: ConnectException) {
        PlaceSearchAnswer.Failed(SearchFailure.Offline)
    } catch (e: SSLException) {
        // A Wi-Fi that asks to sign in first, or that filters the server, breaks the secure link.
        PlaceSearchAnswer.Failed(SearchFailure.Offline)
    } catch (e: IOException) {
        PlaceSearchAnswer.Failed(SearchFailure.Other)
    }

    private companion object {
        const val TIMEOUT_MS = 12_000L

        /** The main server alone, before the others are asked too. */
        const val FIRST_MS = 5_000L
        val SERVERS = listOf(
            "https://overpass-api.de/api/interpreter",
            "https://overpass.private.coffee/api/interpreter",
            "https://overpass.kumi.systems/api/interpreter",
        )
    }
}

/** The cause said for an HTTP [code] of Overpass. */
fun failureOfCode(code: Int): SearchFailure = when (code) {
    429, 502, 503, 504 -> SearchFailure.Busy
    else -> SearchFailure.Other
}

const val PLACE_SEARCH_RADIUS = 10_000

/** The first radius asked (VOB-03): within it, the nearest really come first. */
const val PLACE_SEARCH_NEAR = 2_000
const val PLACE_SEARCH_MAX = 12

/**
 * The places found for (point rounded to about 100 m, kind, words), kept [PLACE_SEARCH_CACHE_MS]
 * (VOB-02), [PLACE_SEARCH_CACHE_SIZE] questions at most. Only in memory: nothing is written.
 */
internal class PlaceSearchCache(private val now: () -> Long) {
    private class Kept(val places: List<FoundPlace>, val at: Long)

    private val kept = object : LinkedHashMap<String, Kept>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Kept>?): Boolean = size > PLACE_SEARCH_CACHE_SIZE
    }

    private fun key(lat: Double, lng: Double, kind: TripPlaceKind, text: String): String =
        "%.3f,%.3f,%s,%s".format(Locale.US, lat, lng, kind.name, text.trim().replace(Regex("\\s+"), " ").lowercase(Locale.FRENCH))

    @Synchronized
    fun get(lat: Double, lng: Double, kind: TripPlaceKind, text: String): List<FoundPlace>? {
        val k = key(lat, lng, kind, text)
        val found = kept[k] ?: return null
        if (now() - found.at > PLACE_SEARCH_CACHE_MS) {
            kept.remove(k)
            return null
        }
        return found.places
    }

    @Synchronized
    fun put(lat: Double, lng: Double, kind: TripPlaceKind, text: String, places: List<FoundPlace>) {
        kept[key(lat, lng, kind, text)] = Kept(places, now())
    }
}

internal const val PLACE_SEARCH_CACHE_MS = 24 * 60 * 60 * 1000L
internal const val PLACE_SEARCH_CACHE_SIZE = 60

/** The OpenStreetMap tags of each kind. */
private fun filters(kind: TripPlaceKind): List<String> = when (kind) {
    TripPlaceKind.Lodging -> listOf("[\"tourism\"~\"^(hotel|guest_house|hostel|motel|chalet|apartment|camp_site|caravan_site|alpine_hut)$\"]")
    TripPlaceKind.Restaurant -> listOf("[\"amenity\"~\"^(restaurant|cafe|fast_food|bar|pub|ice_cream|biergarten)$\"]")
    // Récit 138: an excursion is typed, never searched; as a spot if it ever is.
    TripPlaceKind.Spot, TripPlaceKind.Excursion -> listOf(
        "[\"tourism\"~\"^(attraction|museum|viewpoint|gallery|zoo|theme_park|aquarium)$\"]",
        "[\"historic\"~\"^(castle|monument|ruins|memorial|archaeological_site|fort)$\"]",
        "[\"natural\"=\"beach\"]",
        "[\"leisure\"~\"^(park|water_park|nature_reserve)$\"]",
    )
}

/**
 * The Overpass question: named places of [kind] within [radius] m of the point, whose
 * name holds the typed [text] (any case) when there is one. The text is escaped: it can never
 * change the question.
 */
fun placeSearchQuery(kind: TripPlaceKind, lat: Double, lng: Double, text: String, radius: Int = PLACE_SEARCH_RADIUS): String {
    val around = "(around:$radius,${"%.5f".format(Locale.US, lat)},${"%.5f".format(Locale.US, lng)})"
    val words = searchWords(text)
    val name = if (words.isEmpty()) "[\"name\"]" else "[\"name\"~\"$words\",i]"
    val body = filters(kind).joinToString("") { "nwr$it$name$around;" }
    return "[out:json][timeout:20];($body);out center 80;"
}

/** The typed words, at most 60 characters, as a literal for an Overpass regular expression inside quotes. */
fun searchWords(text: String): String {
    val clean = text.trim().replace(Regex("\\s+"), " ").take(60)
    return buildString {
        clean.forEach { c ->
            when {
                c == '"' || c == '\\' -> Unit
                c in "^$.|?*+()[]{}" -> append("\\\\").append(c)
                else -> append(c)
            }
        }
    }
}

/**
 * The places close by, then those found further (VOB-03): the wide answer holds the first 80 by their
 * number, not by distance, so it may miss some of the near ones.
 */
fun mergeFound(near: List<FoundPlace>, wide: List<FoundPlace>): List<FoundPlace> =
    nearestOfEach(near + wide)

/** Within this distance, two places of the same name are the same one, drawn twice on the map. */
private const val SAME_PLACE_METERS = 300

/** Nearest first, each place once. Two places of the same name far apart (a chain, two « Le Port ») both stay. */
private fun nearestOfEach(places: List<FoundPlace>): List<FoundPlace> {
    val kept = mutableListOf<FoundPlace>()
    places.sortedBy { it.meters }.forEach { place ->
        val known = kept.any { it.name.equals(place.name, ignoreCase = true) && distanceMeters(it.lat, it.lng, place.lat, place.lng) <= SAME_PLACE_METERS }
        if (!known) kept += place
    }
    return kept.take(PLACE_SEARCH_MAX)
}

/** Reads an Overpass answer: named places, nearest first, at most [PLACE_SEARCH_MAX]; null when it is not readable. */
fun parseFoundPlaces(json: String, lat: Double, lng: Double, kind: TripPlaceKind): List<FoundPlace>? = runCatching {
    val elements = Json.parseToJsonElement(json).jsonObject["elements"]?.jsonArray ?: return@runCatching null
    elements.mapNotNull { element ->
        val item: JsonObject = element.jsonObject
        val tags = item["tags"]?.jsonObject ?: return@mapNotNull null
        fun tag(key: String) = tags[key]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
        val name = tag("name") ?: return@mapNotNull null
        val center = item["center"]?.jsonObject
        val pointLat = (item["lat"] ?: center?.get("lat"))?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
        val pointLng = (item["lon"] ?: center?.get("lon"))?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
        val street = listOfNotNull(tag("addr:housenumber"), tag("addr:street")).joinToString(" ").ifEmpty { null }
        val address = listOfNotNull(street, tag("addr:city")).joinToString(", ").ifEmpty { null }
        val key = listOf("tourism", "amenity", "historic", "natural", "leisure").firstNotNullOfOrNull { tag(it) }
        FoundPlace(name.take(120), foundGenre(key, kind), address?.take(200), pointLat, pointLng, distanceMeters(lat, lng, pointLat, pointLng))
    }.let(::nearestOfEach)
}.getOrNull()

/** The kind of a found place in French, from its OpenStreetMap tag. */
fun foundGenre(tag: String?, kind: TripPlaceKind): String = when (tag) {
    "hotel", "motel" -> "Hôtel"
    "guest_house" -> "Chambre d'hôtes"
    "hostel" -> "Auberge de jeunesse"
    "chalet" -> "Gîte"
    "apartment" -> "Appartement"
    "camp_site" -> "Camping"
    "caravan_site" -> "Aire de camping-car"
    "alpine_hut" -> "Refuge"
    "biergarten" -> "Bar"
    "fort" -> "Fort"
    "beach" -> "Plage"
    "park" -> "Parc"
    "water_park" -> "Parc aquatique"
    "nature_reserve" -> "Réserve naturelle"
    null -> when (kind) {
        TripPlaceKind.Lodging -> "Hébergement"
        TripPlaceKind.Restaurant -> "Restaurant"
        TripPlaceKind.Spot -> "Lieu à voir"
        TripPlaceKind.Excursion -> "Excursion"
    }
    else -> genreOf(tag)
}
