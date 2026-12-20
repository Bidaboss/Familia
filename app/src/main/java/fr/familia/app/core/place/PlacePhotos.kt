package fr.familia.app.core.place

import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * A real photo of a place (règle 12, PRODUIT-153), from Wikimedia Commons through the French
 * Wikipedia page of the place, with the credit to show beside it (author and licence).
 */
data class PlacePhoto(val url: String, val credit: String)

/** The photo of a place, read at display time; the images themselves go through the cache of Coil. */
interface PlacePhotos {
    /** The photo of [place], or null when there is none, no network, or a page that names several places. */
    suspend fun of(place: String): PlacePhoto?

    /**
     * The photo of [place], else, when its page has none (« La Samoure », DESIGN-104 A), the photo
     * of the nearest Wikipedia page around [lat], [lng] that has one. Null when none is found.
     */
    suspend fun of(place: String, lat: Double?, lng: Double?): PlacePhoto? = of(place)

    /**
     * The photo of the nearest Wikipedia page around [lat], [lng] that has one, other than [except]:
     * the second chance of a cover whose image could not be shown (retour E-47).
     */
    suspend fun near(lat: Double, lng: Double, except: String? = null): PlacePhoto? = null

    /**
     * « Chercher une photo automatiquement » (DESIGN-3, 03/12): forgets what was kept for [place] and
     * around [lat], [lng], so that the next search asks Wikipedia again.
     */
    fun forget(place: String, lat: Double?, lng: Double?) {}
}

/**
 * True when [key], kept by [WikimediaPlacePhotos], belongs to [title] or to its point: its name, the
 * pages around (« @lat,lng » and « @lat,lng-<image> ») and the towns of OpenStreetMap (« wd10@lat,lng-<name> »).
 */
internal fun keptFor(key: String, title: String, lat: Double?, lng: Double?): Boolean {
    if (key == title) return true
    if (lat == null || lng == null) return false
    val at = "@%.3f,%.3f".format(java.util.Locale.ROOT, lat, lng)
    return key == at || key.startsWith("$at-") || (key.startsWith("wd") && key.contains("$at-"))
}

/**
 * What a photo search found, kept on the phone between launches (retour du 03/12, « les photos sont
 * longues à arriver »): a trip opened again shows its photos at once and asks Wikimedia nothing.
 */
interface PlacePhotoStore {
    fun get(key: String): KeptPhoto?
    fun put(key: String, photo: PlacePhoto?)
    fun removeIf(predicate: (String) -> Boolean)
}

/** A search kept on the phone: its photo (null: none was found) and when it was found. */
data class KeptPhoto(val photo: PlacePhoto?, val atMs: Long) {
    /** A photo is kept 60 days; « none » only 3 days, so a page given a photo since is found. */
    fun isFresh(nowMs: Long): Boolean = nowMs - atMs in 0..(if (photo != null) PHOTO_KEPT_MS else NONE_KEPT_MS)

    /** « time\nurl\ncredit », or « time » alone for none. */
    fun encode(): String = if (photo == null) "$atMs" else "$atMs\n${photo.url}\n${photo.credit}"

    companion object {
        const val PHOTO_KEPT_MS = 60L * 24 * 3_600_000
        const val NONE_KEPT_MS = 3L * 24 * 3_600_000

        fun decode(text: String): KeptPhoto? {
            val parts = text.split('\n', limit = 3)
            val at = parts[0].toLongOrNull() ?: return null
            if (parts.size == 1) return KeptPhoto(null, at)
            val url = parts[1].takeIf { it.startsWith("https://upload.wikimedia.org/") } ?: return null
            return KeptPhoto(PlacePhoto(url, parts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: DEFAULT_CREDIT), at)
        }
    }
}

/** [PlacePhotoStore] in the preferences of the phone; a search kept too long is asked again. */
class PreferencesPlacePhotoStore(
    private val prefs: android.content.SharedPreferences,
    private val now: () -> Long = System::currentTimeMillis,
) : PlacePhotoStore {
    override fun get(key: String): KeptPhoto? =
        prefs.getString(key, null)?.let(KeptPhoto::decode)?.takeIf { it.isFresh(now()) }

    override fun put(key: String, photo: PlacePhoto?) {
        prefs.edit().putString(key, KeptPhoto(photo, now()).encode()).apply()
    }

    override fun removeIf(predicate: (String) -> Boolean) {
        val gone = prefs.all.keys.filter(predicate)
        if (gone.isNotEmpty()) prefs.edit().apply { gone.forEach(::remove) }.apply()
    }
}

