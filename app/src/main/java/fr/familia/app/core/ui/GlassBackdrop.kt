package fr.familia.app.core.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import fr.familia.app.core.theme.LocalPhotoHaze
import fr.familia.app.core.theme.LocalPhotoTheme
import fr.familia.app.core.theme.PhotoBackdrop
import fr.familia.app.core.theme.PhotoScroll
import fr.familia.app.core.theme.themeBackground

/**
 * The background of a [GlassPage] without its top bar, for the screens that have no « ← »
 * (Connexion, Premiers pas): the photo of the theme behind, or the theme's background without a
 * photo theme, and the blur of the glass cards set up for [content].
 */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val photo = LocalPhotoTheme.current
    val scroll = remember { PhotoScroll() }
    Box(modifier.fillMaxSize().then(if (photo == null) Modifier.themeBackground() else Modifier)) {
        CompositionLocalProvider(LocalPhotoHaze provides remember { dev.chrisbanes.haze.HazeState() }) {
            if (photo != null) PhotoBackdrop(photo, scroll)
            content()
        }
    }
}
