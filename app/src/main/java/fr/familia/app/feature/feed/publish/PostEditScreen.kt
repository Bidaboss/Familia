package fr.familia.app.feature.feed.publish

import fr.familia.app.core.ui.FamConfirmDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import fr.familia.app.R
import fr.familia.app.core.ui.frenchCount
import fr.familia.app.feature.tales.TalePublishRow
import fr.familia.app.feature.tales.TaleRowState
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.mention.MentionTextField
import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.photo.keepPhotoAccess
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.GlassColors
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
 * The cream of the sheet (#FFF8EE, spec v1 du 05/12). The sheet stays a sheet over the gazette
 * (retour du 26/11: never a page of its own).
 */
internal val SheetCream = Fam.Cream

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
 * « Publier dans la gazette » v1, version A « Ticket guidé » (validée par l'admin le 05/12, spec
 * design/accueil/publier/v1/spec-publier-v1.md): the terracotta band with my photo and who will see
 * it, the text in serif without a frame, « AJOUTER » and its 4 tiles (Photo, Vidéo, Où je suis,
 * Mention), « 📊 Faire un sondage › », the défi of the month as a check box, then « Publier » fixed at
 * the bottom, above the keyboard. « Modifier le texte » (fiche R4) is the same sheet, filled, its
 * photos fixed. Stateless.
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
    /** « Où je suis » (récit 117); null: no position on this phone. */
    onLocate: (() -> Unit)? = null,
    onRemovePlace: () -> Unit = {},
    /** « 📊 Faire un sondage »: the sheet becomes the poll, the text kept; null: not offered. */
    onPoll: (() -> Unit)? = null,
    /** « Commencer une histoire sans fin » or « Écrire la suite » (A, A bis); null: not offered. */
    taleRow: TaleRowState? = null,
    onTale: () -> Unit = {},
    /** « Je participe au défi du mois » (récit 35 ter): ticked or not. */
    onToggleDefi: () -> Unit = {},
    /** « Vidéo » (récit 120); null: no video on this phone. */
    videos: PostVideoActions? = null,
    /** « 🗓️ Événement » (Albums v2): the photos go to the album of that event; null: none. */
    onChooseEvent: (String?) -> Unit = {},
    /** « Ajouter des grimaces » (récit 160); null: not on this phone. */
    grimaces: GrimaceActions? = null,
    modifier: Modifier = Modifier,
) {
    val editing = state as? PostEditUiState.Editing
    Column(modifier.fillMaxWidth().imePadding()) {
        val heading = stringResource(if (editing?.isNew == false) R.string.gazette_post_edit_title else R.string.gazette_post_title)
        if (editing != null) {
            PublishHeader(
                me = editing.me,
                subtitle = if (editing.isNew) stringResource(R.string.gazette_post_audience) else heading,
                heading = heading,
                closeLabel = stringResource(R.string.gazette_post_close),
                onClose = { if (!editing.isSaving) onClose() },
            )
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                IconButton(onClick = onClose, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.gazette_post_close), tint = SheetBrown)
                }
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
                is PostEditUiState.Editing -> Form(state, onText, onAddPhotos, onRemovePhoto, onMentions, onCancelSending, onLocate, onRemovePlace, onPoll, onToggleDefi, videos, onChooseEvent, taleRow, onTale, grimaces)
            }
        }
        editing?.let {
            // « Publier » style B, fixed at the bottom of the sheet; pale but touchable while empty.
            PublishButton(
                stringResource(if (it.isNew) R.string.gazette_post_publish else R.string.gazette_post_save),
                on = it.canPublish,
                busy = it.isSaving,
                onClick = onSave,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 22.dp),
            )
        }
    }
    if (editing != null && grimaces != null) GrimaceEditorDialog(editing, grimaces)
    editing?.failure?.let { failure ->
        FamConfirmDialog(
            title = stringResource(R.string.gazette_post_failed_title),
            confirm = stringResource(R.string.action_close),
            dismiss = null,
            onConfirm = onDismissFailure,
            onDismiss = onDismissFailure,
            content = {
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
        )
    }
}

/** What the sheet does with videos (récit 120): add, remove, and the Wi-Fi only setting. */
class PostVideoActions(
    val onAdd: (List<String>) -> Unit,
    val onRemove: (String) -> Unit,
    val onWifiOnly: (Boolean) -> Unit,
)


