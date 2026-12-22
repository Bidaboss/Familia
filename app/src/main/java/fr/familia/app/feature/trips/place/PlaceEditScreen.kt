package fr.familia.app.feature.trips.place

import fr.familia.app.core.ui.UnsavedWork
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.form.oneLineField
import fr.familia.app.core.ui.form.onOneLine
import fr.familia.app.core.ui.form.oneLineFieldAction
import fr.familia.app.core.ui.form.oneLineFieldMaxLines
import fr.familia.app.core.ui.formatTime
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CardTravel
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Attractions
import androidx.compose.material.icons.outlined.Hotel
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import fr.familia.app.core.place.directionsUri
import fr.familia.app.core.place.openDirections
import fr.familia.app.core.place.Place as GeoPlace
import fr.familia.app.R
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.form.FormDeleteButton
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.core.ui.form.FormLabel
import fr.familia.app.core.ui.form.TimeBox
import fr.familia.app.feature.help.ScreenHelp
import fr.familia.app.feature.trips.TripFormScaffold
import fr.familia.app.feature.trips.TripTile
import fr.familia.app.feature.trips.detail.TripPathColors
import fr.familia.app.feature.trips.map.PlaceLinkKind
import fr.familia.app.feature.trips.map.placeLinks
import java.time.LocalTime
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamPastels
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.ui.SkeletonList

/** The icon of each kind of place, as on the panel of a destination. */
fun placeKindIcon(kind: TripPlaceKind): ImageVector = when (kind) {
    TripPlaceKind.Lodging -> Icons.Outlined.Hotel
    TripPlaceKind.Restaurant -> Icons.Outlined.Restaurant
    TripPlaceKind.Spot -> Icons.Outlined.Place
    TripPlaceKind.Excursion -> Icons.Outlined.Attractions
}

/** « Hébergement », « Restaurant », « Spot ». */
@Composable
fun placeKindLabel(kind: TripPlaceKind): String = stringResource(
    when (kind) {
        TripPlaceKind.Lodging -> R.string.place_kind_lodging
        TripPlaceKind.Restaurant -> R.string.place_kind_restaurant
        TripPlaceKind.Spot -> R.string.place_kind_spot
        TripPlaceKind.Excursion -> R.string.place_kind_excursion
    },
)

/**
 * The page of an accommodation, a restaurant or a spot (récit 103, règles 19, 21, 24, 26), in tiles
 * on the sky of the trips like the step form: its name, the hour of arrival, a note on several
 * lines, a cost, « Voir sur Tripadvisor », and « Supprimer » at the bottom. Leaving with changes
 * asks first (règle 24). Stateless: every change goes through [onChange].
 */
