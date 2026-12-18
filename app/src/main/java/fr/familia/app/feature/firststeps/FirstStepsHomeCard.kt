package fr.familia.app.feature.firststeps

import fr.familia.app.core.ui.FamDialogButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.theme.ClayTint
import fr.familia.app.core.theme.FamiliaClay
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ClayCard
import fr.familia.app.core.ui.ClayCardTitle
import fr.familia.app.core.ui.ClayLink
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.viewas.LocalViewAs
import fr.familia.app.feature.home.MyDayLine
import fr.familia.app.feature.members.photo.MemberPhotoEditor

/** The state of « Mes premiers pas » and its gestures, shared by the card and the line of the banner. */
private class FirstStepsHome(val card: FirstStepsCard, val onPhoto: () -> Unit, val viewModel: FirstStepsViewModel)

/**
 * The view model of « Mes premiers pas » and its windows (the frame of the photo, its failure); null
 * when there is nothing to show, or in « Voir comme ».
 */
@Composable
private fun rememberFirstStepsHome(container: AppContainer?, currentMember: Member): FirstStepsHome? {
    if (LocalViewAs.current.viewed != null) return null
    val context = LocalContext.current.applicationContext
    val viewModel: FirstStepsViewModel = viewModel(
        key = "firstSteps-${currentMember.id}",
        factory = viewModelFactory {
            initializer {
                FirstStepsViewModel(
                    container?.memberPhotoRepository, container?.memberCardRepository, container?.goodNewsRepository,
                    FirstStepsPreferences(context), currentMember.id, tastesOn = true,
                )
            }
        },
    )
    val card by viewModel.card.collectAsStateWithLifecycle()
    val photoFailed by viewModel.photoFailed.collectAsStateWithLifecycle()
    var framing by rememberSaveable { mutableStateOf(false) }
    if (framing) {
        MemberPhotoEditor(
            member = currentMember,
            hasPhoto = false,
            onSave = { jpeg -> framing = false; viewModel.savePhoto(jpeg) },
            onRemove = { framing = false },
            onDismiss = { framing = false },
        )
    }
    if (photoFailed) {
        AlertDialog(
            onDismissRequest = viewModel::photoFailureShown,
            text = { Text(stringResource(R.string.first_steps_photo_failed)) },
            confirmButton = { FamDialogButton(stringResource(R.string.action_close), onClick = viewModel::photoFailureShown, strong = true) },
        )
    }
    // Null when there is nothing to show, so the Accueil keeps no empty block.
    val shown = card ?: return null
    return FirstStepsHome(shown, onPhoto = { framing = true }, viewModel)
}

/**
 * « Mes premiers pas » on the Accueil (récit 61):
 * the card to place, or null when there is nothing to show, or in « Voir comme ». [onOpenTastes] opens
 * my profile, where « Goûts et passions » is filled; [onOpenGoodNews] the feed of the good news.
 */
@Composable
fun rememberFirstSteps(
    container: AppContainer?,
    currentMember: Member,
    onOpenTastes: () -> Unit,
    onOpenGoodNews: () -> Unit,
): (@Composable () -> Unit)? {
    val home = rememberFirstStepsHome(container, currentMember) ?: return null
    return {
        FirstStepsCardContent(
            card = home.card,
            onPhoto = home.onPhoto,
            onTastes = onOpenTastes,
            onReaction = onOpenGoodNews,
            onLater = home.viewModel::later,
            onDismiss = home.viewModel::dismiss,
        )
    }
}

/**
 * AUDIT-28 (18/12): « Mes premiers pas » as a line of the banner « À la une », the card being gone
 * with the old Accueil. « 🌱 Mes premiers pas · 1 sur 3 fait · Continuer »: the button opens the
 * first gesture left to do. The day all is done, « 🎉 Bravo, c'est parti ! · Fermer ». Null when
 * there is nothing to show, or in « Voir comme ». Not an answer to give: never in the red count.
 */
@Composable
fun rememberFirstStepsLine(
    container: AppContainer?,
    currentMember: Member,
    onOpenTastes: () -> Unit,
    onOpenGoodNews: () -> Unit,
): MyDayLine? {
    val home = rememberFirstStepsHome(container, currentMember) ?: return null
    return firstStepsLine(
        home.card,
        onStep = { step ->
            when (step) {
                FirstStep.Photo -> home.onPhoto()
                FirstStep.Tastes -> onOpenTastes()
                FirstStep.Reaction -> onOpenGoodNews()
            }
        },
        onDismiss = home.viewModel::dismiss,
    )
}

