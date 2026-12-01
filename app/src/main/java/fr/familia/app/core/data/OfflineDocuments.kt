package fr.familia.app.core.data

import android.content.Context
import android.content.SharedPreferences
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import fr.familia.app.FamiliaApplication
import fr.familia.app.core.model.Trip
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/*
 * Les documents d'un voyage sans réseau (récit 137, PRD rév. 462). The tickets and bookings of a
 * trip one goes on are copied on the phone, in the private space of the app: by themselves on Wi-Fi
 * for a trip under way or less than 14 days away, at once and on any network for a trip one keeps
 * with « Garder sans réseau ». They open without network in the viewer of the phone. A copy goes at
 * the next connection when its document, its trip or the person's place in it goes, and 30 days
 * after the trip. 200 Mo at most: beyond, the farthest trips are not copied.
 */

/** Days before the start from which the copy is made by itself. */
const val OFFLINE_DAYS_AHEAD = 14L

/** Days after the end during which the copies stay. */
const val OFFLINE_DAYS_AFTER = 30L

/** The most the copies take on the phone. */
const val OFFLINE_MAX_BYTES = 200L * 1024 * 1024

/** Why the documents of a trip are on the phone: by themselves (soon or under way), or kept. */
enum class OfflineReason { Soon, Kept }

/** Why [trip] has its documents on the phone of [meId], or null: not a traveller, too far, or over. */
fun offlineReason(trip: Trip, meId: String, today: LocalDate, kept: Set<String>): OfflineReason? = when {
    meId !in trip.participantIds -> null
    today > trip.endDate.plusDays(OFFLINE_DAYS_AFTER) -> null
    today >= trip.startDate.minusDays(OFFLINE_DAYS_AHEAD) -> OfflineReason.Soon
    trip.id in kept -> OfflineReason.Kept
    else -> null
}

/** One document of one trip to have on the phone. */
data class OfflineCopy(val tripId: String, val document: TripDocument, val reason: OfflineReason) {
    val key: String get() = offlineKey(tripId, document.id)
}

fun offlineKey(tripId: String, documentId: String) = "$tripId/$documentId"

/**
 * What the phone keeps: the documents of [trips] (each with its reason and its documents), the
 * nearest trip first, whole trips only, until [maxBytes]: beyond, the farthest trips are left out.
 */
fun planOfflineCopies(trips: List<Triple<Trip, OfflineReason, List<TripDocument>>>, maxBytes: Long = OFFLINE_MAX_BYTES): List<OfflineCopy> {
    val copies = mutableListOf<OfflineCopy>()
    var total = 0L
    for ((trip, reason, documents) in trips.sortedWith(compareBy<Triple<Trip, OfflineReason, List<TripDocument>>> { it.first.startDate }.thenBy { it.first.id })) {
        val size = documents.sumOf { it.size.coerceAtLeast(0) }
        if (total + size > maxBytes) break
        total += size
        documents.forEach { copies += OfflineCopy(trip.id, it, reason) }
    }
    return copies
}

/**
 * The copies, in filesDir/trip-docs/{member}/{trip}/{document}.{ext}: private to the app, never
 * emptied by Android like the cache. [changes] moves at each write or removal, for the screens.
 */
class OfflineDocumentStore(private val root: File) {
    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes.asStateFlow()

    fun file(memberId: String, tripId: String, document: TripDocument): File =
        File(root, "$memberId/$tripId/${document.id}.${document.type.extension}")

    /** The copy is whole: a copy cut short (the phone stopped) does not count. */
    fun isAvailable(memberId: String, tripId: String, document: TripDocument): Boolean =
        file(memberId, tripId, document).let { it.isFile && (document.size <= 0 || it.length() == document.size) }

    /** Written aside, then put in place: never half a document under its name. */
    fun write(memberId: String, tripId: String, document: TripDocument, bytes: ByteArray) {
        val target = file(memberId, tripId, document)
        target.parentFile?.mkdirs()
        val part = File(target.parentFile, ".${target.name}.part")
        part.writeBytes(bytes)
        if (!part.renameTo(target)) {
            target.delete()
            part.renameTo(target)
        }
        _changes.update { it + 1 }
    }

    /** The keys of the copies of [memberId] on the phone. */
    fun keys(memberId: String): Set<String> =
        File(root, memberId).listFiles().orEmpty().filter { it.isDirectory }.flatMap { trip ->
            trip.listFiles().orEmpty().filter { it.isFile && !it.name.startsWith(".") }.map { offlineKey(trip.name, it.nameWithoutExtension) }
        }.toSet()

    /** Removes every copy of [memberId] not in [keep], and what was left half written. */
    fun prune(memberId: String, keep: Set<String>) {
        var removed = false
        File(root, memberId).listFiles().orEmpty().filter { it.isDirectory }.forEach { trip ->
            trip.listFiles().orEmpty().forEach { file ->
                if (file.name.startsWith(".") || offlineKey(trip.name, file.nameWithoutExtension) !in keep) {
                    file.delete()
                    removed = true
                }
            }
            if (trip.listFiles().isNullOrEmpty()) trip.delete()
        }
        if (removed) _changes.update { it + 1 }
    }

