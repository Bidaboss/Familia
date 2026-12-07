package fr.familia.app.core.family

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.usage.metered
import fr.familia.app.core.usage.meteredListener
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/** Plusieurs familles (récit 145): a family as the app shows it, its name and its color. */
data class FamilyCard(
    val id: String,
    val name: String,
    /** One of the 13 member colors of the app (MemberColors). */
    val colorIndex: Int,
) {
    val isRoot: Boolean get() = id == FamilyRoot.ROOT_FAMILY
}

/**
 * The families, for the admin principal (carte 169: they alone create and name them). The cards
 * live at families/{fid}; « racine » is the card of the family of today, whose data stays at the
 * root (docs/data-model.md).
 */
interface FamiliesRepository {
    /** Every family card, the family of today first; empty while none was ever named. */
    fun observeFamilies(): Flow<List<FamilyCard>>

    /** The card of family [id], read by its members; null when it has none or cannot be read. */
    suspend fun card(id: String): FamilyCard?

    /** Names the family of today, or renames or recolors a family. */
    suspend fun saveCard(card: FamilyCard)

    /**
     * Creates a family named [name], with a first household [householdName] where [owner] (the
     * admin principal) is an adult chef: they administer it from inside, like the family of today.
     * Returns the id of the family.
     */
    suspend fun createFamily(name: String, colorIndex: Int, householdName: String, owner: Member): String

    /**
     * Carte 168: deletes family [id], only when empty (no member left but [owner], who created it).
     * Returns false, and changes nothing, while someone else is in it. Never the family of today.
     */
    suspend fun deleteFamily(id: String, owner: Member): Boolean = false

    /**
     * Puts [member], of the family [fromFamilyId], in the family [toFamilyId], in its household
     * [householdId], with the same id (récit 145: one account, one card; role and household per
     * family). A child comes with [parentIds], adults of the target. False when already there.
     */
    suspend fun addExistingMember(
        fromFamilyId: String,
        toFamilyId: String,
        member: Member,
        householdId: String,
        parentIds: List<String> = emptyList(),
    ): Boolean = false
}

class FirestoreFamiliesRepository(private val root: FamilyRoot) : FamiliesRepository {

    private val db get() = root.db

    override fun observeFamilies(): Flow<List<FamilyCard>> = callbackFlow {
        val registration = db.collection(FamilyRoot.FAMILIES).meteredListener("FirestoreFamiliesRepository:observe") { snapshot, error ->
            if (error != null) {
                trySend(emptyList())
                return@meteredListener
            }
            val cards = snapshot?.documents.orEmpty().map { doc ->
                FamilyCard(
                    id = doc.id,
                    name = doc.getString("name").orEmpty(),
                    colorIndex = (doc.getLong("colorIndex") ?: 0L).toInt(),
                )
            }
            trySend(cards.sortedWith(compareBy<FamilyCard> { !it.isRoot }.thenBy { it.name.lowercase() }))
        }
        awaitClose { registration.remove() }
    }

