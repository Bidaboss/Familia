package fr.familia.app.core.data

import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.usage.meteredListener
import fr.familia.app.core.usage.metered
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.familySeenBy
import fr.familia.app.core.model.normalizeEmail
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

/**
 * Members live in `members/{memberId}`. The index `memberEmails/{email}` maps a Google address to
 * its member, so security rules can recognise an invited member before they have a Firebase UID.
 * See docs/data-model.md.
 */
class FirestoreMemberRepository(
    private val db: FamilyRoot,
    /** The address of the account signed in: the foyer de test shows to its own members only. */
    private val currentEmail: () -> String?,
) : MemberRepository {

    override suspend fun findByEmail(email: String): Member? {
        findInOpenFamily(email)?.let { return it }
        // Plusieurs familles (récit 145): not (or no longer) in the open family. If the address
        // belongs to another family, that family opens; a member of one family never gets here
        // with a family to open, and the app behaves as before.
        val other = familiesOf(email).firstOrNull { it != db.familyId } ?: return null
        db.openFamily(other)
        return findInOpenFamily(email)
    }

    private suspend fun findInOpenFamily(email: String): Member? {
        val index = db.collection(MEMBER_EMAILS).document(normalizeEmail(email)).get().metered("FirestoreMemberRepository:30").await()
        val memberId = index.getString("memberId") ?: return null
        val doc = db.collection(MEMBERS).document(memberId).get().metered("FirestoreMemberRepository:32").await()
        return if (doc.exists()) doc.toMember() else null
    }

    /**
     * The families of [email]: the family of today when its address is there, then the others named
     * in familyAccess/{email}. Read from the server; a refusal or a missing entry counts as none.
     */
    override suspend fun familiesOf(email: String): List<String> {
        val address = normalizeEmail(email)
        val root = try {
            db.db.collection(MEMBER_EMAILS).document(address).get().metered("FirestoreMemberRepository:familiesOf").await().exists()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
        val others = try {
            @Suppress("UNCHECKED_CAST")
            (db.collection(FAMILY_ACCESS).document(address).get().metered("FirestoreMemberRepository:familyAccess").await()
                .get("families") as? List<String>).orEmpty()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
        return (if (root) listOf(FamilyRoot.ROOT_FAMILY) else emptyList()) + others.filter { it != FamilyRoot.ROOT_FAMILY }
    }

    override suspend fun findCachedByEmail(email: String): Member? = try {
        val index = db.collection(MEMBER_EMAILS).document(normalizeEmail(email)).get(Source.CACHE).metered("FirestoreMemberRepository:37").await()
        index.getString("memberId")?.let { memberId ->
            val doc = db.collection(MEMBERS).document(memberId).get(Source.CACHE).metered("FirestoreMemberRepository:39").await()
            if (doc.exists()) doc.toMember() else null
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        // Not in the phone's copy yet: the server answers instead.
        null
    }

    override suspend fun linkAccount(memberId: String, uid: String) {
        db.collection(MEMBERS).document(memberId).update("uid", uid).await()
    }

    /**
     * The family, shared by every screen (AUDIT-13): it was read by one listener per screen, about
     * 90 places in the app, and made two thirds of the documents read. One shared source per family
     * open; a change of family gets its own. The foyer de test is taken out here, once for them all.
     */
    override fun observeFamily(): Flow<Family> = sharedFamilies.getOrPut(db.familyId) {
        val root = FamilyRoot(db.db, fixed = db.familyId)
        combine(
            snapshots(root, HOUSEHOLDS) { Household(id = it.id, name = it.getString("name").orEmpty(), address = it.getString("address"), isTest = it.getBoolean("isTest") == true) },
            snapshots(root, MEMBERS) { it.toMember() },
            ownerId(root),
        ) { households, members, ownerId -> familySeenBy(currentEmail(), households, members, ownerId) }
            .sharedWhileUsed(scope)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sharedFamilies = ConcurrentHashMap<String, Flow<Family>>()

    /**
     * config/family names the admin principal; only the GitHub workflow writes it. If it cannot be
     * read (rules not published yet), nobody is admin principal and the family list still shows.
     */
    private fun ownerId(root: FamilyRoot): Flow<String?> = callbackFlow {
        val registration = root.collection(CONFIG).document(FAMILY).meteredListener("FirestoreMemberRepository:65") { snapshot, error ->
            trySend(if (error != null) null else snapshot?.getString("ownerMemberId"))
        }
        awaitClose { registration.remove() }
    }

    override fun newMemberId(): String = db.collection(MEMBERS).document().id

    override suspend fun saveMember(member: Member, previousEmail: String?) {
        val batch = db.batch()
        batch.set(db.collection(MEMBERS).document(member.id), member.toFirestore())
        // The rules refuse a member whose email entry is missing, or an old entry left behind.
        if (previousEmail != null && previousEmail != member.email) {
            batch.delete(db.collection(MEMBER_EMAILS).document(previousEmail))
        }
        if (member.email != null && member.email != previousEmail) {
            batch.set(db.collection(MEMBER_EMAILS).document(member.email), mapOf("memberId" to member.id))
        }
        // Plusieurs familles (récit 145): in another family than today's, the address also names
        // this family in familyAccess, so its member finds it at sign-in.
        if (db.prefix.isNotEmpty()) {
            if (previousEmail != null && previousEmail != member.email) {
                batch.set(db.collection(FAMILY_ACCESS).document(previousEmail), mapOf("families" to FieldValue.arrayRemove(db.familyId)), SetOptions.merge())
            }
            if (member.email != null && member.email != previousEmail) {
                batch.set(db.collection(FAMILY_ACCESS).document(member.email), mapOf("families" to FieldValue.arrayUnion(db.familyId)), SetOptions.merge())
            }
        }
        batch.commit().await()
    }

    override suspend fun removeMember(member: Member, updatedChildren: List<Member>) {
        val batch = db.batch()
        batch.delete(db.collection(MEMBERS).document(member.id))
        member.email?.let { batch.delete(db.collection(MEMBER_EMAILS).document(it)) }
        // Plusieurs familles (récit 145): the address no longer leads to this family.
        if (db.prefix.isNotEmpty()) {
            member.email?.let { batch.set(db.collection(FAMILY_ACCESS).document(it), mapOf("families" to FieldValue.arrayRemove(db.familyId)), SetOptions.merge()) }
        }
        updatedChildren.forEach { batch.set(db.collection(MEMBERS).document(it.id), it.toFirestore()) }
        // No photo outlives its member (PRD, récit 3 bis). Deleting a missing document is fine.
        batch.delete(db.collection(MEMBER_PHOTOS).document(member.id))
        batch.commit().await()
    }

    override suspend fun savePhone(memberId: String, phone: String?) {
        db.collection(MEMBERS).document(memberId).update("phone", phone ?: FieldValue.delete()).await()
    }

    override suspend fun saveBirthDate(memberId: String, birthDate: LocalDate) {
        db.collection(MEMBERS).document(memberId).update("birthDate", birthDate.toString()).await()
    }

    override suspend fun saveColor(memberId: String, colorIndex: Int) {
        db.collection(MEMBERS).document(memberId).update("colorIndex", colorIndex).await()
    }

    override suspend fun saveNickname(memberId: String, nickname: String?) {
        val value = nickname?.trim()?.takeIf { it.isNotEmpty() }?.take(Member.NICKNAME_MAX)
        db.collection(MEMBERS).document(memberId).update("nickname", value ?: FieldValue.delete()).await()
    }

    override fun newHouseholdId(): String = db.collection(HOUSEHOLDS).document().id

    override suspend fun saveHousehold(household: Household) {
        db.collection(HOUSEHOLDS).document(household.id)
            .set(buildMap { put("name", household.name); household.address?.let { put("address", it) } }).await()
    }

    override suspend fun deleteHousehold(householdId: String) {
        db.collection(HOUSEHOLDS).document(householdId).delete().await()
    }

    /** Live list of a whole collection; the listener is removed when the screen stops collecting. */
    private fun <T> snapshots(root: FamilyRoot, collection: String, map: (DocumentSnapshot) -> T): Flow<List<T>> = callbackFlow {
        val registration = root.collection(collection).meteredListener("FirestoreMemberRepository:118") { snapshot, error ->
            if (error != null) {
                close(error)
            } else if (snapshot != null) {
                trySend(snapshot.documents.map(map))
            }
        }
        awaitClose { registration.remove() }
    }

    private fun DocumentSnapshot.toMember() = Member(
        id = id,
        firstName = getString("firstName").orEmpty(),
        email = getString("email"),
        birthDate = getString("birthDate")?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
        householdId = getString("householdId").orEmpty(),
        profile = MemberProfile.fromFirestore(getString("profile")),
        isAdmin = getBoolean("isAdmin") == true,
        parentIds = (get("parentIds") as? List<*>).orEmpty().filterIsInstance<String>(),
        uid = getString("uid"),
        colorIndex = getLong("colorIndex")?.toInt(),
        phone = getString("phone"),
        nickname = getString("nickname")?.takeIf { it.isNotBlank() },
    )

    private fun Member.toFirestore(): Map<String, Any?> = buildMap {
        put("firstName", firstName)
        put("email", email)
        put("birthDate", birthDate?.toString())
        put("householdId", householdId)
        put("profile", profile.firestoreValue)
        put("isAdmin", isAdmin)
        put("parentIds", parentIds)
        put("uid", uid)
        // Optional in the rules: absent rather than null when no color was chosen.
        colorIndex?.let { put("colorIndex", it) }
        // Never for a child (the rules refuse it), absent rather than null.
        phone?.takeIf { profile == MemberProfile.Adult }?.let { put("phone", it) }
        // Récit 114: kept when the admin principal saves the rest; absent rather than null.
        nickname?.takeIf { it.isNotBlank() }?.let { put("nickname", it) }
    }

    private companion object {
        const val MEMBERS = "members"
        const val MEMBER_EMAILS = "memberEmails"
        const val FAMILY_ACCESS = "familyAccess"
        const val HOUSEHOLDS = "households"
        const val MEMBER_PHOTOS = FirestoreMemberPhotoRepository.MEMBER_PHOTOS
        const val CONFIG = "config"
        const val FAMILY = "family"
    }
}
