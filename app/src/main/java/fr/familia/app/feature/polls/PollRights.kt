package fr.familia.app.feature.polls

import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Poll
import fr.familia.app.core.model.isOwner
import fr.familia.app.feature.events.answerableMembers
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/*
 * The rights of firebase/firestore.rules (section Sondages), as the app shows them: hiding a button
 * is never the only protection.
 */

/** An adult asks any poll; a child with the app only a coup de main (PRODUIT, 30/11). */
fun canAskPoll(me: Member): Boolean = pollKinds(me).isNotEmpty()

/** The kinds of poll [me] may ask: all for an adult, the coup de main for a child with the app. */
fun pollKinds(me: Member): List<Poll.Kind> = when (me.profile) {
    MemberProfile.Adult -> Poll.Kind.entries
    MemberProfile.ChildWithApp -> listOf(Poll.Kind.Help)
    MemberProfile.ChildWithoutApp -> emptyList()
}

/** Delete: who manages it, or a responsible adult of the child who asked it (PRODUIT, 30/11). */
fun canRemovePoll(poll: Poll, me: Member, family: Family): Boolean =
    canManagePoll(poll, me, family) ||
        family.members.firstOrNull { it.id == poll.authorId }?.let { it.profile != MemberProfile.Adult && me.id in it.parentIds } == true

/** Close, choose the date or delete: the author, or the admin principal. */
fun canManagePoll(poll: Poll, me: Member, family: Family): Boolean = poll.authorId == me.id || family.isOwner(me)

/** Whose answer [me] gives on [poll]: themselves, then their children, when they are asked. */
fun pollAnswerers(poll: Poll, me: Member, family: Family): List<Member> =
    answerableMembers(me, family).filter { it.id in poll.askedIds }

/** The end date is a day: answers are taken until its midnight, in Paris (where the family lives). */
fun closesAtFor(day: LocalDate): Instant = day.plusDays(1).atStartOfDay(PARIS).toInstant()

/** The last day answers are taken, for a poll that ends at [closesAt]. */
fun lastDayOf(closesAt: Instant): LocalDate = closesAt.atZone(PARIS).toLocalDate().minusDays(1)

val PARIS: ZoneId = ZoneId.of("Europe/Paris")
