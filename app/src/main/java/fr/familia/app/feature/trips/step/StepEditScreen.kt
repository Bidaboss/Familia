package fr.familia.app.feature.trips.step

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.outlined.CardTravel
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.model.StepType
import fr.familia.app.core.model.Trip
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.SkeletonList
import fr.familia.app.core.ui.UnsavedWork
import fr.familia.app.core.ui.form.CategoryTiles
import fr.familia.app.core.ui.form.FormDeleteButton
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.core.ui.form.FormLabel
import fr.familia.app.core.ui.form.TimeBox
import fr.familia.app.core.ui.form.onOneLine
import fr.familia.app.core.ui.form.oneLineField
import fr.familia.app.core.ui.form.oneLineFieldAction
import fr.familia.app.core.ui.form.oneLineFieldMaxLines
import fr.familia.app.core.ui.isLargeText
import fr.familia.app.core.ui.isVeryLargeText
import fr.familia.app.feature.help.ScreenHelp
import fr.familia.app.feature.trips.TripDayBox
import fr.familia.app.feature.trips.TripFormColors
import fr.familia.app.feature.trips.TripFormScaffold
import fr.familia.app.feature.trips.TripTile
import fr.familia.app.feature.trips.detail.TripPathColors
import fr.familia.app.feature.trips.list.tripRangeEnds
import fr.familia.app.feature.trips.stepTypeIcon
import fr.familia.app.feature.trips.stepTypeLabel
import java.time.LocalDate
import java.time.LocalTime

/** The parts of the form, in their order on the page, to go up to the first one to fix. */
private enum class StepPart { Where, When, Note }

private fun StepFormError.part(): StepPart = when (this) {
    StepFormError.PlaceMissing, StepFormError.PlaceTooLong -> StepPart.Where
    StepFormError.DepartMissing, StepFormError.ArriveBeforeDepart -> StepPart.When
    StepFormError.NoteTooLong -> StepPart.Note
}

/**
 * Step form (create, edit, delete), in tiles on the sky of the trips (DESIGN-57). Stateless:
 * every change goes through [onChange].
 */
@Composable
fun StepEditScreen(
    state: StepEditUiState,
    onChange: ((StepForm) -> StepForm) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
    /** The form sits in the sheet under the map of the trip (règle 4). */
    inSheet: Boolean = false,
) {
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    val editing = state as? StepEditUiState.Editing
    val hasChanges = editing?.hasChanges == true
    // REG-101: the silent update waits while something is typed here.
    UnsavedWork.Track(hasChanges)
    BackHandler(enabled = hasChanges) { confirmLeave = true }
    if (confirmLeave) {
        FamConfirmDialog(
            title = stringResource(R.string.trip_leave_title),
            body = stringResource(R.string.trip_leave_body),
            confirm = stringResource(R.string.dialog_leave_discard),
            dismiss = stringResource(R.string.trip_leave_keep),
            danger = true,
            onConfirm = { confirmLeave = false; onBack() },
            onDismiss = { confirmLeave = false },
        )
    }
    val isNew = editing?.isNew != false
    val subject = editing?.let { stepSubject(it.form.type) } ?: StepSubject.Step
    TripFormScaffold(
        // Règle des titres (vague 2): « Nouveau transport », « Modifier la destination »…, never « Nouvel élément ».
        title = stringResource(if (isNew) subject.newTitle() else subject.editTitle()),
        help = ScreenHelp.TripStepEdit,
        onBack = { if (hasChanges) confirmLeave = true else onBack() },
        action = editing?.let { stringResource(if (it.isNew) subject.addAction() else R.string.member_save) },
        busy = editing?.isSaving == true,
        onAction = onSave,
        actionEnabled = editing?.let { stepActionEnabled(it.form, it.isNew, it.hasChanges) } ?: true,
        inSheet = inSheet,
        subtitle = editing?.takeIf { it.isNew }?.let { listOfNotNull(stepTypeLabel(it.form.type), it.trip?.title).joinToString(" · ") },
    ) {
        when (state) {
            StepEditUiState.Loading, is StepEditUiState.Done -> SkeletonList(Modifier.padding(16.dp), count = 3)
            StepEditUiState.Unavailable -> CompositionLocalProvider(LocalContentColor provides TripPathColors.Ink) {
                EmptyState(
                    icon = Icons.Outlined.CardTravel,
                    title = stringResource(R.string.trip_step_unavailable_title),
                    body = stringResource(R.string.trip_step_unavailable_body),
                )
            }
            is StepEditUiState.Editing -> FormContent(state, onChange, onDelete)
        }
    }
}