/**
 * « 🗓️ Événement »: a menu of the events of the last days (title · date), and « Aucun événement ».
 * Chosen: « ✓ 🗓️ Repas de Noël », filled like the défi, and the photos go to its album, not to the
 * Moments of the month.
 */
@Composable
private fun EventPill(offers: List<PostEventOffer>, chosenId: String?, onChoose: (String?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val chosen = offers.firstOrNull { it.id == chosenId }
    Box {
        OutlinedButton(
            onClick = { open = true },
            shape = PublishTileShape,
            border = BorderStroke(1.5.dp, if (chosen != null) SheetBrown else Fam.Filet),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (chosen != null) SheetBrown else Color.White,
                contentColor = if (chosen != null) Color.White else SheetBrown,
            ),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            fr.familia.app.core.ui.PictoText(
                chosen?.let { stringResource(R.string.post_event_chosen, it.title) } ?: stringResource(R.string.post_event_chip),
                fontSize = FamSize.Body,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = Color.White) {
            Text(
                stringResource(R.string.post_event_help),
                color = SheetBrown,
                fontSize = FamSize.Note,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            offers.forEach { offer ->
                DropdownMenuItem(
                    text = {
                        Text(
                            (if (offer.id == chosenId) "✓ " else "") + offer.title + " · " + frenchDate(offer.date, "d MMMM"),
                            fontSize = FamSize.Body,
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
                    text = { Text(stringResource(R.string.post_event_none), fontSize = FamSize.Body, color = SheetBrown) },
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
    taleRow: TaleRowState?,
    onTale: () -> Unit,
    grimaces: GrimaceActions?,
) {
    val form = state.form
    val context = LocalContext.current
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(GazettePost.PHOTOS_MAX)) { uris ->
        keepPhotoAccess(context, uris)
        onAddPhotos(uris.map { it.toString() })
    }
    val pickPhotos = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val videoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(GazettePost.VIDEOS_MAX)) { uris ->
        keepPhotoAccess(context, uris)
        videos?.onAdd?.invoke(uris.map { it.toString() })
    }
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val named = state.candidates.filter { it.id in form.mentionIds }
        var field by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue(form.text, TextRange(form.text.length))) }
        val value = if (field.text == form.text) field else TextFieldValue(form.text, TextRange(form.text.length))
        val serif = TextStyle(fontFamily = FontFamily.Serif, fontSize = FamSize.Figure, lineHeight = 27.sp, color = Fam.Ink)
        // The text in serif, without a frame (version A).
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
            placeholder = { Text(stringResource(R.string.gazette_post_hint), style = serif.copy(color = Fam.InkSoft)) },
            isError = PostFormError.TextTooLong in state.errors,
            minLines = 3,
            maxLength = GazettePost.TEXT_MAX,
            enabled = !state.isSaving,
            textStyle = serif,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                errorContainerColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
                focusedBorderColor = Color.Transparent,
                disabledBorderColor = Color.Transparent,
                errorBorderColor = Color.Transparent,
                cursorColor = Fam.BandTerracotta,
            ),
            // The text starts where the band and the tiles start: the field's own inner margin is taken back.
            modifier = Modifier.layout { measurable, constraints ->
                val extra = 24.dp.roundToPx()
                val placeable = measurable.measure(
                    if (constraints.hasBoundedWidth) constraints.copy(minWidth = constraints.minWidth + extra, maxWidth = constraints.maxWidth + extra) else constraints,
                )
                layout((placeable.width - extra).coerceAtLeast(0), placeable.height) { placeable.place(-extra / 2, 0) }
            },
        )

        if (state.isNew) {
            NewMedia(
                state, onRemovePhoto, videos,
                onAddMore = if (state.canAddPhotos && !state.isSaving) pickPhotos else null,
                onOpenGrimaces = grimaces?.takeIf { !state.isSaving }?.onOpen,
            )
            // « Ajouter des grimaces » (récit 160): only with a photo, never for a video alone.
            if (grimaces != null && state.originalPhotos.isNotEmpty() && !state.isSaving) {
                GrimacesRow(state, onOpen = { grimaces.onOpen(null) }, onKeepOriginals = grimaces.onKeepOriginals)
            }
        } else {
            val existing = state.existing!!
            if (existing.photoIds.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    existing.photoIds.forEachIndexed { index, id ->
                        StorageImage(existing.thumbnailPath(id), stringResource(R.string.goodnews_photo_number, index + 1), Modifier.size(64.dp).clip(ThumbShape))
                    }
                }
                FormHint(stringResource(R.string.gazette_post_photos_fixed))
            }
        }

        // « 57 / 1 000 », small, on the right.
        Text(
            stringResource(R.string.publish_text_count, form.text.length, frenchCount(GazettePost.TEXT_MAX)),
            color = if (PostFormError.TextTooLong in state.errors) MaterialTheme.colorScheme.error else Fam.InkSoft,
            fontSize = FamSize.Note,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth(),
        )
        if (PostFormError.Empty in state.errors) FormHint(stringResource(R.string.gazette_post_error_empty), isError = true)

        PlaceRow(state, onRemovePlace)
        if (state.isNew && form.videos.isNotEmpty() && videos != null) VideosWifi(state, videos)

        if (!state.isSaving) {
            val mention = if (state.candidates.isNotEmpty()) {
                {
                    // « Mention »: a « @ » at the cursor, and the field proposes the members.
                    val at = value.selection.start.coerceIn(0, value.text.length)
                    val before = value.text.substring(0, at)
                    val insert = if (before.isEmpty() || before.last().isWhitespace()) "@" else " @"
                    val text = before + insert + value.text.substring(at)
                    if (text.length <= GazettePost.TEXT_MAX) {
                        field = TextFieldValue(text, TextRange(at + insert.length))
                        onText(text)
                    }
                }
            } else {
                null
            }
            val tiles = buildList {
                if (state.isNew) {
                    add(TileSpec("📷", R.string.publish_tile_photo, form.photos.isNotEmpty(), state.canAddPhotos, pickPhotos))
                    if (videos != null) {
                        add(
                            TileSpec("🎬", R.string.publish_tile_video, form.videos.isNotEmpty(), state.canAddVideos) {
                                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                            },
                        )
                    }
                    if (onLocate != null) {
                        add(TileSpec("📍", R.string.publish_tile_place, form.place != null || state.locating, form.place == null && !state.locating, onLocate))
                    }
                }
                if (mention != null) add(TileSpec("＠", R.string.publish_tile_mention, form.mentionIds.isNotEmpty(), true, mention))
            }
            if (tiles.isNotEmpty()) {
                PublishSectionTitle(stringResource(R.string.publish_add))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                    tiles.forEach { tile ->
                        PublishTile(
                            tile.icon, stringResource(tile.label), selected = tile.selected, enabled = tile.enabled, onClick = tile.onClick,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
                        )
                    }
                }
            }
            // « 🗓️ Événement » (Albums v2): with photos, they go to the album of an event of the last days.
            if (state.isNew && form.photos.isNotEmpty() && state.eventOffers.isNotEmpty()) {
                EventPill(state.eventOffers, form.eventId, onChooseEvent)
            }
            // « 📊 Faire un sondage »: a new publication only, never once a photo, a video or a place is on it.
            if (state.isNew && onPoll != null && form.photos.isEmpty() && form.videos.isEmpty() && form.place == null && !state.locating) {
                PublishLinkRow("📊", stringResource(R.string.publish_poll_row), onClick = onPoll)
            }
            // « L'histoire sans fin » (A, A bis): under the poll, on the same conditions.
            if (state.isNew && taleRow != null && form.photos.isEmpty() && form.videos.isEmpty() && form.place == null && !state.locating) {
                TalePublishRow(taleRow, onClick = onTale)
            }
            // « Je participe au défi du mois » (récit 35 ter): a check box (l'admin, 05/12).
            val offer = state.defiOffer
            if (offer != null && state.defiToggleable()) {
                DefiCheckRow(
                    stringResource(R.string.publish_defi_check),
                    offer.draft.title,
                    checked = form.defi == offer.month,
                    enabled = true,
                    onToggle = onToggleDefi,
                )
            }
        }
        SendingProgress(state, onCancelSending)
    }
}

