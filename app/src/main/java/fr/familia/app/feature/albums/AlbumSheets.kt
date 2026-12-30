package fr.familia.app.feature.albums

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FormSubmitButton
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.Picto
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.form.onOneLine
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.core.ui.form.oneLineField
import fr.familia.app.core.ui.form.oneLineFieldMaxLines
import fr.familia.app.feature.month.monthName
import java.time.YearMonth
import java.util.Locale

/** Where the photos go: an album, or a new one named by hand. */
sealed interface MoveChoice {
    data class To(val album: IndexedAlbum) : MoveChoice

    data class New(val title: String) : MoveChoice
}

/**
 * « Déplacer N photos » (spec Albums v2, « Déplacer : UNE seule feuille », maquette écrans 8 et 9):
 * « Chercher un album… », the Moments of the month and the albums used last, « ＋ Nouvel album »,
 * then the past events without photos (retour du 26/12),
 * one album chosen, then « Déplacer ». Its height follows its rows up to about 75 % of the screen,
 * the list then scrolls under the title that stays.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MovePhotosSheet(
    count: Int,
    targets: List<IndexedAlbum>,
    recent: List<String>,
    month: YearMonth,
    onDismiss: () -> Unit,
    onMove: (MoveChoice) -> Unit,
    /** The albums could not be read: said in the list, with « Réessayer » (REG-120). */
    onRetry: (() -> Unit)? = null,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var query by rememberSaveable { mutableStateOf("") }
    var chosenKey by rememberSaveable { mutableStateOf<String?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var newTitle by rememberSaveable { mutableStateOf("") }
    val titles = sheetTitles(targets)
    val shown = remember(targets, recent, month, query, titles) { moveSheetAlbums(targets, recent, month, query) { titles[it.key].orEmpty() } }
    val emptyEvents = remember(targets, shown, query) { moveSheetEmptyEvents(targets, shown, query) }
    val chosen = targets.firstOrNull { it.key == chosenKey }
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.75f).dp
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = GlassColors.Cream) {
        GlassInk {
            Column(Modifier.heightIn(max = maxHeight).navigationBarsPadding().padding(horizontal = 16.dp)) {
                SheetHead(pluralStringResource(R.plurals.album_move_title, count, count), onDismiss)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.album_move_search)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.weight(1f, fill = false).selectableGroup()) {
                    if (query.isBlank()) {
                        item(key = "label") { MoveSection(stringResource(R.string.album_move_recent)) }
                    }
                    if (onRetry != null) {
                        item(key = "failed") {
                            Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(stringResource(R.string.album_move_failed), style = MaterialTheme.typography.bodyLarge)
                                FamButton(stringResource(R.string.action_retry), onRetry, Modifier.fillMaxWidth(), kind = FamButtonKind.Secondary)
                            }
                        }
                    } else if (shown.isEmpty()) {
                        item(key = "none") {
                            Text(stringResource(R.string.albums_search_none), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 16.dp))
                        }
                    }
                    val row: @Composable (IndexedAlbum) -> Unit = { album ->
                        MoveRow(album, titles[album.key].orEmpty(), selected = !creating && chosenKey == album.key) {
                            chosenKey = album.key
                            creating = false
                        }
                    }
                    items(shown, key = { it.key }) { row(it) }
                    item(key = "new") {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .selectable(selected = creating, role = Role.RadioButton) { creating = true },
                            ) {
                                RadioButton(selected = creating, onClick = null)
                                Spacer(Modifier.size(12.dp))
                                Text("＋ " + stringResource(R.string.album_new), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                            }
                            if (creating) {
                                OutlinedTextField(
                                    value = newTitle,
                                    onValueChange = { newTitle = it.onOneLine().take(ALBUM_TITLE_MAX) },
                                    label = { Text(stringResource(R.string.album_name)) },
                                    singleLine = oneLineField(),
                                    maxLines = oneLineFieldMaxLines(),
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                    if (emptyEvents.isNotEmpty()) {
                        item(key = "events") { MoveSection(stringResource(R.string.album_move_empty_events)) }
                        items(emptyEvents, key = { it.key }) { row(it) }
                    }
                }
                val choice = when {
                    creating -> newTitle.trim().takeIf { it.isNotEmpty() }?.let { MoveChoice.New(it) }
                    chosen != null -> MoveChoice.To(chosen)
                    else -> null
                }
                FormSubmitButton(
                    stringResource(R.string.album_move_go),
                    onClick = { choice?.let(onMove) },
                    enabled = choice != null,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
    }
}

/** « Photos de novembre 2026 » in the sheet, where the months of several years meet. */
@Composable
private fun sheetTitles(albums: List<IndexedAlbum>): Map<String, String> = albums.associate { album ->
    album.key to if (album.kind == AlbumKind.Moments) {
        elidedStringResource(R.string.album_move_moments, monthName(album.month).lowercase(Locale.FRENCH), album.month.year)
    } else {
        albumTitle(album)
    }
}

/** The name of a part of the list of « Déplacer ». */
@Composable
private fun MoveSection(title: String) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = GlassColors.Soft,
        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp).semantics { heading() },
    )
}

