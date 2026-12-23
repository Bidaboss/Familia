package fr.familia.app.feature.home

import android.os.SystemClock
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import fr.familia.app.R
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.LocalPhotoInk
import fr.familia.app.core.theme.LocalSpecialLook
import fr.familia.app.core.theme.PhotoTitleShadow
import fr.familia.app.core.theme.photoCard
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.core.ui.isLargeText
import fr.familia.app.feature.families.FamilyHintBubble
import fr.familia.app.feature.families.FamilySwitch
import fr.familia.app.feature.families.FamilyTreeSwitch
import fr.familia.app.feature.secrets.LocalSecretStage
import fr.familia.app.feature.secrets.SecretShow
import fr.familia.app.feature.secrets.SecretSongRules
import fr.familia.app.feature.secrets.TapCounter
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
        // Several families, in large text: « Bonjour » starts under the avatar and keeps the whole width (FAM-28).
        val under = familySwitch != null && isLargeText()
        val top = if (under) 60.dp else 48.dp
        // The bubble of the first time lies over what follows.
        // The shade is drawn by the column, so under the banner: its long fade does not darken the card.
        var bottom by remember { mutableIntStateOf(0) }
        Column(modifier.fillMaxWidth().zIndex(1f).greetingShade(top) { bottom.toFloat() }) {
            Box(Modifier.fillMaxWidth().zIndex(1f).onSizeChanged { bottom = it.height }) {
                Box(Modifier.align(Alignment.TopEnd).padding(top = 8.dp)) { avatar() }
                GreetingRow(firstName, today, familySwitch, Modifier.padding(top = top, end = if (under) 0.dp else 56.dp))
            }
            summary()
        }
        return
    }
    Row(
        modifier.fillMaxWidth().greetingShade(top = 18.dp) { size.height }.padding(top = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        GreetingRowContent(firstName, today, familySwitch)
        avatar()
    }
}

/**
 * A soft dark band behind the greeting and the date (ACC-101, AUDIT-36): on a pale sky the cream date
 * was at 2:1. It follows the height of the text ([top]: where it starts, [bottom]: where it ends), whole
 * behind it, then fades slowly above and under it, without an edge: a short fade cut the photo like a
 * ribbon. It stops short of the status bar, whose icons are dark. None on the paper of Manga (ink text).
 */
@Composable
private fun Modifier.greetingShade(top: Dp, bottom: DrawScope.() -> Float): Modifier {
    if (LocalPhotoInk.current != null) return this
    return drawBehind {
        val above = minOf(top, SHADE_FADE).toPx()
        val under = SHADE_FADE.toPx()
        val from = top.toPx() - above
        val height = bottom() + under - from
        val brush = Brush.verticalGradient(
            *SHADE_EASE.map { (at, part) -> at * above / height to GREETING_SHADE.copy(alpha = GREETING_SHADE.alpha * part) }.toTypedArray(),
            *SHADE_EASE.reversed().map { (at, part) -> 1f - at * under / height to GREETING_SHADE.copy(alpha = GREETING_SHADE.alpha * part) }.toTypedArray(),
            startY = from,
            endY = from + height,
        )
        // Across the screen, over the margins of the page.
        val beside = 48.dp.toPx()
        drawRect(brush, Offset(-beside, from), Size(size.width + 2 * beside, height))
    }
}

/** How far the shade fades above and under the text. */
private val SHADE_FADE = 48.dp

/** The fade, slow at both ends: how far along it, and the part of [GREETING_SHADE] there. */
private val SHADE_EASE = listOf(0f to 0f, 0.25f to 0.16f, 0.5f to 0.5f, 0.75f to 0.84f, 1f to 1f)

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
    if (familySwitch == null) HomeLogo() else FamilyTree(familySwitch)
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
                color = ink ?: Fam.OnDark,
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

/** The width in dp of the bubble of the first time, on a phone wide enough. */
private const val HINT_WIDTH = 330

/** The tree that opens the next family, and the first time its bubble, over the page without moving it. */
@Composable
private fun FamilyTree(switch: FamilySwitch) {
    var hint by rememberSaveable(switch.current.id) { mutableStateOf(switch.firstTime) }
    val width = minOf(HINT_WIDTH, LocalConfiguration.current.screenWidthDp - 40).dp
    // Over the greeting and the date beside it, which are drawn after.
    Box(Modifier.zIndex(1f)) {
        FamilyTreeSwitch(switch, onTouched = { hint = false }) { HomeLogo() }
        if (hint) {
            FamilyHintBubble(
                switch.families.size,
                onDismiss = { hint = false },
                modifier = Modifier.layout { measurable, _ ->
                    val bubble = measurable.measure(Constraints(maxWidth = width.roundToPx()))
                    layout(0, 0) { bubble.place(0, 70.dp.roundToPx()) }
                },
            )
        }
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
    val minTouch = with(LocalDensity.current) { 56.dp.toPx() }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    // Scrolled away, the 👋 is no longer there to hold.
    DisposableEffect(stage) { onDispose { stage?.hand = null } }
    val secretTouch = if (stage == null) {
        Modifier
    } else {
        Modifier
            .onGloballyPositioned {
                stage.bloomFrom = it.boundsInRoot().let { box -> Offset(box.right - nudge, box.center.y) }
                // The 👋 held 5 s plays the hidden song; the whole greeting in a theme that has no 👋.
                val glyph = layout?.let { text -> handIn(text) } ?: Rect(Offset.Zero, it.size.toSize())
                stage.hand = SecretSongRules.touchZone(glyph.translate(it.positionInRoot()), minTouch)
            }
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
        color = ink ?: Fam.OnDark,
        modifier = Modifier.semantics { heading() }.then(secretTouch),
        onTextLayout = { layout = it },
    )
}

/** Where the 👋 is drawn in the greeting; null without one. */
private fun handIn(text: TextLayoutResult): Rect? =
    text.layoutInput.text.text.lastIndexOf("👋").takeIf { it >= 0 }?.let(text::getBoundingBox)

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
                            Text(count.toString(), color = Fam.OnDark, fontSize = FamSize.Note, fontWeight = FontWeight.ExtraBold)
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
            Text(text, color = if (chosen) Fam.OnDark else PhotoBrown, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold)
            badge()
        }
    }
}
