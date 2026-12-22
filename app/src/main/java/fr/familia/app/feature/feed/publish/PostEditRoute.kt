package fr.familia.app.feature.feed.publish

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.FamiliaApplication
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.grimace.AndroidGrimaceStudio
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Poll
import fr.familia.app.core.place.AndroidPlaceLocator
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.PaperTheme
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.UnsavedWork
import fr.familia.app.core.ui.rememberTick
import fr.familia.app.core.video.AndroidVideoPublisher
import fr.familia.app.core.viewas.ViewAsContainer
import fr.familia.app.feature.polls.edit.PollEditUiState
import fr.familia.app.feature.polls.edit.PollEditViewModel
import fr.familia.app.feature.polls.rememberPlanned
import fr.familia.app.feature.tales.TaleSheetActions
import fr.familia.app.feature.tales.TaleSheetScreen
import fr.familia.app.feature.tales.TaleSheetUiState
import fr.familia.app.feature.tales.TaleSheetViewModel
import fr.familia.app.feature.tales.rememberTaleRow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * « Ajouter des grimaces » on a photo of an album (l'admin, 20/12): opens « Publier » on a copy of the
 * photo at [path] in Storage, the editor of grimaces at once. Null where nothing may be published
 * (« Voir comme », previews).
 */
val LocalAddGrimaces = staticCompositionLocalOf<((path: String) -> Unit)?> { null }

/**
 * « Publier dans la gazette » in a sheet that rises from the bottom over the gazette, still seen
 * darkened above it (prototype, retour du 26/11: never a page). Closed by ✕, by a touch on the
 * gazette, or by « retour »; when something would be lost, it asks first. [postId] set: « Modifier
 * le texte », the same sheet already filled. [onClose] once it is gone, published or not.
 * « 📊 Faire un sondage » turns the sheet into the poll on the spot (spec v1 du 05/12): no page of
 * its own any more, and what was written stays for « Revenir au mot simple ».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostEditSheet(
    container: AppContainer?,
    currentMember: Member,
    postId: String?,
    onClose: () -> Unit,
    /** « 📊 Faire un sondage » is offered: only to who may ask one, and never in a modification. */
    canPoll: Boolean = false,
    /** Opened by « Partager … » of the défi of the month: its box is ticked from the start (récit 35 ter). */
    withDefi: Boolean = false,
    /** Photos shared from another app (récit 146): the new publication opens with them. */
    sharedPhotos: List<String> = emptyList(),
    /** A video shared from the gallery (AUDIT-4): the new publication opens with it. */
    sharedVideos: List<String> = emptyList(),
    /** Opened by « Écrire la suite » of the tile or of Ma journée: straight to the story (maquette D). */
    withTale: Boolean = false,
    /** « Ajouter des grimaces » on a photo of an album (l'admin, 20/12): [sharedPhotos] holds its local copy. */
    fromAlbum: Boolean = false,
    /** The file of that photo of the album in Storage (DEV-1). */
    albumPhotoPath: String? = null,
) {
    val app = LocalContext.current.applicationContext
    val online = (app as? FamiliaApplication)?.networkMonitor?.isOnline ?: flowOf(true)
    // One form per opening of the sheet (kept through a turn of the phone): what was undone and left
    // (the défi unticked, then the sheet closed) does not come back at the next « Publier » (l'admin, 01/12).
    val opening = rememberSaveable { java.util.UUID.randomUUID().toString() }
    val viewModel: PostEditViewModel = viewModel(
        key = "gazettePost-$postId-$withDefi-$opening-${sharedPhotos.hashCode()}-${sharedVideos.hashCode()}-$fromAlbum",
        factory = viewModelFactory {
            initializer {
                PostEditViewModel(
                    container?.gazettePostRepository, container?.memberRepository, container?.photoUploader, currentMember.id, postId, online,
                    locator = container?.placeLocator,
                    defis = container?.defiRepository,
                    events = container?.eventRepository,
                    withDefi = withDefi,
                    // Videos only where publishing is possible (not in « Voir comme »): récit 120.
                    videos = container?.gazettePostRepository?.takeIf { container !is ViewAsContainer }?.let { AndroidVideoPublisher(app, container?.openFamilyId) },
                    // The photos go in the background (AUDIT-8): the publication arrives even if the app is closed.
                    background = container?.gazettePostRepository?.takeIf { container !is ViewAsContainer }?.let { WorkManagerGazetteSender(app) },
                    sharedPhotos = sharedPhotos.takeIf { postId == null }.orEmpty(),
                    sharedVideos = sharedVideos.takeIf { postId == null }.orEmpty(),
                    // The grimaces on the photos (récit 160): a new publication, where publishing is possible.
                    grimaces = container?.gazettePostRepository?.takeIf { container !is ViewAsContainer && postId == null }?.let { AndroidGrimaceStudio(app) },
                    fromAlbum = fromAlbum && postId == null,
                    albumPhotoPath = albumPhotoPath?.takeIf { fromAlbum && postId == null },
                )
            }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // The poll in the sheet: made at the first « Faire un sondage », kept while the sheet is open.
    val pollAllowed = canPoll && postId == null
    var pollMode by rememberSaveable { mutableStateOf(false) }
    var pollOpened by rememberSaveable { mutableStateOf(false) }
    val pollViewModel: PollEditViewModel? = if (pollAllowed && pollOpened) {
        viewModel(
            key = "gazettePoll-$opening",
            factory = viewModelFactory {
                initializer {
                    PollEditViewModel(
                        container?.pollRepository, container?.memberRepository, currentMember.id,
                        savedState = createSavedStateHandle(),
                        defaultClosesInDays = 3,
                    )
                }
            },
        )
    } else {
        null
    }
    val pollState = pollViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val pollEditing = pollState as? PollEditUiState.Editing
    // « L'histoire sans fin » in the sheet (maquette A to F), like the poll: never in a modification.
    val taleRepository = container?.taleRepository
    val taleAllowed = postId == null && taleRepository != null
    var taleMode by rememberSaveable { mutableStateOf(withTale && taleAllowed) }
    var taleOpened by rememberSaveable { mutableStateOf(withTale && taleAllowed) }
    // From the row of Publier: « ‹ Revenir au mot simple » brings the text back.
    var taleFromRow by rememberSaveable { mutableStateOf(false) }
    val starters = stringArrayResource(R.array.tale_starters).toList()
    val taleViewModel: TaleSheetViewModel? = if (taleAllowed && taleOpened) {
        viewModel(
            key = "gazetteTale-$opening",
            factory = viewModelFactory {
                initializer { TaleSheetViewModel(taleRepository, container?.memberRepository, currentMember.id, starters) }
            },
        )
    } else {
        null
    }
    val taleState = taleViewModel?.uiState?.collectAsStateWithLifecycle()?.value
    val taleReady = taleState as? TaleSheetUiState.Ready
    val taleRow = if (taleAllowed) rememberTaleRow(taleRepository, currentMember.id) else null
    // The location permission is asked « pendant l'utilisation de l'appli », only when the member wants it.
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) viewModel.locate() else viewModel.locationRefused()
    }
    val locator = container?.placeLocator
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    val anyChanges = hasChanges(state) || pollEditing?.hasChanges == true || taleReady?.text?.isNotBlank() == true
    val anySaving = (state as? PostEditUiState.Editing)?.isSaving == true || pollEditing?.isSaving == true || taleReady?.sending == true
    // REG-101: the silent update waits while something is typed here.
    UnsavedWork.Track(anyChanges)
    val keep by rememberUpdatedState(anyChanges || anySaving)
    val saving by rememberUpdatedState(anySaving)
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
    // Published or sent: a short vibration as the sheet goes (audit design).
    val tick = rememberTick()
    LaunchedEffect(state, pollState, taleState) {
        if (state == PostEditUiState.Done || pollState == PollEditUiState.Done || taleState == TaleSheetUiState.Done) {
            tick()
            close()
        }
    }
    val days = pollEditing?.form?.takeIf { it.kind == Poll.Kind.Date }?.dates?.mapNotNull { it.day }?.distinct().orEmpty()
    val planned = rememberPlanned(container, currentMember.id, days)
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = sheet,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        containerColor = SheetCream,
        contentColor = SheetBrown,
        dragHandle = { BottomSheetDefaults.DragHandle(width = 40.dp, height = 5.dp, color = Fam.Ink) },
    ) {
        // A light sheet whatever the theme, like the prototype.
        PaperTheme {
            // « retour » in the poll: back to the text first.
            BackHandler(enabled = pollMode && !anySaving) { pollMode = false }
            BackHandler(enabled = taleMode && taleFromRow && !anySaving) { taleMode = false }
            val me = (state as? PostEditUiState.Editing)?.me
            if (taleMode && taleViewModel != null && me != null) {
                TaleSheetScreen(
                    me = me,
                    state = taleState ?: TaleSheetUiState.Loading,
                    actions = TaleSheetActions(
                        onText = taleViewModel::setText,
                        onChoose = taleViewModel::choose,
                        onWriteFor = taleViewModel::writeFor,
                        onSend = taleViewModel::send,
                        onPick = taleViewModel::pick,
                    ),
                    onBackToPost = if (taleFromRow) ({ taleMode = false }) else null,
                    onClose = { if (anyChanges) confirmLeave = true else close() },
                )
            } else if (pollMode && pollViewModel != null && me != null) {
                PollSheetScreen(
                    me = me,
                    state = pollState ?: PollEditUiState.Loading,
                    actions = PollSheetActions(
                        onChange = pollViewModel::update,
                        onAsked = pollViewModel::setAsked,
                        onShortcut = pollViewModel::applyShortcut,
                        onAddOption = pollViewModel::addOption,
                        onRemoveOption = pollViewModel::removeOption,
                        onSave = pollViewModel::save,
                    ),
                    onBackToPost = { pollMode = false },
                    onClose = { if (anyChanges) confirmLeave = true else close() },
                    planned = planned,
                )
            } else {
                PostEditScreen(
                    state = state,
                    onText = viewModel::setText,
                    onAddPhotos = viewModel::addPhotos,
                    onRemovePhoto = viewModel::removePhoto,
                    onMentions = viewModel::setMentions,
                    onSave = viewModel::save,
                    onDismissFailure = viewModel::dismissFailure,
                    onCancelSending = viewModel::cancelSending,
                    onClose = { if (anyChanges) confirmLeave = true else close() },
                    onLocate = locator?.let { place ->
                        { if (place.hasPermission()) viewModel.locate() else permission.launch(AndroidPlaceLocator.PERMISSIONS) }
                    },
                    onRemovePlace = viewModel::removePlace,
                    onToggleDefi = viewModel::toggleDefi,
                    onChooseEvent = viewModel::chooseEvent,
                    grimaces = if (viewModel.canGrimace) {
                        GrimaceActions(
                            onOpen = viewModel::openGrimaces,
                            onPhoto = viewModel::chooseGrimacePhoto,
                            onTarget = viewModel::chooseGrimaceTarget,
                            onToggle = viewModel::toggleGrimace,
                            onRemoveFace = viewModel::removeFaceGrimaces,
                            onClear = viewModel::clearGrimaces,
                            onUndo = viewModel::undoClearGrimaces,
                            onUndoOver = viewModel::forgetGrimacesUndo,
                            onFinish = viewModel::finishGrimaces,
                            onDrop = viewModel::dropGrimaces,
                            onPick = viewModel::pickGrimace,
                            onAdjust = viewModel::adjustGrimace,
                            onNudge = viewModel::nudgeGrimace,
                            onRemovePicked = viewModel::removePickedGrimace,
                            onKeepOriginals = viewModel::keepOriginals,
                        )
                    } else {
                        null
                    },
                    videos = if (viewModel.canPublishVideos) {
                        PostVideoActions(viewModel::addVideos, viewModel::removeVideo, viewModel::setVideosWifiOnly)
                    } else {
                        null
                    },
                    // « 📊 Faire un sondage »: the sheet becomes the poll, nothing written is lost.
                    onPoll = if (pollAllowed) ({
                        pollOpened = true
                        pollMode = true
                    }) else null,
                    taleRow = taleRow,
                    onTale = {
                        taleOpened = true
                        taleFromRow = true
                        taleMode = true
                    },
                )
            }
        }
    }
    if (confirmLeave) {
        FamConfirmDialog(
            title = stringResource(R.string.gazette_post_leave_title),
            confirm = stringResource(R.string.dialog_leave_discard),
            dismiss = stringResource(R.string.trip_leave_keep),
            danger = true,
            onConfirm = { confirmLeave = false; onClose() },
            onDismiss = { confirmLeave = false },
        )
    }
}
