package fr.familia.app.feature.capsules

import fr.familia.app.core.ui.SkeletonPage
import fr.familia.app.core.theme.FamEmoji
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.model.Capsule
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.photo.opensFullScreen
import fr.familia.app.core.photo.rememberFullScreenPhotos
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.GlassSection
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp
import java.time.LocalDate

/**
 * One capsule (récit 132, maquette capsule-v1.png), in the glass of the Planning v2. The day it
 * opens, its recipient first sees a closed envelope; « Ouvrir la capsule » shows the message on a
 * light sheet, its photos in a light sepia. Its author sees a sealed one with « Encore scellée » and
 * the red « Supprimer la capsule ». Stateless.
 */
@Composable
fun CapsuleDetailScreen(
    state: CapsuleDetailUiState,
    onRemove: () -> Unit,
    onBack: () -> Unit,
    /** « Ouvrir la capsule », on the envelope. */
    onOpenEnvelope: () -> Unit = {},
    today: LocalDate = familyToday(),
    onRetry: () -> Unit = {},
) {
    GlassPage(
        title = stringResource(R.string.capsule_title),
        onBack = onBack,
        actions = { HelpButton(ScreenHelp.Capsules) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                CapsuleDetailUiState.Loading, CapsuleDetailUiState.Removed -> SkeletonPage()
                CapsuleDetailUiState.Error -> ErrorState(
                    onRetry = onRetry,
                    modifier = Modifier.padding(ClaySpacing.screen).creamGlass(),
                    title = stringResource(R.string.capsule_error_title),
                )
                CapsuleDetailUiState.Missing -> GlassInk {
                    EmptyState(
                        icon = Icons.Outlined.HourglassEmpty,
                        title = stringResource(R.string.capsule_missing_title),
                        body = stringResource(R.string.capsule_missing_body),
                        modifier = Modifier.padding(ClaySpacing.screen).creamGlass(),
                    )
                }
                is CapsuleDetailUiState.Ready -> Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ClaySpacing.screen, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val row = state.row
                    when {
                        state.envelope -> Envelope(row, onOpenEnvelope)
                        row.isMine && !row.capsule.isOpened -> Sealed(state, onRemove)
                        else -> Opened(row, today)
                    }
                }
            }
        }
    }
}

/** The day it opens, for its recipient: the closed envelope, who wrote it and when. */
@Composable
private fun Envelope(row: CapsuleRow, onOpen: () -> Unit) {
    val capsule = row.capsule
    GlassSection(title = null) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        ) {
            Text("💌", fontSize = FamEmoji.Still, modifier = Modifier.clearAndSetSemantics {})
            Text(
                stringResource(R.string.capsule_envelope_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                writtenDay(capsule)?.let { elidedStringResource(R.string.capsule_envelope_from, capsule.authorName, capsuleDay(it)) }
                    ?: elidedStringResource(R.string.capsule_from, capsule.authorName),
                style = MaterialTheme.typography.bodyLarge,
                color = GlassColors.Soft,
                textAlign = TextAlign.Center,
            )
        }
        GlassButton(stringResource(R.string.capsule_envelope_open), onClick = onOpen, strong = true, modifier = Modifier.fillMaxWidth())
    }
}

/** The author's capsule still sealed: until when, for whom, the banner, the message and « Supprimer ». */
@Composable
private fun Sealed(state: CapsuleDetailUiState.Ready, onRemove: () -> Unit) {
    val row = state.row
    val capsule = row.capsule
    GlassSection(title = null) {
        Text(
            stringResource(R.string.capsule_sealed_until, capsuleDay(capsule.openAt)),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.capsule_for_from_you, row.recipients.ifEmpty { stringResource(R.string.capsule_for_nobody) }),
            style = MaterialTheme.typography.bodyLarge,
            color = GlassColors.Soft,
        )
        // The author reads it at any time; the recipients do not even know it exists yet.
        Text(
            stringResource(R.string.capsule_sealed_note),
            style = MaterialTheme.typography.bodyMedium,
            color = GlassColors.Brown,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(GlassColors.PostIt).padding(12.dp),
        )
    }
    GlassSection(title = stringResource(R.string.capsule_your_message)) {
        Text(capsule.text, style = MaterialTheme.typography.bodyLarge)
        Photos(capsule, sepia = false)
    }
    GlassInk {
        // Once opened, it is a keepsake of its recipients: nobody removes it any more (PRD rév. 187).
        if (state.removeFailed) {
            Text(
                stringResource(R.string.capsule_remove_failed),
                color = GlassColors.Danger,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.fillMaxWidth().creamGlass(16.dp).padding(12.dp),
            )
        }
        RemoveButton(onRemove)
    }
}