/** Before the one more try of a cover left drawn (retour du 02/12): past the pause asked by Wikimedia, spread a little. */
fun coverRetryDelayMs(seed: Int): Long = 35_000L + seed.mod(6) * 4_000L

/** The summary service of Wikipedia in French then the image info of Commons: free, no key, a generic User-Agent. */
class WikimediaPlacePhotos(
    /** Why a photo could not be had (retour du 24/11 soir): « refusé 403 fr.wikipedia.org », for « Plantages ». */
    private val onRefused: (String) -> Unit = {},
    /** What was found, kept on the phone between launches (retour du 03/12): null keeps it for the session only. */
    private val store: PlacePhotoStore? = null,
) : PlacePhotos {
    private val known = java.util.concurrent.ConcurrentHashMap<String, Result<PlacePhoto?>>()

    /** What is known for [key]: this session first, then the phone. */
    private fun kept(key: String): Result<PlacePhoto?>? =
        known[key] ?: store?.get(key)?.let { Result.success(it.photo) }?.also { known[key] = it }

    private fun keep(key: String, found: Result<PlacePhoto?>) {
        known[key] = found
        store?.put(key, found.getOrNull())
    }
    override suspend fun of(place: String): PlacePhoto? {
        val title = place.trim().take(MAX_TITLE).takeIf { it.isNotEmpty() } ?: return null
        kept(title)?.let { return it.getOrNull() }
        val found = withContext(Dispatchers.IO) {
            withTimeoutOrNull(TIMEOUT_MS) {
                runCatching {
                    // Retour du 24/11 23 h 57 (« refusé 404 »): no page has the exact name. The name before
                    // its comma, then the search of Wikipedia, before the pages around (in of(place, lat, lng)).
                    val image = titleCandidates(title).firstNotNullOfOrNull { candidate -> read(photoSummaryUrl(candidate))?.let(::parseSummaryImage) }
                        ?: read(searchPhotosUrl(title))?.let { parseNearbyImage(it) }
                        ?: return@runCatching null
                    val credit = read(commonsInfoUrl(image.file))?.let(::parseCredit) ?: DEFAULT_CREDIT
                    PlacePhoto(image.url, credit)
                }
            }
        }
        // Only a real answer is kept for the session: no network tries again next time.
        if (keepable(found)) keep(title, found!!)
        refusal(found)?.let(onRefused)
        return found?.getOrNull()
    }

    override fun forget(place: String, lat: Double?, lng: Double?) {
        val title = place.trim().take(MAX_TITLE)
        known.keys.removeIf { keptFor(it, title, lat, lng) }
        store?.removeIf { keptFor(it, title, lat, lng) }
    }

    override suspend fun of(place: String, lat: Double?, lng: Double?): PlacePhoto? {
        of(place)?.let { return it }
        // Then the item of OpenStreetMap at the point (DEV-1), before the nearest page with a photo.
        val around = if (lat == null || lng == null) null else wikidataAt(place, lat, lng) ?: near(lat, lng) ?: wider(place, lat, lng)
        // For « Plantages »: where the search went, never the place itself.
        if (around == null) onRefused(noPhotoLine(withPoint = lat != null && lng != null))
        return around
    }

    override suspend fun near(lat: Double, lng: Double, except: String?): PlacePhoto? {
        val key = "@%.3f,%.3f".format(java.util.Locale.ROOT, lat, lng) + (except?.let { "-$it" }.orEmpty())
        kept(key)?.let { return it.getOrNull() }
        val found = withContext(Dispatchers.IO) {
            withTimeoutOrNull(TIMEOUT_MS) {
                runCatching {
                    val image = read(nearbyPhotosUrl(lat, lng))?.let { parseNearbyImage(it, except) } ?: return@runCatching null
                    val credit = read(commonsInfoUrl(image.file))?.let(::parseCredit) ?: DEFAULT_CREDIT
                    PlacePhoto(image.url, credit)
                }
            }
        }
        if (keepable(found)) keep(key, found!!)
        refusal(found)?.let(onRefused)
        return found?.getOrNull()
    }

    /**
     * The Wikidata photo of the town or site of OpenStreetMap at [lat], [lng] (DEV-1, 25/11): the one
     * named like [place] first. Null when OpenStreetMap is busy or none has a photo.
     */
    private suspend fun wikidataAt(place: String, lat: Double, lng: Double, radius: Int = WIKIDATA_PLACE_RADIUS, wide: Boolean = false): PlacePhoto? {
        val key = "wd$radius@%.3f,%.3f-".format(java.util.Locale.ROOT, lat, lng) + place.trim().take(MAX_TITLE)
        kept(key)?.let { return it.getOrNull() }
        val found = withContext(Dispatchers.IO) {
            withTimeoutOrNull(WIKIDATA_TIMEOUT_MS) {
                runCatching {
                    val query = wikidataAroundQuery(lat, lng, radius, wide)
                    val items = OVERPASS_SERVERS.firstNotNullOfOrNull { server ->
                        readQuietly(server + "?data=" + java.net.URLEncoder.encode(query, "UTF-8"))?.let { parseWikidataItems(it, lat, lng, place) }
                    } ?: return@runCatching null
                    items.take(WIKIDATA_ITEMS_TRIED).firstNotNullOfOrNull { item ->
                        val file = read(wikidataImageUrl(item))?.let(::parseWikidataImage) ?: return@firstNotNullOfOrNull null
                        read(commonsPhotoUrl(file))?.let(::parseCommonsPhoto)
                    }
                }
            }
        }
        // Kept only when an item was found: OpenStreetMap busy or slow tries again next time.
        if (found != null && found.getOrNull() != null) keep(key, found)
        return found?.getOrNull()
    }

    /**
     * Nothing within 10 km (demande du 25/11 soir, a trip whose cover stayed drawn): the towns of
     * OpenStreetMap within 20, then 30, then 40 km, one search at a time, the first photo ends it.
     * Each found photo is kept for the session like the others; null keeps the drawing.
     */
    private suspend fun wider(place: String, lat: Double, lng: Double): PlacePhoto? =
        WIKIDATA_WIDER_RADII.firstNotNullOfOrNull { radius -> wikidataAt(place, lat, lng, radius, wide = true) }

    /** An answer of OpenStreetMap, or null: a busy server is common and is not a failure for « Plantages ». */
    private fun readQuietly(address: String): String? = runCatching {
        val connection = URL(address).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 5_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("User-Agent", USER_AGENT)
            if (connection.responseCode == 200) connection.inputStream.bufferedReader().readText() else null
        } finally {
            connection.disconnect()
        }
    }.getOrNull()

    /**
     * One answer of Wikimedia. Retour du 30/11 (« refusé 429 commons.wikimedia.org », 9 times on 2 phones):
     * a screen of trips asks for many photos at once and Wikimedia throttles. So at most [MAX_AT_ONCE]
     * questions run together on the phone (the others wait), and a 429 gets one more try after the
     * pause the server asks for, before it counts as a refusal.
     */
    private fun read(address: String): String? {
        // Wikimedia asked to slow down a moment ago: no new question until the pause is over, so the
        // phone stops adding to the throttle (retour du 30/11, « refusé 429 www.wikidata.org »).
        // Retour du 02/12 (escales d'une croisière restées dessinées): a question not asked is not « no
        // photo ». It is thrown, so the search is not kept for the session and the next display asks again.
        if (System.currentTimeMillis() < coolDownUntil) throw PhotoThrottled()
        if (!AT_ONCE.tryAcquire(WAIT_FOR_TURN_MS, java.util.concurrent.TimeUnit.MILLISECONDS)) throw PhotoThrottled()
        try {
            repeat(2) { attempt ->
                val connection = URL(address).openConnection() as HttpURLConnection
                try {
                    connection.connectTimeout = 5_000
                    connection.readTimeout = 5_000
                    connection.setRequestProperty("User-Agent", USER_AGENT)
                    connection.setRequestProperty("Accept", "application/json")
                    val code = connection.responseCode
                    if (code == 200) return connection.inputStream.bufferedReader().readText()
                    if (code == 429 && attempt == 0) {
                        Thread.sleep(retryPauseMs(connection.getHeaderField("Retry-After")))
                    } else {
                        if (code == 429) {
                            coolDownUntil = System.currentTimeMillis() + COOL_DOWN_MS
                            throw PhotoThrottled()
                        }
                        if (reportsRefusal(code)) onRefused(photoRefusalLine(code, connection.url.host))
                        return null
                    }
                } finally {
                    connection.disconnect()
                }
            }
            return null
        } finally {
            AT_ONCE.release()
        }
    }

    companion object {
        private const val USER_AGENT = WIKIMEDIA_USER_AGENT
        private const val TIMEOUT_MS = 8_000L
        private const val WIKIDATA_TIMEOUT_MS = 14_000L
        private const val MAX_TITLE = 100
        private const val MAX_AT_ONCE = 2
        /** At most this many items of OpenStreetMap are asked to Wikidata for one place. */
        private const val WIKIDATA_ITEMS_TRIED = 4
        private const val WAIT_FOR_TURN_MS = 6_000L
        private val AT_ONCE = java.util.concurrent.Semaphore(MAX_AT_ONCE)

        /** After a 429 that stayed, Wikimedia is left alone for this long, for every screen. */
        private const val COOL_DOWN_MS = 30_000L
        @Volatile private var coolDownUntil = 0L
    }
}

