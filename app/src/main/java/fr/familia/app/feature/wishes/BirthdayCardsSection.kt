package fr.familia.app.feature.wishes

import fr.familia.app.core.ui.AppMessages
import androidx.compose.foundation.layout.Arrangement
import fr.familia.app.core.ui.elidedStringResource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.contentDescription
import fr.familia.app.core.ui.form.FormTile
import fr.familia.app.feature.gifts.giftAccent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.BirthdayCard
import fr.familia.app.core.model.Member
import fr.familia.app.core.theme.ClayTint
import fr.familia.app.core.theme.FamiliaClay
import fr.familia.app.core.ui.ClayCard
import fr.familia.app.core.viewas.LocalViewAs
import java.time.LocalDate
import java.time.ZoneId
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi

/** « Cartes de vœux » on a member's page (récit 36), while its module is on. Shows nothing on an ordinary day. */
@Composable
fun BirthdayCardsSection(container: AppContainer?, currentMember: Member, person: Member, year: Int? = null) {
    val today = LocalDate.now(ZoneId.of("Europe/Paris"))
    val viewingAs = LocalViewAs.current.viewed != null
    val viewModel: BirthdayCardsViewModel = viewModel(
        key = "birthdayCards-${person.id}-$today-$year-$viewingAs",
        factory = viewModelFactory {
            initializer {
                BirthdayCardsViewModel(
                    container?.birthdayCardRepository, container?.goodNewsRepository, currentMember, person, today, mayWrite = !viewingAs, birthdayYear = year,
                )
            }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val removed = stringResource(R.string.wishes_undo_remove)
    val undo = stringResource(R.string.action_undo)
    val tooLate = stringResource(R.string.undo_too_late)
    // CAD-22: one touch, then « Carte retirée · Annuler » puts it back as it was, hearts included.
    val onRemove = {
        viewModel.removeLater()
        AppMessages.say(removed, undo) { if (!viewModel.undoRemove()) AppMessages.say(tooLate) }
    }
    BirthdayCardsContent(state, person.firstName, viewModel::send, onRemove, viewModel::toggleLike)
}

@Composable
fun BirthdayCardsContent(
    state: BirthdayCardsState,
    firstName: String,
    onSend: (String) -> Unit,
    onRemove: () -> Unit,
    /** « J'aime » on a card (récit 149), for the person or who looks after a child. */
    onLike: (BirthdayCard) -> Unit = {},
) {
    if (state.isEmpty) return
    // One tile, like the sections of the redone screens (refonte globale, lot 2).
    FormTile(Icons.Outlined.Cake, stringResource(R.string.wishes_title), accent = giftAccent()) {
        if (state.canWrite) Composer(state, firstName, onSend, onRemove)
        state.cards.forEach { WishCard(it, onLike = if (state.canLike) ({ onLike(it) }) else null) }
        if (state.likeFailed) {
            Text(stringResource(R.string.wishes_like_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
}

@Composable
fun WishCard(card: BirthdayCard, onLike: (() -> Unit)? = null) {
    ClayCard(Modifier.fillMaxWidth(), tint = ClayTint.Birthday) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(card.text, style = MaterialTheme.typography.bodyLarge)
                Text(
                    elidedStringResource(R.string.wishes_from, card.authorName),
                    style = MaterialTheme.typography.labelLarge,
                    color = FamiliaClay.colors.onTintVariant(ClayTint.Birthday),
                )
            }
            WishHeart(card, onLike)
        }
    }
}

/**
 * The one heart of a card (récit 149): a tap puts or takes it back, for who may; the others only see
 * it once put. Never a count, never the six reactions of the gazette.
 */
@Composable
private fun WishHeart(card: BirthdayCard, onLike: (() -> Unit)?) {
    // Red like the heart of a favorite recipe.
    val red = MaterialTheme.colorScheme.error
    if (onLike != null) {
        val label = stringResource(if (card.liked) R.string.wishes_unlike else R.string.wishes_like, card.authorName)
        IconToggleButton(
            checked = card.liked,
            onCheckedChange = { onLike() },
            modifier = Modifier.size(56.dp).semantics { contentDescription = label },
        ) {
            Icon(
                if (card.liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = null,
                tint = if (card.liked) red else FamiliaClay.colors.onTintVariant(ClayTint.Birthday),
                modifier = Modifier.size(28.dp),
            )
        }
    } else if (card.liked) {
        Icon(
            Icons.Filled.Favorite,
            contentDescription = stringResource(R.string.wishes_liked),
            tint = red,
            modifier = Modifier.padding(start = 8.dp).size(24.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Composer(state: BirthdayCardsState, firstName: String, onSend: (String) -> Unit, onRemove: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    // My card already sent: its text, to change it.
    LaunchedEffect(state.mine?.text) { state.mine?.let { text = it.text } }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(R.string.wishes_write, firstName), style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(
            value = text,
            onValueChange = { if (it.length <= BirthdayCard.TEXT_MAX) text = it },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.wishes_field)) },
            minLines = 2,
        )
        if (state.failed) {
            Text(stringResource(R.string.wishes_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        // FlowRow: at 200 % the two buttons go one under the other instead of squeezing, the main one first.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Dark like the main action of the redone screens.
            Button(
                onClick = { onSend(text) },
                enabled = text.isNotBlank() && !state.saving && text.trim() != state.mine?.text,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                ),
                modifier = Modifier.heightIn(min = 56.dp),
            ) {
                Text(stringResource(if (state.mine == null) R.string.wishes_send else R.string.wishes_change))
            }
            // After the main action (CAD-22): at 200 % it no longer comes first.
            if (state.mine != null) {
                TextButton(onClick = onRemove, enabled = !state.saving, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.wishes_remove))
                }
            }
        }
    }
}
