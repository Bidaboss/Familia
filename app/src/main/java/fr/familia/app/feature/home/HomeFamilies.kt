package fr.familia.app.feature.home

import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.family.otherFamiliesOf
import fr.familia.app.core.model.Member

/**
 * Plusieurs familles (AUDIT-3, l'admin 21/12): the other families of [me], each with what « Ma
 * journée » reads there and who [me] is there. Empty for a member of one family (nothing changes).
 */
internal suspend fun loadHomeFamilies(container: AppContainer?, me: Member): List<HomeSource> {
    val (_, others) = otherFamiliesOf(container, me) ?: return emptyList()
    return others.mapNotNull { other ->
        val events = other.container.eventRepository ?: return@mapNotNull null
        val members = other.container.memberRepository ?: return@mapNotNull null
        HomeSource(other.tag, events, members, other.meId, rsvps = other.container.rsvpRepository, bring = other.container.bringRepository)
    }
}
