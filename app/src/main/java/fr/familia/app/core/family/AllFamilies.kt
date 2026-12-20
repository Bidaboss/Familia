package fr.familia.app.core.family

import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** One family for the cumulative views of the admin principal: its mark and its repositories. */
class FamilyAccess(val tag: FamilyTag, val container: AppContainer)

/**
 * Plusieurs familles (récit 145, l'admin 20/12): every family, the family of today first, for the
 * views of Administration that add them all up (« Utilisation », « Versions de l'appli ») without
 * changing family. Only the admin principal can list the families (firestore.rules, families/):
 * for anyone else, or when no family was ever named, the list is empty and the views keep to the
 * open family.
 */
suspend fun allFamilies(container: AppContainer): List<FamilyAccess> {
    val cards = try {
        withTimeoutOrNull(LIST_TIMEOUT_MILLIS) { container.familiesRepository?.observeFamilies()?.first() }.orEmpty()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        emptyList()
    }
    if (cards.isEmpty()) return emptyList()
    val ids = (listOf(FamilyRoot.ROOT_FAMILY) + cards.map { it.id }).distinct()
    return ids.mapNotNull { id ->
        val other = container.forFamily(id) ?: return@mapNotNull null
        val card = cards.firstOrNull { it.id == id }
        val fallback = container.text(if (id == FamilyRoot.ROOT_FAMILY) R.string.family_tag_mine else R.string.family_tag_other).orEmpty()
        FamilyAccess(FamilyTag(id, card?.name?.takeIf { it.isNotBlank() } ?: fallback, card?.colorIndex ?: 0), other)
    }
}

private const val LIST_TIMEOUT_MILLIS = 10_000L
