package fr.familia.app.feature.home

import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.Image
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import android.os.SystemClock
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.remember
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import fr.familia.app.feature.secrets.LocalSecretStage
import fr.familia.app.feature.secrets.SecretShow
import fr.familia.app.feature.secrets.TapCounter
import fr.familia.app.core.ui.elidedStringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.LocalPhotoInk
import fr.familia.app.core.theme.LocalSpecialLook
import fr.familia.app.core.theme.PhotoTitleShadow
import fr.familia.app.core.theme.photoCard
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.feature.families.FamilySwitch
import fr.familia.app.feature.families.familyColor
import java.time.LocalDate
import java.util.Locale

/** The cream of the date under the greeting (A1: rgb(255,243,226)). */
internal val DateCream = Color(0xFFFFF3E2)

/**
 * The top of the Accueil on its photo (récit 113, règle 2, fiche A1 §1.1): the olive tree of the app
 * in its red ring, « Bonjour Camille 👋 » and the date in white, then [avatar], which opens the
 * settings (no « + » with the gazette, brief §3: « ＋ Publier » floats at the bottom) (the « ? » is there now, règle 8). It scrolls with the Accueil.
 */
@Composable
fun PhotoHomeHeader(
    firstName: String,
    today: LocalDate,
    avatar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    /** With the gazette: the banner « Ma journée » under the greeting (piste B, prototype v225). */
    summary: (@Composable () -> Unit)? = null,
    /** Plusieurs familles (récit 145): the tree opens the other family; null for one family. */
    familySwitch: FamilySwitch? = null,
) {
    if (summary != null) {
        // The avatar at the top right, as high as on the other screens of the app (retour du 26/11),
        // « Bonjour » and the date under it, then the banner across the whole width.
        Column(modifier.fillMaxWidth()) {
            Box(Modifier.fillMaxWidth().greetingShade(top = 48.dp)) {
                Box(Modifier.align(Alignment.TopEnd).padding(top = 8.dp)) { avatar() }
                GreetingRow(firstName, today, familySwitch, Modifier.padding(top = 48.dp, end = 56.dp))
            }
            summary()
        }
        return
    }
    Row(
        modifier.fillMaxWidth().greetingShade(top = 18.dp).padding(top = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GreetingRowContent(firstName, today, familySwitch)
        avatar()
    }
}

/**
 * A soft dark band behind the greeting and the date (ACC-101, AUDIT-36): on a pale sky the cream date
 * was at 2:1. It follows the height of the text ([top]: where it starts), fades above and under it, and
 * stops short of the status bar, whose icons are dark. None on the paper of Manga (ink text).
 */
@Composable
private fun Modifier.greetingShade(top: Dp): Modifier {
    if (LocalPhotoInk.current != null) return this
    return drawBehind {
        val fade = 18.dp.toPx()
        val from = top.toPx() - fade
        val height = size.height + fade - from
        val brush = Brush.verticalGradient(
            0f to Color.Transparent,
            fade / height to GREETING_SHADE,
            1f - fade / height to GREETING_SHADE,
            1f to Color.Transparent,
            startY = from,
            endY = from + height,
        )
        // Across the screen, over the margins of the page.
        val beside = 48.dp.toPx()
        drawRect(brush, Offset(-beside, from), Size(size.width + 2 * beside, height))
    }
}

/** On a white photo, the cream date keeps 4.5:1 on it (ShadeContrastTest). */
internal val GREETING_SHADE = Fam.PhotoShade.copy(alpha = 0.57f)

/** The olive tree, « Bonjour Camille 👋 » and the date. */
@Composable
private fun GreetingRow(firstName: String, today: LocalDate, familySwitch: FamilySwitch?, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GreetingRowContent(firstName, today, familySwitch)
    }
}

@Composable
private fun RowScope.GreetingRowContent(firstName: String, today: LocalDate, familySwitch: FamilySwitch?) {
    if (familySwitch == null) HomeLogo() else FamilyTreeSwitch(familySwitch)
    Column(Modifier.weight(1f)) {
        Greeting(firstName)
        // « Famille Martin » under « Bonjour » (DESIGN-1 B), only for a member of several families. A plain line:
        // the tree on the left, 56 dp, is the one button that switches family (AUDIT-25, ACC-14).
        // Manga: in ink on its paper, without the shadow (LocalPhotoInk).
        val ink = LocalPhotoInk.current
        val shadow = if (ink == null) PhotoTitleShadow else null
        familySwitch?.let { switch ->
            Text(
                switch.current.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = FamSize.Note, shadow = shadow),
                fontWeight = FontWeight.ExtraBold,
                color = ink ?: Color.White,
            )
        }
        Text(
            frenchDate(today, "EEEE d MMMM").replaceFirstChar { it.titlecase(Locale.FRANCE) },
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = FamSize.Note, shadow = shadow),
            fontWeight = FontWeight.Bold,
            color = ink ?: DateCream,
        )
    }
}