@Composable
private fun FormContent(
    state: StepEditUiState.Editing,
    onChange: ((StepForm) -> StepForm) -> Unit,
    onDelete: () -> Unit,
) {
    val form = state.form
    val errors = state.errors
    val scroll = rememberScrollState()
    val tops = remember { mutableStateMapOf<StepPart, Int>() }
    // After a refused « Ajouter l'étape », the page goes up to the first question to fix.
    LaunchedEffect(errors) {
        val first = errors.map { it.part() }.minOrNull() ?: return@LaunchedEffect
        tops[first]?.let { scroll.animateScrollTo(it) }
    }
    fun Modifier.part(part: StepPart) = onGloballyPositioned { tops[part] = it.positionInParent().y.toInt() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        state.trip?.let { TripReminder(it) }

        // DESIGN-99 A (E-17): the « + » of « Le trajet » already said what is added; only a transport chooses its way.
        if (state.typeOptions.size > 1) TripTile(Icons.Outlined.Category, stringResource(R.string.trip_step_tile_type)) {
            CategoryTiles(
                options = state.typeOptions,
                selected = form.type,
                onSelect = { type -> onChange { it.copy(type = type) } },
                label = { stepTypeLabel(it) },
                icon = ::stepTypeIcon,
                selectedColor = TripFormColors.IconBackground,
                selectedContentColor = TripPathColors.Ink,
                // E-64 (b): the ways on one line up to four (two by two in big text), cream edges, the chosen one dark;
                // five with « Bateau » (récit 125): three then two, the tiles keep their size.
                columns = when {
                    // One a line at 200 % (VOA-31): no word cut in two.
                    isVeryLargeText() -> 1
                    isLargeText() -> 2
                    state.typeOptions.size > 4 -> 3
                    else -> state.typeOptions.size
                },
                edgeColor = FieldCream,
                selectedEdge = 3.dp,
            )
        }

        TripTile(Icons.Outlined.Place, stringResource(R.string.trip_step_tile_where), Modifier.part(StepPart.Where)) {
            val placeError = errorMessage(errors, StepFormError.PlaceMissing, StepFormError.PlaceTooLong)
            if (form.type in TRANSPORT_TYPES) {
                // E-64: two fields, « Départ de » then « Arrivée à », kept as « Paris → Bordeaux ».
                val (from, to) = routeParts(form.place)
                PlaceField(
                    label = stringResource(R.string.trip_step_route_from),
                    example = stringResource(R.string.trip_step_route_from_example),
                    value = from,
                    onValue = { value -> onChange { it.copy(place = routeOf(value, routeParts(it.place).second)) } },
                    isError = placeError != null,
                )
                PlaceField(
                    label = stringResource(R.string.trip_step_route_to),
                    example = stringResource(R.string.trip_step_route_to_example),
                    value = to,
                    onValue = { value -> onChange { it.copy(place = routeOf(routeParts(it.place).first, value)) } },
                    isError = StepFormError.PlaceTooLong in errors,
                )
                FormHint(placeError ?: stringResource(R.string.trip_step_place_hint), isError = placeError != null)
            } else {
                PlaceField(
                    label = stringResource(R.string.trip_step_field_place),
                    example = stringResource(R.string.trip_step_place_example),
                    value = form.place,
                    onValue = { value -> onChange { it.copy(place = value) } },
                    isError = placeError != null,
                )
                if (form.type == StepType.Lodging || placeError != null) {
                    FormHint(placeError ?: stringResource(R.string.trip_step_place_hint_lodging), isError = placeError != null)
                }
            }
        }

        TripTile(Icons.Outlined.Schedule, stringResource(R.string.trip_step_tile_when), Modifier.part(StepPart.When)) {
            FormLabel(stringResource(R.string.trip_step_field_depart))
            DayAndTime(
                day = form.departDate,
                onDay = { day -> onChange { it.copy(departDate = day, arriveDate = it.arriveDate?.takeIf { a -> a >= day }) } },
                time = form.departTime,
                onTime = { time -> onChange { it.copy(departTime = time) } },
                clearDescription = stringResource(R.string.trip_step_clear_depart_time),
            )
            errorMessage(errors, StepFormError.DepartMissing)?.let { FormHint(it, isError = true) }
            FormLabel(stringResource(R.string.trip_step_field_arrive))
            DayAndTime(
                day = form.arriveDate ?: form.departDate,
                onDay = { day -> onChange { it.copy(arriveDate = day) } },
                time = form.arriveTime,
                onTime = { time -> onChange { it.copy(arriveTime = time) } },
                initial = form.departDate,
                clearDescription = stringResource(R.string.trip_step_clear_arrive_time),
            )
            errorMessage(errors, StepFormError.ArriveBeforeDepart)?.let { FormHint(it, isError = true) }
            ReminderBand()
        }

        TripTile(Icons.AutoMirrored.Outlined.Notes, stringResource(R.string.trip_step_tile_note), Modifier.part(StepPart.Note)) {
            val label = stringResource(R.string.event_note)
            OutlinedTextField(
                value = form.note,
                onValueChange = { value -> onChange { it.copy(note = value) } },
                isError = StepFormError.NoteTooLong in errors,
                colors = tripFieldColors(),
                // Several lines, said by the hint, but never a field taller than 6 lines: it scrolls (règle 26).
                minLines = 3,
                maxLines = 6,
                shape = FamRadius.SmallShape,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
            )
            val noteError = errorMessage(errors, StepFormError.NoteTooLong)
            FormHint(noteError ?: stringResource(R.string.trip_step_note_hint), isError = noteError != null)
        }

        if (state.saveFailed) {
            Surface(shape = FamRadius.CardShape, color = Fam.DangerPale) {
                Text(stringResource(R.string.trip_save_failed), color = Fam.Danger, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
            }
        }
        if (state.canDelete) DeleteStepButton(stepSubject(form.type).deleteLabel(), form.place, enabled = !state.isSaving, onDelete)
        Spacer(Modifier.height(8.dp))
    }
}

/**
 * The edge of a field at rest, and its dark edge while typed (E-64 a): red only after a refused save.
 * At rest [Fam.Edge], 3,3:1 on white (AUDIT-29, VOA-12): the cream edge, 1,2:1, did not show where to type.
 */
private val FieldEdge = Fam.Edge

/** The cream edge of the kind tiles, which their pictures already outline. */
private val FieldCream = Fam.Sand
private val FieldFocus = Fam.Ink
private val FieldExample = Fam.InkSoft

@Composable
private fun tripFieldColors() = OutlinedTextFieldDefaults.colors(
    unfocusedBorderColor = FieldEdge,
    focusedBorderColor = FieldFocus,
    cursorColor = FieldFocus,
    focusedLabelColor = FieldFocus,
    unfocusedContainerColor = Color.White,
    focusedContainerColor = Color.White,
    errorContainerColor = Color.White,
    focusedTextColor = TripPathColors.Ink,
    unfocusedTextColor = TripPathColors.Ink,
    errorTextColor = TripPathColors.Ink,
    // The grey example stays readable on the white field in every theme, the dark ones too.
    focusedPlaceholderColor = FieldExample,
    unfocusedPlaceholderColor = FieldExample,
    errorPlaceholderColor = FieldExample,
)

/** A place field of 56 dp, its label above and a grey example inside. */
@Composable
private fun PlaceField(label: String, example: String, value: String, onValue: (String) -> Unit, isError: Boolean) {
    FormLabel(label)
    OutlinedTextField(
        value = value,
        onValueChange = { onValue(it.onOneLine()) },
        isError = isError,
        singleLine = oneLineField(),
        maxLines = oneLineFieldMaxLines(),
        placeholder = { Text(example) },
        shape = FamRadius.SmallShape,
        colors = tripFieldColors(),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = oneLineFieldAction()),
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics { contentDescription = label },
    )
}

