package fr.familia.app.feature.whoisit

import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.ui.SkeletonPage
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.PhotoAlbum
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import fr.familia.app.R
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.model.WhoIsItAnswer
import fr.familia.app.core.model.WhoIsItFace
import fr.familia.app.core.model.WhoIsItGuess
import fr.familia.app.core.model.WhoIsItName
import fr.familia.app.core.model.WhoIsItPeople
import fr.familia.app.core.model.WhoIsItPost
import fr.familia.app.core.model.WhoIsItRevealChoice
import fr.familia.app.core.model.WhoIsItSheet
import fr.familia.app.core.model.whoIsItRevealDays
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.photo.keepPhotoAccess
import fr.familia.app.core.photo.opensFullScreen
import fr.familia.app.core.photo.rememberFullScreenPhotos
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.LocalPhotoTheme
import fr.familia.app.core.theme.PhotoTitleShadow
import fr.familia.app.core.ui.ClayCardTitle
import fr.familia.app.core.ui.ClayLink
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FamiliaFab
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.FormSubmitButton
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.GlassSection
import fr.familia.app.core.ui.KinAvatar
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.form.ChipGroup
import fr.familia.app.core.ui.form.FormChip
import fr.familia.app.core.ui.form.FormDeleteButton
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.core.ui.form.FormOutlineButton
import fr.familia.app.core.ui.form.StickyActionBar
import fr.familia.app.core.ui.form.onOneLine
import fr.familia.app.core.ui.form.oneLineField
import fr.familia.app.core.ui.form.oneLineFieldAction
import fr.familia.app.core.ui.form.oneLineFieldMaxLines
import fr.familia.app.core.ui.form.scrollToFirstError
import fr.familia.app.core.ui.frenchDate
import fr.familia.app.core.ui.rememberFabScroll
import fr.familia.app.core.ui.rememberLeaveGuard
import fr.familia.app.feature.feed.whoIsItStatus
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

/** What one can do on a photo. */
data class WhoIsItActions(
    val onWho: (String) -> Unit = {},
    val onYear: (String) -> Unit = {},
    val onGuess: () -> Unit = {},
    val onDontKnow: () -> Unit = {},
    val onEdit: () -> Unit = {},
    val onCancelEdit: () -> Unit = {},
    val onCorrect: () -> Unit = {},
    val onHint: (String) -> Unit = {},
    val onSaveCorrection: () -> Unit = {},
    val onRevealNow: () -> Unit = {},
    val onPostpone: (LocalDate) -> Unit = {},
    val onRevealEarly: (Boolean) -> Unit = {},
    val onFace: (Int) -> Unit = {},
    val onFaceName: (WhoIsItName) -> Unit = {},
    val onFaceClose: () -> Unit = {},
    val onOpenJudging: () -> Unit = {},
    val onCloseJudging: () -> Unit = {},
    val onJudge: (Int, String, Boolean) -> Unit = { _, _, _ -> },
    val onKeep: (Int, String?) -> Unit = { _, _ -> },
    val onValidate: () -> Unit = {},
)

