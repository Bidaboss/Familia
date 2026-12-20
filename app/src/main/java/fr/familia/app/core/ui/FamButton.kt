package fr.familia.app.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize

/** The three looks of [FamButton] (audit design du 11/12, AUDIT-11). */
enum class FamButtonKind {
    /** The one filled button of a screen: « Enregistrer », « Publier ». */
    Primary,

    /** Outlined, white: « Annuler », « Ajouter une étape ». */
    Secondary,

    /** Outlined in red: « Supprimer ». */
    Danger,
}

/**
 * Where the button sits: everywhere [Fam.Accent], in Voyages the navy of the trips. One filled look in
 * the family (DEV-1, 20/12): « Publier » and the « send » of a sheet keep their brown, the rest terracotta.
 */
enum class FamButtonTone(internal val strong: Color) {
    Family(Fam.Accent),
    Trip(Fam.TripNavy),
}

/**
 * The common button of Familia, in place of the buttons written screen by screen: 56 dp high at
 * least, round ends ([FamRadius.Circle]), the colors of [Fam], its text wraps in large text. Off, its
 * text stays at 4.5:1 ([Fam.InkSoft] on [Fam.Sand]).
 */
@Composable
fun FamButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: FamButtonKind = FamButtonKind.Primary,
    tone: FamButtonTone = FamButtonTone.Family,
    enabled: Boolean = true,
    /** An emoji or a sign before the words (« ＋ », « 🗑 »), silent for TalkBack. */
    leading: String? = null,
    /** A drawn picto before the words (the quill of « Écrire la suite »), as large as the text, silent. */
    icon: ImageVector? = null,
) {
    val label: @Composable () -> Unit = {
        if (icon != null) {
            val side = with(LocalDensity.current) { 20.sp.toDp() }
            Icon(icon, contentDescription = null, modifier = Modifier.size(side))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            if (leading != null) "$leading  $text" else text,
            fontWeight = FontWeight.ExtraBold,
            fontSize = FamSize.Body,
            textAlign = TextAlign.Center,
        )
    }
    val shape = FamRadius.Circle
    val sized = modifier.heightIn(min = 56.dp)
    if (kind == FamButtonKind.Primary) {
        Button(
            onClick = onClick,
            enabled = enabled,
            shape = shape,
            colors = ButtonDefaults.buttonColors(
                containerColor = tone.strong,
                contentColor = Color.White,
                disabledContainerColor = Fam.Sand,
                disabledContentColor = Fam.InkSoft,
            ),
            modifier = sized,
        ) { label() }
    } else {
        val ink = if (kind == FamButtonKind.Danger) Fam.Danger else if (tone == FamButtonTone.Family) Fam.Ink else tone.strong
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            shape = shape,
            border = when {
                kind == FamButtonKind.Danger -> BorderStroke(2.dp, ink)
                else -> BorderStroke(1.5.dp, Fam.Filet)
            },
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = Fam.Surface,
                contentColor = ink,
                disabledContainerColor = Fam.Surface,
                disabledContentColor = Fam.InkSoft,
            ),
            modifier = sized,
        ) { label() }
    }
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
            disabledContainerColor = Fam.Sand,
            disabledContentColor = Fam.InkSoft,
        ),
        modifier = modifier.sizeIn(minWidth = 56.dp, minHeight = 56.dp).size(56.dp).semantics { contentDescription = description },
        content = content,
    )
}
