package fr.familia.app.feature.trips.documents

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.LocalActivity
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.OFFLINE_DAYS_AHEAD
import fr.familia.app.core.data.OfflineDocumentStore
import fr.familia.app.core.data.OfflineDocuments
import fr.familia.app.core.data.OfflineKeptTrips
import fr.familia.app.core.data.OfflineReason
import fr.familia.app.core.data.TripDocument
import fr.familia.app.core.data.TripDocumentKind
import fr.familia.app.core.data.TripDocuments
import fr.familia.app.core.data.offlineReason
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Trip
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamPastels
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.titleFontFamily
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.HouseholdMemberPicker
import fr.familia.app.core.ui.PickGroup
import fr.familia.app.core.ui.SkeletonList
import fr.familia.app.core.ui.form.ChoiceTile
import fr.familia.app.core.ui.form.onOneLine
import fr.familia.app.core.ui.form.oneLineField
import fr.familia.app.core.ui.form.oneLineFieldAction
import fr.familia.app.core.ui.form.oneLineFieldMaxLines
import fr.familia.app.core.ui.householdState
import fr.familia.app.core.ui.toggleHousehold
import fr.familia.app.core.viewas.LocalViewAs
import fr.familia.app.feature.trips.TripPage
import fr.familia.app.feature.trips.TripPageAction
import fr.familia.app.feature.trips.detail.TripDetailUiState
import fr.familia.app.feature.trips.detail.TripDetailViewModel
import fr.familia.app.feature.trips.detail.TripNotLoaded
import fr.familia.app.feature.trips.detail.TripPathColors
import fr.familia.app.feature.trips.joinNames
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** « Documents » of [tripId] (récit 105, règle 41), for those who go only. */
@Composable
fun TripDocumentsRoute(container: AppContainer?, currentMember: Member, tripId: String, onBack: () -> Unit) {
    val detail: TripDetailViewModel = viewModel(
        key = "trip-documents-$tripId",
        factory = viewModelFactory {
            initializer { TripDetailViewModel(container?.tripRepository, container?.memberRepository, currentMember.id, tripId) }
        },
    )
    val documents: TripDocumentsViewModel = viewModel(
        key = "trip-documents-list-$tripId",
        factory = viewModelFactory { initializer { TripDocumentsViewModel(container?.tripDocumentRepository, tripId, currentMember) } },
    )
    val trip by detail.uiState.collectAsStateWithLifecycle()
    val state by documents.state.collectAsStateWithLifecycle()
    val sending by documents.sending.collectAsStateWithLifecycle()
    val problem by documents.problem.collectAsStateWithLifecycle()
    val shown = trip as? TripDetailUiState.Success
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var picked by remember { mutableStateOf<PickedFile.Ok?>(null) }
    var sharing by remember { mutableStateOf<TripDocument?>(null) }
    // The documents being fetched, to say so on their own row (VOB-21).
    var opening by remember { mutableStateOf(emptySet<String>()) }
    val people = shown?.people.orEmpty()
    val households = shown?.households.orEmpty()
    val groups = remember(people, households, currentMember) { travellerGroups(people, households, currentMember) }

    // Sans réseau (récit 137): the copies of this phone, and whether this trip has them.
    val store = remember(context) { OfflineDocumentStore.of(context) }
    val keptTrips = remember(context) { OfflineKeptTrips.of(context) }
    val changes by store.changes.collectAsStateWithLifecycle()
    val keptVersion by keptTrips.version.collectAsStateWithLifecycle()
    val today = shown?.today
    val offline = remember(shown?.trip, today, keptVersion, changes, state) {
        val shownTrip = shown?.trip
        if (shownTrip == null || today == null) {
            null
        } else {
            offlineLook(shownTrip, currentMember.id, today, keptTrips.of(currentMember.id), (state as? DocumentsState.Ready)?.documents.orEmpty()) { document ->
                store.isAvailable(currentMember.id, tripId, document)
            }
        }
    }
    // A document added or shared while here: the copy follows on Wi-Fi.
    val listed = (state as? DocumentsState.Ready)?.documents?.map { it.id }
    val viewingAs = LocalViewAs.current.viewed != null
    LaunchedEffect(offline?.reason, listed) {
        if (offline?.reason != null && !viewingAs) OfflineDocuments.schedule(context, currentMember.id)
    }

    // A file opened last time stays in the cache only until the screen comes back.
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { openedFolder(context).listFiles()?.forEach { it.delete() } } }

    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            when (val file = withContext(Dispatchers.IO) { readPicked(context, uri) }) {
                is PickedFile.Ok -> picked = file
                is PickedFile.Refused -> documents.refuse(file.problem)
            }
        }
    }

    TripDocumentsScreen(
        // Only those who go: a follower who opens the link sees nothing of it.
        loading = shown == null || state == DocumentsState.Loading,
        allowed = shown?.isParticipant == true,
        state = state,
        sending = sending,
        problem = problem,
        canDelete = { document -> canDeleteDocument(document, currentMember, shown?.canManage == true) },
        people = people,
        meId = currentMember.id,
        tripState = trip,
        onRetryTrip = detail::retry,
        onRetry = documents::retry,
        onShare = { document -> sharing = document },
        onAdd = { pick.launch(TripDocumentTypes) },
        opening = opening,
        onOpen = { document ->
            if (document.id !in opening) scope.launch {
              opening += document.id
              try {
                // The copy of the phone first: it opens without network.
                val copy = store.file(currentMember.id, tripId, document)
                val file = if (withContext(Dispatchers.IO) { store.isAvailable(currentMember.id, tripId, document) }) {
                    copy
                } else {
                    val bytes = documents.bytes(document)
                    if (bytes == null) {
                        if (offline?.reason != null) documents.refuse(DocumentProblem.NotOfflineYet)
                        return@launch
                    }
                    withContext(Dispatchers.IO) {
                        File(openedFolder(context), "${document.id}.${document.type.extension}").apply { writeBytes(bytes) }
                    }
                }
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.photos", file)
                val view = Intent(Intent.ACTION_VIEW).setDataAndType(uri, document.type.contentType).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                try {
                    context.startActivity(view)
                } catch (_: ActivityNotFoundException) {
                    documents.refuse(DocumentProblem.NoViewer)
                }
              } finally {
                opening -= document.id
              }
            }
        },
        onDelete = documents::delete,
        onDismissProblem = documents::dismissProblem,
        onBack = onBack,
        offline = offline,
        onKeepOffline = { OfflineDocuments.keep(context, currentMember.id, tripId) },
    )
    picked?.let { file ->
        AddDocumentDialog(
            suggested = file.title,
            groups = groups,
            onConfirm = { title, kind, others ->
                picked = null
                documents.add(file, title, kind, others)
            },
            onDismiss = { picked = null },
        )
    }
    sharing?.let { document ->
        ShareDialog(
            title = document.title,
            groups = groups,
            initial = sharedOthers(document, people.map { it.id }),
            onConfirm = { others ->
                sharing = null
                documents.share(document, others)
            },
            onDismiss = { sharing = null },
        )
    }
}

