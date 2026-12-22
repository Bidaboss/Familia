package fr.familia.app.feature.capsules

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.FamiliaApplication
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.CapsuleReadMarks
import fr.familia.app.core.data.PrefsCapsuleReadMarks
import fr.familia.app.core.model.Member
import fr.familia.app.core.photo.backgroundPhotoSender
import fr.familia.app.core.ui.AppMessages
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.Serializable

/*
 * La capsule temporelle (PRD, récit 39): a message sealed until a day, for chosen members. The
 * rules hide a sealed capsule from everyone but its author (firestore.rules, « Capsule
 * temporelle »), and the server opens it.
 */

@Serializable
data object CapsulesDestination

@Serializable
data class CapsuleDetailDestination(val capsuleId: String)

@Serializable
data object CapsuleEditDestination

@Composable
fun CapsulesRoute(container: AppContainer?, currentMember: Member, onOpen: (String) -> Unit, onBack: () -> Unit, onAdd: (() -> Unit)? = null) {
    val marks = rememberReadMarks(container, currentMember)
    val viewModel: CapsulesViewModel = viewModel(
        factory = viewModelFactory { initializer { CapsulesViewModel(container?.capsuleRepository, container?.memberRepository, currentMember.id, marks) } },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CapsulesScreen(state, onBack, onOpen = onOpen, onAdd = onAdd, onRetry = viewModel::retry)
}

/** A removed capsule closes its page. */
@Composable
fun CapsuleDetailRoute(container: AppContainer?, currentMember: Member, capsuleId: String, onBack: () -> Unit) {
    val marks = rememberReadMarks(container, currentMember)
    val viewModel: CapsuleDetailViewModel = viewModel(
        key = "capsule-$capsuleId",
        factory = viewModelFactory {
            initializer { CapsuleDetailViewModel(container?.capsuleRepository, container?.memberRepository, currentMember.id, capsuleId, readMarks = marks) }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val app = LocalContext.current
    LaunchedEffect(state) {
        if (state == CapsuleDetailUiState.Removed) {
            AppMessages.say(app, R.string.capsule_removed)
            onBack()
        }
    }
    CapsuleDetailScreen(state, viewModel::remove, onBack, onOpenEnvelope = viewModel::openEnvelope, onRetry = viewModel::retry)
}

/** What one opened from its envelope (récit 132), on this phone; none without Firebase (previews). */
@Composable
private fun rememberReadMarks(container: AppContainer?, member: Member): CapsuleReadMarks? {
    val context = LocalContext.current
    return remember(container, member.id) { container?.let { PrefsCapsuleReadMarks(context, member.id) } }
}

/** A sealed capsule opens at once; it can never be changed afterwards. */
@Composable
fun CapsuleEditRoute(container: AppContainer?, currentMember: Member, onSealed: (String) -> Unit, onBack: () -> Unit) {
    val online = (LocalContext.current.applicationContext as? FamiliaApplication)?.networkMonitor?.isOnline ?: flowOf(true)
    val context = LocalContext.current.applicationContext
    val viewModel: CapsuleEditViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                CapsuleEditViewModel(
                    container?.capsuleRepository,
                    container?.memberRepository,
                    container?.photoUploader,
                    currentMember.id,
                    savedState = createSavedStateHandle(),
                    isOnline = online,
                    storage = container?.photoStorage,
                    background = backgroundPhotoSender(container, context),
                )
            }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state) {
        (state as? CapsuleEditUiState.Done)?.let {
            AppMessages.say(context, R.string.capsule_sealed_done)
            onSealed(it.capsuleId)
        }
    }
    val actions = CapsuleEditActions(
        onText = viewModel::setText,
        onToggleRecipient = viewModel::toggleRecipient,
        onRecipients = viewModel::setRecipients,
        onOpenAt = viewModel::setOpenAt,
        onAddPhotos = viewModel::addPhotos,
        onRemovePhoto = viewModel::removePhoto,
        onNext = viewModel::next,
        onPrevious = { viewModel.previous() },
        onShortcut = viewModel::setShortcut,
        onAskSeal = viewModel::askSeal,
        onCancelSeal = viewModel::cancelSeal,
        onSeal = viewModel::seal,
        onRetry = viewModel::retry,
    )
    CapsuleEditScreen(state, actions, onBack)
}
