package fr.familia.app.core.ui

import androidx.compose.foundation.border
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.core.theme.specialDark

/**
 * The one look of the button that creates or publishes, on every menu (demande de l'admin du
 * 29/11, spec design/boutons/spec-boutons-creation.md): change it here, never on a screen.
 * The photo themes never change it. The secondary buttons inside a card (« ＋ Ajouter » of « Mes envies »)
 * stay plain [Edge] brown with the same radius, to tell them apart.
 */
object FamiliaFabDefaults {
    /** Style D « verre crème » (choix de l'admin du 29/11, DESIGN-GAZETTE-2): cream glass, brown edge and text. */
    val Container = Color(0xEBFFF8EC)
    val Content = Color(0xFF3A2A1A)
    val Edge = Color(0xFF3A2A1A)
    val EdgeWidth = 2.dp
    val Height = 56.dp
    val Shape = RoundedCornerShape(28.dp)
    val TextSize = 16.sp

    /** From the right edge and from the bottom bar, the same place on every screen. */
    val Margin = 16.dp

    /**
     * Room under the last card of a list, so that the button never hides it: 56 + 2 × 16. In large
     * text the button is a pill whose label may take 2 lines, so the room grows with it (AUDIT-25,
     * PLA-06, GAZ-30): the button itself does not change.
     */
    val ListBottomSpace: Dp
        @Composable get() = listBottomSpace(LocalDensity.current.fontScale)
}

/** [FamiliaFabDefaults.ListBottomSpace] at [fontScale]: 88 dp, then 2 lines of the label + its edges and margins. */
fun listBottomSpace(fontScale: Float): Dp =
    if (fontScale < LARGE_TEXT_SCALE) 88.dp else maxOf(88.dp, (2 * 22 * fontScale + 64).dp)

/**
 * The main button of a screen that creates or publishes: « ＋ Publier », « ＋ Nouveau voyage »…
 * One per screen, at the bottom right. [expanded] false folds it into a round « ＋ » of 56 dp
 * (see [rememberFabScroll]); at a large font size it stays a pill, its label on 2 lines at most.
 */
@Composable
fun FamiliaFab(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    expanded: Boolean = true,
) {
    val largeFont = isLargeText()
    ExtendedFloatingActionButton(
        onClick = onClick,
        expanded = expanded || largeFont,
        icon = { Text("＋", fontSize = FamiliaFabDefaults.TextSize, fontWeight = FontWeight.ExtraBold) },
        text = {
            Text(
                label,
                fontSize = FamiliaFabDefaults.TextSize,
                // Nunito 800, as on the mock-up (design/boutons/boutons-styles.png, D).
                fontWeight = FontWeight.ExtraBold,
                maxLines = 2,
                textAlign = TextAlign.Start,
            )
        },
        shape = FamiliaFabDefaults.Shape,
        containerColor = FamiliaFabDefaults.Container,
        contentColor = FamiliaFabDefaults.Content,
        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 8.dp, pressedElevation = 4.dp),
        // A marked shadow keeps it seen on a light background; the text of an extended button is
        // hidden from TalkBack (Material 3): the button says it.
        modifier = modifier
            // Thèmes spéciaux: the edge takes the dark of the theme, the button stays the same.
            .border(FamiliaFabDefaults.EdgeWidth, specialDark(FamiliaFabDefaults.Edge), FamiliaFabDefaults.Shape)
            .semantics { contentDescription = label },
    )
}

/**
 * Folds [FamiliaFab] while the content scrolls down, unfolds it when it scrolls back up. Put
 * [connection] on any parent of the list with `Modifier.nestedScroll`, and pass [expanded].
 */
@Stable
class FabScroll {
    var expanded by mutableStateOf(true)
        private set

    val connection: NestedScrollConnection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            // A finger going up (y < 0) scrolls the content down.
            if (available.y < -1f) expanded = false else if (available.y > 1f) expanded = true
            return Offset.Zero
        }
    }
}

@Composable
fun rememberFabScroll(): FabScroll = remember { FabScroll() }

/**
 * The main button at the bottom of every form (« Envoyer le sondage », « Enregistrer », « Ajouter
 * l'envie »…): the same style D as [FamiliaFab], across the width (DESIGN-GAZETTE-4, l'admin 29/11,
 * maquette design/sondages/boutons-envoi.png, option A). [busy] shows a wheel while it sends.
 */
@Composable
fun FormSubmitButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    /** The edge of the button: the one of [FamiliaFab]; the navy of the trips in their forms (AUDIT-12). */
    edge: Color = FamiliaFabDefaults.Edge,
    /** The text of the button, the navy of the trips with [edge] in their forms (AUDIT-12). */
    ink: Color = FamiliaFabDefaults.Content,
) {
    val on = enabled && !busy
    Button(
        onClick = onClick,
        enabled = on,
        shape = FamiliaFabDefaults.Shape,
        colors = ButtonDefaults.buttonColors(
            containerColor = FamiliaFabDefaults.Container,
            contentColor = ink,
            disabledContainerColor = FamiliaFabDefaults.Container.copy(alpha = 0.6f),
            disabledContentColor = ink.copy(alpha = 0.45f),
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp, pressedElevation = 3.dp, disabledElevation = 0.dp),
        border = BorderStroke(FamiliaFabDefaults.EdgeWidth, edge.copy(alpha = if (on || busy) 1f else 0.35f)),
        modifier = modifier.fillMaxWidth().heightIn(min = FamiliaFabDefaults.Height),
    ) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(24.dp), color = ink, strokeWidth = 2.dp)
        } else {
            Text(text, fontSize = FamiliaFabDefaults.TextSize, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
        }
    }
}