/** Stateless. [allowed] is false for someone who does not go: nothing of the documents shows. */
@Composable
fun TripDocumentsScreen(
    loading: Boolean,
    allowed: Boolean,
    state: DocumentsState,
    sending: Boolean,
    problem: DocumentProblem?,
    canDelete: (TripDocument) -> Boolean,
    onAdd: () -> Unit,
    onOpen: (TripDocument) -> Unit,
    onDelete: (TripDocument) -> Unit,
    onDismissProblem: () -> Unit,
    onBack: () -> Unit,
    /** Those who go, for the faces under a shared document (DESIGN-105). */
    people: List<Member> = emptyList(),
    meId: String? = null,
    /** « Partager… » under my own documents; null: no change. */
    onShare: ((TripDocument) -> Unit)? = null,
    /** Sans réseau (récit 137); null: nothing said. */
    offline: OfflineLook? = null,
    onKeepOffline: () -> Unit = {},
    /** The trip: until it is read, [allowed] is not known (VOB-05). */
    tripState: TripDetailUiState? = null,
    onRetryTrip: () -> Unit = {},
    /** « Réessayer » when the documents failed to load. */
    onRetry: () -> Unit = {},
    /** The documents being opened, by their id. */
    opening: Set<String> = emptySet(),
) {
    var deleting by remember { mutableStateOf<TripDocument?>(null) }
    // Fiche F3: the light blue page, the rows in white, « Ajouter un document » the full button at the bottom.
    val action = if (allowed && !loading) {
        TripPageAction(
            text = stringResource(if (sending) R.string.documents_sending else R.string.documents_add),
            onClick = onAdd,
            enabled = !sending && state is DocumentsState.Ready,
            busy = sending,
        )
    } else {
        null
    }
    TripPage(title = stringResource(R.string.documents_title), onBack = onBack, action = action) {
        // Whether this member goes is known only once the trip is read (VOB-05): until then, its
        // skeleton or its error, never « réservés à ceux qui partent ».
        if (tripState != null && tripState !is TripDetailUiState.Success) {
            TripNotLoaded(tripState, onRetryTrip, onBack)
            return@TripPage
        }
        if (loading && allowed) {
            SkeletonList()
            return@TripPage
        }
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!allowed) {
                Text(stringResource(R.string.documents_not_allowed), fontSize = FamSize.Body)
                return@Column
            }
            Text(stringResource(R.string.documents_intro), fontSize = FamSize.Text, color = TripPathColors.Ink.copy(alpha = 0.8f))
            Text(stringResource(R.string.documents_limits), fontSize = FamSize.Note, color = TripPathColors.Ink.copy(alpha = 0.7f))
            offline?.let { OfflineLine(it, onKeepOffline) }
            problem?.let { shownProblem ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                    Text(
                        stringResource(problemText(shownProblem)),
                        color = DocumentRed,
                        fontSize = FamSize.Text,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    FamTextButton(stringResource(R.string.documents_ok), onClick = onDismissProblem)
                }
            }
            when (state) {
                DocumentsState.Loading -> Unit
                DocumentsState.Failed -> ErrorState(onRetry = onRetry, inCard = true, title = stringResource(R.string.documents_not_loaded))
                is DocumentsState.Ready -> {
                    if (state.documents.isEmpty()) {
                        Text(stringResource(R.string.documents_empty), fontSize = FamSize.Body)
                    }
                    TripDocumentKind.entries.forEach { kind ->
                        val ofKind = state.documents.filter { it.kind == kind }
                        if (ofKind.isNotEmpty()) {
                            Text(
                                stringResource(kindHeading(kind)),
                                fontFamily = titleFontFamily,
                                fontSize = FamSize.Lead,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                            )
                            ofKind.forEach { document ->
                                DocumentRow(
                                    document,
                                    faces = document.sharedWith.filter { it != document.ownerId }.mapNotNull { id -> people.firstOrNull { it.id == id } },
                                    onOpen = { onOpen(document) },
                                    onDelete = if (canDelete(document)) ({ deleting = document }) else null,
                                    onShare = if (onShare != null && document.ownerId == meId) ({ onShare(document) }) else null,
                                    offline = offline?.takeIf { it.reason != null }?.let { document.id in it.available },
                                    meId = meId,
                                    opening = document.id in opening,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    deleting?.let { document ->
        FamConfirmDialog(
            title = stringResource(R.string.documents_delete_title),
            body = stringResource(R.string.documents_delete_body, document.title),
            confirm = stringResource(R.string.dialog_delete_document),
            dismiss = stringResource(R.string.documents_cancel),
            danger = true,
            onConfirm = { deleting = null; onDelete(document) },
            onDismiss = { deleting = null },
        )
    }
}

/** What the screen says of the documents without network (récit 137). */
data class OfflineLook(
    /** Why this trip has its documents on the phone; null: it does not. */
    val reason: OfflineReason?,
    /** The documents whose copy is whole on the phone. */
    val available: Set<String>,
    /** « Garder sans réseau » is offered: a trip one goes on, more than 14 days away. */
    val canKeep: Boolean,
)

/** [OfflineLook] of [trip] for [meId], [isAvailable] telling which copies are on the phone. */
fun offlineLook(trip: Trip, meId: String, today: LocalDate, kept: Set<String>, documents: List<TripDocument>, isAvailable: (TripDocument) -> Boolean): OfflineLook {
    val reason = offlineReason(trip, meId, today, kept)
    return OfflineLook(
        reason = reason,
        available = if (reason == null) emptySet() else documents.filter(isAvailable).map { it.id }.toSet(),
        canKeep = reason == null && meId in trip.participantIds && today < trip.startDate.minusDays(OFFLINE_DAYS_AHEAD),
    )
}

/** Under the limits: what happens to the documents without network, and « Garder sans réseau ». */
@Composable
private fun OfflineLine(look: OfflineLook, onKeep: () -> Unit) {
    when {
        look.reason == OfflineReason.Soon -> Text(stringResource(R.string.documents_offline_soon_hint), fontSize = FamSize.Note, color = TripPathColors.Ink.copy(alpha = 0.8f))
        look.reason == OfflineReason.Kept -> Text(stringResource(R.string.documents_offline_kept_hint), fontSize = FamSize.Note, color = TripPathColors.Ink.copy(alpha = 0.8f))
        look.canKeep -> Surface(shape = FamRadius.CardShape, color = Color.White, contentColor = TripPathColors.Ink, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.documents_offline_keep_hint), fontSize = FamSize.Note)
                FamButton(stringResource(R.string.documents_offline_keep), onClick = onKeep, modifier = Modifier.fillMaxWidth(), kind = FamButtonKind.Secondary)
            }
        }
    }
}

/** The green of « ✓ Disponible sans réseau », readable on white. */
private val OfflineGreen = Fam.Success

/** The pale blue of the square behind the icon, and the red of the ✕ (fiche F3). */
private val DocumentIconBlue = FamPastels[0]
private val DocumentRed = Fam.Danger

/**
 * A white row (vague 2 C): the round pastille of its kind, the title, « Ajouté par … · 2 déc. », who
 * sees it, and the menu ⋯ (Ouvrir, Partager… for its owner, Supprimer for who may). A touch opens it.
 */
@Composable
private fun DocumentRow(
    document: TripDocument,
    faces: List<Member>,
    onOpen: () -> Unit,
    onDelete: (() -> Unit)?,
    onShare: (() -> Unit)?,
    /** null: the trip is not kept without network; true: the copy is on the phone. */
    offline: Boolean? = null,
    meId: String? = null,
    opening: Boolean = false,
) {
    val openingText = stringResource(R.string.documents_opening)
    val open = stringResource(R.string.documents_open, document.title)
    val variant = TripPathColors.Ink.copy(alpha = 0.7f)
    Surface(shape = FamRadius.LargeShape, color = Color.White, contentColor = TripPathColors.Ink, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 72.dp)
                    .clickable(enabled = !opening, role = Role.Button, onClickLabel = open, onClick = onOpen)
                    .semantics { if (opening) stateDescription = openingText }
                    .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            ) {
                Box(Modifier.size(40.dp).background(DocumentIconBlue, CircleShape), contentAlignment = Alignment.Center) {
                    if (opening) {
                        CircularProgressIndicator(Modifier.size(24.dp), color = TripPathColors.Ink, strokeWidth = 3.dp)
                    } else {
                        Icon(kindIcon(document.kind), contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                }
                Column {
                    Text(document.title, fontSize = FamSize.Text, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(R.string.documents_by, document.ownerName, documentDay(document.createdAt) ?: document.type.extension.uppercase()),
                        fontSize = FamSize.Note,
                        color = variant,
                    )
                    Text(sharingText(document, faces, meId), fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = variant)
                    // Never a spinning wheel: the copy is there, or it is being prepared.
                    if (offline != null) {
                        Text(
                            stringResource(if (offline) R.string.documents_offline_ready else R.string.documents_offline_preparing),
                            fontSize = FamSize.Note,
                            fontWeight = FontWeight.Bold,
                            color = if (offline) OfflineGreen else variant,
                        )
                    }
                }
            }
            DocumentMenu(document.title, onOpen, onShare, onDelete)
        }
    }
}

/** « Privé : toi seul », « Privé », or « Partagé avec Lou et Sam » (vague 2 C), in words. */
@Composable
private fun sharingText(document: TripDocument, faces: List<Member>, meId: String?): String = when {
    document.isPrivate && document.ownerId == meId -> stringResource(R.string.documents_private_mine)
    document.isPrivate -> stringResource(R.string.documents_private)
    faces.isEmpty() -> stringResource(R.string.documents_shared_left)
    else -> stringResource(R.string.documents_shared_line, joinNames(faces.map { it.firstName }))
}

/** The ⋯ of a document (vague 2 C): Ouvrir, Partager… (its owner), Supprimer (who may), in a 56 dp round. */
@Composable
private fun DocumentMenu(title: String, onOpen: () -> Unit, onShare: (() -> Unit)?, onDelete: (() -> Unit)?) {
    var opened by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { opened = true }, modifier = Modifier.size(56.dp)) {
            Box(Modifier.size(44.dp).background(MenuRound, CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.MoreHoriz, contentDescription = stringResource(R.string.documents_more, title), tint = TripPathColors.Ink)
            }
        }
        DropdownMenu(expanded = opened, onDismissRequest = { opened = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.documents_menu_open)) },
                onClick = { opened = false; onOpen() },
                modifier = Modifier.heightIn(min = 56.dp),
            )
            if (onShare != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.documents_share)) },
                    onClick = { opened = false; onShare() },
                    modifier = Modifier.heightIn(min = 56.dp),
                )
            }
            if (onDelete != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.documents_delete_confirm), color = DocumentRed) },
                    onClick = { opened = false; onDelete() },
                    modifier = Modifier.heightIn(min = 56.dp),
                )
            }
        }
    }
}

