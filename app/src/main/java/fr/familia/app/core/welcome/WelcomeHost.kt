package fr.familia.app.core.welcome

import fr.familia.app.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** What the first opening knows before the welcome: the family. */
internal sealed interface WelcomeChoice {
    data object Waiting : WelcomeChoice
    data object Skip : WelcomeChoice
    data class Play(val family: Family) : WelcomeChoice
}

/** How long the first opening waits for the family before going on without the welcome. */
internal const val WELCOME_WAIT_MILLIS = 2_500L

/**
 * The welcome, once the family is read. It waits
 * at most [WELCOME_WAIT_MILLIS] for the family: offline or slow, the app goes on and
 * the welcome stays for the next opening. [onPlayed] is called as soon as it starts, so that a phone
 * stopped halfway never plays it again by itself; [onDone] once it is over or skipped.
 */
@Composable
fun WelcomeHost(
    family: Flow<Family>?,
    me: Member,
    onPlayed: () -> Unit,
    onDone: () -> Unit,
    photos: Map<String, ImageBitmap> = emptyMap(),
) {
    val done by rememberUpdatedState(onDone)
    val played by rememberUpdatedState(onPlayed)
    var choice by remember(family) { mutableStateOf<WelcomeChoice>(WelcomeChoice.Waiting) }
    LaunchedEffect(family) {
        choice = if (family == null) WelcomeChoice.Skip else chooseWelcome(family, me)
    }
    when (val shown = choice) {
        // A touch goes straight on even while the family is still read (l'admin, 18/11).
        WelcomeChoice.Waiting -> Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = stringResource(R.string.welcome_animation_skip)) { done() },
        )
        WelcomeChoice.Skip -> LaunchedEffect(Unit) { done() }
        is WelcomeChoice.Play -> {
            LaunchedEffect(Unit) { played() }
            WelcomeAnimation(shown.family, me, photos) { done() }
        }
    }
}

/** Play when the family comes in time and I am in it; else skip. */
internal suspend fun chooseWelcome(family: Flow<Family>, me: Member, waitMillis: Long = WELCOME_WAIT_MILLIS): WelcomeChoice {
    val known = try {
        withTimeoutOrNull(waitMillis) { family.first() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    } ?: return WelcomeChoice.Skip
    val mine = known.members.firstOrNull { it.id == me.id }
    return if (mine == null) WelcomeChoice.Skip else WelcomeChoice.Play(known)
}