@Composable
fun PlaceEditScreen(
    state: PlaceEditUiState,
    onChange: ((PlaceForm) -> PlaceForm) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
    /** Opens the search of its kind again (« Choisir un autre … », règle 19); null hides the button. */
    onSearch: (() -> Unit)? = null,
    /** In the sheet under the map of the trip (fiche F2 §4). */
    inSheet: Boolean = false,
    /** Récit 138: what an AI read on the page of a new excursion; null hides « ✨ Remplir avec une IA ». */
    onAiFill: ((ExcursionFill) -> Unit)? = null,
) {
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    val editing = state as? PlaceEditUiState.Editing
    val hasChanges = editing?.hasChanges == true
    // Page d'un voyage v1, fiche d'un lieu A/B: a saved place opens first as a page to read; « ✎ Modifier » opens the form (C).
    var reading by rememberSaveable { mutableStateOf(true) }
    val fiche = editing != null && !editing.isNew && (reading || !editing.canEdit)
    val back = {
        when {
            hasChanges -> confirmLeave = true
            editing != null && !editing.isNew && !reading -> reading = true
            else -> onBack()
        }
    }
    // REG-101: the silent update waits while something is typed here.
    UnsavedWork.Track(hasChanges)
    BackHandler(enabled = hasChanges || (editing != null && !editing.isNew && !reading)) { back() }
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
    TripFormScaffold(
        // Règle des titres (01/12): « Nouveau restaurant », « Modifier le restaurant »; the fiche carries the name of the place.
        title = editing?.let { if (fiche) it.form.name.trim().ifEmpty { placeKindLabel(it.kind) } else pageTitle(it) } ?: stringResource(R.string.place_page_title),
        help = ScreenHelp.TripStepEdit,
        onBack = back,
        action = editing?.takeIf { it.canEdit }?.let {
            when {
                fiche -> stringResource(R.string.place_fiche_edit)
                it.isNew -> stringResource(addLabel(it.kind))
                else -> stringResource(R.string.member_save)
            }
        },
        busy = editing?.isSaving == true,
        onAction = { if (fiche) reading = false else onSave() },
        // « Enregistrer » stays grey while nothing changed.
        actionEnabled = fiche || editing?.isNew == true || hasChanges,
        inSheet = inSheet,
        subtitle = editing?.takeIf { it.isNew }?.let { listOf(placeKindLabel(it.kind), it.destination).filter { part -> part.isNotBlank() }.joinToString(" · ") },
        menu = editing?.takeIf { fiche && it.canDelete }?.let { e -> { PlaceMoreMenu(e.kind, e.form.name, enabled = !e.isSaving, onDelete) } },
    ) {
        when (state) {
            PlaceEditUiState.Loading, PlaceEditUiState.Done -> SkeletonList(Modifier.padding(16.dp), count = 3)
            PlaceEditUiState.Unavailable -> CompositionLocalProvider(LocalContentColor provides TripPathColors.Ink) {
                EmptyState(
                    icon = Icons.Outlined.CardTravel,
                    title = stringResource(R.string.place_unavailable_title),
                    body = stringResource(R.string.place_unavailable_body),
                )
            }
            is PlaceEditUiState.Editing -> if (fiche) PlaceFiche(state) else FormContent(state, onChange, onDelete, onSearch, onAiFill)
        }
    }
}

/** « Heure », « Départ » (an excursion, récit 138) or « Arrivée ». */
private fun timeLabel(kind: TripPlaceKind): Int = when (kind) {
    TripPlaceKind.Spot -> R.string.place_tile_time
    TripPlaceKind.Excursion -> R.string.place_tile_departure
    else -> R.string.place_tile_arrive
}

/**
 * Récit 138, an excursion of a cruise: « Durée » as typed (« 3 h », « 2 h 30 ») and who organises
 * it, « ⚓ Du bateau » or « 🏠 À notre façon », two buttons of 56 dp, the chosen one dark.
 */
