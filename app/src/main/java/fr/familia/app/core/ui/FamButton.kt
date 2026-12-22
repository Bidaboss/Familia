package fr.familia.app.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize

/** The three looks of [FamButton] (AUDIT-11, planche AUDIT-32); the fourth, a link, is [FamTextButton]. */
enum class FamButtonKind {
    /** The one filled button of a card or a screen: « Enregistrer », « Publier ». */
    Primary,

    /** Outlined, white: « Annuler », « Ajouter une étape ». */
    Secondary,

    /** Outlined in red: « Supprimer ». Always opens a question first. */
    Danger,
}

/**
 * Where the button sits: terracotta everywhere, « Publier » and the bottom of the forms included
 * (DESIGN-1, 22/12), and the navy of the trips in Voyages.
 */
enum class FamButtonTone(internal val strong: Color, internal val edge: Color, internal val ink: Color) {
    Family(Fam.Accent, Fam.AnswerEdge, Fam.Ink),
    Trip(Fam.TripNavy, Fam.TripBlue, Fam.TripNavy),
}

/** The tone of the buttons and windows below: the pages of Voyages give [FamButtonTone.Trip] once. */
val LocalFamTone = staticCompositionLocalOf { FamButtonTone.Family }

/**
 * The common button of Familia, in place of the buttons written screen by screen: 56 dp high at
 * least, corners of 28 dp, no shadow, the colors of [Fam], its text wraps in large text. Off, its text
 * stays at 4.5:1. [busy]: same colors, a wheel of the size of the text before the words, no second touch.
 */
@Composable
fun FamButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: FamButtonKind = FamButtonKind.Primary,
    tone: FamButtonTone = LocalFamTone.current,
    enabled: Boolean = true,
    busy: Boolean = false,
    /** An emoji or a sign before the words (« ＋ », « 🗑 »). */
    leading: String? = null,
    /** A drawn picto before the words (the quill of « Écrire la suite »), as large as the text, silent. */
    icon: ImageVector? = null,
    /** Primary only: looks off but can be touched, for a form that says what is missing. */
    pale: Boolean = false,
) {
    val sized = modifier.heightIn(min = 56.dp).busyState(busy)
    if (kind == FamButtonKind.Primary) {
        Button(
            onClick = onClick,
            enabled = enabled && !busy,
            shape = FamRadius.ButtonShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (pale) Fam.Sand else tone.strong,
                contentColor = if (pale) Fam.InkSoft else Color.White,
                disabledContainerColor = if (busy) tone.strong else Fam.Sand,
                disabledContentColor = if (busy) Color.White else Fam.InkSoft,
            ),
            modifier = sized,
        ) { FamButtonLabel(text, busy, leading, icon) }
    } else {
        val danger = kind == FamButtonKind.Danger
        val ink = if (danger) Fam.Danger else tone.ink
        OutlinedButton(
            onClick = onClick,
            enabled = enabled && !busy,
            shape = FamRadius.ButtonShape,
            border = when {
                !enabled && !busy -> BorderStroke(if (danger) 2.dp else 1.5.dp, Fam.Filet)
                danger -> BorderStroke(2.dp, Fam.Danger)
                else -> BorderStroke(1.5.dp, tone.edge)
            },
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Fam.Surface,
                contentColor = ink,
                disabledContainerColor = if (busy) Fam.Surface else Color.Transparent,
                disabledContentColor = if (busy) ink else Fam.InkSoft,
            ),
            modifier = sized,
        ) { FamButtonLabel(text, busy, leading, icon) }
    }
}

/**
 * The link of Familia (AUDIT-32), for what reads or opens something without changing it (« En savoir
 * plus ») and the « Annuler » of a window: no edge, terracotta words (navy in Voyages), 56 dp high.
 * [danger]: red words. [opens]: a « › » after the words, silent, when it leads to another screen.
 */
@Composable
fun FamTextButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: FamButtonTone = LocalFamTone.current,
    enabled: Boolean = true,
    busy: Boolean = false,
    danger: Boolean = false,
    leading: String? = null,
    icon: ImageVector? = null,
    opens: Boolean = false,
) {
    // The pages of the family follow the theme: on its dark ground (kept for tests and previews), its own light accent.
    val onDark = tone == FamButtonTone.Family && MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val ink = when {
        danger -> Fam.Danger
        onDark -> MaterialTheme.colorScheme.primary
        else -> tone.strong
    }
    TextButton(
        onClick = onClick,
        enabled = enabled && !busy,
        // Not a pill: on 2 lines at 200 %, it cut the first letter of the 2nd line (AUDIT-25, REG-01).
        shape = FamRadius.SmallShape,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = ink, disabledContentColor = if (busy) ink else Fam.InkSoft),
        modifier = modifier.heightIn(min = 56.dp).busyState(busy),
    ) {
        // On 2 lines, the words stay beside their picto.
        FamButtonLabel(text, busy, leading, icon, textAlign = if (icon != null) TextAlign.Start else TextAlign.Center)
        if (opens) Text(" ›", fontWeight = FontWeight.SemiBold, fontSize = FamSize.Body, modifier = Modifier.clearAndSetSemantics { })
    }
}

/** The words of a button after their picto or, while it works, the wheel: SemiBold at most, the last real weight of Fredoka is 700. */
@Composable
private fun RowScope.FamButtonLabel(text: String, busy: Boolean, leading: String?, icon: ImageVector?, textAlign: TextAlign = TextAlign.Center) {
    val side = with(LocalDensity.current) { 20.sp.toDp() }
    if (busy) {
        CircularProgressIndicator(Modifier.size(side).clearAndSetSemantics { }, color = LocalContentColor.current, strokeWidth = 2.dp)
        Spacer(Modifier.width(8.dp))
    } else if (icon != null) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(side)) // The words say it.
        Spacer(Modifier.width(8.dp))
    }
    PictoText(
        if (leading != null) "$leading  $text" else text,
        fontWeight = FontWeight.SemiBold,
        fontSize = FamSize.Body,
        textAlign = textAlign,
        // TalkBack says the words, not the name of the sign before them (CAD-46).
        modifier = Modifier.weight(1f, fill = false).then(if (leading != null) Modifier.semantics { contentDescription = text } else Modifier),
    )
}

/** TalkBack says « en cours » while the button works. */
@Composable
private fun Modifier.busyState(busy: Boolean): Modifier {
    val word = stringResource(R.string.button_busy)
    return if (busy) semantics { stateDescription = word } else this
}

/**
 * The round button of an icon or an emoji (back, close, play): 56 dp, white with [Fam.Ink], or
 * [strong] in the tone's color. [description] is what TalkBack says.
 */
@Composable
fun FamRoundButton(
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: FamButtonTone = FamButtonTone.Family,
    strong: Boolean = false,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    FilledIconButton(
        onClick = onClick,
        enabled = enabled,
        shape = FamRadius.Circle,
        colors = IconButtonDefaults.filledIconButtonColors(
            containerColor = if (strong) tone.strong else Fam.Surface,
            contentColor = if (strong) Color.White else Fam.Ink,
            // White like the others, its drawing faded: darker, it looked pressed (FAM-111).
            disabledContainerColor = Fam.Surface,
            disabledContentColor = Fam.InkSoft.copy(alpha = 0.45f),
        ),
        modifier = modifier.sizeIn(minWidth = 56.dp, minHeight = 56.dp).size(56.dp).semantics { contentDescription = description },
        content = content,
    )
}
