package fr.familia.app.feature.whoisit

import fr.familia.app.core.photo.rememberFullScreenPhotos
import fr.familia.app.core.photo.opensFullScreen
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import fr.familia.app.core.ui.FamiliaTopBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import fr.familia.app.R
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Person
import fr.familia.app.core.ui.form.FormDeleteButton
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.core.ui.form.FormOutlineButton
import fr.familia.app.core.ui.form.FormTile
import fr.familia.app.core.ui.form.StickyActionBar
import fr.familia.app.core.ui.form.scrollToFirstError
import fr.familia.app.core.model.WhoIsItAnswer
import fr.familia.app.core.model.WhoIsItGuess
import fr.familia.app.core.model.WhoIsItPost
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.photo.keepPhotoAccess
import fr.familia.app.core.theme.ClayTint
import fr.familia.app.core.theme.FamiliaClay
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.BackButton
import fr.familia.app.core.ui.ClayCard
import fr.familia.app.core.ui.ClayCardTitle
import fr.familia.app.core.ui.ClayLink
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.LoadingState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import fr.familia.app.core.ui.FamiliaFab
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.rememberFabScroll
import androidx.compose.material.icons.outlined.Event
import androidx.compose.ui.text.font.FontWeight
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.model.WhoIsItRevealChoice
import fr.familia.app.core.model.whoIsItRevealDays
import fr.familia.app.core.ui.FormSubmitButton
import fr.familia.app.core.ui.form.ChipGroup
import fr.familia.app.core.ui.form.FormChip
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.feature.feed.whoIsItStatus
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** What one can do on a photo. */
data class WhoIsItActions(
    val onWho: (String) -> Unit = {},
    val onYear: (String) -> Unit = {},
    val onGuess: () -> Unit = {},
    val onDontKnow: () -> Unit = {},
    val onEdit: () -> Unit = {},
    val onCancelEdit: () -> Unit = {},
    val onRevealNow: () -> Unit = {},
    val onPostpone: (LocalDate) -> Unit = {},
    val onRevealEarly: (Boolean) -> Unit = {},
)

/**
 * The photo, its hint and where the reveal stands. Before it: who answered (never what), my answer
 * to give or to change, and for its author « Dévoiler maintenant » and « Repousser ». After: the
 * answer and everyone's guesses with their soft badges. Used by the Accueil card and the page of a
 * photo. No score anywhere.
 */
@Composable
fun ColumnScope.WhoIsItPostContent(state: WhoIsItPostUiState.Ready, actions: WhoIsItActions) {
    val muted = FamiliaClay.colors.onTintVariant(ClayTint.Plain)
    val fullScreen = rememberFullScreenPhotos()
    StorageImage(
        path = state.post.photoPath,
        contentDescription = stringResource(R.string.who_is_it_photo),
        modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(16.dp)).opensFullScreen(fullScreen, listOf(state.post.photoPath)),
        contentScale = ContentScale.Fit,
        showLoading = true,
    )
    if (state.post.hint.isNotBlank()) Text(state.post.hint, style = MaterialTheme.typography.bodyLarge)
    Text(stringResource(R.string.who_is_it_by, state.post.authorName), style = MaterialTheme.typography.bodyMedium, color = muted)
    // « 🔒 Dévoilé dans 3 jours », then « ✅ Dévoilé ! ».
    Text(
        if (state.revealed) stringResource(R.string.who_is_it_revealed) else whoIsItStatus(state.post, Instant.now()),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
    )
    if (state.revealed) {
        state.answer?.let { Answer(it) }
        if (state.guesses.isNotEmpty()) {
            Text(stringResource(R.string.who_is_it_guesses), style = MaterialTheme.typography.titleSmall)
            state.guesses.forEach { guess ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(guessLine(guess), style = MaterialTheme.typography.bodyMedium)
                    WhoIsItBadges(guess, state.answer)
                }
            }
        } else {
            Text(stringResource(R.string.who_is_it_no_guess_yet), style = MaterialTheme.typography.bodyMedium, color = muted)
        }
        return
    }
    WhoIsItAnswered(state.answered, state.players)
    Text(
        stringResource(if (state.isAuthor) R.string.who_is_it_secret_author else R.string.who_is_it_secret),
        style = MaterialTheme.typography.bodyMedium,
        color = muted,
    )
    if (state.isAuthor) {
        state.answer?.let {
            ClayCardTitle(stringResource(R.string.who_is_it_my_solution), style = MaterialTheme.typography.titleSmall)
            Text(it.year?.let { y -> stringResource(R.string.who_is_it_answer_year, it.who, y) } ?: it.who, style = MaterialTheme.typography.bodyLarge)
        }
        if (state.canMoveReveal) AuthorReveal(state, actions)
        return
    }
    if (state.editing) {
        GuessForm(state, actions)
    } else {
        state.myGuess?.let { Text(myGuessLine(it), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold) }
        if (state.canGuess) ClayLink(stringResource(R.string.who_is_it_change_answer), onClick = actions.onEdit)
    }
}

