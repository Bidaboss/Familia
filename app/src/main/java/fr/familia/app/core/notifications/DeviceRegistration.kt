package fr.familia.app.core.notifications

import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.family.otherFamiliesOf
import fr.familia.app.core.model.Member
import kotlinx.coroutines.CancellationException

/**
 * Plusieurs familles (F9, audit du 21/12): this phone is registered for the notifications of every
 * family of [me], not only the open one, so a member of two families hears from both without
 * opening each. The open family first; a family that refuses or cannot be reached is tried again at
 * the next opening, and never keeps the others from theirs. Returns how many families have it.
 */
suspend fun registerInEveryFamily(container: AppContainer, me: Member): Int {
    var registered = 0
    suspend fun register(where: AppContainer, memberId: String) {
        try {
            val repo = where.notificationRepository ?: return
            repo.registerThisDevice(memberId)
            registered++
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Offline or no Play services: the next opening tries again.
        }
    }
    register(container, me.id)
    otherFamiliesOf(container, me)?.second?.forEach { other -> register(other.container, other.meId) }
    return registered
}