/** The year, of a guess or of the answer: four digits, or nothing. */
@Composable
private fun YearField(state: WhoIsItPostUiState.Ready, actions: WhoIsItActions, label: String) {
    OutlinedTextField(
        value = state.year,
        onValueChange = actions.onYear,
        label = { Text(label) },
        singleLine = true,
        isError = state.yearInvalid,
        supportingText = { Text(stringResource(if (state.yearInvalid) R.string.who_is_it_year_invalid else R.string.who_is_it_year_help)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        enabled = !state.sending,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** The name and the year, « Envoyer ma réponse », « Je ne sais pas » (an answer too). */
@Composable
private fun GuessForm(state: WhoIsItPostUiState.Ready, actions: WhoIsItActions) {
    OutlinedTextField(
        value = state.who,
        onValueChange = { actions.onWho(it.onOneLine()) },
        label = { Text(stringResource(R.string.who_is_it_guess_who)) },
        singleLine = oneLineField(),
        maxLines = oneLineFieldMaxLines(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = oneLineFieldAction()),
        enabled = !state.sending,
        modifier = Modifier.fillMaxWidth(),
    )
    YearField(state, actions, stringResource(R.string.who_is_it_guess_year))
    if (state.failed) {
        Text(stringResource(R.string.who_is_it_guess_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    FormSubmitButton(
        text = stringResource(R.string.who_is_it_guess),
        onClick = actions.onGuess,
        enabled = !state.sending && state.who.isNotBlank(),
    )
    ClayLink(stringResource(R.string.who_is_it_dont_know), onClick = actions.onDontKnow)
    if (state.myGuess != null) ClayLink(stringResource(R.string.who_is_it_cancel_change), onClick = actions.onCancelEdit)
}

/** Several faces (30/12): a row per number, the year, then the same buttons. Some faces are enough. */
@Composable
private fun FacesGuessForm(state: WhoIsItPostUiState.Ready, actions: WhoIsItActions) {
    val named = state.names.count { it != null }
    Column {
        state.names.forEachIndexed { i, name ->
            FaceRow(i + 1, filled = name != null, text = if (name == null) stringResource(R.string.feature_who_is_it) else faceName(name), onClick = { actions.onFace(i) })
        }
    }
    YearField(state, actions, stringResource(R.string.who_is_it_guess_year))
    Text(stringResource(R.string.who_is_it_author_reads, state.post.authorName), color = GlassColors.Soft, fontSize = FamSize.Note)
    if (state.failed) {
        Text(stringResource(R.string.who_is_it_guess_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    FormSubmitButton(text = stringResource(R.string.who_is_it_guess), onClick = actions.onGuess, enabled = !state.sending && named > 0)
    if (named == 0) {
        ClayLink(stringResource(R.string.who_is_it_know_nobody), onClick = actions.onDontKnow)
    } else {
        Text(pluralStringResource(R.plurals.who_is_it_faces_named, named, named, state.names.size), color = GlassColors.Soft, fontSize = FamSize.Note)
    }
    if (state.myGuess != null) ClayLink(stringResource(R.string.who_is_it_cancel_change), onClick = actions.onCancelEdit)
}

/** « Mamie Jeanne », « Je ne connais pas ». */
@Composable
internal fun faceName(name: WhoIsItName): String = name.name.ifBlank { stringResource(R.string.who_is_it_face_unknown) }

/** Its author: the hint and the answer to correct, never the photo (the guesses are about it). */
@Composable
private fun CorrectForm(state: WhoIsItPostUiState.Ready, actions: WhoIsItActions) {
    OutlinedTextField(
        value = state.hint,
        onValueChange = actions.onHint,
        label = { Text(stringResource(R.string.who_is_it_hint)) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        enabled = !state.sending,
        modifier = Modifier.fillMaxWidth(),
    )
    val faces = state.post.faces.isNotEmpty()
    if (faces) {
        // The marks do not move any more, the guesses are about them: only who it is.
        Column {
            state.names.forEachIndexed { i, name -> FaceRow(i + 1, filled = true, text = name?.name?.ifBlank { null } ?: stringResource(R.string.who_is_it_face_author_unknown), onClick = { actions.onFace(i) }) }
        }
        FormHint(stringResource(R.string.who_is_it_correct_faces_help))
    } else OutlinedTextField(
        value = state.who,
        onValueChange = { actions.onWho(it.onOneLine()) },
        label = { Text(stringResource(R.string.who_is_it_answer_who)) },
        singleLine = oneLineField(),
        maxLines = oneLineFieldMaxLines(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = oneLineFieldAction()),
        enabled = !state.sending,
        modifier = Modifier.fillMaxWidth(),
    )
    if (!state.revealed) FormHint(stringResource(R.string.who_is_it_answer_who_help))
    YearField(state, actions, stringResource(R.string.who_is_it_answer_year_label))
    if (state.failed) {
        Text(stringResource(R.string.who_is_it_correct_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    FormSubmitButton(text = stringResource(R.string.who_is_it_correct_save), onClick = actions.onSaveCorrection, enabled = !state.sending && (faces || state.who.isNotBlank()), busy = state.sending)
    FormOutlineButton(stringResource(R.string.action_cancel), actions.onCancelEdit, enabled = !state.sending)
}

/** Its author, until revealed: « Dévoiler maintenant », « Repousser », the early reveal. */
@Composable
private fun AuthorReveal(state: WhoIsItPostUiState.Ready, actions: WhoIsItActions) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    if (state.failed) {
        Text(stringResource(R.string.who_is_it_reveal_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
    }
    FormSubmitButton(text = stringResource(R.string.who_is_it_reveal_now), onClick = { confirm = true }, enabled = !state.sending)
    FormOutlineButton(stringResource(R.string.who_is_it_postpone), { picking = true }, Modifier.fillMaxWidth(), enabled = !state.sending, icon = Icons.Outlined.Event)
    WhoIsItRevealEarlyRow(state.post.revealEarly, actions.onRevealEarly, enabled = !state.sending)
    if (state.post.faces.isNotEmpty()) FormHint(stringResource(R.string.who_is_it_reveal_early_help_faces))
    if (confirm) {
        FamConfirmDialog(
            title = stringResource(R.string.who_is_it_reveal_now_title),
            body = stringResource(R.string.who_is_it_reveal_now_body),
            confirm = stringResource(R.string.who_is_it_reveal_now),
            onConfirm = { confirm = false; actions.onRevealNow() },
            onDismiss = { confirm = false },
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

/** « Ta réponse : Mamie Jeanne, vers 1962 ». */
@Composable
private fun myGuessLine(guess: WhoIsItGuess): String = when {
    guess.who.isBlank() -> stringResource(R.string.who_is_it_my_answer_none)
    guess.year != null -> stringResource(R.string.who_is_it_my_answer_year, guess.who, guess.year)
    else -> stringResource(R.string.who_is_it_my_answer, guess.who)
}

/**
 * The page of one photo (maquette qui-est-ce-v2, écrans 2 à 4): on the photo of the theme, the old
 * photo with its light sepia, then blocks of cream glass. Before the reveal: where it stands, my
 * answer, who answered; after: the answer and everyone's. « Retirer » for who may remove it.
 */
@Composable
fun WhoIsItPostScreen(state: WhoIsItPostUiState, actions: WhoIsItActions, onDelete: () -> Unit, onBack: () -> Unit, onRetry: () -> Unit = {}, people: List<WhoIsItPeople> = emptyList()) {
    val judging = (state as? WhoIsItPostUiState.Ready)?.judging == true
    // « Valider les réponses » is a page of its own: Retour goes back to the photo, and asks when something is not validated.
    val guard = rememberLeaveGuard(
        dirty = judging && (state as WhoIsItPostUiState.Ready).unsaved,
        onLeave = actions.onCloseJudging,
        title = stringResource(R.string.who_is_it_judge_leave_title),
        body = stringResource(R.string.who_is_it_judge_leave_body),
        discard = stringResource(R.string.who_is_it_judge_leave),
        keep = stringResource(R.string.who_is_it_judge_stay),
    )
    BackHandler(judging && !(state as WhoIsItPostUiState.Ready).unsaved) { actions.onCloseJudging() }
    GlassPage(title = stringResource(if (judging) R.string.who_is_it_judge else R.string.feature_who_is_it), onBack = if (judging) guard::leave else onBack) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                WhoIsItPostUiState.Loading -> SkeletonPage()
                WhoIsItPostUiState.Error -> ErrorState(
                    onRetry = onRetry,
                    modifier = Modifier.padding(ClaySpacing.screen).creamGlass(),
                    title = stringResource(R.string.who_is_it_post_error_title),
                )
                WhoIsItPostUiState.Missing -> GlassInk {
                    EmptyState(
                        icon = Icons.Outlined.PhotoAlbum,
                        title = stringResource(R.string.who_is_it_missing_title),
                        body = stringResource(R.string.who_is_it_missing_body),
                        modifier = Modifier.padding(ClaySpacing.screen).creamGlass(),
                    )
                }
                is WhoIsItPostUiState.Ready -> Column(
                    // Each of the two pages starts at its top.
                    Modifier.fillMaxSize().verticalScroll(key(state.judging) { rememberScrollState() }).imePadding().padding(horizontal = ClaySpacing.screen, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (state.judging) {
                        PostFaces(state, actions)
                        JudgeSections(state, actions)
                        return@Column
                    }
                    PostSections(state, actions)
                    if (state.canCorrect && !state.correcting) {
                        FormOutlineButton(stringResource(R.string.who_is_it_correct), actions.onCorrect, enabled = !state.sending, icon = Icons.Outlined.Edit)
                    }
                    if (state.canDelete && !state.correcting) GlassInk { RemoveButton(onDelete) }
                }
            }
            val ready = state as? WhoIsItPostUiState.Ready
            ready?.naming?.takeIf { ready.editing || ready.correcting }?.let { face ->
                val unknown = if (ready.correcting) R.string.who_is_it_face_author_unknown else R.string.who_is_it_face_unknown
                FaceNameSheet(face + 1, ready.names[face], people, stringResource(unknown), actions.onFaceName, actions.onFaceClose)
            }
        }
    }
}

/** The photo with its numbers: a touch opens the names while one answers, then says what one answered. */
@Composable
private fun PostFaces(state: WhoIsItPostUiState.Ready, actions: WhoIsItActions) {
    // Revealed, the first name shows: one sees that the faces are to touch.
    var shown by rememberSaveable(state.revealed) { mutableStateOf(if (state.revealed) 0 else null) }
    val writing = state.editing || state.correcting
    val unknown = stringResource(if (state.revealed) R.string.who_is_it_face_still_unknown else R.string.who_is_it_face_author_unknown)
    val names = when {
        state.editing -> state.names.map { name -> name?.let { faceName(it) } }
        state.correcting -> state.names.map { it?.name?.ifBlank { null } ?: unknown }
        // The true names: once revealed, or for their author.
        state.faces.isNotEmpty() -> state.faces.map { it.name.name.ifBlank { unknown } }
        else -> state.myGuess?.names.orEmpty().map { faceName(it) }
    }
    val marks = state.post.faces.mapIndexed { i, face -> WhoIsItMark(face, names.getOrNull(i)) }
    val chosen = if (writing) state.naming else shown
    HideableFacePhoto(
        FacePhotoSource.Stored(state.post.photoPath),
        marks,
        onMark = { face -> if (writing) actions.onFace(face) else shown = face.takeIf { it != shown } },
        selected = chosen,
        bubble = chosen?.takeIf { !writing }?.let { marks.getOrNull(it)?.name },
        naming = writing && chosen != null,
    )
}

/** The blocks of the page of a photo, in the order of the maquette. */
@Composable
private fun ColumnScope.PostSections(state: WhoIsItPostUiState.Ready, actions: WhoIsItActions) {
    if (state.post.faces.isEmpty()) {
        val fullScreen = rememberFullScreenPhotos()
        StorageImage(
            path = state.post.photoPath,
            contentDescription = stringResource(R.string.who_is_it_photo),
            modifier = Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(20.dp)).opensFullScreen(fullScreen, listOf(state.post.photoPath)),
            contentScale = ContentScale.Crop,
            showLoading = true,
            colorFilter = OldPhotoSepia,
        )
    } else {
        PostFaces(state, actions)
    }
    GlassSection(null) {
        Text(state.post.hint.ifBlank { stringResource(R.string.feature_who_is_it) }, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Title)
        Text(stringResource(R.string.who_is_it_by, state.post.authorName), color = GlassColors.Soft, fontSize = FamSize.Note)
        RevealBanner(state)
        if (!state.revealed && state.isAuthor) WhoIsItAnswered(state.answered, state.players)
    }
    when {
        state.correcting -> GlassSection(stringResource(R.string.who_is_it_correct_title)) { CorrectForm(state, actions) }
        state.revealed -> {
            // Without a name on any face (an app from before the faces wrote the answer), its one text.
            val named = state.faces.any { it.name.name.isNotBlank() } || (state.faces.isNotEmpty() && state.answer?.who.isNullOrBlank())
            if (named) FacesAnswer(state) else state.answer?.let { answer ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(GlassColors.GreenPale).padding(16.dp),
                ) {
                    Text(stringResource(R.string.who_is_it_answer).uppercase(Locale.FRANCE), color = GlassColors.Green, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Note)
                    Text(
                        answer.year?.let { stringResource(R.string.who_is_it_answer_year, answer.who, it) } ?: answer.who,
                        color = GlassColors.Brown,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = FamSize.Figure,
                    )
                }
            }
            if (state.canJudge) JudgeEntry(state, actions.onOpenJudging)
            GlassSection(stringResource(R.string.who_is_it_section_everyone, state.guesses.size)) {
                if (state.guesses.isEmpty()) {
                    Text(stringResource(R.string.who_is_it_no_guess_yet), color = GlassColors.Soft)
                } else if (state.faces.isNotEmpty()) {
                    FacesGuesses(state)
                } else {
                    state.guesses.forEach { guess ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KinAvatar(guess.memberId, guess.name, size = 40.dp)
                            Column(Modifier.weight(1f)) {
                                Text(guess.name, fontWeight = FontWeight.ExtraBold)
                                Text(guessText(guess), color = GlassColors.Soft, fontSize = FamSize.Note)
                            }
                        }
                        WhoIsItBadges(guess, state.answer)
                    }
                    Text(stringResource(R.string.who_is_it_no_score), color = GlassColors.Soft, fontSize = FamSize.Note)
                }
            }
        }
        state.isAuthor -> {
            if (state.canJudge) JudgeEntry(state, actions.onOpenJudging)
            state.answer?.let {
                GlassSection(stringResource(R.string.who_is_it_my_solution)) {
                    if (state.faces.isNotEmpty()) {
                        Column { state.faces.forEachIndexed { i, face -> FaceRow(i + 1, filled = true, text = face.name.name.ifBlank { stringResource(R.string.who_is_it_face_author_unknown) }) } }
                        it.year?.let { y -> Text(stringResource(R.string.who_is_it_in_year, y), fontWeight = FontWeight.ExtraBold) }
                    } else Text(it.year?.let { y -> stringResource(R.string.who_is_it_answer_year, it.who, y) } ?: it.who, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Title)
                }
            }
            if (state.canMoveReveal) GlassSection(stringResource(R.string.who_is_it_tile_reveal)) { AuthorReveal(state, actions) }
        }
        else -> {
            GlassSection(stringResource(if (state.myGuess == null) R.string.who_is_it_section_guess else R.string.who_is_it_section_my_answer)) {
                if (state.editing) {
                    if (state.post.faces.isEmpty()) GuessForm(state, actions) else FacesGuessForm(state, actions)
                } else {
                    state.myGuess?.let { mine ->
                        if (mine.names.isEmpty()) {
                            Text(myGuessLine(mine), fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Title)
                        } else {
                            Column { mine.names.forEachIndexed { i, name -> FaceRow(i + 1, filled = true, text = faceName(name)) } }
                            mine.year?.let { Text(stringResource(R.string.who_is_it_my_year, it), fontWeight = FontWeight.ExtraBold) }
                        }
                    }
                    Text(stringResource(R.string.who_is_it_change_until), color = GlassColors.Soft, fontSize = FamSize.Note)
                    if (state.canGuess) GlassButton(stringResource(R.string.who_is_it_change_answer), actions.onEdit)
                }
            }
            GlassSection(stringResource(R.string.who_is_it_section_answered, state.answered.size, maxOf(state.players, state.answered.size))) {
                WhoIsItAnswered(state.answered, state.players)
                // On a photo with faces its author judges the answers, so reads them at once: never « même pour toi ».
                val secret = if (state.post.faces.isEmpty()) stringResource(R.string.who_is_it_secret) else stringResource(R.string.who_is_it_secret_faces, state.post.authorName)
                Text(secret, color = GlassColors.Soft, fontSize = FamSize.Note)
            }
        }
    }
}

/** « 🔒 Dévoilé dans 3 jours » on the yellow of the wait, « ✅ Dévoilé ! » on the green. */
@Composable
internal fun RevealBanner(state: WhoIsItPostUiState.Ready) {
    val text = if (state.revealed) stringResource(R.string.who_is_it_revealed) else whoIsItStatus(state.post, Instant.now())
    Text(
        text,
        color = if (state.revealed) GlassColors.Green else GlassColors.Warning,
        fontWeight = FontWeight.ExtraBold,
        fontSize = FamSize.Text,
        modifier = Modifier
            .fillMaxWidth()
            .clip(FamRadius.CardShape)
            .background(if (state.revealed) GlassColors.GreenPale else WaitYellow)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    )
}

/** « Mamie Jeanne, 1962 », « Je ne sais pas ». */
@Composable
private fun guessText(guess: WhoIsItGuess): String = when {
    guess.who.isBlank() -> stringResource(R.string.who_is_it_badge_dont_know)
    guess.year != null -> stringResource(R.string.who_is_it_answer_year, guess.who, guess.year)
    else -> guess.who
}

/** The pale yellow of « on attend le dévoilement ». */
internal val WaitYellow = Color(0xFFFFF3C4)

/** A light sepia, for the display only (spec du 30/11): the old photo keeps its file as it is. */
internal val OldPhotoSepia: ColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.75f + 0.25f * 0.393f, 0.25f * 0.769f, 0.25f * 0.189f, 0f, 0f,
            0.25f * 0.349f, 0.75f + 0.25f * 0.686f, 0.25f * 0.168f, 0f, 0f,
            0.25f * 0.272f, 0.25f * 0.534f, 0.75f + 0.25f * 0.131f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

@Composable
private fun RemoveButton(onDelete: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    FormDeleteButton(stringResource(R.string.who_is_it_remove), onClick = { confirm = true })
    if (confirm) {
        FamConfirmDialog(
            title = stringResource(R.string.who_is_it_remove_title),
            body = stringResource(R.string.who_is_it_remove_body),
            confirm = stringResource(R.string.who_is_it_remove),
            dismiss = stringResource(R.string.action_keep),
            danger = true,
            onConfirm = { confirm = false; onDelete() },
            onDismiss = { confirm = false },
        )
    }
}

/**
 * Every photo (maquette, écran 1): « À deviner » first, then « Déjà dévoilés », on the photo of the
 * theme in cream glass, with « ＋ Ajouter une photo » floating (style D). [meId] says « Tu as répondu ✓ ».
 */
@Composable
fun WhoIsItListScreen(state: WhoIsItListUiState, onOpen: (String) -> Unit, onAdd: (() -> Unit)?, onBack: () -> Unit, meId: String = "", onRetry: () -> Unit = {}) {
    val fab = rememberFabScroll()
    GlassPage(title = stringResource(R.string.feature_who_is_it), onBack = onBack) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                WhoIsItListUiState.Loading -> SkeletonPage()
                WhoIsItListUiState.Error -> ErrorState(
                    onRetry = onRetry,
                    modifier = Modifier.padding(ClaySpacing.screen).creamGlass(),
                    title = stringResource(R.string.who_is_it_error_title),
                )
                is WhoIsItListUiState.Ready -> if (state.posts.isEmpty()) {
                    GlassInk {
                        EmptyState(
                            icon = Icons.Outlined.PhotoAlbum,
                            title = stringResource(R.string.who_is_it_empty_title),
                            body = stringResource(R.string.who_is_it_empty_body),
                            modifier = Modifier.padding(ClaySpacing.screen).creamGlass(),
                        )
                    }
                } else {
                    val now = remember(state) { Instant.now() }
                    val (toGuess, revealed) = state.posts.partition { !it.isRevealed(now) }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().nestedScroll(fab.connection),
                        contentPadding = PaddingValues(start = ClaySpacing.screen, end = ClaySpacing.screen, top = 8.dp, bottom = FamiliaFabDefaults.ListBottomSpace),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (toGuess.isNotEmpty()) {
                            item(key = "toGuess") { SectionTitle(stringResource(R.string.who_is_it_section_to_guess)) }
                            items(toGuess, key = { it.id }) { post -> PostRow(post, meId, now) { onOpen(post.id) } }
                        }
                        if (revealed.isNotEmpty()) {
                            item(key = "revealed") { SectionTitle(stringResource(R.string.who_is_it_section_revealed)) }
                            items(revealed, key = { it.id }) { post -> PostRow(post, meId, now) { onOpen(post.id) } }
                        }
                    }
                }
            }
            if (onAdd != null) {
                FamiliaFab(
                    stringResource(R.string.who_is_it_add),
                    onClick = onAdd,
                    expanded = fab.expanded,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(FamiliaFabDefaults.Margin),
                )
            }
        }
    }
}

/** A white title on the photo, with its shadow; the ink of the theme without a photo. */
@Composable
private fun SectionTitle(text: String) {
    val photo = LocalPhotoTheme.current != null
    Text(
        text,
        color = if (photo) Fam.OnDark else MaterialTheme.colorScheme.onBackground,
        fontWeight = FontWeight.ExtraBold,
        fontSize = FamSize.Body,
        style = if (photo) LocalTextStyle.current.copy(shadow = PhotoTitleShadow) else LocalTextStyle.current,
        modifier = Modifier.padding(start = 4.dp, top = 10.dp).semantics { heading() },
    )
}

/** One photo: its thumbnail in sepia, the tag, its hint, by whom, then where it stands. */
@Composable
private fun PostRow(post: WhoIsItPost, meId: String, now: Instant, onClick: () -> Unit) {
    val revealed = post.isRevealed(now)
    val status = when {
        revealed -> stringResource(R.string.who_is_it_row_revealed, pluralStringResource(R.plurals.who_is_it_answers, post.guessers.size, post.guessers.size))
        else -> whoIsItStatus(post, now) + " · " + stringResource(
            when {
                post.authorId == meId -> R.string.who_is_it_row_mine
                meId in post.guessers -> R.string.who_is_it_row_answered
                else -> R.string.who_is_it_row_not_answered
            },
        )
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .creamGlass(22.dp)
            .clickable(onClickLabel = stringResource(R.string.who_is_it_open), onClick = onClick)
            .padding(10.dp),
    ) {
        StorageImage(post.thumbPath, null, Modifier.size(80.dp).clip(FamRadius.CardShape), colorFilter = OldPhotoSepia)
        Spacer(Modifier.width(12.dp))
        GlassInk {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    stringResource(R.string.who_is_it_tag),
                    // AUDIT-29 (FAM-29): the ink, the orange read at 4,2:1 on the line color.
                    color = Fam.Ink,
                    fontWeight = FontWeight.Bold,
                    fontSize = FamSize.Note,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(GlassColors.Line).padding(horizontal = 8.dp, vertical = 2.dp),
                )
                Text(
                    post.hint.ifBlank { stringResource(R.string.feature_who_is_it) },
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = FamSize.Lead,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(stringResource(R.string.who_is_it_by, post.authorName), color = GlassColors.Soft, fontSize = FamSize.Note)
                Text(status, color = if (revealed) GlassColors.Green else GlassColors.Warning, fontWeight = FontWeight.Bold, fontSize = FamSize.Note)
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
    val onPlaceFace: (WhoIsItFace) -> Unit = {},
    val onFace: (Int) -> Unit = {},
    val onFaceName: (WhoIsItName) -> Unit = {},
    val onFaceClose: () -> Unit = {},
    val onFaceRemove: () -> Unit = {},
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
    people: List<WhoIsItPeople> = emptyList(),
) {
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            keepPhotoAccess(context, listOf(it))
            actions.onPhoto(it.toString())
        }
    }
    val photoChosen = state.form.photo != null
    val scroll = rememberScrollState()
    // The screen goes to the first tile with an error (plan de refonte du 21/11).
    val firstError = when {
        WhoIsItFormError.PhotoMissing in state.errors -> WhoIsItTile.Photo
        WhoIsItFormError.WhoMissing in state.errors || WhoIsItFormError.YearInvalid in state.errors -> WhoIsItTile.Answer
        WhoIsItFormError.RevealDayMissing in state.errors -> WhoIsItTile.Reveal
        else -> null
    }
    val tileTop = scrollToFirstError(scroll, state.errors, firstError)
    GlassPage(
        title = stringResource(R.string.who_is_it_add),
        onBack = onBack,
        bottomBar = { StickyActionBar(stringResource(R.string.who_is_it_publish), actions.onPublish, enabled = !state.sending, busy = state.sending) },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(scroll).imePadding().padding(horizontal = ClaySpacing.screen, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlassSection(null) { Text(stringResource(R.string.who_is_it_edit_intro), fontSize = FamSize.Body) }
            GlassSection(stringResource(R.string.who_is_it_tile_photo), tileTop(WhoIsItTile.Photo)) {
                val photo = state.form.photo
                if (photo != null) {
                    EditFaces(photo, state, actions)
                }
                GlassButton(
                    stringResource(if (state.form.photo == null) R.string.who_is_it_pick_photo else R.string.who_is_it_change_photo),
                    { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    enabled = !state.sending,
                )
                if (WhoIsItFormError.PhotoMissing in state.errors) FormHint(stringResource(R.string.who_is_it_photo_missing), isError = true)
            }
            GlassSection(stringResource(R.string.who_is_it_tile_hint)) {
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
            val oneText = state.form.faces.isEmpty()
            GlassSection(stringResource(if (oneText) R.string.who_is_it_tile_answer_secret else R.string.who_is_it_tile_year), tileTop(WhoIsItTile.Answer)) {
                if (oneText) OutlinedTextField(
                    value = state.form.who,
                    onValueChange = { actions.onWho(it.onOneLine()) },
                    label = { Text(stringResource(R.string.who_is_it_answer_who)) },
                    isError = WhoIsItFormError.WhoMissing in state.errors,
                    singleLine = oneLineField(),
                    maxLines = oneLineFieldMaxLines(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = oneLineFieldAction()),
                    enabled = !state.sending,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (oneText) FormHint(stringResource(if (photoChosen) R.string.who_is_it_answer_one_text_help else R.string.who_is_it_answer_who_help), isError = WhoIsItFormError.WhoMissing in state.errors)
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
            GlassSection(stringResource(R.string.who_is_it_tile_reveal), tileTop(WhoIsItTile.Reveal)) {
                RevealChoice(state, actions, revealDay, revealDays)
            }
            state.failure?.let {
                GlassSection(null) {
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
    state.naming?.let { at ->
        FaceNameSheet(
            at.index + 1,
            state.form.faces.getOrNull(at.index)?.name.takeIf { !at.isNew },
            people,
            stringResource(R.string.who_is_it_face_author_unknown),
            actions.onFaceName,
            actions.onFaceClose,
            onRemove = actions.onFaceRemove.takeIf { !at.isNew },
        )
    }
}

/** The photo to mark, the numbers and who they are (maquette, écran 1). A mark without a name yet shows while its names are open. */
@Composable
private fun EditFaces(photo: String, state: WhoIsItEditUiState.Editing, actions: WhoIsItEditActions) {
    val unknown = stringResource(R.string.who_is_it_face_author_unknown)
    val faces = state.form.faces
    val marks = faces.map { WhoIsItMark(it.face, it.name.name.ifBlank { unknown }) } +
        listOfNotNull(state.naming?.takeIf { it.isNew }?.let { WhoIsItMark(it.face) })
    HideableFacePhoto(
        FacePhotoSource.Picked(photo),
        marks,
        onMark = actions.onFace,
        selected = state.naming?.index,
        onPlace = if (faces.size < WhoIsItPost.MAX_FACES && !state.sending) actions.onPlaceFace else null,
        naming = state.naming != null,
    )
    FormHint(stringResource(if (faces.size < WhoIsItPost.MAX_FACES) R.string.who_is_it_faces_help else R.string.who_is_it_faces_full))
    if (faces.isNotEmpty()) {
        Column {
            faces.forEachIndexed { i, face -> FaceRow(i + 1, filled = true, text = face.name.name.ifBlank { unknown }, onClick = { actions.onFace(i) }) }
        }
        FormHint(stringResource(R.string.who_is_it_faces_secret))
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
    FormHint(stringResource(if (form.faces.isEmpty()) R.string.who_is_it_reveal_early_help else R.string.who_is_it_reveal_early_help_faces))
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

/** The same with five faces (maquette du 30/12), not answered yet or [answered]. */
internal fun previewWhoIsItFaces(answered: Boolean): WhoIsItPostUiState.Ready {
    val faces = listOf(0.15 to 0.37, 0.34 to 0.31, 0.53 to 0.33, 0.71 to 0.30, 0.86 to 0.95).map { (x, y) -> WhoIsItFace(x, y) }
    val base = previewWhoIsIt(revealed = false)
    val names = listOf(WhoIsItName("Mamie Jeanne", "k1"), WhoIsItName("Papi Louis", "k2"), WhoIsItName.Unknown, WhoIsItName("La cousine de Papi qui tenait la boulangerie du village"), WhoIsItName.Unknown)
    return base.copy(
        post = base.post.copy(faces = faces),
        names = List(faces.size) { i -> names[i].takeIf { i == 0 && !answered } },
        editing = !answered,
        myGuess = if (answered) WhoIsItGuess("d", "Lou", "Mamie Jeanne, Papi Louis", 1960, names) else null,
    )
}

/** Screens 4 and 5 of the maquette: the author judges, then everyone reads. */
internal fun previewWhoIsItJudged(revealed: Boolean): WhoIsItPostUiState.Ready {
    val base = previewWhoIsItFaces(answered = true)
    val rose = WhoIsItName("Tante Rose", "k3")
    val marcel = WhoIsItName("Oncle Marcel", "k4")
    val cousin = WhoIsItName("La cousine de Papi qui tenait la boulangerie du village")
    val (jeanne, louis) = base.myGuess!!.names
    val none = WhoIsItName.Unknown
    fun text(name: String) = WhoIsItName(name)
    val guesses = listOf(
        WhoIsItGuess("b", "Inès", "", 1960, listOf(jeanne, louis, none, marcel, none)),
        WhoIsItGuess("c", "Noé", "", 1961, listOf(jeanne, marcel, none, text("Un ami de Papi"), text("La cousine de la boulangerie"))),
        WhoIsItGuess("d", "Lou", "", null, listOf(jeanne, louis, rose, none, none)),
        WhoIsItGuess("e", "Jules", "", 1958, listOf(text("La maman de Paul"), none, text("Rosie"), marcel, none)),
    )
    val before = WhoIsItSheet(WhoIsItAnswer("", 1961, names = listOf(jeanne, louis, rose, none, cousin)), emptyMap())
    val sheet = if (revealed) before.judge(0, "t:la maman de paul", false).judge(2, "t:rosie", true).keep(3, "p:k4", guesses) else before
    return base.copy(
        post = if (revealed) base.post.copy(revealAt = null) else base.post,
        revealed = revealed,
        isAuthor = !revealed,
        canGuess = false,
        myGuess = null,
        canCorrect = !revealed,
        answer = sheet.answer,
        guesses = guesses,
        faces = sheet.review(guesses),
        canJudge = !revealed,
        judging = !revealed,
    )
}

/** The names of the picker, fictional. */
internal val previewWhoIsItPeople = listOf(
    WhoIsItPeople("Les Martin", listOf(WhoIsItName("Camille", "a"), WhoIsItName("Noé", "c"), WhoIsItName("Lou", "d"))),
    WhoIsItPeople("Les Bernard", listOf(WhoIsItName("Inès", "b"), WhoIsItName("Jules", "e"))),
    WhoIsItPeople("Dans l’arbre", listOf(WhoIsItName("Mamie Jeanne", "k1"), WhoIsItName("Papi Louis", "k2"), WhoIsItName("Tante Rose", "k3"))),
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
