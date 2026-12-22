package fr.familia.app.feature.members.edit

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.MemberColors
import fr.familia.app.core.theme.OnMemberColor
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FamDialogButton
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.GlassSection
import fr.familia.app.core.ui.HouseholdMemberPicker
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.core.ui.SkeletonList
import fr.familia.app.core.ui.UnsavedWork
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.form.ChoiceTile
import fr.familia.app.core.ui.form.ChoiceTiles
import fr.familia.app.core.ui.form.FormDeleteButton
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.core.ui.form.FormLabel
import fr.familia.app.core.ui.form.FormTile
import fr.familia.app.core.ui.form.StickyActionBar
import fr.familia.app.core.ui.form.onOneLine
import fr.familia.app.core.ui.form.oneLineField
import fr.familia.app.core.ui.form.oneLineFieldAction
import fr.familia.app.core.ui.form.oneLineFieldMaxLines
import fr.familia.app.core.ui.form.scrollToFirstError
import fr.familia.app.core.ui.isLargeText
import fr.familia.app.core.ui.memberColorName
import fr.familia.app.core.ui.pickGroups
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Admin form for one member. Stateless: every change goes through [onChange]. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberEditScreen(
    state: MemberEditUiState,
    onChange: ((MemberForm) -> MemberForm) -> Unit,
    onAddHousehold: (String) -> Unit,
    onSave: () -> Unit,
    onBack: () -> Unit,
    today: LocalDate = familyToday(),
    onRemove: () -> Unit = {},
    onInvite: (firstName: String, email: String) -> Unit = { _, _ -> },
) {
    // Leaving a changed form asks first, so a slip of the thumb does not lose what was typed.
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    val hasChanges = (state as? MemberEditUiState.Editing)?.hasChanges == true
    val back: () -> Unit = {
        if (hasChanges) {
            confirmLeave = true
        } else {
            onBack()
        }
    }
    // REG-101: the silent update waits while something is typed here.
    UnsavedWork.Track(hasChanges)
    BackHandler(enabled = hasChanges) { confirmLeave = true }
    if (confirmLeave) {
        FamConfirmDialog(
            title = stringResource(R.string.member_leave_title),
            body = stringResource(R.string.member_leave_body),
            confirm = stringResource(R.string.dialog_leave_discard),
            dismiss = stringResource(R.string.member_leave_keep),
            danger = true,
            onConfirm = { confirmLeave = false; onBack() },
            onDismiss = { confirmLeave = false },
        )
    }
    val editing = state as? MemberEditUiState.Editing
    // In glass like the other forms (AUDIT-12): the photo of the theme, « ← » and « ? » in cream rounds.
    GlassPage(
        title = stringResource(
            when {
                state is MemberEditUiState.Added -> R.string.member_added_title
                editing?.isNew == false -> R.string.member_edit_title
                else -> R.string.member_add_title
            },
        ),
        onBack = back,
        actions = { HelpButton(ScreenHelp.Family) },
        bottomBar = {
            if (editing != null) {
                StickyActionBar(stringResource(R.string.member_save), onClick = onSave, enabled = !editing.isSaving, busy = editing.isSaving)
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                MemberEditUiState.Loading, is MemberEditUiState.Saved ->
                    SkeletonList(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 16.dp), count = 3)
                MemberEditUiState.NotFound -> EmptyState(
                    icon = Icons.Outlined.PersonOff,
                    title = stringResource(R.string.member_not_found_title),
                    body = stringResource(R.string.member_not_found_body),
                )
                is MemberEditUiState.Editing ->
                    MemberFormContent(state, onChange, onAddHousehold, onSave, onRemove, onInvite, today)
                is MemberEditUiState.Added -> AddedContent(state, onInvite, onBack)
            }
        }
    }
}