/** « 2 déc. »: the day a document was added, in the phone's zone; null when not known yet. */
internal fun documentDay(createdAt: Instant?, zone: ZoneId = ZoneId.systemDefault()): String? =
    createdAt?.atZone(zone)?.format(DocumentDay)

private val DocumentDay: DateTimeFormatter = DateTimeFormatter.ofPattern("d\u00A0MMM", Locale.FRENCH)
private val MenuRound = Fam.Sand


/**
 * The title (from the name of the file), the kind and who reads it, before anything is sent: private
 * by default (DESIGN-105, décision de l'admin du 24/11), or shared with the travellers picked by household.
 */
@Composable
private fun AddDocumentDialog(suggested: String, groups: List<PickGroup>, onConfirm: (String, TripDocumentKind, Set<String>) -> Unit, onDismiss: () -> Unit) {
    var title by rememberSaveable { mutableStateOf(suggested) }
    var kind by rememberSaveable { mutableStateOf(TripDocumentKind.Ticket) }
    var shared by rememberSaveable { mutableStateOf(false) }
    var selected by rememberSaveable { mutableStateOf(emptyList<String>()) }
    FamConfirmDialog(
        title = stringResource(R.string.documents_add_title),
        confirm = stringResource(R.string.documents_send),
        dismiss = stringResource(R.string.documents_cancel),
        confirmEnabled = title.isNotBlank(),
        onConfirm = { onConfirm(title.trim(), kind, if (shared) selected.toSet() else emptySet()) },
        onDismiss = onDismiss,
        content = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.onOneLine().take(TripDocuments.TITLE_MAX) },
                    label = { Text(stringResource(R.string.documents_name)) },
                    keyboardOptions = KeyboardOptions(imeAction = oneLineFieldAction()),
                    singleLine = oneLineField(),
                    maxLines = oneLineFieldMaxLines(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TripDocumentKind.entries.forEach { option ->
                        RadioLine(stringResource(kindLabel(option)), option == kind) { kind = option }
                    }
                }
                SharingChoice(groups, shared, { shared = it }, selected.toSet(), { selected = it.toList() })
            }
        },
    )
}

