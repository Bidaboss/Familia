package fr.familia.app.core.data

import fr.familia.app.core.model.Member
import fr.familia.app.feature.trips.FakeTrips
import fr.familia.app.feature.trips.TestTrips
import fr.familia.app.feature.trips.documents.offlineLook
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException
import java.time.LocalDate

/** Les documents sans réseau (récit 137), with the fictional trips of the test family. */
class OfflineDocumentsTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val trip = TestTrips.trip(start = LocalDate.of(2027, 7, 10), end = LocalDate.of(2027, 7, 20))

    private fun doc(id: String, size: Long = 3) =
        TripDocument(id, "adult1", "Adult1", "Billet $id", TripDocumentKind.Ticket, TripDocumentType.Pdf, size, null, listOf("adult1", "adult2"))

    @Test
    fun `a trip one goes on, from 14 days before to 30 days after, or kept`() {
        assertNull(offlineReason(trip, "adult1", LocalDate.of(2027, 6, 25), emptySet()))
        assertEquals(OfflineReason.Soon, offlineReason(trip, "adult1", LocalDate.of(2027, 6, 26), emptySet()))
        assertEquals(OfflineReason.Soon, offlineReason(trip, "adult1", LocalDate.of(2027, 8, 19), emptySet()))
        assertNull(offlineReason(trip, "adult1", LocalDate.of(2027, 8, 20), emptySet()))
        assertEquals(OfflineReason.Kept, offlineReason(trip, "adult1", LocalDate.of(2027, 1, 1), setOf("t1")))
        // Following the trip without going: never.
        assertNull(offlineReason(trip, "kid1", LocalDate.of(2027, 7, 12), setOf("t1")))
    }

    @Test
    fun `beyond the ceiling, the farthest trips are left out, whole`() {
        val near = TestTrips.trip(id = "near", start = LocalDate.of(2027, 7, 1), end = LocalDate.of(2027, 7, 5))
        val far = TestTrips.trip(id = "far", start = LocalDate.of(2027, 9, 1), end = LocalDate.of(2027, 9, 5))
        val plan = planOfflineCopies(
            listOf(
                Triple(far, OfflineReason.Kept, listOf(doc("f1", 4), doc("f2", 4))),
                Triple(near, OfflineReason.Soon, listOf(doc("n1", 5))),
            ),
            maxBytes = 10,
        )
        assertEquals(listOf("near/n1"), plan.map { it.key })
        assertEquals(3, planOfflineCopies(listOf(Triple(far, OfflineReason.Kept, listOf(doc("f1", 4), doc("f2", 4))), Triple(near, OfflineReason.Soon, listOf(doc("n1", 2)))), 10).size)
    }

    @Test
    fun `a copy counts only whole, and the prune keeps only what is asked`() {
        val store = OfflineDocumentStore(folder.root)
        store.write("adult1", "t1", doc("d1"), byteArrayOf(1, 2, 3))
        assertTrue(store.isAvailable("adult1", "t1", doc("d1")))
        assertFalse(store.isAvailable("adult1", "t1", doc("d1", size = 4)))
        store.write("adult1", "t1", doc("d2"), byteArrayOf(1, 2, 3))
        assertEquals(setOf("t1/d1", "t1/d2"), store.keys("adult1"))
        store.prune("adult1", setOf("t1/d2"))
        assertEquals(setOf("t1/d2"), store.keys("adult1"))
        store.prune("adult1", emptySet())
        assertTrue(store.keys("adult1").isEmpty())
    }

    private class FakeDocuments(initial: Map<String, List<TripDocument>>) : TripDocumentRepository {
        val documents = MutableStateFlow(initial)
        var unreadable = emptySet<String>()
        val read = mutableListOf<String>()
        override fun observe(tripId: String, memberId: String): Flow<List<TripDocument>> =
            documents.map { all -> all[tripId].orEmpty().filter { memberId in it.sharedWith } }
        override suspend fun listFromServer(tripId: String, memberId: String): List<TripDocument> {
            if (tripId in unreadable) throw IOException("offline")
            return documents.value[tripId].orEmpty().filter { memberId in it.sharedWith }
        }
        override suspend fun add(tripId: String, me: Member, title: String, kind: TripDocumentKind, type: TripDocumentType, bytes: ByteArray, sharedWith: List<String>) = Unit
        override suspend fun share(tripId: String, document: TripDocument, sharedWith: List<String>) = Unit
        override suspend fun bytes(tripId: String, document: TripDocument): ByteArray {
            read += document.id
            return ByteArray(document.size.toInt())
        }
        override suspend fun delete(tripId: String, document: TripDocument) = Unit
    }

    @Test
    fun `the copy follows the documents, the trip and the travellers`() = runBlocking {
        val store = OfflineDocumentStore(folder.root)
        val trips = FakeTrips(listOf(trip))
        val documents = FakeDocuments(mapOf("t1" to listOf(doc("d1"), doc("d2"))))
        val today = LocalDate.of(2027, 7, 1)

        sync("adult1", keptOnly = false, trips, documents, store, emptySet(), today)
        assertEquals(setOf("t1/d1", "t1/d2"), store.keys("adult1"))

        // Already there: not read again.
        documents.read.clear()
        sync("adult1", keptOnly = false, trips, documents, store, emptySet(), today)
        assertTrue(documents.read.isEmpty())

        // A document deleted goes at the next connection.
        documents.documents.value = mapOf("t1" to listOf(doc("d2")))
        sync("adult1", keptOnly = false, trips, documents, store, emptySet(), today)
        assertEquals(setOf("t1/d2"), store.keys("adult1"))

        // The documents unreadable for a while: the copies stay.
        documents.unreadable = setOf("t1")
        runCatching { sync("adult1", keptOnly = false, trips, documents, store, emptySet(), today) }
        assertEquals(setOf("t1/d2"), store.keys("adult1"))
        documents.unreadable = emptySet()

        // No longer going: everything goes.
        trips.trips.value = listOf(trip.copy(participantIds = listOf("adult2")))
        sync("adult1", keptOnly = false, trips, documents, store, emptySet(), today)
        assertTrue(store.keys("adult1").isEmpty())
    }

    @Test
    fun `on any network, only the kept trips are copied`() = runBlocking {
        val store = OfflineDocumentStore(folder.root)
        val far = TestTrips.trip(id = "far", start = LocalDate.of(2027, 12, 1), end = LocalDate.of(2027, 12, 5))
        val trips = FakeTrips(listOf(trip, far))
        val documents = FakeDocuments(mapOf("t1" to listOf(doc("d1")), "far" to listOf(doc("f1"))))
        sync("adult1", keptOnly = true, trips, documents, store, setOf("far"), LocalDate.of(2027, 7, 1))
        assertEquals(setOf("far/f1"), store.keys("adult1"))
    }

    @Test
    fun `the screen offers to keep a far trip only, and says which copies are there`() {
        val documents = listOf(doc("d1"), doc("d2"))
        val far = offlineLook(trip, "adult1", LocalDate.of(2027, 5, 1), emptySet(), documents) { true }
        assertNull(far.reason)
        assertTrue(far.canKeep)
        assertTrue(far.available.isEmpty())

        val soon = offlineLook(trip, "adult1", LocalDate.of(2027, 7, 1), emptySet(), documents) { it.id == "d1" }
        assertEquals(OfflineReason.Soon, soon.reason)
        assertFalse(soon.canKeep)
        assertEquals(setOf("d1"), soon.available)

        assertFalse(offlineLook(trip, "kid1", LocalDate.of(2027, 5, 1), emptySet(), documents) { true }.canKeep)
    }
}