/** « Dans le voyage · La Samoure · 11 → 16 avril », a small white card, not a button. */
@Composable
private fun TripReminder(trip: Trip) {
    val (from, to) = tripRangeEnds(trip, weekday = false)
    val dates = if (trip.startDate == trip.endDate) to else stringResource(R.string.trip_preview_range, from, to)
    // Fiche F2 §4: a white band 40 dp high, rounded 26, grey bold text.
    Text(
        stringResource(R.string.trip_step_in_trip, trip.title, dates),
        style = MaterialTheme.typography.bodyLarge.copy(fontSize = FamSize.Text),
        fontWeight = FontWeight.Bold,
        color = Fam.InkSoft,
        // E-64 (d): the whole line, never cut, however long the name of the trip.
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .clip(FamRadius.LargeShape)
            .background(Color.White)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    )
}

/**
 * A day box and the hour (TimeBox) side by side, one under the other with a big font. No big
 * « Sans heure » chip under each pair (E-18): « Choisir » already means no hour, and a small
 * « Sans heure » link clears an hour once one is set.
 */
@Composable
private fun DayAndTime(
    day: LocalDate?,
    onDay: (LocalDate) -> Unit,
    time: LocalTime?,
    onTime: (LocalTime?) -> Unit,
    initial: LocalDate? = null,
    /** What TalkBack says on the « Sans heure » link: which hour it clears (C1 of #590). */
    clearDescription: String? = null,
) {
    val dayLabel = stringResource(R.string.trip_step_day)
    val timeLabel = stringResource(R.string.trip_step_time)
    Column {
        if (isLargeText()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TripDayBox(dayLabel, day, onDay, Modifier.fillMaxWidth(), initial = initial)
                TimeBox(time = time, onPick = onTime, modifier = Modifier.fillMaxWidth(), label = timeLabel, clearLabel = null)
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TripDayBox(dayLabel, day, onDay, Modifier.weight(1f), initial = initial)
                TimeBox(time = time, onPick = onTime, modifier = Modifier.weight(1f), label = timeLabel, clearLabel = null)
            }
        }
        if (time != null) {
            FamTextButton(
                stringResource(R.string.event_no_time),
                onClick = { onTime(null) },
                modifier = Modifier.align(Alignment.End)
                    .then(if (clearDescription != null) Modifier.semantics { contentDescription = clearDescription } else Modifier),
            )
        }
    }
}

