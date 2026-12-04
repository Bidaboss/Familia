package fr.familia.app.feature.feed.publish

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import fr.familia.app.R
import fr.familia.app.core.mention.MentionTextField
import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.model.MonthDefi
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.photo.keepPhotoAccess
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.FormSubmitButton
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.core.ui.Skeleton
import fr.familia.app.core.ui.SkeletonCard
import fr.familia.app.core.ui.SkeletonLine
import fr.familia.app.core.ui.SkeletonTitle
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.core.ui.form.FormOutlineButton
import fr.familia.app.core.ui.frenchDate

/** The brown of « Publier » and of the texts of the sheet (prototype, fiche M1): the ink of the glass pages. */
internal val SheetBrown = GlassColors.Brown

/**
 * The cream of the sheet, and the light outline of its field and its pills: the same as the glass
 * tiles of the other pages (habillage verre, l'admin 01/12). The sheet stays a sheet over the
 * gazette (retour du 26/11: never a page of its own).
 */
internal val SheetCream = GlassColors.Cream
private val SheetLine = GlassColors.Line

/** The count of the characters shows from 900 of the 1 000 (fiche M1, tranché le 26/11). */
internal const val COUNT_SHOWN_FROM = 900

/** Whether leaving now would lose what was written. */
fun hasChanges(state: PostEditUiState): Boolean {
    val editing = state as? PostEditUiState.Editing ?: return false
    return if (editing.isNew) {
        editing.form.text.isNotBlank() || editing.form.photos.isNotEmpty() || editing.form.videos.isNotEmpty() || editing.form.place != null
    } else {
        editing.form.text != editing.existing?.text
    }
}

/**
 * « Publier dans la gazette » (récit 117, fiche M1): the content of the sheet that rises over the
 * gazette (prototype, retour du 26/11: never a page of its own). Its title and ✕, a word, « 📷 Ajouter
 * une photo », « 📍 Dire où je suis », « ＠ Mentionner », « 📊 Sondage » (a « @ » typed in the text proposes the members
 * too), then « Publier » across the bottom, on as soon as there is a word or a photo. « Modifier le
 * texte » of one's own publication (fiche R4) is the same sheet, filled, its photos fixed. Stateless.
 */
@Composable
fun PostEditScreen(
    state: PostEditUiState,
    onText: (String) -> Unit,
    onAddPhotos: (List<String>) -> Unit,
    onRemovePhoto: (String) -> Unit,
    onMentions: (Set<String>) -> Unit,
    onSave: () -> Unit,
    onDismissFailure: () -> Unit,
    onCancelSending: () -> Unit,
    /** The ✕: the sheet asks first when something would be lost. */
    onClose: () -> Unit,
    /** « 📍 Dire où je suis » (récit 117); null: no position on this phone. */
    onLocate: (() -> Unit)? = null,
    onRemovePlace: () -> Unit = {},
    /** « 📊 Sondage » (l'admin, 30/11): leaves the sheet for « Nouveau sondage »; null: not offered. */
    onPoll: (() -> Unit)? = null,
    /** « 🏆 Défi · … » (récit 35 ter): on or off. */
    onToggleDefi: () -> Unit = {},
    /** « 🎬 Ajouter une vidéo » (récit 120); null: no video on this phone. */
    videos: PostVideoActions? = null,
    /** « 📅 Événement » (Albums v2): the photos go to the album of that event; null: none. */
    onChooseEvent: (String?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val editing = state as? PostEditUiState.Editing
    Column(modifier.fillMaxWidth().imePadding()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = ClaySpacing.screen, end = 4.dp),
        ) {
            Text(
                stringResource(if (editing?.isNew == false) R.string.gazette_post_edit_title else R.string.gazette_post_title),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                color = SheetBrown,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            IconButton(onClick = { if (editing?.isSaving != true) onClose() }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.gazette_post_close), tint = SheetBrown)
            }
        }
        Box(Modifier.weight(1f, fill = false)) {
            when (state) {
                PostEditUiState.Loading, PostEditUiState.Done -> Skeleton(Modifier.fillMaxWidth().padding(16.dp)) {
                    SkeletonCard {
                        SkeletonTitle()
                        SkeletonLine(0.9f)
                        SkeletonLine(0.7f)
                    }
                }
                PostEditUiState.Unavailable -> EmptyState(
                    icon = Icons.Outlined.EditNote,
                    title = stringResource(R.string.gazette_post_missing_title),
                    body = stringResource(R.string.gazette_post_missing_body),
                )
                is PostEditUiState.Editing -> Form(state, onText, onAddPhotos, onRemovePhoto, onMentions, onCancelSending, onLocate, onRemovePlace, onPoll, onToggleDefi, videos, onChooseEvent)
            }
        }
        editing?.let {
            // « Publier » across the bottom of the sheet: the form button, style D « verre crème » (DESIGN-GAZETTE-4).
            FormSubmitButton(
                stringResource(if (it.isNew) R.string.gazette_post_publish else R.string.gazette_post_save),
                onClick = onSave,
                enabled = it.canPublish,
                busy = it.isSaving,
                modifier = Modifier.padding(horizontal = ClaySpacing.screen, vertical = 12.dp),
            )
        }
    }
    editing?.failure?.let { failure ->
        AlertDialog(
            onDismissRequest = onDismissFailure,
            title = { Text(stringResource(R.string.gazette_post_failed_title)) },
            text = {
                Text(
                    stringResource(
                        when (failure) {
                            PostFailure.PhotoUnreadable -> R.string.goodnews_photo_unreadable
                            PostFailure.Failed -> R.string.gazette_post_failed
                            PostFailure.VideoTooLong -> R.string.gazette_post_video_too_long
                            PostFailure.VideoTooBig -> R.string.gazette_post_video_too_big
                            PostFailure.VideoUnreadable -> R.string.gazette_post_video_unreadable
                        },
                    ),
                )
            },
            confirmButton = { TextButton(onClick = onDismissFailure) { Text(stringResource(R.string.action_ok)) } },
        )
    }
}