@Composable
private fun MemberFormContent(
    state: MemberEditUiState.Editing,
    onChange: ((MemberForm) -> MemberForm) -> Unit,
    onAddHousehold: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSave: () -> Unit,
    onRemove: () -> Unit,
    onInvite: (firstName: String, email: String) -> Unit,
    today: LocalDate,
) {
    val form = state.form
    val errors = state.errors
    val scroll = rememberScrollState()
    // After a refused « Enregistrer », the page goes up to the first tile to fix (recette 3).
    val part = scrollToFirstError(scroll, errors, errors.map { it.part() }.minOrNull())
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // The avatar and its color in one tile (lot-3-fiche-et-reglages.png): no dialog any more.
        AvatarHeader(form) { index -> onChange { it.copy(colorIndex = index) } }

        FormTile(icon = Icons.Outlined.Group, title = stringResource(R.string.member_tile_who), modifier = part(MemberPart.Who)) {
            FormLabel(stringResource(R.string.member_first_name))
            OutlinedTextField(
                value = form.firstName,
                onValueChange = { value -> onChange { it.copy(firstName = value.onOneLine()) } },
                shape = FamRadius.SmallShape,
                isError = FormError.FirstNameMissing in errors || FormError.FirstNameTooLong in errors,
                supportingText = errorText(errors, FormError.FirstNameMissing, FormError.FirstNameTooLong),
                singleLine = oneLineField(),
                maxLines = oneLineFieldMaxLines(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = oneLineFieldAction()),
                modifier = Modifier.fillMaxWidth(),
            )
            BirthDateField(form.birthDate, FormError.BirthDateInFuture in errors, today) { date ->
                onChange { it.copy(birthDate = date) }
            }
            FormLabel(stringResource(R.string.member_profile))
            ChoiceTiles(MemberProfile.entries, columns = 3) { profile, tileModifier ->
                ChoiceTile(
                    title = stringResource(profile.labelRes()),
                    selected = form.profile == profile,
                    onClick = { onChange { it.copy(profile = profile) } },
                    modifier = tileModifier,
                )
            }
            if (form.needsEmail) {
                FormLabel(stringResource(R.string.member_email))
                OutlinedTextField(
                    value = form.email,
                    onValueChange = { value -> onChange { it.copy(email = value.onOneLine()) } },
                    shape = FamRadius.SmallShape,
                    isError = FormError.EmailInvalid in errors || FormError.EmailTaken in errors,
                    supportingText = errorText(errors, FormError.EmailInvalid, FormError.EmailTaken)
                        ?: if (state.canEditEmail) helpText(stringResource(R.string.member_email_help_optional)) else null,
                    enabled = state.canEditEmail,
                    singleLine = oneLineField(),
                    maxLines = oneLineFieldMaxLines(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = oneLineFieldAction()),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            // One sentence for every field this member cannot change, instead of one per field.
            if (!state.canEditEmail && form.needsEmail || !state.canEditParents && form.needsParents) {
                FormHint(stringResource(R.string.member_locked_fields))
            }
        }

        HouseholdSection(
            state.households,
            form.householdId,
            errors,
            onChange,
            onAddHousehold = if (state.canAddHousehold) onAddHousehold else null,
            modifier = part(MemberPart.Household),
        )

        if (form.needsParents) {
            FormTile(icon = Icons.Outlined.FamilyRestroom, title = stringResource(R.string.member_parents), modifier = part(MemberPart.Parents)) {
                FormHint(stringResource(R.string.member_parents_help))
                // By household, the child's first; a household ticks its adults (règle de l'admin, 17/11).
                HouseholdMemberPicker(
                    groups = pickGroups(state.adults, state.households, form.householdId),
                    selected = form.parentIds,
                    onChange = { ids -> onChange { it.copy(parentIds = ids) } },
                    enabled = state.canEditParents,
                )
                errorText(errors, FormError.SoleParentOfChild, FormError.ParentsMissing, FormError.TooManyParents)?.invoke()
            }
        }

        if (state.saveFailed) {
            Text(
                stringResource(R.string.member_save_failed),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (state.canInvite) {
            FamButton(
                stringResource(R.string.invite_send),
                onClick = { onInvite(form.firstName.trim(), form.email.trim().lowercase()) },
                modifier = Modifier.fillMaxWidth(),
                kind = FamButtonKind.Secondary,
            )
        }
        // « Retirer » at the very bottom, with a pale red outline (recette de la refonte, point 7).
        if (state.canRemove) RemoveButton(form.firstName, state.soleParentOf, enabled = !state.isSaving, onRemove)
        if (state.removeOwnerOnly) {
            FormHint(stringResource(R.string.member_remove_owner_only, form.firstName))
        }
    }
}

/** The avatar as it will look, 96 dp, and the colors to choose from under it, in one tile. */
@Composable
private fun AvatarHeader(form: MemberForm, onPickColor: (Int) -> Unit) {
    val preview = form.toMember(id = "preview", uid = null).copy(firstName = form.firstName.ifBlank { "?" })
    GlassSection(null) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MemberAvatar(preview, size = 96.dp)
            // Folded: the name comes first, a color is already given (FAM-11).
            var choosing by rememberSaveable { mutableStateOf(false) }
            if (choosing) {
                ColorChoices(form.colorIndex, onPickColor)
                FormHint(stringResource(R.string.member_color_hint))
            } else {
                FamTextButton(stringResource(R.string.member_color_change), onClick = { choosing = true })
            }
        }
    }
}

@Composable
private fun RemoveButton(firstName: String, soleParentOf: List<String>, enabled: Boolean, onRemove: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    val blocked = soleParentOf.isNotEmpty()
    FormDeleteButton(stringResource(R.string.member_remove), onClick = { confirm = true }, enabled = enabled && !blocked)
    if (blocked) {
        Text(
            stringResource(R.string.member_remove_blocked, soleParentOf.joinToString(", ")),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    if (confirm) {
        FamConfirmDialog(
            title = stringResource(R.string.member_remove_title, firstName),
            body = elidedStringResource(R.string.member_remove_body, firstName),
            confirm = stringResource(R.string.dialog_remove_member),
            dismiss = stringResource(R.string.action_keep),
            danger = true,
            onConfirm = { confirm = false; onRemove() },
            onDismiss = { confirm = false },
        )
    }
}

/** After adding a member: offer to send the invitation right away. */
@Composable
private fun AddedContent(
    state: MemberEditUiState.Added,
    onInvite: (firstName: String, email: String) -> Unit,
    onDone: () -> Unit,
) {
    EmptyState(
        icon = Icons.Outlined.CheckCircle,
        title = stringResource(R.string.member_added_body_title, state.firstName),
        body = when {
            state.email != null -> stringResource(R.string.member_added_body_invite)
            state.hasApp -> stringResource(R.string.member_added_body_no_email, state.firstName)
            else -> stringResource(R.string.member_added_body_no_app, state.firstName)
        },
        action = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                if (state.email != null) {
                    FamButton(stringResource(R.string.invite_send), onClick = { onInvite(state.firstName, state.email) }, modifier = Modifier.fillMaxWidth(), icon = Icons.Outlined.Share)
                }
                FamButton(
                    stringResource(R.string.action_done),
                    onClick = onDone,
                    modifier = Modifier.fillMaxWidth(),
                    kind = if (state.email != null) FamButtonKind.Secondary else FamButtonKind.Primary,
                )
            }
        },
    )
}

@Composable
private fun HouseholdSection(
    households: List<Household>,
    selectedId: String?,
    errors: Set<FormError>,
    onChange: ((MemberForm) -> MemberForm) -> Unit,
    /** Null for a chef de famille: only the admin principal creates households. */
    onAddHousehold: ((String) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var dialogOpen by rememberSaveable { mutableStateOf(false) }
    FormTile(icon = Icons.Outlined.Home, title = stringResource(R.string.member_tile_household), modifier = modifier) {
        ChoiceTiles(households, columns = 2) { household, tileModifier ->
            ChoiceTile(
                title = household.name,
                selected = household.id == selectedId,
                onClick = { onChange { it.copy(householdId = household.id) } },
                modifier = tileModifier,
            )
        }
        if (onAddHousehold != null) {
            FamButton(
                stringResource(R.string.member_household_new),
                onClick = { dialogOpen = true },
                modifier = Modifier.fillMaxWidth(),
                kind = FamButtonKind.Secondary,
                leading = "＋",
            )
        }
        errorText(errors, FormError.HouseholdMissing)?.invoke()
    }
    if (dialogOpen && onAddHousehold != null) {
        var name by rememberSaveable { mutableStateOf("") }
        FamConfirmDialog(
            title = stringResource(R.string.member_household_new),
            confirm = stringResource(R.string.action_create),
            confirmEnabled = name.isNotBlank(),
            onConfirm = { onAddHousehold(name); dialogOpen = false },
            onDismiss = { dialogOpen = false },
            content = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.onOneLine().take(MAX_FIRST_NAME) },
                    label = { Text(stringResource(R.string.member_household_name)) },
                    singleLine = oneLineField(),
                    maxLines = oneLineFieldMaxLines(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = oneLineFieldAction()),
                )
            },
        )
    }
}