/** One of the « AJOUTER » tiles. */
private class TileSpec(val icon: String, val label: Int, val selected: Boolean, val enabled: Boolean, val onClick: () -> Unit)

/** The thumbnails of the sheet: 64 × 64, radius 14. */
private val ThumbShape = RoundedCornerShape(14.dp)

/**
 * The photos and videos chosen, 64 × 64, each with its round brown ✕, then « ＋ » in dashes to add
 * more (6 at most).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewMedia(
    state: PostEditUiState.Editing,
    onRemovePhoto: (String) -> Unit,
    videos: PostVideoActions?,
    onAddMore: (() -> Unit)?,
    onOpenGrimaces: ((String?) -> Unit)? = null,
) {
    val form = state.form
    if (form.photos.isEmpty() && form.videos.isEmpty()) return
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val copies = state.grimaces.copies()
        // Without « Publier aussi la photo d'origine », an original with grimaces is not shown: what is seen goes.
        state.photosToSend.forEachIndexed { index, uri ->
            val isCopy = uri in copies
            val openLabel = stringResource(R.string.publish_grimaces_open_photo, index + 1)
            val photoLabel = stringResource(R.string.goodnews_photo_number, index + 1)
            val copyLabel = stringResource(R.string.publish_grimaces_badge)
            Thumb(
                removeLabel = stringResource(R.string.goodnews_photo_remove, index + 1),
                onRemove = if (state.isSaving) null else ({ onRemovePhoto(uri) }),
                // A copy with grimaces gets its round « Grimaces » of 28 on its bottom left corner.
                badge = isCopy,
            ) {
                AsyncImage(
                    model = uri,
                    contentDescription = if (isCopy) "$photoLabel · $copyLabel" else photoLabel,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .background(Fam.AccentPale)
                        // A touch on a thumbnail opens the editor of grimaces on that photo (récit 160).
                        .then(
                            if (onOpenGrimaces != null) {
                                Modifier.clickable(role = Role.Button, onClickLabel = openLabel) { onOpenGrimaces(uri) }
                            } else {
                                Modifier
                            },
                        ),
                )
            }
        }
        form.videos.forEachIndexed { index, uri ->
            val label = stringResource(R.string.gazette_post_video_number, index + 1)
            Thumb(
                removeLabel = stringResource(R.string.gazette_post_video_remove, index + 1),
                onRemove = if (state.isSaving || videos == null) null else ({ videos.onRemove(uri) }),
            ) {
                Box(
                    Modifier.matchParentSize().background(Fam.Ink).semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) { Text("🎬", fontSize = FamSize.Hero) }
            }
        }
        if (onAddMore != null) {
            val label = stringResource(R.string.gazette_post_add_photo)
            Box(Modifier.padding(top = 12.dp, end = 12.dp)) {
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(ThumbShape)
                        .dashedEdge(Fam.Filet, ThumbShape)
                        .clickable(role = Role.Button, onClickLabel = label, onClick = onAddMore)
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center,
                ) { Text("＋", color = Fam.InkSoft, fontSize = FamSize.Large) }
            }
        }
    }
    if (form.videos.isNotEmpty()) FormHint(stringResource(R.string.gazette_post_video_hint))
}

/** A thumbnail of 64 with its round brown ✕ on the top right corner (touch zone 56). */
@Composable
private fun Thumb(
    removeLabel: String,
    onRemove: (() -> Unit)?,
    badge: Boolean = false,
    content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit,
) {
    Box(Modifier.padding(top = 12.dp, end = 12.dp)) {
        Box(Modifier.size(64.dp).clip(ThumbShape), content = content)
        if (badge) {
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .offset(x = (-6).dp, y = 6.dp)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(Fam.Surface)
                    .border(1.5.dp, Fam.Ink, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Image(painterResource(R.drawable.ic_grimaces), contentDescription = null, modifier = Modifier.size(22.dp))
            }
        }
        if (onRemove != null) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 28.dp, y = (-28).dp)
                    .size(56.dp)
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onRemove)
                    .semantics { contentDescription = removeLabel },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(22.dp).clip(CircleShape).background(Fam.Ink),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Outlined.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp)) }
            }
        }
    }
}

/** « Envoyer les vidéos seulement en Wi-Fi », a setting kept on the phone (récit 120). */
@Composable
private fun VideosWifi(state: PostEditUiState.Editing, actions: PostVideoActions) {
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
                else -> stringResource(R.string.goodnews_sending_photo, photo, state.photosToSend.size)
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
        Surface(color = SheetCream) {
            PostEditScreen(
                PostEditUiState.Editing(PostForm(text = "Belle journée au parc"), null, me, others),
                {}, {}, {}, {}, {}, {}, {}, onClose = {}, onPoll = {},
            )
        }
    }
}
