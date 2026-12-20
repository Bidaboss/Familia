package fr.familia.app.feature.photothrow

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleStartEffect
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member

/**
 * What the throw needs, for the screens of the open family: the mark of the family, who I am, the
 * members (to put a first name on a round and to refuse anyone else) and the link. Null while
 * « Voir comme » shows the app as another member: nothing is thrown nor caught then.
 */
@Stable
class PhotoThrow internal constructor(
    val mark: String,
    val self: Member,
    val members: List<Member>,
    internal val link: PhotoThrowLink,
    private val prefs: ThrowPreferences,
) {
    /** Whether this phone catches the photos thrown nearby (G or B said « Autoriser », or Apparence). */
    var catching by mutableStateOf(prefs.catching)
        private set

    fun turnCatching(on: Boolean) {
        prefs.catching = on
        catching = on
    }

    /** The sheet asking for the permission was shown once (G or B): never again by itself. */
    var asked: Boolean
        get() = prefs.asked
        set(value) {
            prefs.asked = value
        }

    /** A member of this family, null for anyone else. */
    fun member(id: String): Member? = members.firstOrNull { it.id == id }
}

val LocalPhotoThrow = compositionLocalOf<PhotoThrow?> { null }

/** The throw of the open family [familyId] for [self], null when [enabled] is false (« Voir comme »). */
@Composable
fun rememberPhotoThrow(familyId: String?, self: Member, family: Family?, enabled: Boolean): PhotoThrow? {
    val context = LocalContext.current
    val members = family?.members.orEmpty()
    return remember(familyId, self, members, enabled) {
        if (!enabled || familyId == null) {
            null
        } else {
            PhotoThrow(ThrowProtocol.familyMark(familyId), self, members, PhotoThrowLink.of(context), ThrowPreferences(context))
        }
    }
}

/**
 * Catches the photos thrown by the family nearby while Familia is on screen, and lets them land
 * (écran E) over whatever is open. Nothing at all while the app is in the background, nothing kept:
 * no notification, no count, no tile.
 */
@Composable
fun PhotoCatcher() {
    val toss = LocalPhotoThrow.current ?: return
    val context = LocalContext.current
    val on = toss.catching
    LifecycleStartEffect(toss.mark, toss.self.id, on) {
        if (on && NearbyPermissions.granted(context)) toss.link.startCatching(toss.mark, toss.self.id)
        onStopOrDispose { toss.link.stopCatching() }
    }
    var landed by remember { mutableStateOf<CaughtPhoto?>(null) }
    LaunchedEffect(toss) {
        toss.link.incoming.collect { caught ->
            // Étanchéité, once more: only a member of the open family throws here.
            if (toss.member(caught.fromMemberId) != null) landed = caught
        }
    }
    landed?.let { caught ->
        val sender = toss.member(caught.fromMemberId)
        if (sender != null) CatchLanding(caught, sender, onClose = { landed = null })
    }
}