/** The pause before asking again after a 429: what the server asks (in seconds), between 0.5 and 2 s. */
fun retryPauseMs(retryAfter: String?): Long =
    ((retryAfter?.trim()?.toLongOrNull() ?: 1L) * 1_000L).coerceIn(500L, 2_000L)

/**
 * Whether an answer other than 200 goes to « Plantages »: not a 404 (a page that does not exist, the
 * next way is tried) nor a 429 (Wikimedia slowing down: the photo comes next time, nothing to fix).
 */
fun reportsRefusal(code: Int): Boolean = code != 404 && code != 429

/** The line of « Plantages » for an answer other than 200: the code and the site, never the place. */
fun photoRefusalLine(code: Int, host: String?): String = "refusé $code ${host.orEmpty()}".trim().take(60)

/** The line of « Plantages » when no way gave a photo: whether the pages around could be asked. */
fun noPhotoLine(withPoint: Boolean): String =
    if (withPoint) "aucune photo : nom, recherche, Wikidata, 10 à 40 km" else "aucune photo : nom et recherche, lieu sans position"

/**
 * The titles tried for [place]: itself, then the part before its first comma
 * (« Samoure, Charente » then « Samoure »), then without a country or region in brackets
 * (« Port-Joie (Norvège) » then « Port-Joie », retour du 02/12), never empty, never twice.
 */