/** What the sheet does with videos (récit 120): add, remove, and the Wi-Fi only setting. */
class PostVideoActions(
    val onAdd: (List<String>) -> Unit,
    val onRemove: (String) -> Unit,
    val onWifiOnly: (Boolean) -> Unit,
)

/** A pill of the sheet (prototype): light outline of 2 dp, brown bold text, 56 dp high. */
@Composable
private fun SheetPill(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = FamRadius.Circle,
        border = BorderStroke(2.dp, SheetLine),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = SheetBrown),
        modifier = Modifier.heightIn(min = 56.dp),
    ) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }
}

/** The chip of the défi of the month: a toggle, in the color of its ticket when on. */
@Composable
private fun DefiPill(offer: MonthDefi, on: Boolean, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        shape = FamRadius.Circle,
        border = BorderStroke(2.dp, if (on) offer.draft.color.bottom else SheetLine),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (on) offer.draft.color.top else Color.White,
            contentColor = if (on) Color.White else SheetBrown,
        ),
        modifier = Modifier
            .heightIn(min = 56.dp)
            .semantics { toggleableState = if (on) ToggleableState.On else ToggleableState.Off },
    ) {
        Text((if (on) "✓ " else "") + offer.chipLabel, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 2)
    }
}

/**
 * « 📅 Événement »: a menu of the events of the last days (title · date), and « Aucun événement ».
 * Chosen: « ✓ 📅 Repas de Noël », filled like the défi, and the photos go to its album, not to the
 * Moments of the month.
 */