@Composable
private fun ExcursionLengthAndWho(state: PlaceEditUiState.Editing, onChange: ((PlaceForm) -> PlaceForm) -> Unit) {
    val form = state.form
    if (state.canEdit) {
        val label = stringResource(R.string.place_tile_duration)
        AiLabel(label, AiField.Duration in state.aiFields)
        OutlinedTextField(
            value = form.duration,
            onValueChange = { value -> onChange { it.copy(duration = value.take(12)) } },
            isError = PlaceFormError.DurationInvalid in state.errors,
            singleLine = true,
            placeholder = { Text(stringResource(R.string.place_duration_example)) },
            shape = FamRadius.SmallShape,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        )
        val durationError = errorMessage(state.errors, PlaceFormError.DurationInvalid)
        FormHint(durationError ?: stringResource(R.string.place_duration_hint), isError = durationError != null)
        FormLabel(stringResource(R.string.place_fiche_excursion_who))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(true to R.string.excursion_by_ship, false to R.string.excursion_our_way).forEach { (ship, text) ->
                val chosen = form.byShip == ship
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .clip(FamRadius.Circle)
                        .background(if (chosen) TripPathColors.Ink else Color.White)
                        .border(1.5.dp, if (chosen) TripPathColors.Ink else Fam.Edge, FamRadius.Circle)
                        .selectable(selected = chosen, role = Role.RadioButton) { onChange { it.copy(byShip = ship) } }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(stringResource(text), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (chosen) Color.White else TripPathColors.Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    } else {
        parseDuration(form.duration)?.let { Text(durationText(it), style = MaterialTheme.typography.bodyLarge) }
        Text(stringResource(if (form.byShip) R.string.excursion_by_ship else R.string.excursion_our_way), style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * Récit 138, an excursion: « Point de rencontre », « Présentation » (two or three lines) and
 * « N° de réservation », each optional; a follower reads those that are filled.
 */
@Composable
private fun ExcursionDetails(state: PlaceEditUiState.Editing, onChange: ((PlaceForm) -> PlaceForm) -> Unit) {
    val form = state.form
    ExcursionText(
        state, stringResource(R.string.place_tile_meeting), form.meetingPoint, stringResource(R.string.place_meeting_example),
        PlaceFormError.MeetingPointTooLong, lines = 1, ai = AiField.MeetingPoint in state.aiFields,
    ) { value -> onChange { it.copy(meetingPoint = value) } }
    ExcursionText(
        state, stringResource(R.string.place_tile_presentation), form.presentation, stringResource(R.string.place_presentation_example),
        PlaceFormError.PresentationTooLong, lines = 3, ai = AiField.Presentation in state.aiFields,
    ) { value -> onChange { it.copy(presentation = value) } }
    ExcursionText(
        state, stringResource(R.string.place_tile_booking_number), form.bookingNumber, stringResource(R.string.place_booking_number_example),
        PlaceFormError.BookingTooLong, lines = 1,
    ) { value -> onChange { it.copy(bookingNumber = value.take(MAX_EXCURSION_BOOKING + 10)) } }
}

@Composable
private fun ExcursionText(
    state: PlaceEditUiState.Editing,
    label: String,
    value: String,
    example: String,
    tooLong: PlaceFormError,
    lines: Int,
    ai: Boolean = false,
    onValue: (String) -> Unit,
) {
    if (state.canEdit) {
        AiLabel(label, ai)
        OutlinedTextField(
            value = value,
            onValueChange = onValue,
            isError = tooLong in state.errors,
            singleLine = lines == 1,
            minLines = if (lines == 1) 1 else 2,
            maxLines = if (lines == 1) 1 else 5,
            placeholder = { Text(example) },
            shape = FamRadius.SmallShape,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
        )
        errorMessage(state.errors, tooLong)?.let { FormHint(it, isError = true) }
    } else if (value.isNotBlank()) {
        FormLabel(label)
        Text(value.trim(), style = MaterialTheme.typography.bodyLarge)
    }
}

/**
 * The presentation of an excursion on its fiche (récit 138): three lines, then « Lire la suite » to
 * open it all and « Replier » to close it again.
 */
@Composable
private fun ExcursionPresentation(text: String) {
    var open by rememberSaveable { mutableStateOf(false) }
    var long by remember { mutableStateOf(false) }
    TripTile(Icons.Outlined.Attractions, stringResource(R.string.place_tile_presentation)) {
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = if (open) Int.MAX_VALUE else 3,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            onTextLayout = { if (!open) long = it.hasVisualOverflow },
        )
        if (long || open) {
            TextButton(onClick = { open = !open }, modifier = Modifier.heightIn(min = 56.dp)) {
                Text(stringResource(if (open) R.string.place_presentation_less else R.string.place_presentation_more))
            }
        }
    }
}

/** « Ajouter le restaurant » (règle des titres, 01/12). */
private fun addLabel(kind: TripPlaceKind): Int = when (kind) {
    TripPlaceKind.Lodging -> R.string.place_add_lodging
    TripPlaceKind.Restaurant -> R.string.place_add_restaurant
    TripPlaceKind.Spot -> R.string.place_add_spot
    TripPlaceKind.Excursion -> R.string.place_add_excursion
}

/** « Nouveau restaurant » when it is new, « Modifier le restaurant » for a participant, the name for a follower. */
@Composable
private fun pageTitle(state: PlaceEditUiState.Editing): String = when {
    !state.canEdit -> state.form.name.trim().ifEmpty { placeKindLabel(state.kind) }
    state.isNew -> stringResource(
        when (state.kind) {
            TripPlaceKind.Lodging -> R.string.place_new_lodging
            TripPlaceKind.Restaurant -> R.string.place_new_restaurant
            TripPlaceKind.Spot -> R.string.place_new_spot
            TripPlaceKind.Excursion -> R.string.place_new_excursion
        },
    )
    else -> stringResource(
        when (state.kind) {
            TripPlaceKind.Lodging -> R.string.place_edit_lodging
            TripPlaceKind.Restaurant -> R.string.place_edit_restaurant
            TripPlaceKind.Spot -> R.string.place_edit_spot
            TripPlaceKind.Excursion -> R.string.place_edit_excursion
        },
    )
}

@Composable
private fun FormContent(
    state: PlaceEditUiState.Editing,
    onChange: ((PlaceForm) -> PlaceForm) -> Unit,
    onDelete: () -> Unit,
    onSearch: (() -> Unit)?,
    onAiFill: ((ExcursionFill) -> Unit)? = null,
) {
    val form = state.form
    val errors = state.errors
    val ai = state.aiFields
    // Récit 138: the link of the page of the excursion, only in the prompt, never saved.
    var link by rememberSaveable { mutableStateOf("") }
    var aiOpen by rememberSaveable { mutableStateOf(false) }
    val linkShown = onAiFill != null && state.kind == TripPlaceKind.Excursion && state.isNew && state.canEdit
    if (linkShown && aiOpen) {
        excursionLink(link)?.let { valid ->
            ExcursionAiDialog(
                link = valid,
                currency = state.currency,
                onFill = { fill -> onAiFill?.invoke(fill); aiOpen = false },
                onDismiss = { aiOpen = false },
            )
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (linkShown) ExcursionLinkCard(link, onLink = { link = it }, onFill = { aiOpen = true })
        TripTile(placeKindIcon(state.kind), placeKindLabel(state.kind)) {
            if (state.canEdit) {
                val label = stringResource(R.string.place_field_name)
                AiLabel(label, AiField.Name in ai)
                OutlinedTextField(
                    value = form.name,
                    onValueChange = { value -> onChange { it.copy(name = value.onOneLine()) } },
                    isError = PlaceFormError.NameMissing in errors || PlaceFormError.NameTooLong in errors,
                    singleLine = oneLineField(),
                    maxLines = oneLineFieldMaxLines(),
                    shape = FamRadius.SmallShape,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = oneLineFieldAction()),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
                )
                val nameError = errorMessage(errors, PlaceFormError.NameMissing, PlaceFormError.NameTooLong)
                FormHint(nameError ?: stringResource(R.string.place_name_hint), isError = nameError != null)
                form.pick?.takeIf { it.name == form.name.trim() }?.address?.let { FormHint(it) }
                // Récit 138: an excursion is not searched on the map, its name is typed.
                if (onSearch != null && state.kind != TripPlaceKind.Excursion) {
                    TextButton(onClick = onSearch, modifier = Modifier.heightIn(min = 56.dp)) {
                        Icon(Icons.Outlined.Search, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(
                                when (state.kind) {
                                    TripPlaceKind.Lodging -> R.string.place_choose_other_lodging
                                    TripPlaceKind.Restaurant -> R.string.place_choose_other_restaurant
                                    TripPlaceKind.Spot, TripPlaceKind.Excursion -> R.string.place_choose_other_spot
                                },
                            ),
                        )
                    }
                }
            } else {
                Text(form.name, style = MaterialTheme.typography.titleMedium)
                form.pick?.address?.let { FormHint(it) }
            }
            if (state.destination.isNotEmpty()) FormHint(stringResource(R.string.place_in_destination, state.destination))
        }

        // Fiche d'un lieu C (01/12): the stay (récit 122) and the hour in one tile, « Séjour et arrivée » or « Jour et heure ».
        TripTile(Icons.Outlined.Schedule, stringResource(if (state.kind == TripPlaceKind.Lodging) R.string.place_tile_stay_time else R.string.place_tile_day_time)) {
            if (state.stayStart != null && state.stayEnd != null) StayChoice(state, onChange)
            if (state.canEdit) {
                AiLabel(stringResource(timeLabel(state.kind)), AiField.Departure in state.aiFields)
                TimeBox(
                    time = form.arriveTime,
                    onPick = { time -> onChange { it.copy(arriveTime = time) } },
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.trip_step_time),
                    initial = defaultHour(state.kind),
                )
                FormHint(stringResource(if (state.kind == TripPlaceKind.Lodging) R.string.place_time_hint_lodging else R.string.place_time_hint))
            } else {
                Text(form.arriveTime?.let(::hourText) ?: stringResource(R.string.place_no_time), style = MaterialTheme.typography.bodyLarge)
            }
            if (state.kind == TripPlaceKind.Excursion) ExcursionLengthAndWho(state, onChange)
        }

        // Fiche d'un lieu C: the notes and the cost in one tile.
        val symbol = currencySymbol(state.currency)
        if (state.canEdit || form.note.isNotBlank() || form.cost.isNotBlank()) TripTile(Icons.Outlined.EditNote, stringResource(R.string.place_tile_note_cost)) {
            if (state.kind == TripPlaceKind.Excursion) ExcursionDetails(state, onChange)
            if (state.canEdit || form.note.isNotBlank()) {
                if (state.canEdit) {
                    FormLabel(stringResource(R.string.place_tile_note))
                    val label = stringResource(R.string.place_tile_note)
                    OutlinedTextField(
                        value = form.note,
                        onValueChange = { value -> onChange { it.copy(note = value) } },
                        isError = PlaceFormError.NoteTooLong in errors,
                        placeholder = {
                            Text(stringResource(if (state.kind == TripPlaceKind.Lodging) R.string.place_note_example_lodging else R.string.place_note_example))
                        },
                        // Several lines, said clearly, without a field too high (règle 26).
                        minLines = 3,
                        maxLines = 6,
                        shape = FamRadius.SmallShape,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
                    )
                    val noteError = errorMessage(errors, PlaceFormError.NoteTooLong)
                    FormHint(
                        noteError ?: stringResource(R.string.place_note_hint, form.note.trim().length, MAX_PLACE_NOTE),
                        isError = noteError != null,
                    )
                } else {
                    Text(form.note.trim(), style = MaterialTheme.typography.bodyLarge)
                }
            }
            if (state.canEdit || form.cost.isNotBlank()) {
                if (state.canEdit) {
                    val label = stringResource(R.string.place_tile_cost, symbol)
                    AiLabel(label, AiField.Cost in ai)
                    OutlinedTextField(
                        value = form.cost,
                        onValueChange = { value -> onChange { it.copy(cost = value.take(12)) } },
                        isError = PlaceFormError.CostInvalid in errors,
                        singleLine = true,
                        placeholder = { Text("0") },
                        shape = FamRadius.SmallShape,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
                    )
                    val costError = errorMessage(errors, PlaceFormError.CostInvalid)
                    FormHint(costError ?: stringResource(R.string.place_cost_hint), isError = costError != null)
                } else {
                    Text("${form.cost} $symbol", style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        if (state.kind != TripPlaceKind.Excursion) TripadvisorLink(form.name, state.destination)

        if (state.saveFailed) {
            Surface(shape = FamRadius.CardShape, color = Fam.DangerPale) {
                Text(stringResource(R.string.trip_save_failed), color = Fam.Danger, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
            }
        }
        if (state.canDelete) DeletePlaceButton(state.kind, form.name, enabled = !state.isSaving, onDelete)
        Spacer(Modifier.height(8.dp))
    }
}

/**
 * « Jour » (récit 122): the day of a restaurant or a spot in the stay, « Pas encore de jour (à caser) »
 * when it has none; « Nuits » for an accommodation, the whole stay unless chosen. A button of 56 dp
 * opens the choice; a follower only reads it.
 */
@Composable
private fun StayChoice(state: PlaceEditUiState.Editing, onChange: ((PlaceForm) -> PlaceForm) -> Unit) {
    val start = state.stayStart ?: return
    val end = state.stayEnd ?: return
    val form = state.form
    var open by rememberSaveable { mutableStateOf(false) }
    if (state.kind == TripPlaceKind.Lodging) {
        val nights = lodgingNights(form.toPlace("", "", TripPlaceKind.Lodging), start, end)
        val text = nightsLabel(nights.checkIn, nights.checkOut)
        FormLabel(stringResource(R.string.place_tile_nights))
        if (state.canEdit) {
            ChoiceButton(text, stringResource(R.string.place_nights_change)) { open = true }
            FormHint(stringResource(R.string.place_nights_hint))
        } else {
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
        if (open) {
            NightsChoiceSheet(
                name = form.name.ifBlank { placeKindLabel(state.kind) },
                start = start,
                end = end,
                checkIn = nights.checkIn,
                checkOut = nights.checkOut,
                onChoose = { checkIn, checkOut -> onChange { it.copy(checkIn = checkIn, checkOut = checkOut) } },
                onDismiss = { open = false },
            )
        }
    } else {
        val days = stayDays(start, end)
        val day = form.day?.takeIf { it in days }
        val text = day?.let { stayDayLabel(it, days.indexOf(it) + 1) } ?: stringResource(R.string.place_day_none)
        FormLabel(stringResource(R.string.place_tile_day))
        if (state.canEdit) {
            ChoiceButton(text, stringResource(R.string.place_day_change)) { open = true }
            FormHint(stringResource(R.string.place_day_hint))
        } else {
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
        if (open) {
            DayChoiceSheet(
                name = form.name.ifBlank { placeKindLabel(state.kind) },
                destination = state.destination,
                days = days,
                chosen = day,
                onChoose = { chosen -> onChange { it.copy(day = chosen) }; open = false },
                onDismiss = { open = false },
            )
        }
    }
}

/** A white line of 56 dp that says the choice and opens it, read as « Changer le jour, lun. 12 avril ». */
@Composable
private fun ChoiceButton(text: String, action: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(FamRadius.CardShape)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(role = Role.Button, onClickLabel = action, onClick = onClick)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Text(action, style = MaterialTheme.typography.labelLarge, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

/** « Voir sur Tripadvisor » (demande du 23/11): a search with the name and the town, our icon, never their logo. */
@Composable
private fun TripadvisorLink(name: String, destination: String) {
    val query = listOf(name.trim(), destination).filter { it.isNotEmpty() }.joinToString(" ")
    val link = placeLinks(query)?.firstOrNull { it.kind == PlaceLinkKind.Tripadvisor } ?: return
    val uri = LocalUriHandler.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(FamRadius.CardShape)
            .background(MaterialTheme.colorScheme.surface)
            .clickable(role = Role.Button) { runCatching { uri.openUri(link.url) } }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.place_tripadvisor), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Outlined.OpenInNew, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DeletePlaceButton(kind: TripPlaceKind, name: String, enabled: Boolean, onDelete: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    FormDeleteButton(stringResource(deleteLabel(kind)), onClick = { confirm = true }, enabled = enabled)
    if (confirm) DeletePlaceDialog(name, onConfirm = { confirm = false; onDelete() }, onDismiss = { confirm = false })
}

/** The colour of the band of a place without a photo of its own, and of its round (page d'un voyage v1). */
internal fun placeKindColor(kind: TripPlaceKind): Color = when (kind) {
    TripPlaceKind.Lodging -> FamPastels[4]
    TripPlaceKind.Restaurant -> Fam.DangerPale
    TripPlaceKind.Spot -> Fam.SuccessPale
    TripPlaceKind.Excursion -> FamPastels[3]
}

/**
 * Fiche d'un lieu A/B (page d'un voyage v1, 01/12): a saved place opens first to be read. A band of
 * its colour with its icon, its whole name, the stay or the day, the hour and the cost, the address
 * with « Itinéraire », the notes and « Voir sur Tripadvisor ». « ✎ Modifier » at the bottom opens the form.
 */
@Composable
private fun PlaceFiche(state: PlaceEditUiState.Editing) {
    val form = state.form
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().height(120.dp).clip(FamRadius.LargeShape).background(placeKindColor(state.kind)),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.7f)), contentAlignment = Alignment.Center) {
                Icon(placeKindIcon(state.kind), contentDescription = null, tint = TripPathColors.Ink, modifier = Modifier.size(32.dp))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                form.name.trim().ifEmpty { placeKindLabel(state.kind) },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = TripPathColors.Ink,
                modifier = Modifier.semantics { heading() },
            )
            val where = listOf(placeKindLabel(state.kind), state.destination).filter { it.isNotBlank() }.joinToString(" · ")
            Text(where, style = MaterialTheme.typography.bodyMedium, color = TripPathColors.Ink.copy(alpha = 0.7f))
        }
        TripTile(Icons.Outlined.Schedule, stringResource(if (state.kind == TripPlaceKind.Lodging) R.string.place_tile_stay_time else R.string.place_tile_day_time)) {
            val start = state.stayStart
            val end = state.stayEnd
            if (start != null && end != null) {
                if (state.kind == TripPlaceKind.Lodging) {
                    val nights = lodgingNights(form.toPlace("", "", TripPlaceKind.Lodging), start, end)
                    FicheLine(stringResource(R.string.place_fiche_stay), nightsLabel(nights.checkIn, nights.checkOut))
                } else {
                    val days = stayDays(start, end)
                    val day = form.day?.takeIf { it in days }
                    FicheLine(stringResource(R.string.place_fiche_day), day?.let { stayDayLabel(it, days.indexOf(it) + 1) } ?: stringResource(R.string.place_day_none))
                }
            }
            FicheLine(
                stringResource(
                    when (state.kind) {
                        TripPlaceKind.Spot -> R.string.place_fiche_time
                        TripPlaceKind.Excursion -> R.string.place_fiche_departure
                        else -> R.string.place_fiche_arrival
                    },
                ),
                form.arriveTime?.let(::hourText) ?: stringResource(R.string.place_no_time),
            )
            if (state.kind == TripPlaceKind.Excursion) {
                parseDuration(form.duration)?.let { FicheLine(stringResource(R.string.place_fiche_duration), durationText(it)) }
                FicheLine(stringResource(R.string.place_fiche_excursion_who), stringResource(if (form.byShip) R.string.excursion_by_ship else R.string.excursion_our_way))
                form.meetingPoint.trim().takeIf { it.isNotEmpty() }?.let { FicheLine(stringResource(R.string.place_fiche_meeting), it) }
                form.bookingNumber.trim().takeIf { it.isNotEmpty() }?.let { FicheLine(stringResource(R.string.place_fiche_booking), it) }
            }
            if (form.cost.isNotBlank()) FicheLine(stringResource(R.string.place_fiche_cost), "${form.cost} ${currencySymbol(state.currency)}")
        }
        val pick = form.pick?.takeIf { it.name == form.name.trim() }
        val address = pick?.address?.takeIf { it.isNotBlank() }
        val lat = pick?.lat
        val lng = pick?.lng
        val directions = when {
            lat != null && lng != null -> directionsUri(GeoPlace(lat, lng, form.name.trim(), address))
            address != null -> directionsUri(address)
            else -> null
        }
        if (address != null || directions != null) {
            TripTile(Icons.Outlined.Place, stringResource(R.string.place_fiche_address)) {
                address?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                if (directions != null) {
                    OutlinedButton(onClick = { openDirections(context, directions) }, modifier = Modifier.heightIn(min = 56.dp)) {
                        Icon(Icons.Outlined.Directions, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.place_directions))
                    }
                }
            }
        }
        if (state.kind == TripPlaceKind.Excursion) form.presentation.trim().takeIf { it.isNotEmpty() }?.let { ExcursionPresentation(it) }
        TripTile(Icons.Outlined.EditNote, stringResource(R.string.place_fiche_notes)) {
            Text(form.note.trim().ifEmpty { stringResource(R.string.place_fiche_no_note) }, style = MaterialTheme.typography.bodyLarge)
        }
        if (state.kind != TripPlaceKind.Excursion) TripadvisorLink(form.name, state.destination)
        Spacer(Modifier.height(8.dp))
    }
}

/** « Séjour    du 11 au 16 avril »: a label on the left, its value on the right. */
@Composable
private fun FicheLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

/** « ⋯ » at the top of the fiche (fiche d'un lieu A): « Supprimer », after a confirmation. */
@Composable
private fun PlaceMoreMenu(kind: TripPlaceKind, name: String, enabled: Boolean, onDelete: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, enabled = enabled, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.place_fiche_more))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(deleteLabel(kind)), color = MaterialTheme.colorScheme.error) },
                leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                onClick = { open = false; confirm = true },
                modifier = Modifier.heightIn(min = 56.dp),
            )
        }
    }
    if (confirm) DeletePlaceDialog(name, onConfirm = { confirm = false; onDelete() }, onDismiss = { confirm = false })
}