/** « Partager… »: who reads [title] from now on. */
@Composable
private fun ShareDialog(title: String, groups: List<PickGroup>, initial: Set<String>, onConfirm: (Set<String>) -> Unit, onDismiss: () -> Unit) {
    var shared by rememberSaveable { mutableStateOf(initial.isNotEmpty()) }
    var selected by rememberSaveable { mutableStateOf(initial.toList()) }
    FamConfirmDialog(
        title = stringResource(R.string.documents_share_title, title),
        confirm = stringResource(R.string.documents_share_save),
        dismiss = stringResource(R.string.documents_cancel),
        onConfirm = { onConfirm(if (shared) selected.toSet() else emptySet()) },
        onDismiss = onDismiss,
        content = {
            Column {
                SharingChoice(groups, shared, { shared = it }, selected.toSet(), { selected = it.toList() })
            }
        },
    )
}

/**
 * Who reads it: « Privé » (me alone) or « Partagé avec… »; shared, « Tous les voyageurs » ticks
 * everyone, then the travellers by household (HouseholdMemberPicker). Alone on the trip: private.
 */
@Composable
internal fun SharingChoice(groups: List<PickGroup>, shared: Boolean, onShared: (Boolean) -> Unit, selected: Set<String>, onSelected: (Set<String>) -> Unit) {
    Text(
        stringResource(R.string.documents_who),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
    )
    val everyone = groups.flatMap { group -> group.members.map { it.id } }
    if (everyone.isEmpty()) {
        Text(stringResource(R.string.documents_alone), style = MaterialTheme.typography.bodyMedium)
        return
    }
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        RadioLine(stringResource(R.string.documents_private_choice), !shared) { onShared(false) }
        RadioLine(stringResource(R.string.documents_shared_choice), shared) { onShared(true) }
    }
    if (shared) {
        val state = householdState(selected, everyone)
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .triStateToggleable(state = state, role = Role.Checkbox) { onSelected(toggleHousehold(selected, everyone)) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TriStateCheckbox(state = state, onClick = null)
            Text(stringResource(R.string.documents_all_travellers), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = 16.dp))
        }
        val others = stringResource(R.string.documents_others)
        HouseholdMemberPicker(
            groups = groups.map { if (it.name.isBlank()) it.copy(name = others) else it },
            selected = selected,
            onChange = onSelected,
        )
    }
}

