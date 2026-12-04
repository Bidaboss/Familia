package fr.familia.app.feature.gifts.surprise.admin

import fr.familia.app.core.ui.SkeletonList
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.model.OfferedSurprise
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.ModuleEmoji
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.isLargeText
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

sealed interface OfferedSurprisesState {
    data object Loading : OfferedSurprisesState
    data object Error : OfferedSurprisesState
    data class Ready(val surprises: List<OfferedSurprise>) : OfferedSurprisesState
}

private val dayFormat = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.FRANCE)

/**
 * « Surprises offertes récemment » (brief § 9), in the glass of the rest of the app (maquette
 * design/administration/surprises-offertes-v1.png, l'admin 01/12): the photo of the theme, one glass
 * card per surprise with « Annuler » style D. The title, the date and the person, never what was
 * inside; « Annuler » with a confirmation puts it back « À confirmer » for its members.
 */
@Composable
fun OfferedSurprisesScreen(
    state: OfferedSurprisesState,
    onBack: () -> Unit,
    onCancel: (String) -> Unit,
    actionFailed: Boolean = false,
    onFailureShown: () -> Unit = {},
) {
    var cancelling by rememberSaveable { mutableStateOf<String?>(null) }
    GlassPage(
        title = stringResource(R.string.offered_surprises_title),
        onBack = onBack,
        actions = { HelpButton(ScreenHelp.Administration) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                OfferedSurprisesState.Loading -> SkeletonList(Modifier.fillMaxSize().padding(horizontal = ClaySpacing.screen, vertical = 16.dp))
                OfferedSurprisesState.Error -> GlassMessage(
                    stringResource(R.string.offered_surprises_error_title),
                    stringResource(R.string.offered_surprises_error_body),
                )
                is OfferedSurprisesState.Ready -> if (state.surprises.isEmpty()) {
                    GlassMessage(
                        stringResource(R.string.offered_surprises_empty_title),
                        stringResource(R.string.offered_surprises_empty_body),
                    )
                } else {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(start = ClaySpacing.screen, end = ClaySpacing.screen, top = 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        state.surprises.forEach { surprise ->
                            OfferedCard(surprise, onCancel = { cancelling = surprise.id })
                        }
                        GlassNote(stringResource(R.string.offered_surprises_empty_body))
                    }
                }
            }
        }
    }
    val surprises = (state as? OfferedSurprisesState.Ready)?.surprises.orEmpty()
    surprises.firstOrNull { it.id == cancelling }?.let { target ->
        AlertDialog(
            onDismissRequest = { cancelling = null },
            title = { Text(stringResource(R.string.offered_surprises_cancel_title)) },
            text = { Text(stringResource(R.string.offered_surprises_cancel_body, target.title, target.beneficiaryName)) },
            confirmButton = {
                TextButton(onClick = { cancelling = null; onCancel(target.id) }, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.offered_surprises_cancel))
                }
            },
            dismissButton = {
                TextButton(onClick = { cancelling = null }, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.action_keep)) }
            },
        )
    }
    if (actionFailed) {
        AlertDialog(
            onDismissRequest = onFailureShown,
            text = { Text(stringResource(R.string.offered_surprises_failed)) },
            confirmButton = {
                TextButton(onClick = onFailureShown, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.action_ok)) }
            },
        )
    }
}

/** One surprise in its glass card: 🎁 in a pale round, the title, for whom and when, then « Annuler ». */
@Composable
private fun OfferedCard(surprise: OfferedSurprise, onCancel: () -> Unit) {
    val large = isLargeText()
    Column(Modifier.fillMaxWidth().creamGlass().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassInk {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(FamRadius.SmallShape).background(GlassColors.LilacPale),
                    contentAlignment = Alignment.Center,
                ) { ModuleEmoji("🎁", 24.sp) }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        surprise.title,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.titleMedium,
                        color = GlassColors.Brown,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        surprise.date?.let { stringResource(R.string.offered_surprises_for_on, surprise.beneficiaryName, dayFormat.format(it)) }
                            ?: stringResource(R.string.offered_surprises_for, surprise.beneficiaryName),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodySmall,
                        color = GlassColors.Soft,
                    )
                    surprise.offeredAt?.let {
                        Text(
                            stringResource(R.string.offered_surprises_offered_on, dayFormat.format(it.atZone(ZoneId.systemDefault()))),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodySmall,
                            color = GlassColors.Soft,
                        )
                    }
                }
                if (!surprise.cancelAsked && !large) {
                    Spacer(Modifier.width(10.dp))
                    GlassButton(stringResource(R.string.offered_surprises_cancel_short), onClick = onCancel, strong = true)
                }
            }
            if (surprise.cancelAsked) {
                Text(
                    stringResource(R.string.offered_surprises_cancel_asked),
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.bodySmall,
                    color = GlassColors.Warning,
                )
            } else if (large) {
                // Large text: the button on its own line, so no word is cut in two.
                GlassButton(stringResource(R.string.offered_surprises_cancel_short), onClick = onCancel, strong = true, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** A sentence under the cards, on the glass. */
@Composable
private fun GlassNote(text: String) {
    Box(Modifier.fillMaxWidth().creamGlass(radius = FamRadius.Card).padding(horizontal = 16.dp, vertical = 10.dp)) {
        GlassInk { Text(text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall, color = GlassColors.Soft) }
    }
}

/** Nothing to show (empty or unreadable): 🎁, a title and a sentence in one glass card. */
@Composable
private fun GlassMessage(title: String, body: String) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = ClaySpacing.screen, vertical = 96.dp)
            .creamGlass()
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        GlassInk {
            ModuleEmoji("🎁", 44.sp)
            Text(
                title,
                fontWeight = FontWeight.ExtraBold,
                style = MaterialTheme.typography.titleLarge,
                color = GlassColors.Brown,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(body, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium, color = GlassColors.Soft, textAlign = TextAlign.Center)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun OfferedSurprisesScreenPreview() {
    FamiliaTheme {
        OfferedSurprisesScreen(
            OfferedSurprisesState.Ready(
                listOf(
                    OfferedSurprise("a", "Les 40 ans", LocalDate.of(2026, 11, 20), "Adulte", Instant.parse("2026-11-20T18:00:00Z"), false),
                    OfferedSurprise("b", "Noël", LocalDate.of(2026, 11, 2), "Enfant", Instant.parse("2026-11-02T18:00:00Z"), true),
                ),
            ),
            onBack = {},
            onCancel = {},
        )
    }
}