@Composable
private fun MoveRow(album: IndexedAlbum, title: String, selected: Boolean, onClick: () -> Unit) {
    // An event without photos says its day: « Judo » comes back every week. The 🗓️ says what it is.
    val detail = album.date?.takeIf { album.isEmptyEvent }?.let { stringResource(R.string.album_move_empty_event, Picto.Calendar.emoji, frenchDate(it, "d MMMM")) }
        ?: "${kindLabel(album.kind)} · ${pluralStringResource(R.plurals.trip_photo_count, album.photoCount, album.photoCount)}"
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    ) {
        RadioButton(selected = selected, onClick = null)
        Box(Modifier.size(48.dp).clip(FamRadius.SmallShape).background(kindTone(album.kind).pale)) {
            album.coverThumb?.let { StorageImage(path = it, contentDescription = null, modifier = Modifier.size(48.dp)) }
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            fr.familia.app.core.ui.PictoText(detail, style = MaterialTheme.typography.bodyMedium, color = GlassColors.Soft)
        }
    }
}

@Composable
private fun SheetHead(title: String, onClose: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        IconButton(onClick = onClose, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.album_sheet_close))
        }
    }
}

/**
 * « Supprimer N photos ? » (spec Albums v2, Droits): the red « Supprimer » and « Annuler ». A photo
 * of a publication goes from the publication too (Q4 de PRODUIT), and the sheet says so.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeletePhotosSheet(count: Int, fromPosts: Boolean, onDismiss: () -> Unit, onDelete: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = GlassColors.Cream) {
        GlassInk {
            Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetHead(pluralStringResource(R.plurals.album_delete_title, count, count), onDismiss)
                Text(pluralStringResource(R.plurals.album_delete_body, count), style = MaterialTheme.typography.bodyLarge)
                if (fromPosts) Text(stringResource(R.string.album_delete_from_post), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                FamButton(
                    stringResource(R.string.album_photo_remove),
                    onClick = onDelete,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    kind = FamButtonKind.Danger,
                )
                GlassButton(stringResource(R.string.album_cancel), onClick = onDismiss, modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp))
            }
        }
    }
}

/** « ＋ Nouvel album » or « Renommer l'album »: its name, 60 characters at most. */
@Composable
fun AlbumNameDialog(title: String, initial: String, confirm: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    FamConfirmDialog(
        title = title,
        confirm = confirm,
        dismiss = stringResource(R.string.album_cancel),
        confirmEnabled = name.isNotBlank(),
        onConfirm = { onConfirm(name.trim()) },
        onDismiss = onDismiss,
        content = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.onOneLine().take(ALBUM_TITLE_MAX) },
                label = { Text(stringResource(R.string.album_name)) },
                singleLine = oneLineField(),
                maxLines = oneLineFieldMaxLines(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
        },
    )
}

/** « Supprimer l'album ? »: the photos moved into it go back where they came from. */
@Composable
fun DeleteAlbumDialog(onDismiss: () -> Unit, onDelete: () -> Unit) {
    FamConfirmDialog(
        title = stringResource(R.string.album_delete_album_title),
        body = stringResource(R.string.album_delete_album_body),
        confirm = stringResource(R.string.dialog_delete_album),
        dismiss = stringResource(R.string.album_cancel),
        danger = true,
        onConfirm = onDelete,
        onDismiss = onDismiss,
    )
}
