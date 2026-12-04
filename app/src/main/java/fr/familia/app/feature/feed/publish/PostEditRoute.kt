package fr.familia.app.feature.feed.publish

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.FamiliaApplication
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.place.AndroidPlaceLocator
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.PaperTheme
import fr.familia.app.core.ui.rememberTick
import fr.familia.app.core.video.AndroidVideoPublisher
import fr.familia.app.core.viewas.ViewAsContainer
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * « Publier dans la gazette » in a sheet that rises from the bottom over the gazette, still seen
 * darkened above it (prototype, retour du 26/11: never a page). Closed by ✕, by a touch on the
 * gazette, or by « retour »; when something would be lost, it asks first. [postId] set: « Modifier
 * le texte », the same sheet already filled. [onClose] once it is gone, published or not.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostEditSheet(
    container: AppContainer?,
    currentMember: Member,
    postId: String?,
    onClose: () -> Unit,
    /** « 📊 Sondage »: the sheet goes, then « Nouveau sondage » opens; null for who cannot ask one. */
    onNewPoll: (() -> Unit)? = null,
    /** Opened by « Partager … » of the défi of the month: its chip is on from the start (récit 35 ter). */
    withDefi: Boolean = false,
) {
    val app = LocalContext.current.applicationContext
    val online = (app as? FamiliaApplication)?.networkMonitor?.isOnline ?: flowOf(true)
    // One form per opening of the sheet (kept through a turn of the phone): what was undone and left
    // (the défi chip off, then the sheet closed) does not come back at the next « Publier » (l'admin, 01/12).
    val opening = rememberSaveable { java.util.UUID.randomUUID().toString() }
    val viewModel: PostEditViewModel = viewModel(
        key = "gazettePost-$postId-$withDefi-$opening",
        factory = viewModelFactory {
            initializer {
                PostEditViewModel(
                    container?.gazettePostRepository, container?.memberRepository, container?.photoUploader, currentMember.id, postId, online,
                    locator = container?.placeLocator,
                    defis = container?.defiRepository,
                    events = container?.eventRepository,
                    withDefi = withDefi,
                    // Videos only where publishing is possible (not in « Voir comme »): récit 120.
                    videos = container?.gazettePostRepository?.takeIf { container !is ViewAsContainer }?.let { AndroidVideoPublisher(app) },
                    // The photos go in the background (AUDIT-8): the publication arrives even if the app is closed.
                    background = container?.gazettePostRepository?.takeIf { container !is ViewAsContainer }?.let { WorkManagerGazetteSender(app) },
                )
            }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // The location permission is asked « pendant l'utilisation de l'appli », only when the member wants it.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) viewModel.locate() else viewModel.locationRefused()
    }
    val locator = container?.placeLocator
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    // « 📊 Sondage » with something written: what was written goes only once the member says so.
    var leaveForPoll by rememberSaveable { mutableStateOf(false) }
    val keep by rememberUpdatedState(hasChanges(state) || (state as? PostEditUiState.Editing)?.isSaving == true)
    val saving by rememberUpdatedState((state as? PostEditUiState.Editing)?.isSaving == true)
    val sheet = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { value ->
            // A swipe, a touch on the gazette or « retour » with something written: ask, stay open.
            if (value == SheetValue.Hidden && keep) {
                if (!saving) confirmLeave = true
                false
            } else {
                true
            }
        },
    )
    val scope = rememberCoroutineScope()
    val close: () -> Unit = { scope.launch { sheet.hide() }.invokeOnCompletion { onClose() } }
    // Published: a short vibration as the sheet goes (audit design).
    val tick = rememberTick()
    LaunchedEffect(state) {
        if (state == PostEditUiState.Done) {
            tick()
            close()
        }
    }
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheet,
        shape = RoundedCornerShape(topStart = FamRadius.Large, topEnd = FamRadius.Large),
        containerColor = SheetCream,
        contentColor = SheetBrown,
    ) {
        // A light sheet whatever the theme, like the prototype.
        PaperTheme {
            PostEditScreen(
                state = state,
                onText = viewModel::setText,
                onAddPhotos = viewModel::addPhotos,
                onRemovePhoto = viewModel::removePhoto,
                onMentions = viewModel::setMentions,
                onSave = viewModel::save,
                onDismissFailure = viewModel::dismissFailure,
                onCancelSending = viewModel::cancelSending,
                onClose = { if (hasChanges(state)) confirmLeave = true else close() },
                onLocate = locator?.let { place ->
                    { if (place.hasPermission()) viewModel.locate() else permission.launch(AndroidPlaceLocator.PERMISSIONS) }
                },
                onRemovePlace = viewModel::removePlace,
                onToggleDefi = viewModel::toggleDefi,
                onChooseEvent = viewModel::chooseEvent,
                videos = if (viewModel.canPublishVideos) {
                    PostVideoActions(viewModel::addVideos, viewModel::removeVideo, viewModel::setVideosWifiOnly)
                } else {
                    null
                },
                onPoll = onNewPoll?.let { open ->
                    {
                        if (hasChanges(state)) {
                            leaveForPoll = true
                            confirmLeave = true
                        } else {
                            scope.launch { sheet.hide() }.invokeOnCompletion { onClose(); open() }
                        }
                    }
                },
            )
        }
    }
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = {
                confirmLeave = false
                leaveForPoll = false
            },
            title = { Text(stringResource(R.string.gazette_post_leave_title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmLeave = false
                        leaveForPoll = false
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.member_leave_keep)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        confirmLeave = false
                        // Leaving: what was written goes, the sheet closes (then « Nouveau sondage » when asked).
                        onClose()
                        if (leaveForPoll) onNewPoll?.invoke()
                        leaveForPoll = false
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.member_leave_discard)) }
            },
        )
    }
}
