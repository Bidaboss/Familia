package fr.familia.app.feature.capsules

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import fr.familia.app.R
import fr.familia.app.core.model.Capsule
import fr.familia.app.core.photo.keepPhotoAccess
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamChoiceRow
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.GlassSection
import fr.familia.app.core.ui.LoadingState
import fr.familia.app.core.ui.PickGroup
import fr.familia.app.core.ui.Picto
import fr.familia.app.core.ui.PictoText
import fr.familia.app.core.ui.UnsavedWork
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.core.ui.form.PeopleRow
import fr.familia.app.core.ui.form.PersonChoice
import fr.familia.app.core.ui.form.StickyActionBar
import fr.familia.app.core.ui.householdState
import fr.familia.app.core.ui.toggleHousehold
import fr.familia.app.core.ui.toggleMember
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/** What the screen can ask of its ViewModel. */
data class CapsuleEditActions(
    val onText: (String) -> Unit = {},
    val onToggleRecipient: (String) -> Unit = {},
    val onRecipients: (Set<String>) -> Unit = {},
    val onOpenAt: (LocalDate) -> Unit = {},
    val onAddPhotos: (List<String>) -> Unit = {},
    val onRemovePhoto: (String) -> Unit = {},
    /** « Suivant : le jour ». */
    val onNext: () -> Unit = {},
    /** « ← » on the day: back to the message. */
    val onPrevious: () -> Unit = {},
    val onShortcut: (CapsuleShortcut) -> Unit = {},
    /** « Sceller la capsule »: asks « Sceller pour le … ? ». */
    val onAskSeal: () -> Unit = {},
    val onCancelSeal: () -> Unit = {},
    /** « Sceller », in the sheet: it cannot be undone. */
    val onSeal: () -> Unit = {},
    /** « Réessayer », when the family could not be read. */
    val onRetry: () -> Unit = {},
)

/**
 * « Nouvelle capsule » in two steps (récit 132, maquette capsule-v1.png), in the glass of the
 * Planning v2: the message, its photos and for whom; then the day, with « Noël prochain »,
 * « Dans 1 an », « Dans 5 ans » or « Choisir un jour », and the time left in words. « Sceller »
 * asks first, in a sheet. Stateless.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CapsuleEditScreen(state: CapsuleEditUiState, actions: CapsuleEditActions, onBack: () -> Unit) {
    val editing = state as? CapsuleEditUiState.Editing
    val onDay = editing?.step == CapsuleStep.Day
    // On the day, « ← » goes back to the message, which is kept.
    BackHandler(enabled = onDay && editing?.isSaving == false) { actions.onPrevious() }
    // On the message, a capsule begun is asked before it is lost (audit du 18/12, CAD-02).
    val form = editing?.form
    val begun = !onDay && form != null && (form.text.isNotBlank() || form.photos.isNotEmpty() || form.recipientIds.isNotEmpty())
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    // REG-101: the silent update waits while something is typed here.
    UnsavedWork.Track(begun)
    BackHandler(enabled = begun && editing?.isSaving == false) { confirmLeave = true }
    if (confirmLeave) {
        FamConfirmDialog(
            title = stringResource(R.string.capsule_leave_title),
            body = stringResource(R.string.capsule_leave_body),
            confirm = stringResource(R.string.dialog_leave_discard),
            dismiss = stringResource(R.string.capsule_leave_keep),
            danger = true,
            onConfirm = { confirmLeave = false; onBack() },
            onDismiss = { confirmLeave = false },
        )
    }
    GlassPage(
        title = stringResource(R.string.capsules_add),
        onBack = {
            when {
                onDay -> actions.onPrevious()
                begun -> confirmLeave = true
                else -> onBack()
            }
        },
        actions = { HelpButton(ScreenHelp.Capsules) },
        bottomBar = {
            if (editing != null) {
                StickyActionBar(
                    text = stringResource(if (onDay) R.string.capsule_edit_seal else R.string.capsule_edit_next),
                    onClick = if (onDay) actions.onAskSeal else actions.onNext,
                    enabled = !editing.isSaving,
                    busy = editing.isSaving,
                    leading = if (onDay) "🔏" else null,
                )
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                CapsuleEditUiState.Loading, is CapsuleEditUiState.Done -> LoadingState(Modifier.align(Alignment.Center))
                CapsuleEditUiState.Unavailable -> ErrorState(
                    onRetry = actions.onRetry,
                    modifier = Modifier.padding(ClaySpacing.screen).creamGlass(),
                    title = stringResource(R.string.capsule_form_error_title),
                )
                is CapsuleEditUiState.Editing -> Form(state, actions)
            }
        }
    }
    val day = editing?.form?.openAt
    if (editing != null && editing.confirming && day != null) SealSheet(day, actions)
}

@Composable
private fun Form(state: CapsuleEditUiState.Editing, actions: CapsuleEditActions) {
    val scroll = rememberScrollState()
    // A new step starts at its top.
    LaunchedEffect(state.step) { scroll.scrollTo(0) }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(scroll).imePadding().padding(horizontal = ClaySpacing.screen, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StepLine(state.step)
        when (state.step) {
            CapsuleStep.Message -> MessageStep(state, actions)
            CapsuleStep.Day -> DayStep(state, actions)
        }
        state.failure?.let { failure ->
            GlassSection(title = null) {
                FormHint(
                    stringResource(
                        when (failure) {
                            CapsuleSaveFailure.NeedsNetwork -> R.string.capsule_edit_needs_network
                            CapsuleSaveFailure.PhotoUnreadable -> R.string.capsule_edit_photo_unreadable
                            CapsuleSaveFailure.Failed -> R.string.capsule_edit_failed
                        },
                    ),
                    isError = true,
                )
            }
        }
        state.sendingPhoto?.let { n ->
            // Text only: a moving bar would freeze the screenshots.
            GlassSection(title = null) {
                Text(
                    if (n == 0) stringResource(R.string.capsule_edit_sealing) else stringResource(R.string.capsule_edit_sending_photo, n, state.form.photos.size),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** « Étape 1 sur 2 », on a small cream glass, readable on every photo. */