@Composable
private fun EventPill(offers: List<PostEventOffer>, chosenId: String?, onChoose: (String?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val chosen = offers.firstOrNull { it.id == chosenId }
    Box {
        OutlinedButton(
            onClick = { open = true },
            shape = FamRadius.Circle,
            border = BorderStroke(2.dp, if (chosen != null) SheetBrown else SheetLine),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (chosen != null) SheetBrown else Color.White,
                contentColor = if (chosen != null) Color.White else SheetBrown,
            ),
            modifier = Modifier.heightIn(min = 56.dp),
        ) {
            Text(
                chosen?.let { stringResource(R.string.post_event_chosen, it.title) } ?: stringResource(R.string.post_event_chip),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = Color.White) {
            Text(
                stringResource(R.string.post_event_help),
                color = SheetBrown,
                fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            offers.forEach { offer ->
                DropdownMenuItem(
                    text = {
                        Text(
                            (if (offer.id == chosenId) "✓ " else "") + offer.title + " · " + frenchDate(offer.date, "d MMMM"),
                            fontSize = 16.sp,
                            fontWeight = if (offer.id == chosenId) FontWeight.Bold else FontWeight.Normal,
                            color = SheetBrown,
                        )
                    },
                    onClick = {
                        open = false
                        onChoose(offer.id)
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                )
            }
            if (chosen != null) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.post_event_none), fontSize = 16.sp, color = SheetBrown) },
                    onClick = {
                        open = false
                        onChoose(null)
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Form(
    state: PostEditUiState.Editing,
    onText: (String) -> Unit,
    onAddPhotos: (List<String>) -> Unit,
    onRemovePhoto: (String) -> Unit,
    onMentions: (Set<String>) -> Unit,
    onCancelSending: () -> Unit,
    onLocate: (() -> Unit)?,
    onRemovePlace: () -> Unit,
    onPoll: (() -> Unit)?,
    onToggleDefi: () -> Unit,
    videos: PostVideoActions?,
    onChooseEvent: (String?) -> Unit,
) {
    val form = state.form
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = ClaySpacing.screen, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(ClaySpacing.between),
    ) {
        // « Alix · Toute la famille le verra » (fiche M1).
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MemberAvatar(state.me, size = 40.dp)
            Column {
                Text(state.me.firstName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = SheetBrown)
                Text(stringResource(R.string.gazette_post_audience), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        val named = state.candidates.filter { it.id in form.mentionIds }
        var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(form.text, TextRange(form.text.length))) }
        val value = if (field.text == form.text) field else TextFieldValue(form.text, TextRange(form.text.length))
        MentionTextField(
            value = value,
            onChange = { next, stillNamed ->
                field = next
                if (next.text != form.text) onText(next.text)
                val ids = stillNamed.map { it.id }.toSet()
                if (ids != form.mentionIds) onMentions(ids)
            },
            groups = state.mentionGroups,
            chosen = named,
            label = null,
            placeholder = { Text(stringResource(R.string.gazette_post_hint)) },
            isError = PostFormError.TextTooLong in state.errors,
            supportingText = if (form.text.length >= COUNT_SHOWN_FROM) {
                { Text(stringResource(R.string.goodnews_text_count, form.text.length, GazettePost.TEXT_MAX)) }
            } else {
                null
            },
            minLines = 4,
            maxLength = GazettePost.TEXT_MAX,
            enabled = !state.isSaving,
            // Prototype: rounded (24 dp), white, a light outline of 2 dp.
            shape = FamRadius.LargeShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                disabledContainerColor = Color.White,
                unfocusedBorderColor = SheetLine,
                focusedBorderColor = SheetBrown,
            ),
        )
        if (PostFormError.Empty in state.errors) FormHint(stringResource(R.string.gazette_post_error_empty), isError = true)

        if (state.isNew) {
            NewPhotos(state, onRemovePhoto)
            if (videos != null) NewVideos(state, videos)
        } else {
            val existing = state.existing!!
            if (existing.photoIds.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    existing.photoIds.forEachIndexed { index, id ->
                        StorageImage(existing.thumbnailPath(id), stringResource(R.string.goodnews_photo_number, index + 1), Modifier.size(84.dp).clip(FamRadius.CardShape))
                    }
                }
                FormHint(stringResource(R.string.gazette_post_photos_fixed))
            }
        }

        PlaceRow(state, onRemovePlace)

        if (!state.isSaving) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // « 🏆 Défi · Le mois de Noël » (récit 35 ter): first, filled with the color of the month when on.
                val offer = state.defiOffer
                if (state.isNew && offer != null) DefiPill(offer, on = form.defi == offer.month, onClick = onToggleDefi)
                // « 📅 Événement » (Albums v2): with photos, they go to the album of an event of the last days.
                if (state.isNew && form.photos.isNotEmpty() && state.eventOffers.isNotEmpty()) {
                    EventPill(state.eventOffers, form.eventId, onChooseEvent)
                }
                if (state.canAddPhotos) {
                    val context = LocalContext.current
                    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(GazettePost.PHOTOS_MAX)) { uris ->
                        keepPhotoAccess(context, uris)
                        onAddPhotos(uris.map { it.toString() })
                    }
                    SheetPill(
                        stringResource(R.string.gazette_post_add_photo),
                        onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    )
                }
                if (videos != null && state.canAddVideos) {
                    val context = LocalContext.current
                    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(GazettePost.VIDEOS_MAX)) { uris ->
                        keepPhotoAccess(context, uris)
                        videos.onAdd(uris.map { it.toString() })
                    }
                    SheetPill(
                        stringResource(R.string.gazette_post_add_video),
                        onClick = { videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) },
                    )
                }
                if (state.isNew && onLocate != null && form.place == null && !state.locating) {
                    SheetPill(stringResource(R.string.gazette_post_locate), onClick = onLocate)
                }
                if (state.candidates.isNotEmpty()) {
                    // « ＠ Mentionner »: a « @ » at the cursor, and the field proposes the members.
                    SheetPill(
                        stringResource(R.string.gazette_post_mention),
                        onClick = {
                            val at = value.selection.start.coerceIn(0, value.text.length)
                            val before = value.text.substring(0, at)
                            val insert = if (before.isEmpty() || before.last().isWhitespace()) "@" else " @"
                            val text = before + insert + value.text.substring(at)
                            if (text.length <= GazettePost.TEXT_MAX) {
                                field = TextFieldValue(text, TextRange(at + insert.length))
                                onText(text)
                            }
                        },
                    )
                }
                // « 📊 Sondage »: a new publication only, never while a photo or a place is on it.
                if (state.isNew && onPoll != null) {
                    SheetPill(stringResource(R.string.gazette_post_poll), onClick = onPoll)
                }
            }
        }
        SendingProgress(state, onCancelSending)
    }
}

