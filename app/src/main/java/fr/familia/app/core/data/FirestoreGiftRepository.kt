package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import fr.familia.app.core.usage.metered
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import fr.familia.app.core.model.ClaimType
import fr.familia.app.core.model.GiftClaim
import fr.familia.app.core.model.GiftContribution
import fr.familia.app.core.model.GiftItem
import fr.familia.app.core.model.GiftList
import fr.familia.app.core.model.GiftListKind
import fr.familia.app.core.model.GiftOccasion
import fr.familia.app.core.model.GiftShare
import fr.familia.app.core.model.ReceivedGift
import fr.familia.app.core.model.SharedWish
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.tasks.await
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/** Gift lists live in `giftLists/{listId}` and its subcollections. See docs/data-model.md. */
class FirestoreGiftRepository(private val db: FamilyRoot) : GiftRepository {

    override fun observeVisibleLists(memberId: String): Flow<List<GiftList>> {
        val lists = db.collection(LISTS)
        // Four queries the rules can prove, merged: Firestore has no OR across these fields. The ideas
        // of the family (récit 9 ter) are read for everyone but oneself (index kind + beneficiaryId).
        return combine(
            lists.whereArrayContains("viewerIds", memberId).observe { it.toGiftList() },
            lists.whereEqualTo("kind", GiftListKind.Wishes.firestoreValue).observe { it.toGiftList() },
            lists.whereEqualTo("beneficiaryId", memberId).whereEqualTo("revealed", true).observe { it.toGiftList() },
            // Until « Publier Firebase » builds its index, this query fails: the tab goes on without ideas.
            lists.whereEqualTo("kind", GiftListKind.Ideas.firestoreValue).whereNotEqualTo("beneficiaryId", memberId)
                .observe { it.toGiftList() }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(emptyList())
                },
        ) { seen, wishes, revealed, ideas -> (seen + wishes + revealed + ideas).distinctBy { it.id } }
    }

    override fun observeList(listId: String): Flow<GiftList?> = callbackFlow {
        // Metadata changes too: the server's answer arrives even when it says the same as the cache.
        val registration = db.collection(LISTS).document(listId).meteredListener("FirestoreGiftRepository:58", MetadataChanges.INCLUDE) { snapshot, error ->
            if (error != null) {
                // A list that is not visible (or deleted with its rights) reads as missing.
                trySend(null)
            } else if (snapshot != null) {
                // Not on the phone yet: wait for the server rather than show an empty list for a
                // moment (retour du 17/11, « ses envies mettent du temps à arriver »). Offline, the
                // screen keeps its wheel and says the network is gone.
                if (!snapshot.exists() && snapshot.metadata.isFromCache) return@meteredListener
                trySend(snapshot.takeIf { it.exists() }?.toGiftList())
            }
        }
        awaitClose { registration.remove() }
    }

    override fun observeItems(listId: String, hiddenFromMe: Boolean): Flow<List<GiftItem>> {
        val items: Query = db.collection(LISTS).document(listId).collection(ITEMS)
        val query = if (hiddenFromMe) items.whereEqualTo("visibleToBeneficiary", true) else items
        return query.observe(waitForServerWhenEmpty = true) { it.toGiftItem() }
    }

    override fun observeClaims(listId: String): Flow<List<GiftClaim>> =
        db.collection(LISTS).document(listId).collection(CLAIMS).observe { it.toGiftClaim() }

    override fun observeShares(
        listId: String,
        itemIds: List<String>,
        memberId: String,
        allOf: Set<String>,
    ): Flow<Map<String, List<GiftShare>>> {
        if (itemIds.isEmpty()) return flowOf(emptyMap())
        val claims = db.collection(LISTS).document(listId).collection(CLAIMS)
        val flows = itemIds.map { itemId ->
            val shares = claims.document(itemId).collection(SHARES)
            val parts = if (itemId in allOf) shares.observe { it.toGiftShare() } else shares.document(memberId).observeOne()
            parts.retryRefused()
        }
        return combine(flows) { parts -> itemIds.zip(parts.toList()).toMap() }
    }

    override fun newListId(): String = db.collection(LISTS).document().id

    override fun newItemId(listId: String): String =
        db.collection(LISTS).document(listId).collection(ITEMS).document().id

    override suspend fun saveList(list: GiftList, isNew: Boolean) {
        val ref = db.collection(LISTS).document(list.id)
        val fields = mapOf(
            "title" to list.title,
            "occasion" to list.occasion?.firestoreValue,
            "date" to list.date?.toString(),
            "viewerIds" to list.viewerIds,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        if (isNew) {
            ref.set(
                fields + mapOf(
                    "kind" to list.kind.firestoreValue,
                    "beneficiaryId" to list.beneficiaryId,
                    "creatorId" to list.creatorId,
                    "creatorName" to list.creatorName,
                    "revealed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } else {
            ref.update(fields).await()
        }
    }

    override suspend fun deleteList(listId: String) {
        db.collection(LISTS).document(listId).delete().await()
    }

    override suspend fun saveItem(listId: String, item: GiftItem, isNew: Boolean) {
        val ref = db.collection(LISTS).document(listId).collection(ITEMS).document(item.id)
        val fields = mapOf(
            "title" to item.title,
            "url" to item.url,
            "price" to item.price,
            "note" to item.note,
            "imageUrl" to item.imageUrl,
            "occasion" to item.occasion?.takeIf { it == GiftOccasion.Christmas || it == GiftOccasion.Birthday }?.firestoreValue,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        val batch = db.batch()
        if (isNew) {
            // Left out when there is none, so the item fits the rules of before the photo too.
            val photo = item.photo?.let { mapOf("photo" to it) }.orEmpty()
            // The same for « Déjà acheté » (récit 68), before « Publier Firebase ».
            val bought = if (item.alreadyBought) mapOf("alreadyBought" to true) else emptyMap()
            val shared = item.coBeneficiaryId?.let { mapOf("coBeneficiaryId" to it) }.orEmpty()
            // « Où trouver le cadeau ? » too, left out when there is none.
            val where = item.whereToFind?.let { mapOf("whereToFind" to it) }.orEmpty()
            batch.set(
                ref,
                fields + photo + bought + shared + where + mapOf(
                    "authorId" to item.authorId,
                    "authorName" to item.authorName,
                    "visibleToBeneficiary" to item.visibleToBeneficiary,
                    "createdAt" to FieldValue.serverTimestamp(),
                ),
            )
        } else {
            // Removing a field that is not there changes nothing, under the old rules too.
            batch.update(
                ref,
                fields + ("photo" to (item.photo ?: FieldValue.delete())) +
                    ("alreadyBought" to (if (item.alreadyBought) true else FieldValue.delete())) +
                    ("coBeneficiaryId" to (item.coBeneficiaryId ?: FieldValue.delete())) +
                    ("whereToFind" to (item.whereToFind ?: FieldValue.delete())),
            )
        }
        // « Cadeau commun avec… » (récit 73): the list names who shares one of its wishes, in the same
        // write, so that the rules keep its reservations from them from then on.
        item.coBeneficiaryId?.let { co ->
            batch.update(
                db.collection(LISTS).document(listId),
                mapOf("coBeneficiaryIds" to FieldValue.arrayUnion(co), "updatedAt" to FieldValue.serverTimestamp()),
            )
        }
        batch.commit().await()
    }

    override fun observeClaimsOf(listId: String, itemIds: List<String>): Flow<List<GiftClaim>> {
        if (itemIds.isEmpty()) return flowOf(emptyList())
        val claims = db.collection(LISTS).document(listId).collection(CLAIMS)
        // One by one: the rules let whoever shares a wish of the list read the others' reservations
        // this way only (récit 73). A reservation refused or missing reads as none.
        return combine(itemIds.map { id -> claims.document(id).observeClaim() }) { all -> all.filterNotNull() }
    }

    override fun observeWishesSharedWith(memberId: String, listIds: List<String>): Flow<List<SharedWish>> {
        if (listIds.isEmpty()) return flowOf(emptyList())
        return combine(
            listIds.map { listId ->
                db.collection(LISTS).document(listId).collection(ITEMS)
                    .whereEqualTo("coBeneficiaryId", memberId)
                    .whereEqualTo("visibleToBeneficiary", true)
                    .observe { doc -> doc.toGiftItem()?.let { SharedWish(listId, it) } }
                    // A « Mes envies » nobody created yet cannot be read: it shares nothing.
                    .catch { e ->
                        if (e is CancellationException) throw e
                        emit(emptyList())
                    }
            },
        ) { all -> all.flatMap { it } }
    }

    private fun DocumentReference.observeClaim(): Flow<GiftClaim?> = callbackFlow {
        val registration = meteredListener("FirestoreGiftRepository:208") { snapshot, error ->
            trySend(if (error != null) null else snapshot?.takeIf { it.exists() }?.toGiftClaim())
        }
        awaitClose { registration.remove() }
    }

    override suspend fun deleteItem(listId: String, itemId: String) {
        db.collection(LISTS).document(listId).collection(ITEMS).document(itemId).delete().await()
    }

    override suspend fun markWishReceived(listId: String, item: GiftItem) {
        val list = db.collection(LISTS).document(listId)
        db.batch()
            .set(
                list.collection("received").document(item.id),
                mapOf(
                    "title" to item.title,
                    "url" to item.url,
                    "imageUrl" to item.imageUrl,
                    "giverIds" to emptyList<String>(),
                    "givers" to emptyList<String>(),
                    "joint" to false,
                    "occasion" to null,
                    "year" to null,
                    "thanked" to false,
                    "revealedAt" to FieldValue.serverTimestamp(),
                    "self" to true,
                ),
            )
            .delete(list.collection(ITEMS).document(item.id))
            .commit()
            .await()
    }

    override suspend fun claim(listId: String, claim: GiftClaim) {
        db.collection(LISTS).document(listId).collection(CLAIMS).document(claim.itemId).set(
            mapOf(
                "type" to claim.type.firestoreValue,
                "holderId" to claim.holderId,
                "holderName" to claim.holderName,
                "createdAt" to FieldValue.serverTimestamp(),
            ),
        ).await()
    }

    override suspend fun release(listId: String, itemId: String) {
        db.collection(LISTS).document(listId).collection(CLAIMS).document(itemId).delete().await()
    }

    override suspend fun setShare(listId: String, itemId: String, share: GiftShare, isNew: Boolean) {
        val ref = shareRef(listId, itemId, share.memberId)
        if (isNew) {
            ref.set(
                mapOf(
                    "amount" to share.amount,
                    "memberName" to share.memberName,
                    "received" to false,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
        } else {
            ref.update(mapOf("amount" to share.amount, "updatedAt" to FieldValue.serverTimestamp())).await()
        }
    }

    override suspend fun markShareReceived(listId: String, itemId: String, memberId: String, received: Boolean) {
        shareRef(listId, itemId, memberId)
            .update(mapOf("received" to received, "updatedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    override suspend fun leaveShare(listId: String, itemId: String, memberId: String) {
        shareRef(listId, itemId, memberId).delete().await()
    }

    override suspend fun setClaimOccasion(listId: String, itemId: String, occasion: GiftOccasion) {
        db.collection(LISTS).document(listId).collection(CLAIMS).document(itemId)
            .update("occasion", occasion.firestoreValue)
            .await()
    }

    override fun observeContributions(
        listId: String,
        itemIds: List<String>,
        memberId: String,
        all: Boolean,
    ): Flow<Map<String, List<GiftContribution>>> {
        if (itemIds.isEmpty()) return flowOf(emptyMap())
        val items = db.collection(LISTS).document(listId).collection(ITEMS)
        val flows = itemIds.map { itemId ->
            val item = items.document(itemId)
            // Whoever keeps the lists reads the first names alone (récit 93); the others their own part.
            val read = if (all) {
                item.collection(CONTRIBUTORS).observe { it.toContributor() }
            } else {
                item.collection(CONTRIBUTIONS).document(memberId).observeOneContribution().onEach { mine ->
                    mine.firstOrNull()?.let { backfillContributor(item, it) }
                }
            }
            // The parts never take the list down: without them, the wish shows its total only.
            read.catch { e ->
                if (e is CancellationException) throw e
                emit(emptyList())
            }
        }
        return combine(flows) { parts -> itemIds.zip(parts.toList()).toMap() }
    }

    /** The parts whose first name this phone already checked, so that it asks the server once. */
    private val checkedContributors = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    /**
     * A part taken before récit 93 has no first name in contributors/: its author writes it the next
     * time they see it, since nobody else could (the keeper no longer reads the parts).
     */
    private suspend fun backfillContributor(item: DocumentReference, part: GiftContribution) {
        if (!checkedContributors.add(item.path)) return
        try {
            val name = item.collection(CONTRIBUTORS).document(part.memberId)
            if (!name.get().metered("FirestoreGiftRepository:327").await().exists()) {
                name.set(mapOf("memberName" to part.memberName, "updatedAt" to FieldValue.serverTimestamp())).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            checkedContributors.remove(item.path)
        }
    }

    /**
     * The part, its first name and the total of the wish in one batch, as the rules want: an
     * increment rather than a transaction, so it waits in the queue offline like the other writes.
     */
    override suspend fun setContribution(listId: String, itemId: String, contribution: GiftContribution, previous: Int) {
        val item = db.collection(LISTS).document(listId).collection(ITEMS).document(itemId)
        db.batch()
            .set(
                item.collection(CONTRIBUTIONS).document(contribution.memberId),
                mapOf(
                    "amount" to contribution.amount.toLong(),
                    "memberName" to contribution.memberName,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            .set(
                item.collection(CONTRIBUTORS).document(contribution.memberId),
                mapOf("memberName" to contribution.memberName, "updatedAt" to FieldValue.serverTimestamp()),
            )
            .update(item, "contributedTotal", FieldValue.increment((contribution.amount - previous).toLong()))
            .commit()
            .await()
    }

    override suspend fun removeContribution(listId: String, itemId: String, memberId: String, previous: Int) {
        val item = db.collection(LISTS).document(listId).collection(ITEMS).document(itemId)
        db.batch()
            .delete(item.collection(CONTRIBUTIONS).document(memberId))
            .delete(item.collection(CONTRIBUTORS).document(memberId))
            .update(item, "contributedTotal", FieldValue.increment(-previous.toLong()))
            .commit()
            .await()
    }

    override fun observeReceived(listId: String): Flow<List<ReceivedGift>> =
        db.collection(LISTS).document(listId).collection(RECEIVED).observe { it.toReceivedGift() }

    override suspend fun thank(listId: String, itemId: String) {
        db.collection(LISTS).document(listId).collection(RECEIVED).document(itemId)
            .update(mapOf("thanked" to true, "thankedAt" to FieldValue.serverTimestamp()))
            .await()
    }

    private fun shareRef(listId: String, itemId: String, memberId: String) =
        db.collection(LISTS).document(listId).collection(CLAIMS).document(itemId).collection(SHARES).document(memberId)

    /**
     * The rules read the reservation to let the responsible read every part. Right after « Cadeau
     * commun », the listener can reach the server before the reservation does, and is refused. The
     * parts then read empty at once, so the whole list stays on screen, and the listener is tried
     * again, less and less often, for about two minutes. Any other error ends the parts, empty.
     */
    private fun Flow<List<GiftShare>>.retryRefused(): Flow<List<GiftShare>> =
        retryWhen { cause, attempt ->
            val refused = cause is FirebaseFirestoreException &&
                cause.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
            if (!refused || attempt >= SHARE_RETRIES) return@retryWhen false
            if (attempt == 0L) emit(emptyList())
            delay(minOf(SHARE_RETRY_DELAY_MILLIS * (attempt + 1), SHARE_RETRY_MAX_DELAY_MILLIS))
            true
        }.catch { e ->
            if (e is CancellationException) throw e
            emit(emptyList())
        }

    /** One live document as a list of zero or one item: a part that does not exist yet is empty. */
    private fun DocumentReference.observeOne(): Flow<List<GiftShare>> = callbackFlow {
        val registration = meteredListener("FirestoreGiftRepository:404") { snapshot, error ->
            if (error != null) {
                close(error)
            } else if (snapshot != null) {
                trySend(listOfNotNull(snapshot.takeIf { it.exists() }?.toGiftShare()))
            }
        }
        awaitClose { registration.remove() }
    }

    /** One part of a wish already bought, as a list of zero or one (récit 68). */
    private fun DocumentReference.observeOneContribution(): Flow<List<GiftContribution>> = callbackFlow {
        val registration = meteredListener("FirestoreGiftRepository:416") { snapshot, error ->
            if (error != null) {
                close(error)
            } else if (snapshot != null) {
                trySend(listOfNotNull(snapshot.takeIf { it.exists() }?.toContribution()))
            }
        }
        awaitClose { registration.remove() }
    }

    /** Live documents of a query; malformed ones are skipped rather than crash the screen. */
    /**
     * [waitForServerWhenEmpty]: an empty answer from the phone's cache alone is not sent, since the
     * items of a list never opened on this phone are not there yet; the server's answer follows.
     */
    private fun <T> Query.observe(waitForServerWhenEmpty: Boolean = false, map: (DocumentSnapshot) -> T?): Flow<List<T>> =
        sharedQueries.getOrPut(this to waitForServerWhenEmpty) { listen(waitForServerWhenEmpty).sharedWhileUsed(scope) }
            .map { documents -> documents.mapNotNull(map) }

    /**
     * One listener per query for the whole app (AUDIT-13): the lists, a wish and the Accueil share it.
     * The query already holds its family's path, so it is the key on its own.
     */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sharedQueries = ConcurrentHashMap<Pair<Query, Boolean>, Flow<List<DocumentSnapshot>>>()

    private fun Query.listen(waitForServerWhenEmpty: Boolean): Flow<List<DocumentSnapshot>> = callbackFlow {
        // Metadata changes too, when waiting: the server's « still empty » then arrives as well.
        val changes = if (waitForServerWhenEmpty) MetadataChanges.INCLUDE else MetadataChanges.EXCLUDE
        val registration = meteredListener("FirestoreGiftRepository:434", changes) { snapshot, error ->
            if (error != null) {
                close(error)
            } else if (snapshot != null) {
                if (waitForServerWhenEmpty && snapshot.isEmpty && snapshot.metadata.isFromCache) return@meteredListener
                trySend(snapshot.documents)
            }
        }
        awaitClose { registration.remove() }
    }

    private fun DocumentSnapshot.toGiftList(): GiftList? {
        val kind = GiftListKind.fromFirestore(getString("kind")) ?: return null
        @Suppress("UNCHECKED_CAST")
        val viewers = (get("viewerIds") as? List<Any?>)?.filterIsInstance<String>() ?: emptyList()
        return GiftList(
            id = id,
            kind = kind,
            title = getString("title").orEmpty(),
            occasion = GiftOccasion.fromFirestore(getString("occasion")),
            date = getString("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            beneficiaryId = getString("beneficiaryId") ?: return null,
            viewerIds = viewers,
            creatorId = getString("creatorId").orEmpty(),
            creatorName = getString("creatorName").orEmpty(),
            revealed = getBoolean("revealed") == true,
            coBeneficiaryIds = (get("coBeneficiaryIds") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
        )
    }

    private fun DocumentSnapshot.toGiftItem(): GiftItem? {
        return GiftItem(
            id = id,
            title = getString("title") ?: return null,
            url = getString("url"),
            price = getDouble("price"),
            note = getString("note"),
            authorId = getString("authorId").orEmpty(),
            authorName = getString("authorName").orEmpty(),
            visibleToBeneficiary = getBoolean("visibleToBeneficiary") == true,
            imageUrl = getString("imageUrl"),
            occasion = GiftOccasion.fromFirestore(getString("occasion")),
            addedAt = getTimestamp("createdAt")?.toDate()?.toInstant(),
            photo = getString("photo"),
            alreadyBought = getBoolean("alreadyBought") == true,
            contributedTotal = getLong("contributedTotal")?.toInt()?.coerceAtLeast(0) ?: 0,
            coBeneficiaryId = getString("coBeneficiaryId"),
            whereToFind = getString("whereToFind")?.takeIf { it.isNotBlank() },
        )
    }

    private fun DocumentSnapshot.toContribution(): GiftContribution? {
        return GiftContribution(
            memberId = id,
            memberName = getString("memberName").orEmpty(),
            amount = getLong("amount")?.toInt()?.takeIf { it > 0 } ?: return null,
        )
    }

    /** A first name alone (récit 93): the amount of a part is never read by the keeper. */
    private fun DocumentSnapshot.toContributor(): GiftContribution? =
        GiftContribution(memberId = id, memberName = getString("memberName").orEmpty())

    private fun DocumentSnapshot.toGiftClaim(): GiftClaim? {
        return GiftClaim(
            itemId = id,
            type = ClaimType.fromFirestore(getString("type")) ?: return null,
            holderId = getString("holderId") ?: return null,
            holderName = getString("holderName").orEmpty(),
            sharesTotal = getDouble("sharesTotal") ?: 0.0,
            sharesCount = getLong("sharesCount")?.toInt() ?: 0,
            occasion = GiftOccasion.fromFirestore(getString("occasion")),
            createdOn = getTimestamp("createdAt")?.toDate()?.toInstant()?.atZone(java.time.ZoneId.of("Europe/Paris"))?.toLocalDate(),
        )
    }

    private fun DocumentSnapshot.toGiftShare(): GiftShare? {
        return GiftShare(
            memberId = id,
            memberName = getString("memberName").orEmpty(),
            amount = getDouble("amount") ?: return null,
            received = getBoolean("received") == true,
        )
    }

    private fun DocumentSnapshot.toReceivedGift(): ReceivedGift? {
        @Suppress("UNCHECKED_CAST")
        val givers = (get("givers") as? List<Any?>)?.filterIsInstance<String>() ?: emptyList()
        return ReceivedGift(
            id = id,
            title = getString("title") ?: return null,
            url = getString("url"),
            imageUrl = getString("imageUrl"),
            givers = givers,
            joint = getBoolean("joint") == true,
            occasion = GiftOccasion.fromFirestore(getString("occasion")),
            year = getLong("year")?.toInt(),
            thanked = getBoolean("thanked") == true,
            photo = getString("photo"),
        )
    }

    private companion object {
        const val LISTS = "giftLists"
        const val ITEMS = "items"
        const val CLAIMS = "claims"
        const val SHARES = "shares"
        const val CONTRIBUTIONS = "contributions"
        const val CONTRIBUTORS = "contributors"
        const val RECEIVED = "received"
        const val SHARE_RETRIES = 20L
        const val SHARE_RETRY_DELAY_MILLIS = 750L
        const val SHARE_RETRY_MAX_DELAY_MILLIS = 10_000L
    }
}