/** The capsule opened: from whom, written and opened when, the message on a light sheet, the photos in sepia. */
@Composable
private fun Opened(row: CapsuleRow, today: LocalDate) {
    val capsule = row.capsule
    GlassSection(title = null) {
        Text(
            if (row.isMine) capsuleHeadline(row) else elidedStringResource(R.string.capsule_opened_header, capsule.authorName),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.semantics { heading() },
        )
        Text(openedMeta(capsule, today), style = MaterialTheme.typography.bodyLarge, color = GlassColors.Soft)
    }
    // The words of the capsule are the point of the screen (DESIGN-11): a sheet of light paper.
    GlassInk {
        Text(
            capsule.text,
            style = MaterialTheme.typography.bodyLarge,
            lineHeight = 26.sp,
            modifier = Modifier
                .fillMaxWidth()
                .shadow(3.dp, FamRadius.SmallShape)
                .clip(FamRadius.SmallShape)
                .background(PaperSheet)
                .padding(horizontal = 20.dp, vertical = 22.dp),
        )
    }
    if (capsule.photoCount > 0) {
        GlassSection(title = null) { Photos(capsule, sepia = true) }
    }
}

/** « Écrite le 2 novembre 2025 · ouverte aujourd'hui », or the day it opened when it was not written down. */
@Composable
private fun openedMeta(capsule: Capsule, today: LocalDate): String {
    val written = writtenDay(capsule) ?: return capsuleDateLine(capsule)
    return if (capsule.openAt == today) {
        stringResource(R.string.capsule_opened_meta_today, capsuleDay(written))
    } else {
        stringResource(R.string.capsule_opened_meta, capsuleDay(written), capsuleDay(capsule.openAt))
    }
}

private fun writtenDay(capsule: Capsule): LocalDate? = capsule.createdAt?.atZone(FAMILY_ZONE)?.toLocalDate()

/** The photos, fitted in a 4:3 frame; a touch opens them in full screen. [sepia]: the light sepia of a souvenir. */
@Composable
private fun Photos(capsule: Capsule, sepia: Boolean) {
    if (capsule.photoCount == 0) return
    val fullScreen = rememberFullScreenPhotos()
    val paths = (1..capsule.photoCount).map { capsule.photoPath(it) }
    (1..capsule.photoCount).forEach { n ->
        StorageImage(
            path = capsule.photoPath(n),
            contentDescription = stringResource(R.string.capsule_photo, n, capsule.photoCount),
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(14.dp))
                .then(if (sepia) Modifier.drawWithContent { drawContent(); drawRect(SepiaTint, blendMode = BlendMode.Multiply) } else Modifier)
                .opensFullScreen(fullScreen, paths, n - 1),
            contentScale = ContentScale.Fit,
        )
    }
}

@Composable
private fun RemoveButton(onRemove: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    GlassButton(stringResource(R.string.capsule_remove), onClick = { confirm = true }, danger = true, modifier = Modifier.fillMaxWidth())
    if (confirm) {
        FamConfirmDialog(
            title = stringResource(R.string.capsule_remove_title),
            body = stringResource(R.string.capsule_remove_body),
            confirm = stringResource(R.string.dialog_delete_capsule),
            dismiss = stringResource(R.string.action_keep),
            danger = true,
            onConfirm = { confirm = false; onRemove() },
            onDismiss = { confirm = false },
        )
    }
}

private val PaperSheet = Color(0xFFFFFDF6)

/** Multiplied over a photo: the light sepia of the maquette, the photo still well readable. */
private val SepiaTint = Color(0xFFF1E0C6)

/** Camille's sealed capsule for the children, without photos so nothing loads in screenshots. */
internal fun previewCapsuleDetail(): CapsuleDetailUiState.Ready =
    CapsuleDetailUiState.Ready(CapsuleRow(previewCapsules()[1], "Noé et Lou", isMine = true))

/** Noé's capsule for Camille, opened: the envelope, then the sheet. */
internal fun previewCapsuleEnvelope(envelope: Boolean = true): CapsuleDetailUiState.Ready =
    CapsuleDetailUiState.Ready(CapsuleRow(previewCapsules()[3], "Camille", isMine = false), envelope = envelope)

@FamiliaPreviews
@Composable
private fun CapsuleDetailPreview() {
    FamiliaTheme { Surface { CapsuleDetailScreen(previewCapsuleDetail(), {}, {}, today = LocalDate.of(2026, 11, 2)) } }
}

@FamiliaPreviews
@Composable
private fun CapsuleEnvelopePreview() {
    FamiliaTheme { Surface { CapsuleDetailScreen(previewCapsuleEnvelope(), {}, {}, today = LocalDate.of(2026, 11, 2)) } }
}
