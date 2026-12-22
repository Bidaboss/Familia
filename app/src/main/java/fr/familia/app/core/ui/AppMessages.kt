package fr.familia.app.core.ui

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * The short messages of the app, in place of an Android Toast (audit design du 11/12): the message
 * area of FamiliaApp, or the one of the full-screen window on top ([WithMessages]), so a message
 * asked from the story or the photo viewer shows over it and not behind. Callable from outside
 * composition too (sharing, the calendar, « Voir comme »). Does nothing in previews and screenshots.
 */
object AppMessages {
    private class Host(val state: SnackbarHostState, val scope: CoroutineScope)

    /** The message areas on screen, the last one on top. */
    private val hosts = mutableListOf<Host>()

    /** Shows [message] in the message area on top, for [CONFIRMATION_MILLIS]. */
    fun say(message: String) {
        val host = synchronized(hosts) { hosts.lastOrNull() } ?: return
        host.scope.launch { host.state.showConfirmation(message) }
    }

    /**
     * Shows [message] with a button [action] (« Annuler », AUDIT-24) for [UNDO_MILLIS]: [onAction]
     * runs if it is touched in time. A newer message replaces it, without running [onAction].
     */
    fun say(message: String, action: String, onAction: () -> Unit) {
        val host = synchronized(hosts) { hosts.lastOrNull() } ?: return
        host.scope.launch {
            host.state.currentSnackbarData?.dismiss()
            val result = withTimeoutOrNull(UNDO_MILLIS) {
                host.state.showSnackbar(message, actionLabel = action, duration = SnackbarDuration.Indefinite)
            }
            if (result == SnackbarResult.ActionPerformed) onAction()
        }
    }

    /** True once a message area is on screen (a message asked before would be lost). */
    val ready: Boolean get() = synchronized(hosts) { hosts.isNotEmpty() }

    /** Same, with a text of the app. */
    fun say(context: Context, @StringRes message: Int) = say(context.getString(message))

    /** Makes [state] the message area on top while it is on screen. */
    @Composable
    fun Register(state: SnackbarHostState) {
        val scope = rememberCoroutineScope()
        DisposableEffect(state, scope) {
            val host = Host(state, scope)
            synchronized(hosts) { hosts += host }
            onDispose { synchronized(hosts) { hosts -= host } }
        }
    }
}

/**
 * The inside of a full-screen window (Dialog) with its own message area at the bottom: what it says
 * through [LocalSay], [LocalSnackbarHost] or [AppMessages] shows over the window.
 */
@Composable
fun WithMessages(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val state = remember { SnackbarHostState() }
    AppMessages.Register(state)
    CompositionLocalProvider(LocalSnackbarHost provides state, LocalSay provides { AppMessages.say(it) }) {
        Box(modifier.fillMaxSize()) {
            content()
            SnackbarHost(state, Modifier.align(Alignment.BottomCenter).navigationBarsPadding())
        }
    }
}