/** The olive tree of the app in its red ring. */
@Composable
private fun HomeLogo() {
    Box(Modifier.size(48.dp).clip(CircleShape).background(colorResource(R.color.ic_launcher_background))) {
        // The foreground is drawn on the 108 grid: its middle 72 is what the launcher shows.
        Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.requiredSize(72.dp).align(Alignment.Center))
    }
}

/**
 * Plusieurs familles (DESIGN-1 B): the tree in a ring of the color of the family open, with a dot of
 * the color of the next one hung on it; a touch opens the next family at once (no sheet, l'admin
 * 06/12 0 h 29).
 */
@Composable
private fun FamilyTreeSwitch(switch: FamilySwitch) {
    val label = elidedStringResource(R.string.families_switch, switch.next.name)
    Box(
        Modifier
            .size(56.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = switch.onSwitch)
            .semantics { contentDescription = label },
    ) {
        Box(Modifier.size(52.dp).align(Alignment.Center).border(3.dp, familyColor(switch.current.colorIndex), CircleShape).padding(2.dp)) {
            HomeLogo()
        }
        Box(
            Modifier
                .size(18.dp)
                .align(Alignment.BottomEnd)
                .clip(CircleShape)
                .background(familyColor(switch.next.colorIndex))
                .border(2.dp, Color.White, CircleShape),
        )
    }
}

/** « Bonjour Camille 👋 », white on the photo, or the greeting of a special theme. */
@Composable
private fun Greeting(firstName: String) {
    // Thèmes spéciaux: their own words (« Ohé, Camille ») in their title font, the same size and place.
    val special = LocalSpecialLook.current
    val ink = LocalPhotoInk.current
    val style = MaterialTheme.typography.titleLarge.copy(fontSize = FamSize.Heading, lineHeight = 26.sp, shadow = if (ink == null) PhotoTitleShadow else null)
    // Secret (récit 159 ter, DEV-1 du 21/12): 5 touches in a row on « Bonjour Camille 👋 » make the
    // leaves fall from the 👋, then everything blooms. Nothing shows it can be touched.
    val stage = LocalSecretStage.current
    val taps = remember { TapCounter() }
    val nudge = with(LocalDensity.current) { 14.dp.toPx() }
    val secretTouch = if (stage == null) {
        Modifier
    } else {
        Modifier
            .onGloballyPositioned { stage.bloomFrom = it.boundsInRoot().let { box -> Offset(box.right - nudge, box.center.y) } }
            .pointerInput(stage) {
                detectTapGestures {
                    val now = SystemClock.uptimeMillis()
                    if (taps.onTap(now)) stage.play(SecretShow.Bloom(now.toInt()))
                }
            }
    }
    Text(
        stringResource(special?.greeting ?: R.string.home_photo_greeting, firstName),
        style = if (special == null) style else style.copy(fontFamily = special.titleFont, fontWeight = special.titleWeight),
        color = ink ?: Color.White,
        modifier = Modifier.semantics { heading() }.then(secretTouch),
    )
}

/** The brown of the texts on the cream of the photo cards (A1: rgb(90,58,46)). */
internal val PhotoBrown = Fam.Ink

/**
 * The same pill switch (.seg) for another screen, such as the two tabs of a surprise (fiche C4):
 * [labels], an [accent] count pill on each one above 0, [chosen] drawn [dark].
 */
@Composable
fun PhotoSegmentedSwitch(
    labels: List<String>,
    counts: List<Int>,
    chosen: Int,
    accent: Color,
    dark: Color,
    onChoose: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxWidth().heightIn(min = 56.dp)) {
        Box(Modifier.matchParentSize().padding(vertical = 1.dp).photoCard(24.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .selectableGroup()
                .padding(horizontal = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            labels.forEachIndexed { index, label ->
                Segment(label, chosen = index == chosen, dark = dark, onClick = { onChoose(index) }, modifier = Modifier.weight(1f)) {
                    val count = counts.getOrElse(index) { 0 }
                    if (count > 0) {
                        Box(
                            Modifier
                                .padding(start = 8.dp)
                                .clip(CircleShape)
                                .background(accent)
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(count.toString(), color = Color.White, fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Segment(
    text: String,
    chosen: Boolean,
    dark: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: @Composable () -> Unit = {},
) {
    // 56 dp to touch, the pill of the chosen one drawn 44 dp high in it.
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 56.dp)
            .selectable(selected = chosen, role = Role.Tab, onClick = onClick),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(FamRadius.Circle)
                .background(if (chosen) dark else Color.Transparent)
                .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, color = if (chosen) Color.White else PhotoBrown, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold)
            badge()
        }
    }
}
