package fr.familia.app.feature.trips.guest

import com.google.firebase.functions.FirebaseFunctions
import fr.familia.app.core.photo.PhotoRefusedException
import fr.familia.app.core.photo.PhotoStorage
import java.io.FileNotFoundException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

/**
 * Voyage partagé (DEV-9 suite): the photos, videos and films of a trip of another family, for one
 * of its followers there (a guest). Storage would refuse them (storage.rules knows only the members
 * of the family), so their links come from the function guestTripMediaLinks, which checks that the
 * caller follows the trip and never gives its stories, documents or voice notes. Read only.
 *
 * The photos of a screen ask at about the same time: they are gathered for [windowMillis] and asked
 * in one call (at most [MAX_PATHS] at once), and each link is kept for the life of the page.
 */
class GuestTripPhotoStorage(
    private val ask: suspend (List<String>) -> Map<String, String>,
    private val windowMillis: Long = 40,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) : PhotoStorage {
    private val links = ConcurrentHashMap<String, String>()
    private val mutex = Mutex()
    private val waiting = LinkedHashMap<String, CompletableDeferred<String?>>()
    private var sending: Job? = null

    override suspend fun downloadUrl(path: String): String {
        links[path]?.let { return it }
        val answer = mutex.withLock {
            val deferred = waiting.getOrPut(path) { CompletableDeferred() }
            if (sending == null) sending = scope.launch { delay(windowMillis); send() }
            deferred
        }
        return answer.await() ?: throw FileNotFoundException(path)
    }

    private suspend fun send() {
        val batch = mutex.withLock {
            sending = null
            LinkedHashMap(waiting).also { waiting.clear() }
        }
        for (chunk in batch.keys.chunked(MAX_PATHS)) {
            val found = try {
                ask(chunk)
            } catch (e: CancellationException) {
                chunk.forEach { batch.getValue(it).cancel() }
                throw e
            } catch (e: Exception) {
                // Offline, or the trip is no longer shared: these photos show as missing, asked again later.
                chunk.forEach { batch.getValue(it).completeExceptionally(e) }
                continue
            }
            chunk.forEach { path ->
                found[path]?.let { links[path] = it }
                batch.getValue(path).complete(found[path])
            }
        }
    }

    override fun knownUrl(path: String): String? = links[path]

    override suspend fun upload(path: String, jpeg: ByteArray) = throw PhotoRefusedException(IllegalStateException("guest"))

    override suspend fun delete(path: String) = throw PhotoRefusedException(IllegalStateException("guest"))

    companion object {
        /** As the function allows (MAX_GUEST_PATHS of guestMedia.ts). */
        const val MAX_PATHS = 60

        /** The storage of the trip [tripId] of the family [familyId], through the function. */
        fun of(functions: FirebaseFunctions, familyId: String, tripId: String) = GuestTripPhotoStorage(ask = { paths ->
            val result = functions.getHttpsCallable("guestTripMediaLinks")
                .call(mapOf("familyId" to familyId, "tripId" to tripId, "paths" to paths))
                .await()
            @Suppress("UNCHECKED_CAST")
            val found = (result.getData() as? Map<String, Any?>)?.get("links") as? Map<String, Any?>
            found.orEmpty().mapNotNull { (k, v) -> (v as? String)?.let { k to it } }.toMap()
        })
    }
}

/** The participants of a shared trip for its guest (function guestTripPeopleOf); empty on any failure. */
suspend fun askGuestTripPeople(functions: FirebaseFunctions, familyId: String, tripId: String): List<fr.familia.app.core.model.Member> = try {
    val result = functions.getHttpsCallable("guestTripPeopleOf").call(mapOf("familyId" to familyId, "tripId" to tripId)).await()
    @Suppress("UNCHECKED_CAST")
    val people = (result.getData() as? Map<String, Any?>)?.get("people") as? List<Map<String, Any?>>
    guestPeopleOf(people.orEmpty())
} catch (e: kotlinx.coroutines.CancellationException) {
    throw e
} catch (e: Exception) {
    emptyList()
}

/** The answer of guestTripPeopleOf as members of the trip's family, without address. Pure, tested on the JVM. */
fun guestPeopleOf(people: List<Map<String, Any?>>): List<fr.familia.app.core.model.Member> = people.mapNotNull { p ->
    val id = p["id"] as? String ?: return@mapNotNull null
    fr.familia.app.core.model.Member(
        id = id,
        firstName = p["firstName"] as? String ?: "",
        email = null,
        birthDate = null,
        householdId = p["householdId"] as? String ?: "",
        profile = fr.familia.app.core.model.MemberProfile.entries.firstOrNull { it.firestoreValue == p["profile"] } ?: fr.familia.app.core.model.MemberProfile.Adult,
        isAdmin = false,
        parentIds = emptyList(),
        uid = null,
        colorIndex = (p["colorIndex"] as? Number)?.toInt(),
        nickname = p["nickname"] as? String,
    )
}