    companion object {
        @Volatile private var shared: OfflineDocumentStore? = null

        /** One store for the app, so a screen sees what the background copy writes. */
        fun of(context: Context): OfflineDocumentStore =
            shared ?: synchronized(this) { shared ?: OfflineDocumentStore(File(context.applicationContext.filesDir, "trip-docs")).also { shared = it } }
    }
}

/** The trips one keeps with « Garder sans réseau », on this phone, by member. */
class OfflineKeptTrips(private val prefs: SharedPreferences) {
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version.asStateFlow()

    fun of(memberId: String): Set<String> = prefs.getStringSet(key(memberId), emptySet()).orEmpty().toSet()

    fun keep(memberId: String, tripId: String) {
        prefs.edit().putStringSet(key(memberId), of(memberId) + tripId).apply()
        _version.update { it + 1 }
    }

    private fun key(memberId: String) = "kept_$memberId"

    companion object {
        @Volatile private var shared: OfflineKeptTrips? = null

        fun of(context: Context): OfflineKeptTrips =
            shared ?: synchronized(this) {
                shared ?: OfflineKeptTrips(context.applicationContext.getSharedPreferences("offline_documents", Context.MODE_PRIVATE)).also { shared = it }
            }
    }
}

/** Starts the copies with WorkManager: the app can be closed, it goes on when the network comes back. */
object OfflineDocuments {
    /**
     * At each opening of the app: a copy now when on Wi-Fi, and again every 12 hours on Wi-Fi, so
     * the documents are there before leaving even if the app is not opened.
     */
    fun schedule(context: Context, memberId: String) {
        val wifi = Constraints.Builder().setRequiredNetworkType(NetworkType.UNMETERED).setRequiresBatteryNotLow(true).build()
        val manager = WorkManager.getInstance(context)
        manager.enqueueUniquePeriodicWork(
            "offline-documents:$memberId",
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<OfflineDocumentsWorker>(12, TimeUnit.HOURS)
                .setConstraints(wifi)
                .setInputData(workDataOf(OfflineDocumentsWorker.MEMBER to memberId))
                .build(),
        )
        manager.enqueueUniqueWork(
            "offline-documents-now:$memberId",
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<OfflineDocumentsWorker>()
                .setConstraints(wifi)
                .setInputData(workDataOf(OfflineDocumentsWorker.MEMBER to memberId))
                .build(),
        )
    }

    /** « Garder sans réseau »: the trip is kept, and its documents copied at once, on any network. */
    fun keep(context: Context, memberId: String, tripId: String) {
        OfflineKeptTrips.of(context).keep(memberId, tripId)
        WorkManager.getInstance(context).enqueueUniqueWork(
            "offline-documents-kept:$memberId",
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<OfflineDocumentsWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInputData(workDataOf(OfflineDocumentsWorker.MEMBER to memberId, OfflineDocumentsWorker.KEPT_ONLY to true))
                .build(),
        )
    }
}

/**
 * Reads, from the server, the trips one goes on and their documents; copies what is missing; removes
 * what no longer has to be there. A trip whose documents could not be read keeps its copies.
 * [KEPT_ONLY]: on any network, only the trips kept with « Garder sans réseau » are copied.
 */
class OfflineDocumentsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val memberId = inputData.getString(MEMBER) ?: return Result.failure()
        val keptOnly = inputData.getBoolean(KEPT_ONLY, false)
        val container = (applicationContext as? FamiliaApplication)?.container ?: return Result.failure()
        val trips = container.tripRepository ?: return Result.success()
        val documents = container.tripDocumentRepository ?: return Result.success()
        val store = OfflineDocumentStore.of(applicationContext)
        return try {
            sync(memberId, keptOnly, trips, documents, store, OfflineKeptTrips.of(applicationContext).of(memberId), familyToday())
            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (runAttemptCount >= MAX_ATTEMPTS) Result.failure() else Result.retry()
        }
    }

    companion object {
        const val MEMBER = "member"
        const val KEPT_ONLY = "keptOnly"
        private const val MAX_ATTEMPTS = 3
    }
}

/** The work itself, apart from Android, for the tests. */
suspend fun sync(
    memberId: String,
    keptOnly: Boolean,
    trips: TripRepository,
    documents: TripDocumentRepository,
    store: OfflineDocumentStore,
    kept: Set<String>,
    today: LocalDate,
) {
    // Throws offline: nothing is removed on an old picture of the trips.
    val mine = trips.followedTripsFromServer(memberId).mapNotNull { trip -> offlineReason(trip, memberId, today, kept)?.let { trip to it } }
    val unread = mutableSetOf<String>()
    val listed = mine.mapNotNull { (trip, reason) ->
        try {
            Triple(trip, reason, documents.listFromServer(trip.id, memberId))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            unread += trip.id
            null
        }
    }
    val plan = planOfflineCopies(listed)
    val onPhone = store.keys(memberId)
    store.prune(memberId, plan.map { it.key }.toSet() + onPhone.filter { it.substringBefore('/') in unread })
    var failed = false
    for (copy in plan) {
        if (keptOnly && copy.reason != OfflineReason.Kept) continue
        if (store.isAvailable(memberId, copy.tripId, copy.document)) continue
        val bytes = documents.bytes(copy.tripId, copy.document)
        if (bytes == null) failed = true else store.write(memberId, copy.tripId, copy.document, bytes)
    }
    if (failed || unread.isNotEmpty()) throw IllegalStateException("some documents could not be copied yet")
}
