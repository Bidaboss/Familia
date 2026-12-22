package fr.familia.app.feature.firststeps

import fr.familia.app.core.ui.FamDialogButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.viewas.LocalViewAs
import fr.familia.app.feature.home.MyDayLine
import fr.familia.app.feature.members.photo.MemberPhotoEditor

/** The state of « Mes premiers pas » and its gestures, for the line of the banner. */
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