fun titleCandidates(place: String): List<String> =
    listOfNotNull(place.trim(), place.substringBefore(',').trim(), withoutQualifier(place)).filter { it.isNotEmpty() }.distinct()

/**
 * [place] without a trailing qualifier in brackets that starts with a capital (« Port-Joie (Norvège) »
 * → « Port-Joie »); null when it has none. « En mer (vers Port-Joie) » keeps its words: not a place.
 */
fun withoutQualifier(place: String): String? {
    val match = Regex("^(.+?)\\s*\\((\\p{Lu}[^()]*)\\)\\s*$").matchEntire(place.trim()) ?: return null
    return match.groupValues[1].substringBefore(',').trim().ifEmpty { null }
}

/** The search of French Wikipedia for [place]: the three best pages, with their main image. */
fun searchPhotosUrl(place: String): String =
    "https://fr.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&generator=search" +
        "&gsrsearch=" + URLEncoder.encode(place.trim(), "UTF-8") +
        "&gsrlimit=3&prop=pageimages&piprop=thumbnail%7Coriginal&pithumbsize=$PHOTO_WIDTH"

/**
 * Wikimedia asked to slow down (429), or the phone's turn to ask did not come: the photo is not
 * known yet. Never kept as « no photo », never written to « Plantages » (nothing to fix).
 */
