package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import fr.familia.app.core.model.Custody
import fr.familia.app.core.model.CustodyConfig
import fr.familia.app.core.model.CustodyDays
import fr.familia.app.core.model.CustodyOverride
import fr.familia.app.core.model.CustodyPlace
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

/**
 * custody/{config, secret, days, override} (récit 135): where the member of the config is, from the
 * calendar of custody read by the server, or chosen by them for the day.
 * - config: read by every member, written by the admin principal.
 * - secret: the iCal address, written and removed by the admin principal, read by nobody.
 * - days: written by the server alone.
 * - override: written by the member of the config (removed by them or the admin principal).
 */
interface CustodyRepository {
    /** The three readable documents together; a missing or unreadable one is null. */
    fun observe(): Flow<Custody>

    /** The admin principal saves the settings (a new title makes the server read again). */
    suspend fun saveConfig(config: CustodyConfig)

    /** The admin principal pastes the secret address (the server reads it at once). */
    suspend fun saveUrl(url: String)

    /** « Retirer l'adresse »: nothing is read any more. */
    suspend fun removeUrl()

    /** « Lire maintenant ». */
    suspend fun requestRead()

    /** « Je suis à… », for [day] only. */
    suspend fun choose(place: CustodyPlace, day: LocalDate)

    /** « Revenir à l'agenda ». */
    suspend fun clearChoice()
}

/** The secret address of a Google calendar, as the rules ask it. */
fun isCustodyUrl(url: String): Boolean {
    val trimmed = url.trim()
    return trimmed.length <= CUSTODY_URL_MAX && CUSTODY_URL.matches(trimmed)
}

private val CUSTODY_URL = Regex("^https://calendar\\.google\\.com/calendar/ical/[^\\s]+\\.ics$")
private const val CUSTODY_URL_MAX = 500

class FirestoreCustodyRepository(private val db: FamilyRoot) : CustodyRepository {

    private fun doc(id: String) = db.collection("custody").document(id)

    private fun <T> watch(id: String, read: (DocumentSnapshot) -> T?): Flow<T?> = callbackFlow<T?> {
        val registration = doc(id).meteredListener("CustodyRepository:68") { snapshot, error ->
            if (error != null) close(error) else trySend(snapshot?.takeIf { it.exists() }?.let(read))
        }
        awaitClose { registration.remove() }
    }.onStart { emit(null) }.catch { emit(null) }

    override fun observe(): Flow<Custody> = combine(
        watch("config", this::readConfig),
        watch("days", this::readDays),
        watch("override", this::readOverride),
    ) { config, days, override -> Custody(config, days, override) }

    override suspend fun saveConfig(config: CustodyConfig) {
        doc("config").set(
            mapOf(
                "title" to config.title,
                "placeWith" to config.placeWith,
                "placeWithout" to config.placeWithout,
                "word" to config.word,
                "householdId" to config.householdId,
                "memberId" to config.memberId,
                "updatedAt" to FieldValue.serverTimestamp(),
            ),
            SetOptions.merge(),
        ).await()
    }

    override suspend fun saveUrl(url: String) {
        doc("secret").set(mapOf("url" to url.trim(), "updatedAt" to FieldValue.serverTimestamp())).await()
    }

    override suspend fun removeUrl() {
        doc("secret").delete().await()
    }

    override suspend fun requestRead() {
        doc("config").set(
            mapOf("requestedAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp()),
            SetOptions.merge(),
        ).await()
    }

    override suspend fun choose(place: CustodyPlace, day: LocalDate) {
        doc("override").set(
            mapOf("place" to place.firestoreValue, "day" to day.toString(), "updatedAt" to FieldValue.serverTimestamp()),
        ).await()
    }

    override suspend fun clearChoice() {
        doc("override").delete().await()
    }

    private fun readConfig(snapshot: DocumentSnapshot): CustodyConfig? {
        val memberId = snapshot.getString("memberId") ?: return null
        return CustodyConfig(
            title = snapshot.getString("title").orEmpty(),
            placeWith = snapshot.getString("placeWith").orEmpty(),
            placeWithout = snapshot.getString("placeWithout").orEmpty(),
            word = snapshot.getString("word").orEmpty(),
            householdId = snapshot.getString("householdId").orEmpty(),
            memberId = memberId,
        )
    }

    private fun readDays(snapshot: DocumentSnapshot): CustodyDays = CustodyDays(
        days = (snapshot.get("days") as? List<*>).orEmpty().mapNotNull { (it as? String)?.let(::parseDay) }.toSet(),
        hasUrl = snapshot.getBoolean("hasUrl") == true,
        readAt = (snapshot.get("readAt") as? Timestamp)?.toDate()?.toInstant(),
        found = snapshot.getLong("found")?.toInt() ?: 0,
        error = snapshot.getString("error")?.takeIf { it.isNotBlank() },
    )

    private fun readOverride(snapshot: DocumentSnapshot): CustodyOverride? {
        val place = CustodyPlace.from(snapshot.getString("place")) ?: return null
        val day = snapshot.getString("day")?.let(::parseDay) ?: return null
        return CustodyOverride(place, day)
    }

    private fun parseDay(text: String): LocalDate? = runCatching { LocalDate.parse(text) }.getOrNull()
}
