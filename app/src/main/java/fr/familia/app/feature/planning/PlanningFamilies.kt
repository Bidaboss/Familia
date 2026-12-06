package fr.familia.app.feature.planning

import android.content.Context
import androidx.core.os.bundleOf
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.family.FamilyRoot
import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.family.restartOnFamily
import fr.familia.app.core.model.Member
import fr.familia.app.core.notifications.FamiliaMessagingService
import kotlinx.coroutines.CancellationException

/**
 * Plusieurs familles (récit 145): the other families of [me], each with its repositories and who
 * [me] is there, and the mark of the open family. Null for a member of one family (nothing
 * changes) or when it cannot be read.
 */
internal suspend fun loadOtherFamilies(container: AppContainer?, me: Member): Pair<FamilyTag, List<PlanningSource>>? = try {
    val email = me.email
    val members = container?.memberRepository
    if (container == null || email == null || members == null) {
        null
    } else {
        val openId = container.openFamilyId
        val sources = members.familiesOf(email).distinct().filter { it != openId }.mapNotNull { id ->
            val other = container.forFamily(id) ?: return@mapNotNull null
            val events = other.eventRepository ?: return@mapNotNull null
            val theirMembers = other.memberRepository ?: return@mapNotNull null
            val meThere = theirMembers.findByEmail(email) ?: return@mapNotNull null
            PlanningSource(tagOf(container, id), events, theirMembers, meThere.id)
        }
        if (sources.isEmpty()) null else tagOf(container, openId) to sources
    }
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    null
}

private suspend fun tagOf(container: AppContainer, familyId: String): FamilyTag {
    val card = container.familiesRepository?.card(familyId)
    val fallback = if (familyId == FamilyRoot.ROOT_FAMILY) "Ma famille" else "Autre famille"
    return FamilyTag(familyId, card?.name?.takeIf { it.isNotBlank() } ?: fallback, card?.colorIndex ?: 0)
}

/** An event of another family: the app opens that family, then the event (as a notification does). */
internal fun openInFamily(context: Context, container: AppContainer?, familyId: String, eventId: String) {
    container?.openFamily(familyId)
    restartOnFamily(
        context,
        bundleOf(FamiliaMessagingService.EXTRA_EVENT_ID to eventId, FamiliaMessagingService.EXTRA_FAMILY_ID to familyId),
    )
}
