package fr.familia.app.feature.events.bring

import fr.familia.app.core.model.BringItem
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Rsvp
import fr.familia.app.core.model.RsvpStatus

/*
 * « À apporter » (récit 155): what the card of the gazette and the section of the event share. The
 * same lines, the same order, the same buttons, the same counts (spec-a-apporter-v1).
 */

/** One line as this member sees it. */
data class BringRow(
    val item: BringItem,
    /** I bring it: I took it, or I am among those of a line « plusieurs possibles ». */
    val isMine: Boolean,
    /** « Je ne l’apporte plus »: only whoever took it, or the adult who took it for their child (l'admin, 19/12). */
    val canRelease: Boolean,
    /** Its author or one who manages the event retires it, only while nobody took it (l'admin, 19/12). */
    val canDelete: Boolean,
)

/** What I may do with the list, from my answer to the event (spec: « Réponds d'abord pour prendre »). */
enum class BringAccess {
    /** « Je viens » or « Peut-être », or I organize the event: every button. */
    Open,

    /** Not answered yet: the lines without buttons, and « Tu viens ? ». */
    AnswerFirst,

    /** « Non », or « Voir comme »: the lines only. */
    ReadOnly,
}

/**
 * [meId] organizes the event or answered « Je viens » / « Peut-être »: open. Not answered: answer
 * first. « Non »: read only.
 */
fun bringAccess(myStatus: RsvpStatus?, isOrganizer: Boolean, readOnly: Boolean): BringAccess = when {
    readOnly -> BringAccess.ReadOnly
    isOrganizer || myStatus == RsvpStatus.Yes || myStatus == RsvpStatus.Maybe -> BringAccess.Open
    myStatus == null -> BringAccess.AnswerFirst
    else -> BringAccess.ReadOnly
}

/** The rows of [items] for [meId]: [careIds] are the children I answer for, [canManage] the event's « Modifier ». */
fun bringRows(items: List<BringItem>, meId: String, canManage: Boolean, careIds: Set<String> = emptySet()): List<BringRow> =
    items.map { item ->
        val mine = meId in item.takers
        BringRow(
            item = item,
            isMine = mine,
            canRelease = item.takerId != null && (mine || item.takerId in careIds),
            canDelete = (item.authorId == meId || canManage) && !item.isTaken,
        )
    }

/** The order of the card (spec §carte): the free lines first, then the taken ones, each in the order added. */
fun bringOrder(rows: List<BringRow>): List<BringRow> = rows.filter { !it.item.isTaken } + rows.filter { it.item.isTaken }

/** « 3 sur 7 pris »: the lines with at least one taker. */
fun bringTaken(items: List<BringItem>): Int = items.count { it.isTaken }

/**
 * « Pour qui ? » (règle 6): the children without the app I answer for who come or may come. Empty:
 * a touch on « Je l'apporte » takes the line for me at once.
 */
fun bringCareChildren(me: Member, family: Family, rsvps: List<Rsvp>): List<Member> {
    val coming = rsvps.filter { it.status != RsvpStatus.No }.map { it.memberId }.toSet()
    return family.members.filter { it.profile == MemberProfile.ChildWithoutApp && me.id in it.parentIds && it.id in coming }
}

/** The first names of those who bring [item], « Jules, Lou »: [names] knows the family, the line knows its single taker. */
fun bringTakerNames(item: BringItem, names: Map<String, String>): String =
    if (item.many) item.takerIds.mapNotNull { names[it] }.joinToString(", ") else item.takerName ?: item.takerId?.let { names[it] }.orEmpty()

/** I (or a child I answer for) bring something on the list: I answered it. */
fun bringsSomething(items: List<BringItem>, meId: String, careIds: Set<String> = emptySet()): Boolean =
    items.any { item -> item.takers.any { it == meId || it in careIds } }

/**
 * « Non concernés : Jules, Lou » under the list (19/12): those who said it, me apart (I read my own
 * line), and never one who brings something after all.
 */
fun bringOutNames(outIds: Set<String>, items: List<BringItem>, meId: String, names: Map<String, String>): List<String> {
    val bringing = items.flatMap { it.takers }.toSet()
    return outIds.filter { it != meId && it !in bringing }.mapNotNull { names[it]?.takeIf { n -> n.isNotBlank() } }.sorted()
}

/** The last lines of the card before « Voir les n autres » (spec: 5 lines at most). */
const val BRING_CARD_LINES = 5
