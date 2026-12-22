package fr.familia.app.feature.families

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.family.FamilyCard
import fr.familia.app.core.family.restartOnFamily
import fr.familia.app.core.model.Member
import fr.familia.app.core.viewas.LocalViewAs

/**
 * Plusieurs familles (récit 145, DESIGN-1 B): the families of a member of several, in their order.
 * [current] is the one open now; the tree of the Accueil opens [next] at once, the menu of my photo
 * opens the one chosen (AUDIT-39). [onOpen] starts the app again on that family.
 */
data class FamilySwitch(
    val current: FamilyCard,
    val families: List<FamilyCard>,
    /** The family just left with the tree or the menu, once after the restart: « … est ouverte · Revenir ». */
    val left: FamilyCard? = null,
    /** The first time with several families: the bubble under the tree. */
    val firstTime: Boolean = false,
    val onOpen: (String) -> Unit,
) {
    val next: FamilyCard get() = families[(families.indexOfFirst { it.id == current.id } + 1) % families.size]
}

/**
 * The switch of [member], or null for a member of one family: then nothing shows and the Accueil
 * stays exactly as today. Read once when the Accueil opens.
 */
@Composable
fun rememberFamilySwitch(container: AppContainer?, member: Member): FamilySwitch? {
    val context = LocalContext.current
    val email = member.email
    // Nothing of this phone's member is said or kept while the admin looks through someone's eyes.
    val viewingAs = LocalViewAs.current.viewed != null
    var state by remember { mutableStateOf<FamilySwitch?>(null) }
    LaunchedEffect(container, email, viewingAs) {
        val memory = FamilySwitchMemory(context.applicationContext)
        val read = readFamilySwitch(container, email) { id ->
            memory.leave(container?.openFamilyId)
            container?.openFamily(id)
            restartOnFamily(context)
        }
        // The member is known by their account: they have another fiche in each family.
        val key = member.uid
        state = if (read == null || viewingAs || key == null) {
            read
        } else {
            read.copy(left = leftFamily(read, memory.takeLeft()), firstTime = memory.isFirstTime(key))
        }
    }
    return state
}

/** The card of the family just left, or null when there is none, when it is open again or no longer mine. */
internal fun leftFamily(switch: FamilySwitch, leftId: String?): FamilyCard? =
    switch.families.firstOrNull { it.id == leftId && it.id != switch.current.id }

/**
 * What the change of family keeps on the phone: the family left, across the restart of the app, and
 * the members who have already seen the bubble.
 */
class FamilySwitchMemory(context: Context) {
    private val prefs = context.getSharedPreferences("familia", Context.MODE_PRIVATE)

    /** Written at once: the app stops right after. */
    fun leave(familyId: String?) = prefs.edit(commit = true) { putString(KEY_LEFT, familyId) }

    /** The family left, told once. */
    fun takeLeft(): String? = prefs.getString(KEY_LEFT, null)?.also { prefs.edit { remove(KEY_LEFT) } }

    /** True once per phone and per member ([key]). */
    fun isFirstTime(key: String): Boolean {
        val seen = prefs.getStringSet(KEY_SEEN, emptySet()).orEmpty()
        if (key in seen) return false
        prefs.edit { putStringSet(KEY_SEEN, seen + key) }
        return true
    }

    private companion object {
        const val KEY_LEFT = "familySwitchLeft"
        const val KEY_SEEN = "familySwitchHintSeen"
    }
}

private suspend fun readFamilySwitch(container: AppContainer?, email: String?, open: (String) -> Unit): FamilySwitch? {
    val members = container?.memberRepository ?: return null
    val cards = container.familiesRepository ?: return null
    if (email == null) return null
    val ids = members.familiesOf(email)
    if (ids.size < 2) return null
    val families = ids.mapIndexed { i, id -> cards.card(id) ?: FamilyCard(id, "", if (i == 0) 0 else 3) }
    val current = families[ids.indexOf(container.openFamilyId).coerceAtLeast(0)]
    return FamilySwitch(current, families, onOpen = open)
}
