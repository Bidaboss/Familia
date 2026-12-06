package fr.familia.app.feature.families

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.family.FamilyCard
import fr.familia.app.core.family.restartOnFamily
import fr.familia.app.core.model.Member

/**
 * Plusieurs familles (récit 145, DESIGN-1 B): for a member of several families, the tree of the
 * Accueil opens the next family's gazette. [current] is the family open now, [next] the one a touch
 * opens.
 */
data class FamilySwitch(
    val current: FamilyCard,
    val next: FamilyCard,
    val onSwitch: () -> Unit,
)

/**
 * The switch of [member], or null for a member of one family: then nothing shows and the Accueil
 * stays exactly as today. Read once when the Accueil opens.
 */
@Composable
fun rememberFamilySwitch(container: AppContainer?, member: Member): FamilySwitch? {
    val context = LocalContext.current
    val email = member.email
    val state by produceState<FamilySwitch?>(initialValue = null, container, email) {
        val members = container?.memberRepository ?: return@produceState
        val cards = container.familiesRepository ?: return@produceState
        if (email == null) return@produceState
        val ids = members.familiesOf(email)
        if (ids.size < 2) return@produceState
        val open = container.openFamilyId
        val index = ids.indexOf(open).coerceAtLeast(0)
        val nextId = ids[(index + 1) % ids.size]
        val current = cards.card(ids[index]) ?: FamilyCard(ids[index], "", 0)
        val next = cards.card(nextId) ?: FamilyCard(nextId, "", 3)
        value = FamilySwitch(current, next) {
            container.openFamily(nextId)
            restartOnFamily(context)
        }
    }
    return state
}