/** « Changer », in the field of the birth date. */
@Composable
private fun ChangeLabel() = Text(
    stringResource(R.string.member_birth_date_change),
    color = Fam.Accent,
    fontWeight = FontWeight.ExtraBold,
    fontSize = FamSize.Note,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BirthDateField(date: LocalDate?, inFuture: Boolean, today: LocalDate, onPick: (LocalDate?) -> Unit) {
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    // Its label above, like the other fields; a tap on the box opens the calendar.
    FormLabel(stringResource(R.string.member_birth_date))
    // In large text, « Changer » goes under the date and « Effacer » under the field: the date keeps its words whole.
    val large = isLargeText()
    val shown = date?.format(dateFormatter) ?: stringResource(R.string.member_birth_date_none)
    val field: @Composable (Modifier) -> Unit = { modifier ->
        Surface(
            onClick = { pickerOpen = true },
            shape = FamRadius.SmallShape,
            color = Fam.Surface,
            border = BorderStroke(1.5.dp, if (inFuture) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outline),
            modifier = modifier.heightIn(min = 56.dp),
        ) {
            // A white field of 12 dp, the date and « Changer » at its end (AUDIT-12, maquette Membre).
            if (large) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                    Text(shown, style = MaterialTheme.typography.titleMedium)
                    ChangeLabel()
                }
            } else {
                Row(Modifier.padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(shown, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    ChangeLabel()
                }
            }
        }
    }
    val clear: @Composable () -> Unit = {
        if (date != null) {
            FamTextButton(stringResource(R.string.action_clear), onClick = { onPick(null) })
        }
    }
    if (large) {
        Column {
            field(Modifier.fillMaxWidth())
            clear()
        }
    } else {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            field(Modifier.weight(1f))
            clear()
        }
    }
    if (inFuture) errorText(setOf(FormError.BirthDateInFuture), FormError.BirthDateInFuture)?.invoke()
    if (pickerOpen) {
        val todayMillis = today.toUtcMillis()
        // A birth date is typed rather than scrolled to, decades back (audit DESIGN du 14/11);
        // the calendar stays one tap away.
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date?.toUtcMillis(),
            initialDisplayMode = DisplayMode.Input,
            selectableDates = remember(todayMillis) {
                object : SelectableDates {
                    override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMillis
                    override fun isSelectableYear(year: Int) = year <= today.year
                }
            },
        )
        DatePickerDialog(
            onDismissRequest = { pickerOpen = false },
            confirmButton = {
                FamDialogButton(stringResource(R.string.action_choose), onClick = {
                    pickerState.selectedDateMillis?.let { onPick(it.toUtcDate()) }
                    pickerOpen = false
                })
            },
            dismissButton = {
                FamDialogButton(stringResource(R.string.action_cancel), onClick = { pickerOpen = false })
            },
        ) { DatePicker(state = pickerState) }
    }
}

