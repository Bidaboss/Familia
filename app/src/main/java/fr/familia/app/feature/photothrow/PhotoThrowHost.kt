package fr.familia.app.feature.photothrow

import fr.familia.app.core.theme.Fam
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleStartEffect
import fr.familia.app.R
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import kotlinx.coroutines.delay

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
    /** One answer per phone, whatever the family: shared with [elsewhere]. */
    private val catchingState: MutableState<Boolean> = mutableStateOf(prefs.catching),
) {
    /** Whether this phone catches the photos thrown nearby (G or B said « Autoriser », or Apparence). */
    val catching: Boolean by catchingState

    fun turnCatching(on: Boolean) {
        prefs.catching = on
        catchingState.value = on
    }

    /** The sheet asking for the permission was shown once (G or B): never again by itself. */
    var asked: Boolean
        get() = prefs.asked
        set(value) {
            prefs.asked = value
        }

    /** A member of this family, null for anyone else. */
    fun member(id: String): Member? = members.firstOrNull { it.id == id }

    /**
     * The throw of a photo of another family of mine ([familyId]), as [self] there: only a phone open
     * on that same family is found or catches it, nothing goes to the open family (étanchéité).
     */
    fun elsewhere(familyId: String, self: Member, members: List<Member>): PhotoThrow =
        PhotoThrow(ThrowProtocol.familyMark(familyId), self, members, link, prefs, catchingState)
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
    ThrowWelcome(toss)
    landed?.let { caught ->
        val sender = toss.member(caught.fromMemberId)
        if (sender != null) CatchLanding(caught, sender, onClose = { landed = null })
    }
}

/**
 * Écran G: at the first opening after the update, once, for everyone, the sheet « Un tour de magie se
 * cache dans Familia », which tells neither what nor where. « Autoriser »: this phone catches from
 * now on, with no question per photo. « Pas maintenant »: Réglages › Apparence, later.
 */
@Composable
private fun ThrowWelcome(toss: PhotoThrow) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(toss) {
        if (toss.asked) return@LaunchedEffect
        // After the first screen settles, not over the opening itself.
        delay(WELCOME_DELAY_MS)
        if (!toss.asked) open = true
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        toss.turnCatching(result.isNotEmpty() && result.values.all { it })
        open = false
    }
    if (!open) return
    fun later() {
        toss.asked = true
        open = false
    }
    Dialog(
        onDismissRequest = ::later,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().background(Fam.PhotoShade.copy(alpha = 0.45f))) {
            AskSheet(
                title = stringResource(R.string.photo_throw_welcome_title),
                body = stringResource(R.string.photo_throw_welcome_body),
                onAllow = {
                    toss.asked = true
                    if (NearbyPermissions.granted(context)) {
                        toss.turnCatching(true)
                        open = false
                    } else {
                        ask.launch(NearbyPermissions.required().toTypedArray())
                    }
                },
                onNotNow = ::later,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}

private const val WELCOME_DELAY_MS = 2_000L