@Composable
private fun StepLine(step: CapsuleStep) {
    GlassInk {
        Text(
            stringResource(R.string.capsule_edit_step, step.ordinal + 1),
            color = GlassColors.Brown,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.creamGlass(16.dp).padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

/** Step 1: the message and its photos, then for whom. */
@Composable
private fun MessageStep(state: CapsuleEditUiState.Editing, actions: CapsuleEditActions) {
    val form = state.form
    val enabled = !state.isSaving
    GlassSection(stringResource(R.string.capsule_edit_message_title)) {
        val label = stringResource(R.string.capsule_edit_text)
        val missing = CapsuleFormError.TextMissing in state.errors
        OutlinedTextField(
            value = form.text,
            onValueChange = actions.onText,
            isError = missing,
            minLines = 5,
            enabled = enabled,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        )
        FormHint(stringResource(R.string.capsule_edit_count, form.text.length, Capsule.MAX_TEXT), isError = missing)
        Photos(state, actions)
    }
    GlassSection(stringResource(R.string.capsule_edit_who)) {
        if (state.groups.isNotEmpty()) {
            // By household (règle de l'admin, 17/11): the household box ticks all of it.
            Faces(state.groups, form.recipientIds, enabled, actions.onRecipients)
        } else {
            PeopleRow(
                choices = state.members.map { PersonChoice(it.id, it.firstName, selected = it.id in form.recipientIds, memberId = it.id) },
                multiple = true,
                onToggle = { id -> if (enabled) actions.onToggleRecipient(id) },
            )
        }
        if (CapsuleFormError.NoRecipient in state.errors) FormHint(stringResource(R.string.capsule_edit_no_recipient), isError = true)
    }
}

/** Step 2: the day, by a shortcut or the calendar, and the time left in words. */
@Composable
private fun DayStep(state: CapsuleEditUiState.Editing, actions: CapsuleEditActions) {
    val day = state.form.openAt
    val enabled = !state.isSaving
    val first = Capsule.earliestOpening(state.today)
    val last = Capsule.latestOpening(state.today)
    GlassSection(stringResource(R.string.capsule_edit_when)) {
        val shortcuts = CapsuleShortcut.entries.associateWith { shortcutDay(it, state.today) }
        shortcuts.forEach { (shortcut, shortcutDay) ->
            FamChoiceRow(
                stringResource(
                    when (shortcut) {
                        CapsuleShortcut.NextChristmas -> R.string.capsule_shortcut_christmas
                        CapsuleShortcut.InOneYear -> R.string.capsule_shortcut_one_year
                        CapsuleShortcut.InFiveYears -> R.string.capsule_shortcut_five_years
                    },
                ),
                onClick = { actions.onShortcut(shortcut) },
                enabled = enabled,
                selected = day == shortcutDay,
                lead = if (shortcut == CapsuleShortcut.NextChristmas) ({ ChoiceSign("🎄") }) else null,
            )
        }
        OpenDayButton(day, first, last, enabled, chosen = day != null && day !in shortcuts.values, onPick = actions.onOpenAt)
        val wrong = CapsuleFormError.DateMissing in state.errors || CapsuleFormError.DateOutOfRange in state.errors
        if (wrong) FormHint(stringResource(R.string.capsule_edit_no_date), isError = true)
        if (day != null) {
            Text(
                stringResource(R.string.capsule_opens_on, capsuleDay(day)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
            )
            timeUntil(state.today, day)?.let { (years, months) -> Text(remainingWords(years, months), style = MaterialTheme.typography.bodyLarge) }
        }
        FormHint(stringResource(R.string.capsule_edit_when_hint, capsuleDay(first), capsuleDay(last)))
        FormHint(stringResource(R.string.capsule_edit_sealed_note))
    }
}

/** « Elle s'ouvrira dans 1 an et 3 mois. » */
@Composable
private fun remainingWords(years: Int, months: Int): String {
    val y = pluralStringResource(R.plurals.capsule_years, years, years)
    val m = pluralStringResource(R.plurals.capsule_months, months, months)
    return when {
        years == 0 -> stringResource(R.string.capsule_remaining_one, m)
        months == 0 -> stringResource(R.string.capsule_remaining_one, y)
        else -> stringResource(R.string.capsule_remaining_two, y, m)
    }
}

/** « Sceller pour le 25 décembre 2027 ? »: sealing cannot be undone. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SealSheet(day: LocalDate, actions: CapsuleEditActions) {
    ModalBottomSheet(onDismissRequest = actions.onCancelSeal, containerColor = GlassColors.Cream) {
        SealChoices(day, actions)
    }
}

/** What the sheet of « Sceller » holds. */
@Composable
internal fun SealChoices(day: LocalDate, actions: CapsuleEditActions) {
    GlassInk {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                stringResource(R.string.capsule_seal_confirm_title, capsuleDay(day)),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(R.string.capsule_edit_sealed_note), style = MaterialTheme.typography.bodyLarge, color = GlassColors.Soft)
            FamButton(stringResource(R.string.capsule_seal_confirm), onClick = actions.onSeal, modifier = Modifier.fillMaxWidth(), leading = "🔏")
            GlassButton(stringResource(R.string.action_cancel), onClick = actions.onCancelSeal, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Each household: its box, which ticks all of it, then a round per member. */
@Composable
private fun Faces(groups: List<PickGroup>, selected: Set<String>, enabled: Boolean, onChange: (Set<String>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        groups.forEach { group ->
            val ids = group.members.map { it.id }
            val state = householdState(selected, ids)
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .triStateToggleable(state = state, enabled = enabled && ids.isNotEmpty(), role = Role.Checkbox) { onChange(toggleHousehold(selected, ids)) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TriStateCheckbox(state = state, onClick = null, enabled = enabled && ids.isNotEmpty())
                Spacer(Modifier.width(12.dp))
                Text(
                    group.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).semantics { heading() },
                )
            }
            PeopleRow(
                choices = group.members.map { PersonChoice(it.id, it.firstName, selected = it.id in selected, memberId = it.id) },
                multiple = true,
                onToggle = { id -> if (enabled) onChange(toggleMember(selected, id)) },
            )
        }
    }
}

@Composable
private fun Photos(state: CapsuleEditUiState.Editing, actions: CapsuleEditActions) {
    // The Android photo picker: no permission to ask, and it works on every phone of the family.
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(Capsule.MAX_PHOTOS)) { uris ->
        keepPhotoAccess(context, uris)
        actions.onAddPhotos(uris.map { it.toString() })
    }
    state.form.photos.forEachIndexed { index, uri ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            AsyncImage(
                model = uri,
                contentDescription = stringResource(R.string.capsule_photo, index + 1, state.form.photos.size),
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(72.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant),
            )
            if (!state.isSaving) {
                FamButton(
                    stringResource(R.string.capsule_edit_photo_remove, index + 1),
                    onClick = { actions.onRemovePhoto(uri) },
                    modifier = Modifier.fillMaxWidth(),
                    kind = FamButtonKind.Secondary,
                )
            }
        }
    }
    if (state.canAddPhotos && !state.isSaving) {
        FamButton(
            stringResource(R.string.capsule_edit_add_photos, Capsule.MAX_PHOTOS - state.form.photos.size),
            onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            modifier = Modifier.fillMaxWidth(),
            kind = FamButtonKind.Secondary,
            icon = Icons.Outlined.AddAPhoto,
        )
    }
}

/** The sign before a choice of the day: seen, never read out (CAD-46). */
@Composable
private fun ChoiceSign(emoji: String) = PictoText(emoji, Modifier.clearAndSetSemantics {}, fontSize = FamSize.Lead)

/** « 🗓️ Choisir un jour »: a calendar where only the days the rules accept can be picked. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpenDayButton(day: LocalDate?, first: LocalDate, last: LocalDate, enabled: Boolean, chosen: Boolean, onPick: (LocalDate) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    FamChoiceRow(stringResource(R.string.capsule_shortcut_pick), onClick = { open = true }, enabled = enabled, selected = chosen, lead = { ChoiceSign(Picto.Calendar.emoji) })
    if (open) {
        val firstMillis = first.toUtcMillis()
        val lastMillis = last.toUtcMillis()
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = (day ?: first.plusMonths(11)).toUtcMillis(),
            yearRange = first.year..last.year,
            selectableDates = remember(firstMillis, lastMillis) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis in firstMillis..lastMillis
                }
            },
        )
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                FamTextButton(
                    stringResource(R.string.action_choose),
                    onClick = {
                        pickerState.selectedDateMillis?.let { onPick(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                        open = false
                    },
                )
            },
            dismissButton = {
                FamTextButton(stringResource(R.string.action_cancel), onClick = { open = false })
            },
        ) { DatePicker(state = pickerState) }
    }
}

private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

/** A half-written capsule of Camille for Inès, for previews and screenshots: no photo to load. */
internal fun previewCapsuleEdit(): CapsuleEditUiState.Editing = CapsuleEditUiState.Editing(
    form = CapsuleForm(text = "Un petit mot pour Noël prochain.", recipientIds = setOf("b"), openAt = LocalDate.of(2027, 12, 24)),
    today = LocalDate.of(2026, 11, 16),
    members = listOf(RecipientChoice("a", "Camille"), RecipientChoice("b", "Inès"), RecipientChoice("c", "Noé"), RecipientChoice("d", "Lou")),
)

/** The same capsule at its second step: a day chosen in the calendar. */
internal fun previewCapsuleEditDay(): CapsuleEditUiState.Editing = previewCapsuleEdit().copy(step = CapsuleStep.Day)

@FamiliaPreviews
@Composable
private fun CapsuleEditPreview() {
    FamiliaTheme { Surface { CapsuleEditScreen(previewCapsuleEdit(), CapsuleEditActions(), {}) } }
}

@FamiliaPreviews
@Composable
private fun CapsuleEditDayPreview() {
    FamiliaTheme { Surface { CapsuleEditScreen(previewCapsuleEditDay(), CapsuleEditActions(), {}) } }
}