/** The line of the banner for [card]; [onStep] opens a gesture, [onDismiss] closes « Bravo ». */
@Composable
internal fun firstStepsLine(card: FirstStepsCard, onStep: (FirstStep) -> Unit, onDismiss: () -> Unit): MyDayLine? = when (card) {
    FirstStepsCard.Bravo -> MyDayLine(
        key = "first-steps",
        emoji = "🎉",
        title = stringResource(R.string.first_steps_bravo_title),
        detail = null,
        action = stringResource(R.string.first_steps_close),
        onAction = onDismiss,
    )
    is FirstStepsCard.Steps -> {
        val next = nextFirstStep(card)
        if (next == null) {
            null
        } else {
            val done = card.lines.count { it.done }
            MyDayLine(
                key = "first-steps",
                emoji = "🌱",
                title = stringResource(R.string.first_steps_title),
                detail = stringResource(R.string.first_steps_banner_count, done, card.lines.size),
                action = stringResource(R.string.first_steps_continue),
                onAction = { onStep(next) },
            )
        }
    }
}

/** The first gesture left to do, in the order of the card; null when all are done. */
internal fun nextFirstStep(card: FirstStepsCard.Steps): FirstStep? = card.lines.firstOrNull { !it.done }?.step

/** The card itself, stateless: the gestures with their tick, or « Bravo, c'est parti ! ». No counter. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FirstStepsCardContent(
    card: FirstStepsCard,
    onPhoto: () -> Unit,
    onTastes: () -> Unit,
    onReaction: () -> Unit,
    onLater: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = ClayTint.Family
    val muted = FamiliaClay.colors.onTintVariant(tint)
    ClayCard(modifier.fillMaxWidth(), tint = tint) {
        when (card) {
            FirstStepsCard.Bravo -> {
                ClayCardTitle(stringResource(R.string.first_steps_bravo_title))
                Text(stringResource(R.string.first_steps_bravo_body), style = MaterialTheme.typography.bodyLarge)
                TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.first_steps_close)) }
            }
            is FirstStepsCard.Steps -> {
                ClayCardTitle(stringResource(R.string.first_steps_title))
                Text(stringResource(R.string.first_steps_body), style = MaterialTheme.typography.bodyMedium, color = muted)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    card.lines.forEach { line ->
                        StepLine(
                            line,
                            when (line.step) {
                                FirstStep.Photo -> onPhoto
                                FirstStep.Tastes -> onTastes
                                FirstStep.Reaction -> onReaction
                            },
                        )
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onLater, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.first_steps_later)) }
                    TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.first_steps_never)) }
                }
            }
        }
    }
}

@Composable
private fun StepLine(line: FirstStepLine, onOpen: () -> Unit) {
    val label = stringResource(
        when (line.step) {
            FirstStep.Photo -> R.string.first_steps_photo
            FirstStep.Tastes -> R.string.first_steps_tastes
            FirstStep.Reaction -> R.string.first_steps_reaction
        },
    )
    val state = stringResource(if (line.done) R.string.first_steps_done else R.string.first_steps_to_do)
    Row(
        // A gesture done is read as one line with its state; one to do keeps its link, which says it.
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .then(if (line.done) Modifier.semantics(mergeDescendants = true) { stateDescription = state } else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            if (line.done) Icons.Filled.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
            contentDescription = null, // The state description says it.
            tint = if (line.done) MaterialTheme.colorScheme.primary else FamiliaClay.colors.onTintVariant(ClayTint.Family),
            modifier = Modifier.size(24.dp),
        )
        if (line.done) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        } else {
            ClayLink(label, onOpen, Modifier.weight(1f).semantics { stateDescription = state })
        }
    }
}

@FamiliaPreviews
@Composable
private fun FirstStepsCardPreview() {
    FamiliaTheme {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            FirstStepsCardContent(
                FirstStepsCard.Steps(
                    listOf(
                        FirstStepLine(FirstStep.Photo, done = true),
                        FirstStepLine(FirstStep.Tastes, done = false),
                        FirstStepLine(FirstStep.Reaction, done = false),
                    ),
                ),
                {}, {}, {}, {}, {},
            )
            FirstStepsCardContent(FirstStepsCard.Bravo, {}, {}, {}, {}, {})
        }
    }
}
