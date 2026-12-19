package fr.familia.app.feature.photothrow

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.security.MessageDigest

/**
 * Lancer une photo au téléphone d'à côté (PRODUIT-10, 20/12): what passes between two phones of the
 * same family, nothing else. Pure, tested without a phone.
 *
 * - The name a phone shows nearby is `1.{family mark}.{member id}`: no first name in the air, the
 *   phone that throws finds the first name in its own list of members.
 * - The family mark is a short hash of the family id: a phone of another family never matches it, so
 *   it never shows as a round and its throw is refused (étanchéité).
 * - A throw carries the path of a photo already in Familia and the member id of who throws. The
 *   phone that catches loads the photo from Familia itself: no image passes between the phones.
 */
object ThrowProtocol {
    /** The Nearby service of Familia: only phones running Familia see each other. */
    const val SERVICE_ID = "fr.familia.app.lancer"
    const val VERSION = 1

    /** Bigger is refused unread: a throw is about 150 bytes. */
    const val MAX_PAYLOAD_BYTES = 2_048

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** 12 hex characters of SHA-256 of the family id: the same on every phone of one family. */
    fun familyMark(familyId: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest("familia-lancer|$familyId".toByteArray(Charsets.UTF_8))
        return digest.take(MARK_BYTES).joinToString("") { "%02x".format(it) }
    }

    /** The name shown nearby by the phone of [memberId] in the family of [mark]. */
    fun endpointName(mark: String, memberId: String): String = "$VERSION.$mark.$memberId"

    /** The member id behind a name seen nearby, only when it is of the family of [mark]; null otherwise. */
    fun memberOf(endpointName: String, mark: String): String? {
        val parts = endpointName.split('.', limit = 3)
        if (parts.size != 3 || parts[0] != VERSION.toString() || parts[1] != mark) return null
        return parts[2].takeIf { isMemberId(it) }
    }

    fun encode(toss: PhotoToss): ByteArray = json.encodeToString(PhotoToss.serializer(), toss).toByteArray(Charsets.UTF_8)

    /**
     * The throw read from [bytes], only when it is of the family of [mark], from [senderId] (the
     * member id seen in the name of the phone connected) and for a photo path of Familia; null otherwise.
     */
    fun decode(bytes: ByteArray, mark: String, senderId: String): PhotoToss? {
        if (bytes.size > MAX_PAYLOAD_BYTES) return null
        val toss = runCatching { json.decodeFromString(PhotoToss.serializer(), bytes.toString(Charsets.UTF_8)) }.getOrNull()
            ?: return null
        return toss.takeIf {
            it.version == VERSION && it.family == mark && it.from == senderId && isPhotoPath(it.path) &&
                (it.album == null || it.album.length <= ALBUM_MAX)
        }
    }

    /**
     * A path of Storage as Familia keeps its photos, read in the folder of the open family: a JPEG,
     * never above that folder, never in another family's folder.
     */
    fun isPhotoPath(path: String): Boolean =
        path.length in 5..PATH_MAX &&
            path.endsWith(".jpg") &&
            !path.startsWith("/") &&
            !path.startsWith("families/") &&
            !path.contains("..") &&
            !path.contains("://") &&
            path.all { it.isLetterOrDigit() || it in "/_-." }

    private fun isMemberId(id: String): Boolean =
        id.length in 1..MEMBER_ID_MAX && id.all { it.isLetterOrDigit() || it == '_' || it == '-' }

    private const val MARK_BYTES = 6
    private const val PATH_MAX = 300
    private const val MEMBER_ID_MAX = 64
    const val ALBUM_MAX = 80
}

/** One photo thrown: [path] in the open family's Storage, [from] the member who throws. */
@Serializable
data class PhotoToss(
    @SerialName("v") val version: Int = ThrowProtocol.VERSION,
    /** [ThrowProtocol.familyMark] of the family of who throws. */
    val family: String,
    val from: String,
    val path: String,
    /** The name of the album or of the trip, shown under « … t'a lancé une photo », when known. */
    val album: String? = null,
)
