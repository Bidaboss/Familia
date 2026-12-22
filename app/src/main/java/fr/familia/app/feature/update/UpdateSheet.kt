package fr.familia.app.feature.update

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.titleFontFamily
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.ModuleEmoji
import fr.familia.app.core.welcome.OLIVE_RING_RADIUS
import fr.familia.app.core.welcome.OLIVE_RING_WIDTH
import fr.familia.app.core.welcome.drawOlive
import fr.familia.app.core.welcome.rememberOlivePaths

/** The yellow of an update, the same on every theme (DESIGN-47, maquette mise-a-jour v2). */
internal val UPDATE_YELLOW = Fam.Highlight
internal val UPDATE_DARK = Color(0xFF1E1B18)

/** The sheet stays cream on every theme, as the pages of Familia (DESIGN-47 F; audit design 19/12, AUDIT-4: no more white and black). */
private val SHEET_BACKGROUND = Fam.Cream
private val SHEET_INK = Fam.Ink
private val SHEET_MUTED = Color(0xFF5C5650)
private val SHEET_KICKER = Fam.Success

/** « Voir ce qui change » (maquette v2, A): blue on a pale blue, a dashed border drawn as a plain one. */
private val LINK_BLUE = Fam.BandBlue
private val LINK_BACKGROUND = Color(0xFFF3F8FB)
private val LINK_BORDER = Color(0xFFBFD3E0)
private val HIDE_BACKGROUND = Fam.SkeletonLight
private val HIDE_BORDER = Fam.Filet
private val HIDE_INK = Fam.Ink
private val NEWS_BACKGROUND = Color(0xFFF7F2EA)

/**
 * The pop-up of a new version (DESIGN-47 F, maquette mise-a-jour v2 A): it comes once per version,
 * at the opening of a tab, then once more 7 days later ([shouldShowUpdateSheet]). « Plus tard », a
 * swipe down or back all close it; the yellow dot on my photo then stays until the update.
 * It never blocks the app.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateSheet(versionName: String, changes: UpdateChanges, onUpdate: () -> Unit, onLater: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onLater, containerColor = SHEET_BACKGROUND, contentColor = SHEET_INK) {
        UpdateSheetContent(versionName, changes, onUpdate, onLater)
    }
}

/**
 * What the pop-up holds; it scrolls, so that it holds at a large font size. « Voir ce qui change »
 * unfolds the sentences of the new version in place of the olive tree and the line (A bis).
 */
@Composable
internal fun UpdateSheetContent(
    versionName: String,
    changes: UpdateChanges,
    onUpdate: () -> Unit,
    onLater: () -> Unit,
    modifier: Modifier = Modifier,
    startOpen: Boolean = false,
) {
    var open by rememberSaveable { mutableStateOf(startOpen) }
    Column(
        modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (!open) UpdateOlive(size = 104)
        Text(
            stringResource(R.string.update_sheet_kicker, versionName),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = SHEET_KICKER,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.update_banner_title),
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = titleFontFamily, fontSize = FamSize.Large, lineHeight = 30.sp),
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        if (open) {
            UpdateNews(changes)
        } else {
            Text(
                stringResource(R.string.update_sheet_line),
                style = MaterialTheme.typography.bodyLarge,
                color = SHEET_MUTED,
                textAlign = TextAlign.Center,
            )
        }
        ChangesToggle(open, onToggle = { open = !open })
        FamButton(
            stringResource(R.string.update_sheet_action),
            onClick = onUpdate,
            modifier = Modifier.fillMaxWidth(),
        )
        FamTextButton(stringResource(R.string.update_later), onClick = onLater, modifier = Modifier.fillMaxWidth())
    }
}

/** « Voir ce qui change », or « Masquer » once open, with its arrow: 56 dp, the whole pill is the target. */
@Composable
private fun ChangesToggle(open: Boolean, onToggle: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val state = stringResource(if (open) R.string.home_banner_unfolded else R.string.home_banner_folded)
    val ink = if (open) HIDE_INK else LINK_BLUE
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(shape)
            .background(if (open) HIDE_BACKGROUND else LINK_BACKGROUND)
            .border(BorderStroke(1.5.dp, if (open) HIDE_BORDER else LINK_BORDER), shape)
            .clickable(role = Role.Button, onClick = onToggle)
            .semantics { stateDescription = state }
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text(
            stringResource(if (open) R.string.update_sheet_hide_changes else R.string.update_sheet_see_changes),
            color = ink,
            fontWeight = FontWeight.ExtraBold,
            fontSize = FamSize.Text,
            textAlign = TextAlign.Center,
            modifier = Modifier.weight(1f, fill = false),
        )
        Icon(if (open) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
    }
}

/**
 * The sentences of « Quoi de neuf » of the new version, one per line with its emoji; the
 * corrections are only named, never listed (AUDIT-10). Without any sentence, that line alone.
 */
@Composable
private fun UpdateNews(changes: UpdateChanges) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(NEWS_BACKGROUND)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        changes.lines.forEach { NewsLine(it.emoji, it.text) }
        if (changes.fixes || changes.isEmpty) NewsLine(FIXES_LINE_EMOJI, stringResource(R.string.update_sheet_fixes_line))
    }
}

private const val FIXES_LINE_EMOJI = "🛠️"

@Composable
private fun NewsLine(emoji: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.semantics(mergeDescendants = true) { }) {
        Box(Modifier.width(24.dp).clearAndSetSemantics { }, contentAlignment = Alignment.TopCenter) { ModuleEmoji(emoji, 16.sp) }
        Text(text, fontWeight = FontWeight.Bold, fontSize = FamSize.Note, lineHeight = 20.sp, color = SHEET_INK, modifier = Modifier.weight(1f))
    }
}

/** The final olive tree in its sun and thin red ring, as on the icon. Decorative only. */
@Composable
internal fun UpdateOlive(size: Int) {
    val olive = rememberOlivePaths()
    Canvas(Modifier.size(size.dp)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val unit = (this.size.minDimension / 2f) / (OLIVE_RING_RADIUS + OLIVE_RING_WIDTH)
        drawOlive(olive, center, unit, fruitDetails = false)
    }
}

/** Two sentences and the corrections, for previews, tests and screenshots. Fictional texts. */
internal val SAMPLE_UPDATE_CHANGES = UpdateChanges(
    listOf(
        UpdateChangeLine("🔔", "La gazette te prévient quand on te répond."),
        UpdateChangeLine("❤️", "Un cœur sur les cartes de vœux."),
    ),
    fixes = true,
)

@FamiliaPreviews
@Composable
private fun UpdateSheetPreview() {
    FamiliaTheme { Surface(color = SHEET_BACKGROUND) { UpdateSheetContent("1.0.12", SAMPLE_UPDATE_CHANGES, {}, {}) } }
}

@FamiliaPreviews
@Composable
private fun UpdateSheetOpenPreview() {
    FamiliaTheme { Surface(color = SHEET_BACKGROUND) { UpdateSheetContent("1.0.12", SAMPLE_UPDATE_CHANGES, {}, {}, startOpen = true) } }
}
