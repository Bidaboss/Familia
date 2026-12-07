package fr.familia.app.core.family

import android.content.Context
import android.os.Bundle
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.notifications.FamiliaMessagingService
import kotlinx.coroutines.CancellationException

/** Another family of a member of several (récit 145): its repositories, its mark, and who the member is there. */
class OtherFamily(val tag: FamilyTag, val container: AppContainer, val meId: String)

/**
 * Plusieurs familles (récit 145): the other families of [me], and the mark of the open family.
 * Null for a member of one family (nothing changes) or when it cannot be read.
 */
suspend fun otherFamiliesOf(container: AppContainer?, me: Member): Pair<FamilyTag, List<OtherFamily>>? = try {
    val email = me.email
    val members = container?.memberRepository
    if (container == null || email == null || members == null) {
        null
    } else {
        val openId = container.openFamilyId
        val others = members.familiesOf(email).distinct().filter { it != openId }.mapNotNull { id ->
            val other = container.forFamily(id) ?: return@mapNotNull null
            val meThere = other.memberRepository?.findByEmail(email) ?: return@mapNotNull null
            OtherFamily(familyTagOf(container, id), other, meThere.id)
        }
        if (others.isEmpty()) null else familyTagOf(container, openId) to others
    }
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    null
}

/** The name and color of [familyId], from its card; « Ma famille » or « Autre famille » without one. */
suspend fun familyTagOf(container: AppContainer, familyId: String): FamilyTag {
    val card = try {
        container.familiesRepository?.card(familyId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
    val fallback = container.text(if (familyId == FamilyRoot.ROOT_FAMILY) R.string.family_tag_mine else R.string.family_tag_other).orEmpty()
    return FamilyTag(familyId, card?.name?.takeIf { it.isNotBlank() } ?: fallback, card?.colorIndex ?: 0)
}

/** Something of another family: the app opens that family, then [extras] (as a notification does). */
fun openInFamily(context: Context, container: AppContainer?, familyId: String, extras: Bundle) {
    container?.openFamily(familyId)
    restartOnFamily(context, Bundle(extras).apply { putString(FamiliaMessagingService.EXTRA_FAMILY_ID, familyId) })
}