    override suspend fun card(id: String): FamilyCard? = try {
        val doc = db.collection(FamilyRoot.FAMILIES).document(id).get().metered("FirestoreFamiliesRepository:card").await()
        if (doc.exists()) FamilyCard(id, doc.getString("name").orEmpty(), (doc.getLong("colorIndex") ?: 0L).toInt()) else null
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    override suspend fun saveCard(card: FamilyCard) {
        db.collection(FamilyRoot.FAMILIES).document(card.id)
            .set(mapOf("name" to card.name.trim().take(NAME_MAX), "colorIndex" to card.colorIndex), SetOptions.merge())
            .await()
    }

    override suspend fun createFamily(name: String, colorIndex: Int, householdName: String, owner: Member): String {
        val family = db.collection(FamilyRoot.FAMILIES).document()
        val folder = family.path
        family.set(
            mapOf("name" to name.trim().take(NAME_MAX), "colorIndex" to colorIndex, "createdAt" to FieldValue.serverTimestamp()),
        ).await()
        // The rules check that a member's household exists before the member: two writes.
        val household = db.collection("$folder/households").document()
        household.set(mapOf("name" to householdName.trim().take(NAME_MAX))).await()
        val email = owner.email
        val batch = db.batch()
        batch.set(
            db.collection("$folder/members").document(owner.id),
            buildMap {
                put("firstName", owner.firstName)
                put("email", email)
                put("birthDate", owner.birthDate?.toString())
                put("householdId", household.id)
                put("profile", MemberProfile.Adult.firestoreValue)
                put("isAdmin", true)
                put("parentIds", emptyList<String>())
                put("uid", null)
                owner.colorIndex?.let { put("colorIndex", it) }
                // The card is common to every family (récit 145): phone and surname come along.
                owner.phone?.let { put("phone", it) }
                owner.nickname?.let { put("nickname", it) }
            },
        )
        if (email != null) {
            batch.set(db.collection("$folder/memberEmails").document(email), mapOf("memberId" to owner.id))
            batch.set(
                db.collection("familyAccess").document(email),
                mapOf("families" to FieldValue.arrayUnion(family.id)),
                SetOptions.merge(),
            )
        }
        batch.commit().await()
        // And the photo, once the member exists (the rules check it). A failure keeps the family:
        // the photo can be set again from the card.
        try {
            val photo = db.collection("memberPhotos").document(owner.id).get().metered("FirestoreFamiliesRepository:photo").await()
            photo.getBlob("jpeg")?.let { jpeg ->
                db.collection("$folder/memberPhotos").document(owner.id)
                    .set(mapOf("jpeg" to jpeg, "updatedAt" to FieldValue.serverTimestamp())).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Nothing: see above.
        }
        return family.id
    }

    override suspend fun addExistingMember(
        fromFamilyId: String,
        toFamilyId: String,
        member: Member,
        householdId: String,
        parentIds: List<String>,
    ): Boolean {
        val email = member.email
        val adult = member.profile == MemberProfile.Adult
        if (!adult && parentIds.isEmpty()) return false
        val to = folderOf(toFamilyId)
        if (db.collection("${to}members").document(member.id).get().metered("FirestoreFamiliesRepository:existing").await().exists()) return false
        if (email != null && db.collection("${to}memberEmails").document(email).get().metered("FirestoreFamiliesRepository:existing").await().exists()) return false
        val batch = db.batch()
        batch.set(
            db.collection("${to}members").document(member.id),
            buildMap {
                put("firstName", member.firstName)
                put("email", email)
                put("birthDate", member.birthDate?.toString())
                put("householdId", householdId)
                put("profile", member.profile.firestoreValue)
                put("isAdmin", false)
                put("parentIds", if (adult) emptyList() else parentIds.take(4))
                put("uid", null)
                member.colorIndex?.let { put("colorIndex", it) }
                // Rules: a phone for an adult only.
                if (adult) member.phone?.let { put("phone", it) }
                member.nickname?.let { put("nickname", it) }
            },
        )
        if (email != null) batch.set(db.collection("${to}memberEmails").document(email), mapOf("memberId" to member.id))
        // familyAccess lists the families other than today's: the family of today has its own index.
        if (email != null && toFamilyId != FamilyRoot.ROOT_FAMILY) {
            batch.set(db.collection("familyAccess").document(email), mapOf("families" to FieldValue.arrayUnion(toFamilyId)), SetOptions.merge())
        }
        batch.commit().await()
        // The photo of the card comes along, once the member exists. A failure keeps the member.
        try {
            val photo = db.collection("${folderOf(fromFamilyId)}memberPhotos").document(member.id).get()
                .metered("FirestoreFamiliesRepository:photo").await()
            photo.getBlob("jpeg")?.let { jpeg ->
                db.collection("${to}memberPhotos").document(member.id)
                    .set(mapOf("jpeg" to jpeg, "updatedAt" to FieldValue.serverTimestamp())).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Nothing: the photo can be set again from the card.
        }
        return true
    }

    private fun folderOf(familyId: String): String =
        if (familyId == FamilyRoot.ROOT_FAMILY) "" else "${FamilyRoot.FAMILIES}/$familyId/"

    override suspend fun deleteFamily(id: String, owner: Member): Boolean {
        val email = owner.email ?: return false
        if (id == FamilyRoot.ROOT_FAMILY || id.isBlank()) return false
        val folder = "${FamilyRoot.FAMILIES}/$id"
        val members = db.collection("$folder/members").get().metered("FirestoreFamiliesRepository:delete").await().documents
        if (members.any { it.getString("email") != email }) return false
        // Only the card and the address's access: what is left inside (the admin's card, the first
        // household) is out of everyone's reach, nothing is erased, and comes back with the card.
        val batch = db.batch()
        batch.set(db.collection("familyAccess").document(email), mapOf("families" to FieldValue.arrayRemove(id)), SetOptions.merge())
        batch.delete(db.collection(FamilyRoot.FAMILIES).document(id))
        batch.commit().await()
        return true
    }

    private companion object {
        const val NAME_MAX = 40
    }
}