@Composable
internal fun ColorChoices(selected: Int?, onPick: (Int) -> Unit) {
    // As many as the width holds, spread so that the 13th never stays alone on its line (audit design 21/12).
    fr.familia.app.core.ui.BalancedRows(MemberColors.size, 56.dp) { index ->
        val isSelected = index == selected
        val label = memberColorName(index)
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MemberColors[index])
                .then(
                    // Two rings, dark then white: seen on a dark color as on a pale one (FAM-120).
                    if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape).padding(2.dp).border(3.dp, Fam.Surface, CircleShape) else Modifier,
                )
                .selectable(selected = isSelected, role = Role.RadioButton) { onPick(index) }
                .semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) {
            if (isSelected) Icon(Icons.Filled.Check, contentDescription = null, tint = OnMemberColor)
        }
    }
}

/** Supporting text showing the first of [kinds] present in [errors], or null if none is. */
@Composable
internal fun errorText(errors: Set<FormError>, vararg kinds: FormError): (@Composable () -> Unit)? {
    val error = kinds.firstOrNull { it in errors } ?: return null
    val message = stringResource(error.messageRes())
    return { Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
}

private fun helpText(text: String): @Composable () -> Unit = { Text(text) }

/** The tiles of the fiche, in their order on the page: the first one in error is scrolled to. */
private enum class MemberPart { Who, Household, Parents }

private fun FormError.part(): MemberPart = when (this) {
    FormError.FirstNameMissing, FormError.FirstNameTooLong, FormError.EmailInvalid, FormError.EmailTaken,
    FormError.BirthDateInFuture,
    -> MemberPart.Who
    FormError.HouseholdMissing -> MemberPart.Household
    FormError.ParentsMissing, FormError.TooManyParents, FormError.SoleParentOfChild -> MemberPart.Parents
}

internal fun FormError.messageRes(): Int = when (this) {
    FormError.FirstNameMissing -> R.string.error_first_name_missing
    FormError.FirstNameTooLong -> R.string.error_first_name_too_long
    FormError.EmailInvalid -> R.string.error_email_invalid
    FormError.EmailTaken -> R.string.error_email_taken
    FormError.HouseholdMissing -> R.string.error_household_missing
    FormError.ParentsMissing -> R.string.error_parents_missing
    FormError.TooManyParents -> R.string.error_too_many_parents
    FormError.SoleParentOfChild -> R.string.error_sole_parent_of_child
    FormError.BirthDateInFuture -> R.string.error_birth_date_future
}

internal fun MemberProfile.labelRes(): Int = when (this) {
    MemberProfile.Adult -> R.string.profile_adult
    MemberProfile.ChildWithApp -> R.string.profile_child_with_app
    MemberProfile.ChildWithoutApp -> R.string.profile_child_without_app
}

private val dateFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Locale.FRANCE)