class PhotoThrottled : Exception("Wikimedia freine")

/**
 * Whether [found] may be kept for the session: only a real answer of Wikipedia, with or without a
 * photo. A search that broke, ran out of time or was slowed down is asked again next time.
 */
internal fun keepable(found: Result<PlacePhoto?>?): Boolean = found != null && found.isSuccess

/** A search that broke (no network, unreadable answer) or ran out of time; null when it answered or was only slowed down. */
internal fun refusal(found: Result<PlacePhoto?>?): String? = when {
    found == null -> "délai dépassé"
    found.exceptionOrNull() is PhotoThrottled -> null
    found.isFailure -> found.exceptionOrNull()?.javaClass?.simpleName?.take(60) ?: "erreur"
    else -> null
}

/** Shown when Commons does not say who took the photo. */
const val DEFAULT_CREDIT = "Wikimedia Commons"

/**
 * The width asked to Commons: sharp on a phone, light enough on mobile data. Wikimedia now serves
 * its thumbnails only at standard widths (20, 40, 60, 120, 250, 330, 500, 960, 1280, 1920, 3840);
 * another one is refused, and the cover fell back on its drawing (retour E-47, 1080 before).
 */
const val PHOTO_WIDTH = 960

/** The thumbnail widths Wikimedia serves (retour E-47). */
val WIKIMEDIA_WIDTHS = listOf(20, 40, 60, 120, 250, 330, 500, 960, 1280, 1920, 3840)

/**
 * The User-Agent of every call to Wikipedia, Wikivoyage and Commons, images included: the policy of
 * Wikimedia refuses the default one of a library (« okhttp/… »). Generic: nothing about the family.
 * Retour du 20/12 (HTTP 429 on the image of the day): the policy also asks for a contact, without one the
 * traffic counts as unidentified and gets the lowest limits. The contact is the public repository, as
 * the server's (THIS_DAY_USER_AGENT in thisDay.ts): no name, no address of a person.
 */
const val WIKIMEDIA_USER_AGENT = "Familia/1.0 (https://github.com/Bidaboss/Familia; application familiale Android)"

/** The summary address of a Wikipedia page: spaces become underscores, the rest is encoded. */
fun photoSummaryUrl(title: String): String =
    "https://fr.wikipedia.org/api/rest_v1/page/summary/" + URLEncoder.encode(title.trim().replace(' ', '_'), "UTF-8").replace("+", "%20")

/** The image information of a Commons file, with its author and licence. */
fun commonsInfoUrl(file: String): String =
    "https://commons.wikimedia.org/w/api.php?action=query&format=json&formatversion=2&prop=imageinfo&iiprop=extmetadata&titles=" +
        URLEncoder.encode("File:$file", "UTF-8")

/** The pages of French Wikipedia within 10 km of a point, nearest first, with their main image. */
fun nearbyPhotosUrl(lat: Double, lng: Double): String =
    "https://fr.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&generator=geosearch" +
        "&ggscoord=" + URLEncoder.encode("%.3f|%.3f".format(java.util.Locale.ROOT, lat, lng), "UTF-8") +
        "&ggsradius=10000&ggslimit=10&prop=pageimages&piprop=thumbnail%7Coriginal&pithumbsize=$PHOTO_WIDTH"

/**
 * The first photo among the nearby pages (their order is « index », the nearest first): a real
 * photo (jpg, png, webp), never a drawing, a map or a flag. Null when none has one.
 */