/** The name and the year, « Envoyer ma réponse », « Je ne sais pas » (an answer too). */
@Composable
private fun GuessForm(state: WhoIsItPostUiState.Ready, actions: WhoIsItActions) {
    OutlinedTextField(
        value = state.who,
        onValueChange = actions.onWho,
        label = { Text(stringResource(R.string.who_is_it_guess_who)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        enabled = !state.sending,
        modifier = Modifier.fillMaxWidth(),
    )
    OutlinedTextField(
        value = state.year,
        onValueChange = actions.onYear,
        label = { Text(stringResource(R.string.who_is_it_guess_year)) },
        singleLine = true,
        isError = state.yearInvalid,
        supportingText = { Text(stringResource(if (state.yearInvalid) R.string.who_is_it_year_invalid else R.string.who_is_it_year_help)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        enabled = !state.sending,
        modifier = Modifier.fillMaxWidth(),
    )
    if (state.failed) {
        Text(stringResource(R.string.who_is_it_guess_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    }
    FormSubmitButton(
        text = stringResource(R.string.who_is_it_guess),
        onClick = actions.onGuess,
        enabled = !state.sending && state.who.isNotBlank(),
    )
    ClayLink(stringResource(R.string.who_is_it_dont_know), onClick = actions.onDontKnow)
    if (state.myGuess != null) ClayLink(stringResource(R.string.who_is_it_cancel_change), onClick = actions.onCancelEdit)
}

/** Its author, until revealed: « Dévoiler maintenant », « Repousser », the early reveal. */
@Composable
private fun AuthorReveal(state: WhoIsItPostUiState.Ready, actions: WhoIsItActions) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    if (state.failed) {
        Text(stringResource(R.string.who_is_it_reveal_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
    }
    FormSubmitButton(text = stringResource(R.string.who_is_it_reveal_now), onClick = { confirm = true }, enabled = !state.sending)
    FormOutlineButton(stringResource(R.string.who_is_it_postpone), { picking = true }, Modifier.fillMaxWidth(), enabled = !state.sending, icon = Icons.Outlined.Event)
    WhoIsItRevealEarlyRow(state.post.revealEarly, actions.onRevealEarly, enabled = !state.sending)
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.who_is_it_reveal_now_title)) },
            text = { Text(stringResource(R.string.who_is_it_reveal_now_body)) },
            confirmButton = {
                TextButton(onClick = { confirm = false; actions.onRevealNow() }, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.who_is_it_reveal_now))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
    if (picking) {
        val days = whoIsItRevealDays(Instant.now(), FAMILY_ZONE)
        WhoIsItRevealDayDialog(days, state.post.revealAt?.atZone(FAMILY_ZONE)?.toLocalDate(), actions.onPostpone) { picking = false }
    }
}

@Composable
private fun Answer(answer: WhoIsItAnswer) {
    ClayCardTitle(stringResource(R.string.who_is_it_answer), style = MaterialTheme.typography.titleMedium)
    Text(
        answer.year?.let { stringResource(R.string.who_is_it_answer_year, answer.who, it) } ?: answer.who,
        style = MaterialTheme.typography.bodyLarge,
    )
}

/** « Lou : Mamie Jeanne, vers 1962 », « Noé ne savait pas ». */
@Composable
private fun guessLine(guess: WhoIsItGuess): String = when {
    guess.who.isBlank() -> stringResource(R.string.who_is_it_guess_none, guess.name)
    guess.year != null -> stringResource(R.string.who_is_it_guess_line_year, guess.name, guess.who, guess.year)
    else -> stringResource(R.string.who_is_it_guess_line, guess.name, guess.who)
}

/** « Ta réponse : Mamie Jeanne, vers 1962 ». */
@Composable
private fun myGuessLine(guess: WhoIsItGuess): String = when {
    guess.who.isBlank() -> stringResource(R.string.who_is_it_my_answer_none)
    guess.year != null -> stringResource(R.string.who_is_it_my_answer_year, guess.who, guess.year)
    else -> stringResource(R.string.who_is_it_my_answer, guess.who)
}

/** The page of one photo, with « Retirer » for its author or the admin principal. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhoIsItPostScreen(state: WhoIsItPostUiState, actions: WhoIsItActions, onDelete: () -> Unit, onBack: () -> Unit) {
    Scaffold(
        topBar = { FamiliaTopBar(title = { Text(stringResource(R.string.feature_who_is_it), maxLines = 2, overflow = TextOverflow.Ellipsis) }, navigationIcon = { BackButton(onClick = onBack) }) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                WhoIsItPostUiState.Loading -> LoadingState(Modifier.align(Alignment.Center))
                WhoIsItPostUiState.Missing -> EmptyState(
                    icon = Icons.Outlined.PhotoAlbum,
                    title = stringResource(R.string.who_is_it_missing_title),
                    body = stringResource(R.string.who_is_it_missing_body),
                )
                is WhoIsItPostUiState.Ready -> Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ClaySpacing.screen, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(ClaySpacing.between),
                ) {
                    ClayCard(Modifier.fillMaxWidth(), emphasis = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { WhoIsItPostContent(state, actions) }
                    }
                    if (state.canDelete) RemoveButton(onDelete)
                }
            }
        }
    }
}

@Composable
private fun RemoveButton(onDelete: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    FormDeleteButton(stringResource(R.string.who_is_it_remove), onClick = { confirm = true })
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.who_is_it_remove_title)) },
            text = { Text(stringResource(R.string.who_is_it_remove_body)) },
            confirmButton = {
                TextButton(onClick = { confirm = false; onDelete() }, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.who_is_it_remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.action_keep)) }
            },
        )
    }
}

/** Every photo, newest first, with « Publier une photo ». */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhoIsItListScreen(state: WhoIsItListUiState, onOpen: (String) -> Unit, onAdd: (() -> Unit)?, onBack: () -> Unit) {
    val fab = rememberFabScroll()
    Scaffold(
        modifier = Modifier.nestedScroll(fab.connection),
        topBar = { FamiliaTopBar(title = { Text(stringResource(R.string.feature_who_is_it), maxLines = 2, overflow = TextOverflow.Ellipsis) }, navigationIcon = { BackButton(onClick = onBack) }) },
        floatingActionButton = {
            if (onAdd != null) {
                FamiliaFab(stringResource(R.string.who_is_it_add), onClick = onAdd, expanded = fab.expanded)
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                WhoIsItListUiState.Loading -> LoadingState(Modifier.align(Alignment.Center))
                WhoIsItListUiState.Error -> EmptyState(
                    icon = Icons.Outlined.PhotoAlbum,
                    title = stringResource(R.string.who_is_it_error_title),
                    body = stringResource(R.string.who_is_it_error_body),
                )
                is WhoIsItListUiState.Ready -> if (state.posts.isEmpty()) {
                    EmptyState(
                        icon = Icons.Outlined.PhotoAlbum,
                        title = stringResource(R.string.who_is_it_empty_title),
                        body = stringResource(R.string.who_is_it_empty_body),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = ClaySpacing.screen, end = ClaySpacing.screen, top = 8.dp, bottom = FamiliaFabDefaults.ListBottomSpace),
                        verticalArrangement = Arrangement.spacedBy(ClaySpacing.between),
                    ) {
                        items(state.posts, key = { it.id }) { post -> PostRow(post) { onOpen(post.id) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun PostRow(post: WhoIsItPost, onClick: () -> Unit) {
    ClayCard(Modifier.fillMaxWidth(), onClick = onClick, onClickLabel = stringResource(R.string.who_is_it_open)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StorageImage(post.thumbPath, null, Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    post.hint.ifBlank { stringResource(R.string.feature_who_is_it) },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.who_is_it_by, post.authorName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = FamiliaClay.colors.onTintVariant(ClayTint.Plain),
                )
            }
        }
    }
}

data class WhoIsItEditActions(
    val onPhoto: (String?) -> Unit = {},
    val onHint: (String) -> Unit = {},
    val onWho: (String) -> Unit = {},
    val onYear: (String) -> Unit = {},
    val onReveal: (WhoIsItRevealChoice) -> Unit = {},
    val onRevealDay: (LocalDate) -> Unit = {},
    val onRevealEarly: (Boolean) -> Unit = {},
    val onPublish: () -> Unit = {},
)

/**
 * « Publier une photo »: the photo, a hint, the answer the family will see at the reveal, and when
 * to reveal (récit 131). [revealDay] is the day the form gives now; [revealDays] what the picker offers.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhoIsItEditScreen(
    state: WhoIsItEditUiState.Editing,
    actions: WhoIsItEditActions,
    onBack: () -> Unit,
    revealDay: LocalDate? = null,
    revealDays: ClosedRange<LocalDate> = whoIsItRevealDays(Instant.now(), FAMILY_ZONE),
) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            keepPhotoAccess(context, listOf(it))
            actions.onPhoto(it.toString())
        }
    }
    val scroll = rememberScrollState()
    // The screen goes to the first tile with an error (plan de refonte du 21/11).
    val firstError = when {
        WhoIsItFormError.PhotoMissing in state.errors -> WhoIsItTile.Photo
        WhoIsItFormError.WhoMissing in state.errors || WhoIsItFormError.YearInvalid in state.errors -> WhoIsItTile.Answer
        WhoIsItFormError.RevealDayMissing in state.errors -> WhoIsItTile.Reveal
        else -> null
    }
    val tileTop = scrollToFirstError(scroll, state.errors, firstError)
    Scaffold(
        topBar = { FamiliaTopBar(title = { Text(stringResource(R.string.who_is_it_add), maxLines = 2, overflow = TextOverflow.Ellipsis) }, navigationIcon = { BackButton(onClick = onBack) }) },
        bottomBar = { StickyActionBar(stringResource(R.string.who_is_it_publish), actions.onPublish, enabled = !state.sending, busy = state.sending) },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(scroll).imePadding().padding(horizontal = ClaySpacing.screen, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(ClaySpacing.between),
        ) {
            Text(stringResource(R.string.who_is_it_edit_intro), style = MaterialTheme.typography.bodyLarge)
            FormTile(Icons.Outlined.PhotoAlbum, stringResource(R.string.who_is_it_tile_photo), tileTop(WhoIsItTile.Photo)) {
                state.form.photo?.let {
                    AsyncImage(
                        model = it,
                        contentDescription = stringResource(R.string.who_is_it_photo),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
                    )
                    Spacer(Modifier.height(12.dp))
                }
                FormOutlineButton(
                    stringResource(if (state.form.photo == null) R.string.who_is_it_pick_photo else R.string.who_is_it_change_photo),
                    { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    Modifier.fillMaxWidth(),
                    enabled = !state.sending,
                    icon = Icons.Outlined.AddAPhoto,
                )
                if (WhoIsItFormError.PhotoMissing in state.errors) FormHint(stringResource(R.string.who_is_it_photo_missing), isError = true)
            }
            FormTile(Icons.Outlined.Lightbulb, stringResource(R.string.who_is_it_tile_hint)) {
                OutlinedTextField(
                    value = state.form.hint,
                    onValueChange = actions.onHint,
                    label = { Text(stringResource(R.string.who_is_it_hint)) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    enabled = !state.sending,
                    modifier = Modifier.fillMaxWidth(),
                )
                FormHint(stringResource(R.string.who_is_it_hint_help))
            }
            FormTile(Icons.Outlined.Person, stringResource(R.string.who_is_it_answer), tileTop(WhoIsItTile.Answer)) {
                OutlinedTextField(
                    value = state.form.who,
                    onValueChange = actions.onWho,
                    label = { Text(stringResource(R.string.who_is_it_answer_who)) },
                    isError = WhoIsItFormError.WhoMissing in state.errors,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    enabled = !state.sending,
                    modifier = Modifier.fillMaxWidth(),
                )
                FormHint(stringResource(R.string.who_is_it_answer_who_help), isError = WhoIsItFormError.WhoMissing in state.errors)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = state.form.year,
                    onValueChange = actions.onYear,
                    label = { Text(stringResource(R.string.who_is_it_answer_year_label)) },
                    isError = WhoIsItFormError.YearInvalid in state.errors,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    enabled = !state.sending,
                    modifier = Modifier.fillMaxWidth(),
                )
                val yearInvalid = WhoIsItFormError.YearInvalid in state.errors
                FormHint(stringResource(if (yearInvalid) R.string.who_is_it_year_invalid else R.string.who_is_it_year_help), isError = yearInvalid)
            }
            FormTile(Icons.Outlined.Event, stringResource(R.string.who_is_it_tile_reveal), tileTop(WhoIsItTile.Reveal)) {
                RevealChoice(state, actions, revealDay, revealDays)
            }
            state.failure?.let {
                ErrorText(
                    stringResource(
                        when (it) {
                            WhoIsItSaveFailure.NeedsNetwork -> R.string.who_is_it_needs_network
                            WhoIsItSaveFailure.PhotoUnreadable -> R.string.who_is_it_photo_unreadable
                            WhoIsItSaveFailure.Failed -> R.string.who_is_it_failed
                        },
                    ),
                )
            }
        }
    }
}

private enum class WhoIsItTile { Photo, Answer, Reveal }

/** « Dans 3 jours », « Dimanche prochain », « Choisir une date », the day it gives, the early reveal. */
@Composable
private fun RevealChoice(state: WhoIsItEditUiState.Editing, actions: WhoIsItEditActions, revealDay: LocalDate?, revealDays: ClosedRange<LocalDate>) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val form = state.form
    ChipGroup {
        FormChip(stringResource(R.string.who_is_it_reveal_3days), form.reveal == WhoIsItRevealChoice.InThreeDays, { actions.onReveal(WhoIsItRevealChoice.InThreeDays) }, enabled = !state.sending)
        FormChip(stringResource(R.string.who_is_it_reveal_sunday), form.reveal == WhoIsItRevealChoice.NextSunday, { actions.onReveal(WhoIsItRevealChoice.NextSunday) }, enabled = !state.sending)
        FormChip(stringResource(R.string.who_is_it_reveal_date), form.reveal == WhoIsItRevealChoice.OnDate, { picking = true }, enabled = !state.sending)
    }
    Spacer(Modifier.height(8.dp))
    val missing = WhoIsItFormError.RevealDayMissing in state.errors
    when {
        revealDay != null -> FormHint(stringResource(R.string.who_is_it_reveal_on, frenchDate(revealDay, "EEEE d MMMM")))
        missing || form.reveal == WhoIsItRevealChoice.OnDate -> FormHint(stringResource(R.string.who_is_it_reveal_day_missing), isError = missing)
    }
    WhoIsItRevealEarlyRow(form.revealEarly, actions.onRevealEarly, enabled = !state.sending)
    FormHint(stringResource(R.string.who_is_it_reveal_early_help))
    if (picking) WhoIsItRevealDayDialog(revealDays, form.revealDay, actions.onRevealDay) { picking = false }
}

@Composable
private fun ErrorText(text: String) {
    Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
}

/** Fictional data for previews and screenshots: no real first name. */
internal fun previewWhoIsIt(revealed: Boolean) = WhoIsItPostUiState.Ready(
    post = WhoIsItPost(
        "w1", "a", "Camille", "Un mariage, au printemps", null,
        revealAt = if (revealed) null else Instant.now().plus(Duration.ofDays(3)),
        guessers = listOf("b", "c"),
    ),
    revealed = revealed,
    answer = if (revealed) WhoIsItAnswer("Mamie Jeanne et Papi Louis", 1961) else null,
    guesses = if (revealed) listOf(WhoIsItGuess("b", "Inès", "Mamie Jeanne", 1961), WhoIsItGuess("c", "Noé", "", null)) else emptyList(),
    isAuthor = false,
    canDelete = false,
    canGuess = !revealed,
    answered = listOf(WhoIsItPlayer("b", "Inès"), WhoIsItPlayer("c", "Noé")),
    players = 12,
    editing = !revealed,
)

@FamiliaPreviews
@Composable
private fun WhoIsItGuessPreview() {
    FamiliaTheme { Surface { WhoIsItPostScreen(previewWhoIsIt(revealed = false), WhoIsItActions(), {}, {}) } }
}

@FamiliaPreviews
@Composable
private fun WhoIsItRevealPreview() {
    FamiliaTheme { Surface { WhoIsItPostScreen(previewWhoIsIt(revealed = true), WhoIsItActions(), {}, {}) } }
}
