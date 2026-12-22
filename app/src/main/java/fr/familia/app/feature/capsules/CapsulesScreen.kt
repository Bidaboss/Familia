package fr.familia.app.feature.capsules

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.model.Capsule
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.FamiliaFab
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.LoadingState
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.core.ui.isLargeText
import fr.familia.app.core.ui.rememberFabScroll
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp
import java.time.LocalDate

/**
 * « Capsules temporelles » (récit 132, maquette design/accueil/capsule/capsule-v1.png), in the glass
 * of the Planning v2: « À lire » first, then « Mes capsules scellées » (only their author sees them),
 * then « Déjà ouvertes »; « ＋ Nouvelle capsule » floating, style D. Stateless.
 */
@Composable
fun CapsulesScreen(
    state: CapsulesUiState,
    onBack: () -> Unit,
    /** Opens a capsule (null in previews of the list alone). */
    onOpen: ((capsuleId: String) -> Unit)? = null,
    /** « Nouvelle capsule », once the form exists. */
    onAdd: (() -> Unit)? = null,
    today: LocalDate = familyToday(),
    onRetry: () -> Unit = {},
) {
    val fab = rememberFabScroll()
    GlassPage(
        title = stringResource(R.string.capsules_title),
        onBack = onBack,
        actions = { HelpButton(ScreenHelp.Capsules) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                CapsulesUiState.Loading -> LoadingState(Modifier.align(Alignment.Center))
                CapsulesUiState.Failed -> ErrorState(
                    onRetry = onRetry,
                    modifier = Modifier.padding(ClaySpacing.screen).creamGlass(),
                    title = stringResource(R.string.capsules_error_title),
                )
                is CapsulesUiState.Ready -> CapsuleList(state, today, onOpen, Modifier.nestedScroll(fab.connection))
            }
            if (state is CapsulesUiState.Ready && onAdd != null) {
                FamiliaFab(
                    stringResource(R.string.capsules_add),
                    onClick = onAdd,
                    expanded = fab.expanded,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(FamiliaFabDefaults.Margin),
                )
            }
        }
    }
}

/**
 * A plain column that scrolls: a family keeps a few dozen capsules at most, and the list draws no
 * photo. (A lazy list left its titles in the tree of the next page in the contrast pass.)
 */
@Composable
private fun CapsuleList(state: CapsulesUiState.Ready, today: LocalDate, onOpen: ((String) -> Unit)?, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            // Room at the bottom so the add button never hides the last capsule.
            .padding(start = ClaySpacing.screen, end = ClaySpacing.screen, top = 8.dp, bottom = FamiliaFabDefaults.ListBottomSpace),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (state.isEmpty) EmptyCapsules()
        Section(R.string.capsules_to_read, null, state.toRead, CapsuleLook.ToRead, today, onOpen)
        Section(R.string.capsules_sealed, R.string.capsules_sealed_hint, state.sealed, CapsuleLook.Sealed, today, onOpen)
        Section(R.string.capsules_opened, null, state.opened, CapsuleLook.Opened, today, onOpen)
    }
}

/** How a capsule of the list looks: its round and its color. */
internal enum class CapsuleLook(val emoji: String, val round: Color) {
    ToRead("💌", Color(0xFFFFE1D2)),
    Sealed("🔏", Color(0xFFFFF0C8)),
    Opened("📬", Color(0xFFE4EEF7)),
}

@Composable
private fun Section(
    @StringRes title: Int,
    @StringRes hint: Int?,
    rows: List<CapsuleRow>,
    look: CapsuleLook,
    today: LocalDate,
    onOpen: ((String) -> Unit)?,
) {
    if (rows.isEmpty()) return
    SectionTitle(stringResource(title), hint?.let { stringResource(it) })
    rows.forEach { row ->
        key(row.capsule.id) { CapsuleListCard(row, look, today, onOpen?.let { open -> { open(row.capsule.id) } }) }
    }
}

/**
 * The title of a section on a band of cream glass, as wide as its cards so that it does not look like
 * a filter to touch (CAD-36): white letters straight on the photo were not
 * readable on the light themes (Lac, 2.3:1).
 */
@Composable
private fun SectionTitle(text: String, hint: String?) {
    GlassInk {
        Column(Modifier.padding(top = 10.dp).fillMaxWidth().creamGlass(16.dp).padding(horizontal = 14.dp, vertical = 8.dp)) {
            Text(text, color = GlassColors.Brown, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Body, modifier = Modifier.semantics { heading() })
            if (hint != null) Text(hint, color = GlassColors.Soft, fontWeight = FontWeight.Bold, fontSize = FamSize.Note)
        }
    }
}

