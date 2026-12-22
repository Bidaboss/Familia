package fr.familia.app.core.model

import java.time.LocalDate

/** What a member can do in the app (PRD, "Profils"). */
enum class MemberProfile(val firestoreValue: String) {
    Adult("adult"),
    ChildWithApp("childWithApp"),
    ChildWithoutApp("childWithoutApp"),
    ;

    companion object {
        fun fromFirestore(value: String?): MemberProfile =
            entries.firstOrNull { it.firestoreValue == value } ?: ChildWithoutApp
    }
}

/**
 * One of the 13 family members. A child lists the adults responsible for them in [parentIds]
 * (no limit to two: a step-parent has the same rights as a parent).
 */
data class Member(
    val id: String,
    val firstName: String,
    val email: String?,
    val birthDate: LocalDate?,
    val householdId: String,
    val profile: MemberProfile,
    /** Chef de famille: renames their household and manages its events (PRD, carte DEV-8; récit 114, C2). */
    val isAdmin: Boolean,
    val parentIds: List<String>,
    val uid: String?,
    /** Index in the 13 member colors, chosen by an admin. Null until one is chosen. */
    val colorIndex: Int? = null,
    /** Coordonnées (récit 66): optional, for an adult only, set by the member themselves. */
    val phone: String? = null,
    /**
     * Récit 114: a surnom shown next to the first name (« Gaspard · Papi »), never instead of it in
     * the notices. Set by the member or the admin principal; null when there is none.
     */
    val nickname: String? = null,
) {
    companion object {
        /** The rules check it too. */
        const val NICKNAME_MAX = 24
    }
}

/** Firestore stores emails in lower case so a member is recognised whatever the casing typed. */
fun normalizeEmail(email: String): String = email.trim().lowercase()

/** A household of the family (Parents, a sister's family…). */
data class Household(
    val id: String,
    val name: String,
    /** Coordonnées (récit 66): optional, set by who manages the household. */
    val address: String? = null,
    /** The foyer de test of the admin principal (AUDIT-2, 22/12), set in the Firebase console only. */
    val isTest: Boolean = false,
)

/**
 * Everything the Famille tab shows. [ownerId] is the admin principal (config/family), who has every
 * right; null while it cannot be read.
 *
 * [testHouseholds] and [testMembers] are the foyer de test, kept out of the two lists: only
 * Administration names it. See [familySeenBy].
 */
data class Family(
    val households: List<Household>,
    val members: List<Member>,
    val ownerId: String? = null,
    val testHouseholds: List<Household> = emptyList(),
    val testMembers: List<Member> = emptyList(),
) {
    /** Those of [ids] who belong to the foyer de test: an edit made without seeing them keeps them. */
    fun testMembersAmong(ids: Collection<String>): List<String> = testMembers.map { it.id }.filter { it in ids }
}

/**
 * The family as the account [email] sees it: without the foyer de test (households/{id}.isTest) nor
 * its members, so that nobody meets them in a list, the tree or a choice of people, and nothing
 * waits for their answer. A member of the foyer de test sees everyone, themselves included:
 * without themselves in the family, the app would not open.
 */
fun familySeenBy(email: String?, households: List<Household>, members: List<Member>, ownerId: String?): Family {
    val testIds = households.filter { it.isTest }.map { it.id }.toSet()
    if (testIds.isEmpty()) return Family(households, members, ownerId)
    val (hidden, shown) = members.partition { it.householdId in testIds }
    val me = email?.let(::normalizeEmail)
    if (me != null && hidden.any { it.email?.let(::normalizeEmail) == me }) return Family(households, members, ownerId)
    return Family(households.filterNot { it.isTest }, shown, ownerId, households.filter { it.isTest }, hidden)
}