fun parseNearbyImage(json: String, except: String? = null): SummaryImage? = runCatching {
    val pages = Json.parseToJsonElement(json).jsonObject["query"]?.jsonObject?.get("pages")?.jsonArray ?: return@runCatching null
    pages.map { it.jsonObject }
        .sortedBy { it["index"]?.jsonPrimitive?.contentOrNull?.toIntOrNull() ?: Int.MAX_VALUE }
        .firstNotNullOfOrNull { page ->
            val thumb = page["thumbnail"]?.jsonObject?.get("source")?.jsonPrimitive?.contentOrNull
            val original = page["original"]?.jsonObject?.get("source")?.jsonPrimitive?.contentOrNull
            val source = (thumb ?: original)?.takeIf { it.startsWith("https://upload.wikimedia.org/") } ?: return@firstNotNullOfOrNull null
            val file = fileName(original ?: source)?.takeIf(::isPhotoFile) ?: return@firstNotNullOfOrNull null
            // A montage of several photos (retour du 25/11 soir): the next page is tried.
            if (!hasCoverShape(page.size("thumbnail", "width"), page.size("thumbnail", "height"))) return@firstNotNullOfOrNull null
            SummaryImage(url = widened(source), file = file).takeIf { it.url != except }
        }
}.getOrNull()

/** A size of an image in an answer of Wikipedia (« thumbnail » → « width »), or null. */
private fun JsonObject.size(image: String, key: String): Int? =
    this[image]?.jsonObject?.get(key)?.jsonPrimitive?.contentOrNull?.toIntOrNull()

/** The image of a summary: its address at [PHOTO_WIDTH] and the name of its Commons file. */
data class SummaryImage(val url: String, val file: String)

/** Reads the image of a summary answer; null for a disambiguation page, no image, or something unreadable. */
fun parseSummaryImage(json: String): SummaryImage? = runCatching {
    val root: JsonObject = Json.parseToJsonElement(json).jsonObject
    if (root["type"]?.jsonPrimitive?.contentOrNull == "disambiguation") return@runCatching null
    val thumb = root["thumbnail"]?.jsonObject?.get("source")?.jsonPrimitive?.contentOrNull
    val original = root["originalimage"]?.jsonObject?.get("source")?.jsonPrimitive?.contentOrNull
    val source = thumb ?: original ?: return@runCatching null
    if (!source.startsWith("https://upload.wikimedia.org/")) return@runCatching null
    // Drawings (svg, maps, flags, coats of arms) are not photos of the place.
    val file = fileName(original ?: source) ?: return@runCatching null
    if (!isPhotoFile(file)) return@runCatching null
    // A montage of several photos (retour du 25/11 soir): the search and the pages around are tried next.
    if (!hasCoverShape(root.size("thumbnail", "width"), root.size("thumbnail", "height"))) return@runCatching null
    SummaryImage(url = widened(source), file = file)
}.getOrNull()

/** « …/thumb/a/ab/Port.jpg/320px-Port.jpg » asked at [PHOTO_WIDTH] pixels; an original stays as it is. */
fun widened(url: String): String = url.replace(Regex("/\\d+px-([^/]+)$"), "/${PHOTO_WIDTH}px-$1")

/** The file of a Commons address, decoded: « Port de Samoure.jpg ». */
fun fileName(url: String): String? {
    val path = url.substringBefore('?')
    val name = if ("/thumb/" in path) path.substringAfter("/thumb/").split('/').getOrNull(2) else path.substringAfterLast('/')
    return name?.takeIf { it.isNotBlank() }?.let { java.net.URLDecoder.decode(it, "UTF-8") }
}

/** « Photo : Jean Dupont, CC BY-SA 4.0, Wikimedia Commons » from the image information, without its HTML. */
fun parseCredit(json: String): String? = runCatching {
    val page = Json.parseToJsonElement(json).jsonObject["query"]?.jsonObject?.get("pages")?.jsonArray?.firstOrNull()?.jsonObject
    val meta = page?.get("imageinfo")?.jsonArray?.firstOrNull()?.jsonObject?.get("extmetadata")?.jsonObject ?: return@runCatching null
    fun value(key: String) = meta[key]?.jsonObject?.get("value")?.jsonPrimitive?.contentOrNull?.let(::plain)?.takeIf { it.isNotBlank() }
    val parts = listOfNotNull(value("Artist")?.take(60), value("LicenseShortName"), DEFAULT_CREDIT)
    parts.joinToString(", ")
}.getOrNull()

/** The text of a bit of HTML: no tags, no entities, one line. */
fun plain(html: String): String =
    html.replace(Regex("<[^>]*>"), "")
        .replace("&amp;", "&").replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ")
        .replace(Regex("\\s+"), " ")
        .trim()
