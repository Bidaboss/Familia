package fr.familia.app.core.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.collectLatest

/** The field and its button, tied together by [rememberKeepInView]. */
@OptIn(ExperimentalFoundationApi::class)
@Stable
class KeepInView internal constructor() {
    internal val requester = BringIntoViewRequester()
    internal var focused by mutableStateOf(false)
    internal var fieldHeight by mutableIntStateOf(0)

    /** On the field being typed. */
    val field: Modifier = Modifier.onFocusChanged { focused = it.hasFocus }.onSizeChanged { fieldHeight = it.height }

    /** On the button that sends it. */
    val button: Modifier = Modifier.bringIntoViewRequester(requester)
}

/**
 * Keeps the button of a field above the keyboard while one types: a field alone only brings its own
 * cursor into view, and « Publier le commentaire » stayed below (retour d'essai, 31/12). The page goes
 * down to the button when the field is touched, when the keyboard rises and when the text takes a new line.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberKeepInView(): KeepInView {
    val keep = remember { KeepInView() }
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    LaunchedEffect(keep, ime, density) {
        snapshotFlow { Triple(keep.focused, ime.getBottom(density), keep.fieldHeight) }.collectLatest { (focused, keyboard, _) ->
            if (focused && keyboard > 0) keep.requester.bringIntoView()
        }
    }
    return keep
}
