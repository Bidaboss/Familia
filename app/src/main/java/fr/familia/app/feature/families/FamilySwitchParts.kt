package fr.familia.app.feature.families

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.isVeryLargeText
import kotlinx.coroutines.delay

/** How long « Famille Martin est ouverte · Revenir » stays; longer when TalkBack is on. */
private const val OPENED_MILLIS = 3_000L

/**
 * The tree of the Accueil for a member of several families (AUDIT-39, FAM-28): [tree] in a ring of the
 * color of the family open, and hung on it a round of the color of the next one with two arrows, so
 * that the tree is seen to change something. The whole tree is the button.
 */
@Composable
internal fun FamilyTreeSwitch(switch: FamilySwitch, onTouched: () -> Unit, modifier: Modifier = Modifier, tree: @Composable () -> Unit) {
    val label = elidedStringResource(R.string.families_switch, switch.next.name)
    Box(
        modifier
            .size(60.dp)
            .clickable(remember { MutableInteractionSource() }, ripple(bounded = false, radius = 32.dp), role = Role.Button) {
                onTouched()
                switch.onOpen(switch.next.id)
            }
            .semantics { contentDescription = label },
    ) {
        Box(Modifier.size(52.dp).border(3.dp, familyColor(switch.current.colorIndex), CircleShape).padding(2.dp)) { tree() }
        Box(
            Modifier
                .size(28.dp)
                .align(Alignment.BottomEnd)
                .clip(CircleShape)
                .background(familyColor(switch.next.colorIndex))
                .border(2.dp, Fam.Surface, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Outlined.SwapHoriz, contentDescription = null, tint = Fam.Surface, modifier = Modifier.size(19.dp)) }
    }
}

/** A small arrow that points up at the tree. */
private val Beak = GenericShape { size, _ ->
    moveTo(0f, size.height)
    lineTo(size.width / 2, 0f)
    lineTo(size.width, size.height)
    close()
}

/** « Tu as deux familles »: under the tree, once per phone and per member. [count] families in all. */
@Composable
internal fun FamilyHintBubble(count: Int, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        Box(Modifier.padding(start = 18.dp).size(width = 22.dp, height = 11.dp).background(Fam.Cream, Beak))
        Surface(
            shape = FamRadius.CardShape,
            color = Fam.Cream,
            contentColor = Fam.Ink,
            border = BorderStroke(1.dp, Fam.AnswerEdge),
            shadowElevation = 8.dp,
        ) {
            Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp)) {
                Text(if (count == 2) stringResource(R.string.families_hint_two_title) else stringResource(R.string.families_hint_title, count), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(stringResource(if (count == 2) R.string.families_hint_two else R.string.families_hint_more), style = MaterialTheme.typography.bodyLarge)
                FamTextButton(stringResource(R.string.families_hint_ok), onClick = onDismiss)
            }
        }
    }
}

/**
 * « Famille Martin est ouverte · Revenir » after the restart, above « ＋ Publier » (AUDIT-39): the touch
 * on the tree is said, and undone with one touch. Said by TalkBack; it leaves by itself, or for good
 * as soon as the Accueil is left. [onHome] false: nothing is drawn, but the caller keeps it in place,
 * so that it is remembered as told; taken away and put back, it would say it again at each return.
 */
@Composable
fun FamilyOpenedMessage(switch: FamilySwitch, modifier: Modifier = Modifier, onHome: Boolean = true) {
    val left = switch.left ?: return
    var shown by rememberSaveable(left.id) { mutableStateOf(true) }
    var seen by rememberSaveable(left.id) { mutableStateOf(false) }
    if (!shown) return
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(left.id, onHome) {
        if (!onHome) {
            if (seen) shown = false
            return@LaunchedEffect
        }
        seen = true
        delay(accessibility?.calculateRecommendedTimeoutMillis(OPENED_MILLIS, containsIcons = false, containsText = true, containsControls = true) ?: OPENED_MILLIS)
        shown = false
    }
    if (!onHome || !shown) return
    val back = @Composable {
        FamTextButton(stringResource(R.string.families_back), onClick = {
            shown = false
            switch.onOpen(left.id)
        })
    }
    val words = @Composable { m: Modifier ->
        Row(m.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(14.dp).clip(CircleShape).background(familyColor(switch.current.colorIndex)))
            Text(
                openedLine(switch.current.name),
                fontSize = FamSize.Body,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
    Surface(
        shape = FamRadius.CardShape,
        color = Fam.Cream,
        contentColor = Fam.Ink,
        border = BorderStroke(1.dp, Fam.AnswerEdge),
        shadowElevation = 8.dp,
        modifier = modifier.widthIn(max = 560.dp).fillMaxWidth(),
    ) {
        if (isVeryLargeText()) {
            Column(Modifier.padding(start = 16.dp, end = 8.dp, top = 10.dp)) {
                words(Modifier.fillMaxWidth())
                Box(Modifier.align(Alignment.End)) { back() }
            }
        } else {
            Row(
                Modifier.heightIn(min = 56.dp).padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                words(Modifier.weight(1f))
                back()
            }
        }
    }
}

/** « Famille Martin est ouverte », or « L'autre famille est ouverte » while it has no name. */
@Composable
private fun openedLine(name: String): String =
    if (name.isBlank()) stringResource(R.string.families_opened_unnamed) else stringResource(R.string.families_opened, name)
