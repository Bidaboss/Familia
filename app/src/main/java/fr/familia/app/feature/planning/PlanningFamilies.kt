package fr.familia.app.feature.planning

import android.content.Context
import androidx.core.os.bundleOf
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.family.otherFamiliesOf
import fr.familia.app.core.model.Member
import fr.familia.app.core.notifications.FamiliaMessagingService

/**
 * Plusieurs familles (récit 145): the other families of [me], each with its events and who [me]
 * is there, and the mark of the open family. Null for a member of one family (nothing changes).
 */
internal suspend fun loadOtherFamilies(container: AppContainer?, me: Member): Pair<FamilyTag, List<PlanningSource>>? {
    val (open, others) = otherFamiliesOf(container, me) ?: return null
    val sources = others.mapNotNull { other ->
        val events = other.container.eventRepository ?: return@mapNotNull null
        val members = other.container.memberRepository ?: return@mapNotNull null
        PlanningSource(other.tag, events, members, other.meId, trips = other.container.tripRepository)
    }
    return if (sources.isEmpty()) null else open to sources
}

/** An event of another family: the app opens that family, then the event (as a notification does). */
internal fun openInFamily(context: Context, container: AppContainer?, familyId: String, eventId: String) =
    fr.familia.app.core.family.openInFamily(context, container, familyId, bundleOf(FamiliaMessagingService.EXTRA_EVENT_ID to eventId))

/** A trip of another family of the member: the app opens that family, then the trip (as « Voyages » does). */
internal fun openTripInFamily(context: Context, container: AppContainer?, familyId: String, tripId: String) =
    fr.familia.app.core.family.openInFamily(context, container, familyId, bundleOf(FamiliaMessagingService.EXTRA_TRIP_ID to tripId))