/** The reminder of « Bien arrivé », in a pale blue band with a clock. */
@Composable
private fun ReminderBand() {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(FamRadius.CardShape)
            .background(TripFormColors.IconBackground)
            .padding(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(Icons.Outlined.Schedule, contentDescription = null, tint = TripFormColors.Icon, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(R.string.trip_step_field_arrive_help), style = MaterialTheme.typography.bodyMedium, color = TripFormColors.Icon)
    }
}

@Composable
private fun DeleteStepButton(label: Int, place: String, enabled: Boolean, onDelete: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    FormDeleteButton(stringResource(label), onClick = { confirm = true }, enabled = enabled)
    if (confirm) {
        FamConfirmDialog(
            title = stringResource(R.string.trip_step_delete_title, place.trim()),
            body = stringResource(R.string.trip_step_delete_body),
            confirm = stringResource(R.string.dialog_delete_step),
            dismiss = stringResource(R.string.action_keep),
            danger = true,
            onConfirm = { confirm = false; onDelete() },
            onDismiss = { confirm = false },
        )
    }
}

private fun StepSubject.newTitle(): Int = when (this) {
    StepSubject.Transport -> R.string.step_transport_new
    StepSubject.Destination -> R.string.step_destination_new
    StepSubject.Step -> R.string.trip_step_add_title
}

private fun StepSubject.editTitle(): Int = when (this) {
    StepSubject.Transport -> R.string.step_transport_edit
    StepSubject.Destination -> R.string.step_destination_edit
    StepSubject.Step -> R.string.trip_step_edit_title
}

private fun StepSubject.addAction(): Int = when (this) {
    StepSubject.Transport -> R.string.step_transport_add
    StepSubject.Destination -> R.string.step_destination_add
    StepSubject.Step -> R.string.trip_step_add
}

private fun StepSubject.deleteLabel(): Int = when (this) {
    StepSubject.Transport -> R.string.step_transport_delete
    StepSubject.Destination -> R.string.step_destination_delete
    StepSubject.Step -> R.string.trip_step_delete
}

@Composable
private fun errorMessage(errors: Set<StepFormError>, vararg kinds: StepFormError): String? {
    val error = kinds.firstOrNull { it in errors } ?: return null
    return stringResource(
        when (error) {
            StepFormError.PlaceMissing -> R.string.error_step_place_missing
            StepFormError.PlaceTooLong -> R.string.error_event_place_too_long
            StepFormError.DepartMissing -> R.string.error_event_date_missing
            StepFormError.ArriveBeforeDepart -> R.string.error_step_arrive_before_depart
            StepFormError.NoteTooLong -> R.string.error_event_note_too_long
        },
    )
}

/** Fictional data for previews and screenshots. */
internal fun previewStepEditState(isNew: Boolean = false, errors: Set<StepFormError> = emptySet()): StepEditUiState.Editing = StepEditUiState.Editing(
    form = StepForm(
        type = StepType.Flight,
        place = if (errors.isEmpty()) "Clairval → Ajaccio" else "",
        departDate = LocalDate.of(2027, 8, 2),
        departTime = LocalTime.of(8, 15),
        arriveDate = LocalDate.of(2027, 8, 2),
        arriveTime = LocalTime.of(9, 40),
        note = "Vol AF 7520",
    ),
    isNew = isNew,
    canDelete = !isNew,
    errors = errors,
    trip = Trip("t1", "Corse", LocalDate.of(2027, 8, 2), LocalDate.of(2027, 8, 16), emptyList(), emptyList(), "a", "Camille"),
)

@FamiliaPreviews
@Composable
private fun StepEditScreenPreview() {
    FamiliaTheme { Surface { StepEditScreen(previewStepEditState(), {}, {}, {}, {}) } }
}