/** « Supprimer le restaurant ». */
private fun deleteLabel(kind: TripPlaceKind): Int = when (kind) {
    TripPlaceKind.Lodging -> R.string.place_delete_lodging
    TripPlaceKind.Restaurant -> R.string.place_delete_restaurant
    TripPlaceKind.Spot -> R.string.place_delete_spot
    TripPlaceKind.Excursion -> R.string.place_delete_excursion
}

@Composable
private fun DeletePlaceDialog(name: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    FamConfirmDialog(
        title = stringResource(R.string.place_delete_title, name.trim()),
        body = stringResource(R.string.place_delete_body),
        confirm = stringResource(R.string.dialog_delete_place),
        dismiss = stringResource(R.string.action_keep),
        danger = true,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/** The hour the clock opens on: arrival at 16 h for a bed, 20 h for a restaurant, 10 h for a visit. */
internal fun defaultHour(kind: TripPlaceKind): LocalTime = when (kind) {
    TripPlaceKind.Lodging -> LocalTime.of(16, 0)
    TripPlaceKind.Restaurant -> LocalTime.of(20, 0)
    TripPlaceKind.Spot -> LocalTime.of(10, 0)
    TripPlaceKind.Excursion -> LocalTime.of(9, 0)
}

/** « 20 h 30 », « 9 h ». */
internal fun hourText(time: LocalTime): String = formatTime(time)

/** « € » for the euro or no money, the French symbol of [code] else, the code itself when unknown. */
internal fun currencySymbol(code: String?): String {
    if (code == null || code == "EUR") return "€"
    return runCatching { java.util.Currency.getInstance(code).getSymbol(java.util.Locale.FRANCE) }.getOrDefault(code)
}

@Composable
private fun errorMessage(errors: Set<PlaceFormError>, vararg kinds: PlaceFormError): String? {
    val error = kinds.firstOrNull { it in errors } ?: return null
    return stringResource(
        when (error) {
            PlaceFormError.NameMissing -> R.string.error_place_name_missing
            PlaceFormError.NameTooLong -> R.string.error_event_place_too_long
            PlaceFormError.NoteTooLong -> R.string.error_place_note_too_long
            PlaceFormError.CostInvalid -> R.string.error_place_cost
            PlaceFormError.DurationInvalid -> R.string.error_place_duration
            PlaceFormError.MeetingPointTooLong -> R.string.error_place_meeting_too_long
            PlaceFormError.PresentationTooLong -> R.string.error_place_presentation_too_long
            PlaceFormError.BookingTooLong -> R.string.error_place_booking_too_long
        },
    )
}

/** Fictional data for previews, screenshots and the accessibility tests. */
internal fun previewPlaceEditState(
    kind: TripPlaceKind = TripPlaceKind.Restaurant,
    isNew: Boolean = false,
    canEdit: Boolean = true,
    errors: Set<PlaceFormError> = emptySet(),
    day: java.time.LocalDate? = java.time.LocalDate.of(2027, 4, 12),
): PlaceEditUiState.Editing = PlaceEditUiState.Editing(
    kind = kind,
    form = PlaceForm(
        name = if (PlaceFormError.NameMissing in errors) "" else "Le Bistrot du Port",
        arriveTime = LocalTime.of(20, 0),
        note = "Table réservée au nom de Camille.\nGoûter le fiadone.",
        cost = if (PlaceFormError.CostInvalid in errors) "beaucoup" else "80",
        day = day,
    ),
    isNew = isNew,
    canEdit = canEdit,
    canDelete = canEdit && !isNew,
    errors = errors,
    destination = "Ajaccio",
    stayStart = java.time.LocalDate.of(2027, 4, 11),
    stayEnd = java.time.LocalDate.of(2027, 4, 16),
)

@FamiliaPreviews
@Composable
private fun PlaceEditScreenPreview() {
    FamiliaTheme { Surface { PlaceEditScreen(previewPlaceEditState(), {}, {}, {}, {}) } }
}