/** One choice as a tile (refonte, DESIGN-57): no more radio buttons. */
@Composable
private fun RadioLine(label: String, selected: Boolean, onClick: () -> Unit) {
    ChoiceTile(
        title = label,
        selected = selected,
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        titleStyle = MaterialTheme.typography.bodyLarge,
    )
}

private val TripDocumentTypes = arrayOf("application/pdf", "image/jpeg", "image/png")

/** The cache folder shared through the FileProvider (res/xml/photo_paths.xml), emptied at each visit. */
private fun openedFolder(context: Context): File = File(context.cacheDir, "documents").apply { mkdirs() }

/** Reads a picked file, no more than one byte over the limit. */
private fun readPicked(context: Context, uri: Uri): PickedFile {
    val resolver = context.contentResolver
    val name = runCatching {
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
    val bytes = runCatching {
        resolver.openInputStream(uri)?.use { input -> input.readNBytesCompat((TripDocuments.MAX_BYTES + 1).toInt()) }
    }.getOrNull()
    return checkPicked(resolver.getType(uri), name, bytes)
}

private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    while (out.size() < max) {
        val read = read(buffer, 0, minOf(buffer.size, max - out.size()))
        if (read < 0) break
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}

private fun problemText(problem: DocumentProblem): Int = when (problem) {
    DocumentProblem.TooBig -> R.string.documents_too_big
    DocumentProblem.WrongType -> R.string.documents_wrong_type
    DocumentProblem.AddFailed -> R.string.documents_add_failed
    DocumentProblem.OpenFailed -> R.string.documents_open_failed
    DocumentProblem.NoViewer -> R.string.documents_no_viewer
    DocumentProblem.DeleteFailed -> R.string.documents_delete_failed
    DocumentProblem.ShareFailed -> R.string.documents_share_failed
    DocumentProblem.NotOfflineYet -> R.string.documents_not_offline_yet
}

private fun kindHeading(kind: TripDocumentKind): Int = when (kind) {
    TripDocumentKind.Ticket -> R.string.documents_heading_tickets
    TripDocumentKind.Booking -> R.string.documents_heading_bookings
    TripDocumentKind.Paper -> R.string.documents_heading_papers
}

private fun kindLabel(kind: TripDocumentKind): Int = when (kind) {
    TripDocumentKind.Ticket -> R.string.documents_kind_ticket
    TripDocumentKind.Booking -> R.string.documents_kind_booking
    TripDocumentKind.Paper -> R.string.documents_kind_paper
}

private fun kindIcon(kind: TripDocumentKind): ImageVector = when (kind) {
    TripDocumentKind.Ticket -> Icons.Outlined.LocalActivity
    TripDocumentKind.Booking -> Icons.Outlined.Hotel
    TripDocumentKind.Paper -> Icons.Outlined.Lock
}