/** « Écris à la famille de demain »: ⏳ in a round and a sentence; to write, the floating button. */
@Composable
private fun EmptyCapsules() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .creamGlass(22.dp)
            .padding(horizontal = 16.dp, vertical = 22.dp),
    ) {
        GlassInk {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(72.dp).clip(CircleShape).background(CapsuleLook.ToRead.round).clearAndSetSemantics {},
            ) { Text("⏳", fontSize = 34.sp) }
            Text(
                stringResource(R.string.capsules_empty_title),
                fontWeight = FontWeight.ExtraBold,
                fontSize = FamSize.Figure,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                stringResource(R.string.capsules_empty_body),
                color = GlassColors.Soft,
                fontWeight = FontWeight.Bold,
                fontSize = FamSize.Text,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * One capsule of the list: its round (💌 to read, 🔏 sealed, 📬 opened), « De Camille » or the start
 * of one's own message, then when and for whom, and « ✨ Nouvelle » for one to read.
 */
@Composable
private fun CapsuleListCard(row: CapsuleRow, look: CapsuleLook, today: LocalDate, onClick: (() -> Unit)?) {
    val capsule = row.capsule
    val title = if (row.isMine) capsule.text.lineSequence().first().ifBlank { capsuleHeadline(row) } else capsuleHeadline(row)
    val large = isLargeText()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .creamGlass(22.dp)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClickLabel = stringResource(R.string.capsules_open), onClick = onClick)
                } else {
                    Modifier
                },
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        GlassInk {
            // In large text the round goes above the words, which take the whole width (CAD-105).
            if (!large) CapsuleRound(look)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                if (large) CapsuleRound(look)
                Text(title, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Lead, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(capsuleListLine(row, today), color = GlassColors.Soft, fontWeight = FontWeight.Bold, fontSize = FamSize.Note)
                if (look == CapsuleLook.ToRead) {
                    Text(stringResource(R.string.capsule_new), color = GlassColors.Warning, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Note)
                }
            }
            if (!large) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = GlassColors.Soft)
        }
    }
}

@Composable
private fun CapsuleRound(look: CapsuleLook) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(look.round).clearAndSetSemantics {},
    ) { Text(look.emoji, fontSize = FamSize.Large) }
}

/** « Ouverte aujourd'hui · pour toi », « S'ouvre le 19 juillet 2033 · pour Lou ». */
@Composable
internal fun capsuleListLine(row: CapsuleRow, today: LocalDate): String {
    val capsule = row.capsule
    val day = when {
        capsule.isOpened && capsule.openAt == today -> stringResource(R.string.capsule_opened_today)
        else -> capsuleDateLine(capsule)
    }
    val forWhom = if (row.isMine) stringResource(R.string.capsule_for_lower, row.recipients.ifEmpty { stringResource(R.string.capsule_for_nobody) }) else stringResource(R.string.capsule_for_you)
    return "$day · $forWhom"
}

/** « De Camille » for a capsule received; « Pour Noé et Lou » for one's own. */
@Composable
internal fun capsuleHeadline(row: CapsuleRow): String =
    if (row.isMine) {
        stringResource(R.string.capsule_for, row.recipients.ifEmpty { stringResource(R.string.capsule_for_nobody) })
    } else {
        elidedStringResource(R.string.capsule_from, row.capsule.authorName)
    }

/** « Ouverte le 12 décembre 2026 » or « S'ouvre le 12 décembre 2027 ». */
@Composable
internal fun capsuleDateLine(capsule: Capsule): String =
    stringResource(if (capsule.isOpened) R.string.capsule_opened_on else R.string.capsule_opens_on, capsuleDay(capsule.openAt))

internal fun capsuleDay(day: LocalDate): String = frenchDate(day, "d MMMM yyyy")

/** Fictional capsules for previews and screenshots: Inès wrote to Camille, Camille to the children. */
internal fun previewCapsules(): List<Capsule> = listOf(
    Capsule("k1", "Joyeux anniversaire ! Te souviens-tu de ce pique-nique au bord du lac ? Je voulais te le rappeler un an après.", 1, listOf("a"), LocalDate.of(2026, 11, 2), listOf("a"), null, "b", "Inès", null),
    Capsule("k2", "Pour vos 18 ans : voici ce que vous aimiez à 10 ans.", 0, listOf("c", "d"), LocalDate.of(2031, 7, 19), emptyList(), null, "a", "Camille", null),
    Capsule("k3", "Un petit mot pour Noël prochain.", 2, listOf("b"), LocalDate.of(2027, 12, 24), emptyList(), null, "a", "Camille", null),
    Capsule("k4", "Nos vœux pour la nouvelle année, un an plus tard.", 0, listOf("a"), LocalDate.of(2025, 12, 25), listOf("a"), null, "c", "Noé", null),
)

internal fun previewCapsulesState(): CapsulesUiState.Ready = previewCapsules().let { list ->
    CapsulesUiState.Ready(
        opened = listOf(CapsuleRow(list[3], "Camille", isMine = false)),
        sealed = listOf(CapsuleRow(list[2], "Inès", isMine = true), CapsuleRow(list[1], "Noé et Lou", isMine = true)),
        toRead = listOf(CapsuleRow(list[0], "Camille", isMine = false)),
    )
}

@FamiliaPreviews
@Composable
private fun CapsulesScreenPreview() {
    FamiliaTheme { Surface { CapsulesScreen(previewCapsulesState(), {}, onOpen = {}, onAdd = {}, today = LocalDate.of(2026, 11, 2)) } }
}