/** « 📍 Annecy · Haute-Savoie — Ta position, partagée 2 h avec la famille   Retirer » (fiche R1). */
@Composable
private fun PlaceRow(state: PostEditUiState.Editing, onRemove: () -> Unit) {
    val place = state.form.place ?: state.existing?.place
    when {
        state.locating -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            CircularProgressIndicator(Modifier.size(24.dp))
            Text(stringResource(R.string.gazette_post_locating), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        place != null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("📍", style = MaterialTheme.typography.headlineSmall)
            Column(Modifier.weight(1f)) {
                Text(place.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    stringResource(if (state.isNew) R.string.gazette_post_place_hint else R.string.gazette_post_place_fixed),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (state.isNew && !state.isSaving) {
                TextButton(onClick = onRemove, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.gazette_post_place_remove)) }
            }
        }
        state.placeProblem != null -> FormHint(
            stringResource(
                when (state.placeProblem) {
                    PlaceProblem.NoPermission -> R.string.gazette_post_place_no_permission
                    PlaceProblem.NoPosition -> R.string.gazette_post_place_none
                },
            ),
            isError = true,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewPhotos(state: PostEditUiState.Editing, onRemovePhoto: (String) -> Unit) {
    if (state.form.photos.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.form.photos.forEachIndexed { index, uri ->
            Box(Modifier.size(96.dp)) {
                AsyncImage(
                    model = uri,
                    contentDescription = stringResource(R.string.goodnews_photo_number, index + 1),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize().clip(FamRadius.CardShape).background(MaterialTheme.colorScheme.surfaceVariant),
                )
                if (!state.isSaving) {
                    FilledTonalIconButton(onClick = { onRemovePhoto(uri) }, modifier = Modifier.align(Alignment.TopEnd).size(56.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.goodnews_photo_remove, index + 1))
                    }
                }
            }
        }
    }
    Text(
        stringResource(R.string.gazette_post_photo_count, state.form.photos.size, GazettePost.PHOTOS_MAX),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/**
 * The videos chosen (récit 120): a dark tile 🎬 for each, with its ✕, then what happens to them and
 * « Envoyer les vidéos seulement en Wi-Fi », a setting kept on the phone.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewVideos(state: PostEditUiState.Editing, actions: PostVideoActions) {
    if (state.form.videos.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.form.videos.forEachIndexed { index, uri ->
            val label = stringResource(R.string.gazette_post_video_number, index + 1)
            Box(
                Modifier.size(96.dp).clip(FamRadius.CardShape).background(SheetBrown).semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) {
                Text("🎬", fontSize = 32.sp)
                if (!state.isSaving) {
                    FilledTonalIconButton(onClick = { actions.onRemove(uri) }, modifier = Modifier.align(Alignment.TopEnd).size(56.dp)) {
                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.gazette_post_video_remove, index + 1))
                    }
                }
            }
        }
    }
    FormHint(stringResource(R.string.gazette_post_video_hint))
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = state.videosWifiOnly, enabled = !state.isSaving, role = Role.Switch, onValueChange = actions.onWifiOnly),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.gazette_post_videos_wifi), style = MaterialTheme.typography.titleSmall, color = SheetBrown)
            Text(
                stringResource(R.string.gazette_post_videos_wifi_help),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = state.videosWifiOnly, onCheckedChange = null, enabled = !state.isSaving)
    }
}

/** While the videos are made, then the photos go: a bar that fills, a line without network, and « Annuler l'envoi ». */
@Composable
private fun SendingProgress(state: PostEditUiState.Editing, onCancel: () -> Unit) {
    if (!state.isNew) return
    val video = state.preparingVideo
    val photo = state.sendingPhoto ?: if (video != null) -1 else return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            when {
                video != null -> stringResource(R.string.gazette_post_preparing_video, video, state.form.videos.size)
                photo == 0 -> stringResource(R.string.goodnews_saving)
                else -> stringResource(R.string.goodnews_sending_photo, photo, state.form.photos.size)
            },
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        val progress = state.progress
        if (progress == null) LinearProgressIndicator(Modifier.fillMaxWidth()) else LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        if (state.offline) {
            Text(stringResource(R.string.goodnews_waiting_network), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
        if (photo != 0) FormOutlineButton(stringResource(R.string.goodnews_cancel_sending), onCancel)
    }
}

@FamiliaPreviews
@Composable
private fun PostEditScreenPreview() {
    val family = fr.familia.app.feature.goodnews.previewGoodNewsFamily()
    val me = family.members.first()
    val others = family.members.drop(1)
    FamiliaTheme {
        Surface {
            PostEditScreen(
                PostEditUiState.Editing(PostForm(text = "Belle journée au parc"), null, me, others),
                {}, {}, {}, {}, {}, {}, {}, onClose = {},
            )
        }
    }
}
