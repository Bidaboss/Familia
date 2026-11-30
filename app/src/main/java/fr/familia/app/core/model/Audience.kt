package fr.familia.app.core.model

/**
 * The one place that says who an event concerns (PRD, cartes AVIS-7 et AVIS-8). The notifications
 * (functions/src/logic.ts, same rule) and the « Mon foyer » filter of the planning both use it, so
 * a future « cercle » only changes this function. Never test « tous les membres » elsewhere.
 *
 * An event concerns [me] when it is for the whole family, or when its target is in my scope: me,
 * a member or a child of my household, my household itself, or a child I am a responsible adult
 * for (in their parentIds, even in another household).
 */
fun concerns(target: EventTarget, me: Member, family: Family): Boolean = when (target) {
    EventTarget.ForFamily -> true
    is EventTarget.ForHousehold -> target.householdId == me.householdId
    is EventTarget.ForSelf -> isInMyScope(target.memberId, me, family)
    is EventTarget.ForChild -> isInMyScope(target.memberId, me, family)
    // Only those named, and the responsible adults of a child named: not their whole household.
    is EventTarget.ForMembers -> target.memberIds.any { id ->
        id == me.id || family.members.firstOrNull { it.id == id }?.parentIds?.contains(me.id) == true
    }
}

/**
 * Whether [me] may see an event in a list that shows everything (the « Famille » view of the
 * planning, la gazette). Every member reads every event in Firestore, but an event for a few
 * members (a « coup de main », récit 129 bis) stays with them, their responsible adults and the
 * admin principal.
 */
fun canSee(target: EventTarget, me: Member?, family: Family): Boolean =
    target !is EventTarget.ForMembers || (me != null && (family.isOwner(me) || concerns(target, me, family)))

private fun isInMyScope(memberId: String, me: Member, family: Family): Boolean {
    if (memberId == me.id) return true
    val member = family.members.firstOrNull { it.id == memberId } ?: return false
    return member.householdId == me.householdId || me.id in member.parentIds
}

/**
 * Everyone a message to the whole family can reach (PRD récit 69, same rule as withApp in
 * functions/src/audience.ts): the members who have the app, so not a child without it. A future
 * « cercle » only changes this function; never list « tous les membres » elsewhere.
 */
fun familyAudience(family: Family): List<Member> =
    family.members.filter { it.profile != MemberProfile.ChildWithoutApp }