// The date picker works in UTC milliseconds.
private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun Long.toUtcDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

/** Fictional data for previews and screenshots. */
internal fun previewEditState(errors: Set<FormError> = emptySet()) = MemberEditUiState.Editing(
    form = MemberForm(
        firstName = "Lou",
        profile = MemberProfile.ChildWithApp,
        email = "lou@example.com",
        householdId = "h1",
        birthDate = LocalDate.of(2015, 3, 12),
        parentIds = setOf("a"),
        colorIndex = 4,
    ),
    isNew = true,
    households = listOf(Household("h1", "Foyer Martin"), Household("h2", "Foyer Bernard")),
    adults = listOf(
        Member("a", "Camille", null, null, "h1", MemberProfile.Adult, true, emptyList(), null),
        Member("b", "Sacha", null, null, "h1", MemberProfile.Adult, false, emptyList(), null),
    ),
    errors = errors,
    canAddHousehold = true,
)

/** An existing member who has not signed in yet, and is the only responsible adult of a child. */
internal fun previewExistingState() = previewEditState().copy(
    form = MemberForm(firstName = "Sacha", email = "sacha@example.com", householdId = "h1", colorIndex = 2),
    isNew = false,
    canRemove = true,
    soleParentOf = listOf("Noé"),
    canInvite = true,
)

@FamiliaPreviews
@Composable
private fun MemberEditScreenPreview() {
    FamiliaTheme {
        Surface {
            MemberEditScreen(previewEditState(), {}, {}, {}, {}, today = LocalDate.of(2026, 11, 14))
        }
    }
}

@FamiliaPreviews
@Composable
private fun MemberEditExistingPreview() {
    FamiliaTheme {
        Surface {
            MemberEditScreen(previewExistingState(), {}, {}, {}, {}, today = LocalDate.of(2026, 11, 14))
        }
    }
}

@FamiliaPreviews
@Composable
private fun MemberAddedPreview() {
    FamiliaTheme { Surface { MemberEditScreen(MemberEditUiState.Added("Lou", "lou@example.com"), {}, {}, {}, {}) } }
}
