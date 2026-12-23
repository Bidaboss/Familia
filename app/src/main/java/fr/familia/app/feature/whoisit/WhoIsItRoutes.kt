package fr.familia.app.feature.whoisit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.FamiliaApplication
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.ui.LocalIsOwner
import fr.familia.app.core.viewas.LocalViewAs
import kotlinx.coroutines.flow.flowOf
import kotlinx.serialization.Serializable
import fr.familia.app.core.photo.backgroundPhotoSender

@Serializable
data object WhoIsItDestination

@Serializable
data class WhoIsItPostDestination(val postId: String)

@Serializable
data object WhoIsItEditDestination

@Composable
private fun rememberMemory(): WhoIsItMemory {
    val context = LocalContext.current
    return remember(context) { WhoIsItPreferences(context.applicationContext) }
}

@Composable
private fun postViewModel(container: AppContainer?, currentMember: Member, postId: String): WhoIsItPostViewModel {
    val memory = rememberMemory()
    val viewingAs = LocalViewAs.current.viewed != null
    val isOwner = LocalIsOwner.current
    return viewModel(
        key = "whoIsIt-$postId-${currentMember.id}-$viewingAs",
        factory = viewModelFactory {
            initializer {
                WhoIsItPostViewModel(
                    container?.whoIsItRepository,
                    currentMember.id,
                    currentMember.firstName,
                    postId,
                    isOwner,
                    canWrite = !viewingAs,
                    memory = memory,
                    family = container?.memberRepository?.observeFamily() ?: flowOf(null),
                )
            }
        },
    )
}

private fun actionsOf(viewModel: WhoIsItPostViewModel) = WhoIsItActions(
    onWho = viewModel::setWho,
    onYear = viewModel::setYear,
    onGuess = viewModel::guess,
    onDontKnow = viewModel::dontKnow,
    onEdit = viewModel::editGuess,
    onCancelEdit = viewModel::cancelEdit,
    onCorrect = viewModel::correct,
    onHint = viewModel::setHint,
    onSaveCorrection = viewModel::saveCorrection,
    onRevealNow = viewModel::revealNow,
    onPostpone = viewModel::postpone,
    onRevealEarly = viewModel::setRevealEarly,
)

@Composable
fun WhoIsItListRoute(container: AppContainer?, onOpen: (String) -> Unit, onAdd: () -> Unit, onBack: () -> Unit, meId: String = "") {
    val viewModel: WhoIsItListViewModel = viewModel(factory = viewModelFactory { initializer { WhoIsItListViewModel(container?.whoIsItRepository) } })
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val viewingAs = LocalViewAs.current.viewed != null
    WhoIsItListScreen(state, onOpen, onAdd = if (viewingAs) null else onAdd, onBack = onBack, meId = meId, onRetry = viewModel::retry)
}

/** A removed photo closes its page. */
@Composable
fun WhoIsItPostRoute(container: AppContainer?, currentMember: Member, postId: String, onBack: () -> Unit) {
    val viewModel = postViewModel(container, currentMember, postId)
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (state is WhoIsItPostUiState.Ready) seen = true
        if (seen && state == WhoIsItPostUiState.Missing) onBack()
    }
    WhoIsItPostScreen(state, actionsOf(viewModel), onDelete = viewModel::delete, onBack = onBack, onRetry = viewModel::retry)
}

/** The published photo opens in place of the form. */
@Composable
fun WhoIsItEditRoute(container: AppContainer?, currentMember: Member, onPublished: (String) -> Unit, onBack: () -> Unit) {
    val online = (LocalContext.current.applicationContext as? FamiliaApplication)?.networkMonitor?.isOnline ?: flowOf(true)
    val context = LocalContext.current.applicationContext
    val viewModel: WhoIsItEditViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                WhoIsItEditViewModel(
                    container?.whoIsItRepository,
                    container?.photoUploader,
                    currentMember.id,
                    currentMember.firstName,
                    savedState = createSavedStateHandle(),
                    isOnline = online,
                    storage = container?.photoStorage,
                    background = backgroundPhotoSender(container, context),
                )
            }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state) { (state as? WhoIsItEditUiState.Done)?.let { onPublished(it.postId) } }
    val editing = state as? WhoIsItEditUiState.Editing ?: return
    val actions = WhoIsItEditActions(
        onPhoto = viewModel::setPhoto,
        onHint = viewModel::setHint,
        onWho = viewModel::setWho,
        onYear = viewModel::setYear,
        onReveal = viewModel::setReveal,
        onRevealDay = viewModel::setRevealDay,
        onRevealEarly = viewModel::setRevealEarly,
        onPublish = viewModel::publish,
    )
    WhoIsItEditScreen(editing, actions, onBack, revealDay = viewModel.revealDay(editing.form), revealDays = viewModel.revealDays())
}

// --- The Accueil (DESIGN-11: a chip that opens its card under the row) ----------------------------
