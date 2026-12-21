package fr.familia.app.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.LocalPhotoHaze
import fr.familia.app.core.theme.LocalPhotoTheme
import fr.familia.app.core.theme.PhotoBackdrop
import fr.familia.app.core.theme.PhotoScroll
import fr.familia.app.core.theme.PhotoTitleShadow
import fr.familia.app.core.theme.photoCard
import fr.familia.app.core.theme.themeBackground

/**
 * A page in the language of the Planning v2 (29/11): the photo of the theme behind (the theme's
 * background without a photo theme), the white title with its shadow, « ← » and the actions in
 * cream rounds, then [content] made of [GlassSection]s. [bottomBar]: the button of the page, style D.
 */
@Composable
fun GlassPage(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    /** In place of « ← » (« ✕ » of a selection); null keeps « ← ». */
    navigationIcon: (@Composable () -> Unit)? = null,
    /** An album's grid, the photo viewer, a Voyages sky: the whole width, even on a tablet. */
    fullWidth: Boolean = false,
    content: @Composable (PaddingValues) -> Unit,
) {
    val photo = LocalPhotoTheme.current
    val scroll = remember { PhotoScroll() }
    Box(modifier.fillMaxSize().then(if (photo == null) Modifier.themeBackground() else Modifier)) {
        CompositionLocalProvider(LocalPhotoHaze provides remember { dev.chrisbanes.haze.HazeState() }) {
            if (photo != null) PhotoBackdrop(photo, scroll)
            Scaffold(
                containerColor = Color.Transparent,
                modifier = Modifier.nestedScroll(scroll.connection),
                topBar = {
                    FamiliaTopBar(
                        title = {
                            Text(
                                title,
                                maxLines = topBarTitleMaxLines(),
                                overflow = TextOverflow.Ellipsis,
                                style = if (photo != null) LocalTextStyle.current.copy(shadow = PhotoTitleShadow) else LocalTextStyle.current,
                            )
                        },
                        navigationIcon = navigationIcon ?: { BackButton(onClick = onBack) },
                        actions = actions,
                        contentColor = if (photo != null) Color.White else Color.Unspecified,
                    )
                },
                // On a tablet, the content and the button below hold in the reading column (DESIGN-4).
                bottomBar = { ReadingColumn(enabled = !fullWidth) { bottomBar() } },
                content = { padding -> ReadingColumn(Modifier.fillMaxSize(), enabled = !fullWidth) { content(padding) } },
            )
        }
    }
}

/**
 * The cream glass of the Planning: the frosted card of the photo themes, and without a photo an
 * opaque cream card with a soft shadow (a shadow under a see-through glass would darken it).
 */
@Composable
fun Modifier.creamGlass(radius: Dp = 24.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return if (LocalPhotoTheme.current != null) {
        photoCard(radius)
    } else {
        shadow(4.dp, shape, clip = false).clip(shape).background(GlassColors.Cream)
    }
}

/**
 * A block of a [GlassPage]: its title in capitals (« LA QUESTION »), then [content] on the cream
 * glass. The glass is always light, so what is inside takes the brown ink and light fields, even in
 * a dark theme ([GlassColors.scheme]).
 */
@Composable
fun GlassSection(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
            .fillMaxWidth()
            .creamGlass()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        GlassInk {
            if (title != null) {
                Text(
                    title.uppercase(java.util.Locale.FRANCE),
                    color = GlassColors.Soft,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = FamSize.Note,
                    letterSpacing = 0.6.sp,
                    modifier = Modifier.semantics { heading() },
                )
            }
            content()
        }
    }
}

/** What lies on the cream glass: the brown ink, and the Material parts in light colors. */
@Composable
fun GlassInk(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = GlassColors.scheme(MaterialTheme.colorScheme)) {
        CompositionLocalProvider(LocalContentColor provides GlassColors.Brown, content = content)
    }
}

/**
 * A button on the cream glass: white with a light edge; [strong] with the brown edge of the choice
 * that matters (« 🗓️ Choisir le sam. 19 »), [danger] in red (« Supprimer le sondage »). 56 dp high,
 * and its text wraps in large text.
 */
@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    strong: Boolean = false,
    danger: Boolean = false,
) {
    val ink = if (danger) GlassColors.Danger else GlassColors.Brown
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(if (strong || danger) 2.dp else 1.5.dp, if (strong || danger) ink else GlassColors.Line),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.White,
            contentColor = ink,
            disabledContainerColor = Color.White,
            disabledContentColor = GlassColors.Soft,
        ),
        modifier = modifier.heightIn(min = 56.dp),
    ) {
        // « 🗓️ Choisir le sam. 19 »: the app draws the calendar, never the « July 17 » of an old phone.
        PictoText(text, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Body, textAlign = TextAlign.Center)
    }
}

/** The colors of the glass pages (maquettes Planning v2 et Sondages v2), now named by role in [Fam]. */
object GlassColors {
    val Brown = Fam.Ink
    val Soft = Fam.InkSoft
    val Coral = Color(0xFFE8A98C)
    val Orange = Fam.Accent
    val Cream = Fam.Cream
    val Line = Fam.Line
    val Green = Fam.Success
    val GreenPale = Fam.SuccessPale
    val Warning = Color(0xFF9A4413)
    val Lilac = Fam.Mention
    val LilacLight = Color(0xFFB9A8F0)
    val LilacPale = Color(0xFFECE6FA)
    val PostIt = Color(0xFFFFE98A)
    val Danger = Fam.Danger

    /** [base] with the light colors of the glass: white fields, brown ink, brown when chosen. */
    fun scheme(base: androidx.compose.material3.ColorScheme) = base.copy(
        primary = Brown,
        onPrimary = Color.White,
        primaryContainer = Fam.Sand,
        onPrimaryContainer = Brown,
        secondaryContainer = Fam.Sand,
        onSecondaryContainer = Brown,
        surface = Color.White,
        onSurface = Brown,
        surfaceVariant = Color(0xFFF4EDE3),
        onSurfaceVariant = Soft,
        surfaceContainerHighest = Color(0xFFF4EDE3),
        surfaceContainerHigh = Color(0xFFF7F1E8),
        surfaceContainer = Color(0xFFFAF5EE),
        surfaceContainerLow = Color(0xFFFCF8F2),
        surfaceContainerLowest = Color.White,
        background = Cream,
        onBackground = Brown,
        outline = Fam.Edge,
        outlineVariant = Color(0xFFE3D6C8),
        error = Danger,
        onError = Color.White,
    )
}
