package fr.familia.app.feature.trips.edit

import fr.familia.app.core.ui.UnsavedWork
import fr.familia.app.core.ui.form.oneLineField
import fr.familia.app.core.ui.form.onOneLine
import fr.familia.app.core.ui.form.oneLineFieldAction
import fr.familia.app.core.ui.form.oneLineFieldMaxLines
import fr.familia.app.core.ui.isLargeText
import fr.familia.app.core.ui.FamConfirmDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardTravel
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.IconButton
import androidx.compose.ui.layout.ContentScale
import fr.familia.app.core.ui.LocalMemberPhotos
import fr.familia.app.core.theme.MemberColors
import fr.familia.app.core.theme.OnMemberColor
import fr.familia.app.core.ui.form.FormDeleteButton
import kotlin.math.absoluteValue
import fr.familia.app.R
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Trip
import fr.familia.app.core.model.TripLandscape
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.HouseholdMemberPicker
import fr.familia.app.core.ui.PickGroup
import fr.familia.app.core.ui.form.ChipGroup
import fr.familia.app.core.ui.form.FormChip
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.core.ui.form.FormLabel
import fr.familia.app.core.ui.householdState
import fr.familia.app.core.ui.toggleHousehold
import fr.familia.app.core.ui.toggleMember
import fr.familia.app.feature.help.ScreenHelp
import fr.familia.app.feature.trips.TripDayBox
import fr.familia.app.feature.trips.TripFormScaffold
import fr.familia.app.feature.trips.TripTile
import fr.familia.app.feature.trips.detail.TripPathColors
import fr.familia.app.feature.trips.list.MiniLandscape
import fr.familia.app.feature.trips.list.tripLength
import fr.familia.app.feature.trips.list.tripRangeEnds
import java.time.LocalDate
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.ui.SkeletonList

/** The parts of the form, in their order on the page, to go up to the first one to fix. */
private enum class TripPart { Trip, Who }

private fun TripFormError.part(): TripPart = when (this) {
    TripFormError.TooManyParticipants -> TripPart.Who
    else -> TripPart.Trip
}

/**
 * Trip form (create, edit, delete), in tiles on the sky of the trips (récit 81, DESIGN-56).
 * Stateless: every change goes through [onChange].
 */
@Composable
fun TripEditScreen(
    state: TripEditUiState,
    onChange: ((TripForm) -> TripForm) -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit,
    /** The image of the place (règle 12): a real photo, else satellite, else the drawn landscape; null: the drawing. */
    cover: (@Composable (Modifier) -> Unit)? = null,
    /** The form sits in the sheet under the map of the trip (règle 4). */
    inSheet: Boolean = false,
) {
    var confirmLeave by rememberSaveable { mutableStateOf(false) }
    val editing = state as? TripEditUiState.Editing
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
    TripFormScaffold(
        title = stringResource(if (editing?.isNew == false) R.string.trip_edit_title else R.string.trip_add_title),
        help = ScreenHelp.TripEdit,
        onBack = { if (hasChanges) confirmLeave = true else onBack() },
        action = editing?.let { stringResource(if (it.isNew) R.string.trip_create else R.string.member_save) },
        busy = editing?.isSaving == true,
        onAction = onSave,
        // Page d'un voyage v1, formulaire: « Créer le voyage » grey while the name or the dates are missing, « Enregistrer » while nothing changed.
        actionEnabled = editing?.let { tripActionEnabled(it.form, it.isNew, it.hasChanges) } ?: false,
        inSheet = inSheet,
    ) {
        when (state) {
            TripEditUiState.Loading, is TripEditUiState.Done -> SkeletonList(Modifier.padding(16.dp), count = 3)
            TripEditUiState.Unavailable -> CompositionLocalProvider(LocalContentColor provides TripPathColors.Ink) {
                EmptyState(
                    icon = Icons.Outlined.CardTravel,
                    title = stringResource(R.string.trip_missing_title),
                    body = stringResource(R.string.trip_unavailable_body),
                )
            }
            is TripEditUiState.Editing -> FormContent(state, onChange, onDelete, cover, banner = !inSheet)
        }
    }
}

@Composable
private fun FormContent(
    state: TripEditUiState.Editing,
    onChange: ((TripForm) -> TripForm) -> Unit,
    onDelete: () -> Unit,
    cover: (@Composable (Modifier) -> Unit)?,
    /** False under the map: the satellite map above already shows the place, the image would show it twice. */
    banner: Boolean = true,
) {
    val form = state.form
    val errors = state.errors
    val scroll = rememberScrollState()
    val tops = remember { mutableStateMapOf<TripPart, Int>() }
    // After a refused « Créer le voyage », the page goes up to the first question to fix.
    LaunchedEffect(errors) {
        val first = errors.map { it.part() }.minOrNull() ?: return@LaunchedEffect
        tops[first]?.let { scroll.animateScrollTo(it) }
    }
    fun Modifier.part(part: TripPart) = onGloballyPositioned { tops[part] = it.positionInParent().y.toInt() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (banner) PreviewBanner(form, cover)

        TripTile(Icons.Outlined.CardTravel, stringResource(R.string.trip_tile_trip), Modifier.part(TripPart.Trip)) {
            FormLabel(stringResource(R.string.trip_field_title))
            val titleLabel = stringResource(R.string.trip_field_title)
            OutlinedTextField(
                value = form.title,
                onValueChange = { value -> onChange { it.copy(title = value.onOneLine()) } },
                isError = TripFormError.TitleMissing in errors || TripFormError.TitleTooLong in errors,
                singleLine = oneLineField(),
                maxLines = oneLineFieldMaxLines(),
                shape = FamRadius.SmallShape,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = oneLineFieldAction()),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = titleLabel },
            )
            val titleError = errorMessage(errors, TripFormError.TitleMissing, TripFormError.TitleTooLong)
            FormHint(titleError ?: stringResource(R.string.trip_title_hint), isError = titleError != null)
            // « Type de voyage » (demande de l'admin du 29/11): the pills of the forms (DESIGN-50),
            // 56 dp, one radio group for TalkBack, going to the line with large text.
            FormLabel(stringResource(R.string.trip_field_kind))
            ChipGroup {
                fr.familia.app.core.model.TripKind.entries.forEach { kind ->
                    val name = stringResource(tripKindLabel(kind))
                    FormChip(
                        label = "${tripKindEmoji(kind)} $name",
                        selected = form.kind == kind,
                        onClick = { onChange { it.copy(kind = kind) } },
                        description = name,
                    )
                }
            }
            FormHint(stringResource(R.string.trip_kind_hint))
            // Récit 125: a cruise may name its ship (« À bord · Belle Étoile » under each port of call).
            if (form.kind == fr.familia.app.core.model.TripKind.Cruise) {
                val shipLabel = stringResource(R.string.trip_ship_name)
                FormLabel(shipLabel)
                OutlinedTextField(
                    value = form.shipName,
                    onValueChange = { value -> onChange { it.copy(shipName = value.onOneLine().take(fr.familia.app.core.model.MAX_SHIP_NAME)) } },
                    singleLine = oneLineField(),
                    maxLines = oneLineFieldMaxLines(),
                    shape = FamRadius.SmallShape,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = oneLineFieldAction()),
                    modifier = Modifier.fillMaxWidth().semantics { contentDescription = shipLabel },
                )
            }
            DateBoxes(form, onChange)
            // A past trip: « Combien de jours ? » instead of searching the return in the calendar (règle 15).
            if (startsInPast(form, remember { java.time.LocalDate.now() })) PastDays(form, onChange)
            val start = form.startDate
            val end = form.endDate
            if (start != null && end != null && end >= start) {
                // « 5 nuitées » under the dates, as on the prototype (règle 13).
                val nights = java.time.temporal.ChronoUnit.DAYS.between(start, end).toInt()
                Text(
                    if (nights == 0) stringResource(R.string.trip_form_no_night) else pluralStringResource(R.plurals.trip_form_nights, nights, nights),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            errorMessage(errors, TripFormError.StartMissing, TripFormError.EndMissing, TripFormError.EndBeforeStart)
                ?.let { FormHint(it, isError = true) }
        }

        TripTile(Icons.Outlined.Groups, stringResource(R.string.trip_field_participants), Modifier.part(TripPart.Who)) {
            // By household, a box per household ticks all of its members (règle de l'admin, 17/11).
            // The creator always takes part: unticking them, alone or with their household, does nothing.
            val locked = state.participants.filter { it.locked }.map { it.id }.toSet()
            val going = (form.participantIds + locked).size
            Text(pluralStringResource(R.plurals.trip_who_count, going, going), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            HouseholdFaces(
                groups = state.participantGroups,
                selected = form.participantIds + locked,
                locked = locked,
                openAtFirst = openedHouseholds(state.participantGroups, locked, state.isNew),
                onChange = { picked -> onChange { it.withParticipantSet(picked + locked) } },
            )
            val whoError = errorMessage(errors, TripFormError.TooManyParticipants)
            FormHint(whoError ?: stringResource(R.string.trip_who_hint), isError = whoError != null)
        }

        TripTile(Icons.Outlined.Visibility, stringResource(R.string.trip_field_readers)) {
            Readers(state, onChange)
        }

        if (state.saveFailed) {
            Surface(shape = FamRadius.CardShape, color = Fam.DangerPale) {
                Text(stringResource(R.string.trip_save_failed), color = Fam.Danger, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(14.dp))
            }
        }
        if (!state.isNew) DeleteTripButton(form.title, enabled = !state.isSaving, onDelete)
        Spacer(Modifier.height(8.dp))
    }
}

/** The image of the place (règle 12), with a white label that fills in while the name and the dates are typed. */
@Composable
private fun PreviewBanner(form: TripForm, cover: (@Composable (Modifier) -> Unit)?) {
    Box(Modifier.fillMaxWidth().height(180.dp)) {
        if (cover != null) cover(Modifier.fillMaxSize()) else MiniLandscape(form.landscape, Modifier.fillMaxSize())
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp)
                .clip(FamRadius.CardShape)
                .background(Color.White)
                .padding(horizontal = 14.dp, vertical = 8.dp),
        ) {
            Text(
                form.title.trim().ifEmpty { stringResource(R.string.trip_preview_title) },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = TripPathColors.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val start = form.startDate
            val end = form.endDate
            if (start != null && end != null && end >= start) {
                val trip = Trip("", form.title, start, end, emptyList(), emptyList(), "", "")
                val (from, to) = tripRangeEnds(trip, weekday = true)
                val days = tripLength(trip)
                val range = if (start == end) to else stringResource(R.string.trip_preview_range, from, to)
                Text(
                    stringResource(R.string.trips_dates_and_length, range, pluralStringResource(R.plurals.trips_days, days, days)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TripPathColors.InkSoft,
                )
            }
        }
    }
}

/**
 * « Départ » and « Retour », two boxes that open « Dates du voyage » (fiche F4): one calendar for both,
 * the first touch the departure, the second the return.
 */
@Composable
private fun DateBoxes(form: TripForm, onChange: ((TripForm) -> TripForm) -> Unit) {
    val stacked = isLargeText()
    var open by rememberSaveable { mutableStateOf(false) }
    val start: @Composable (Modifier) -> Unit = { modifier ->
        TripDayBox(stringResource(R.string.trip_start_label), form.startDate, modifier = modifier, onPick = {}, onOpen = { open = true })
    }
    val end: @Composable (Modifier) -> Unit = { modifier ->
        TripDayBox(stringResource(R.string.trip_end_label), form.endDate, modifier = modifier, onPick = {}, onOpen = { open = true })
    }
    if (stacked) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            start(Modifier.fillMaxWidth())
            end(Modifier.fillMaxWidth())
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            start(Modifier.weight(1f))
            end(Modifier.weight(1f))
        }
    }
    if (open) {
        TripDatesDialog(
            start = form.startDate,
            end = form.endDate,
            onSave = { first, last ->
                open = false
                onChange { it.copy(startDate = first, endDate = last) }
            },
            onDismiss = { open = false },
        )
    }
}

/** « Combien de jours ? » − 6 jours +, for a trip already done; it moves the return date. */
@Composable
private fun PastDays(form: TripForm, onChange: ((TripForm) -> TripForm) -> Unit) {
    val days = formDays(form) ?: 1
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.trip_past_days_title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val less = stringResource(R.string.trip_past_days_less)
            OutlinedButton(
                onClick = { onChange { withDays(it, days - 1) } },
                enabled = days > 1,
                modifier = Modifier.size(56.dp).semantics { contentDescription = less },
                contentPadding = PaddingValues(0.dp),
            ) { Text("−", style = MaterialTheme.typography.titleLarge) }
            Text(
                pluralStringResource(R.plurals.trips_days, days, days),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.width(96.dp),
                textAlign = TextAlign.Center,
            )
            val more = stringResource(R.string.trip_past_days_more)
            OutlinedButton(
                onClick = { onChange { withDays(it, days + 1) } },
                enabled = days < MAX_PAST_TRIP_DAYS,
                modifier = Modifier.size(56.dp).semantics { contentDescription = more },
                contentPadding = PaddingValues(0.dp),
            ) { Text("+", style = MaterialTheme.typography.titleLarge) }
        }
        FormHint(stringResource(R.string.trip_past_days_hint), isError = false)
    }
}

/** « Créer le voyage » once it has a name and its dates; « Enregistrer » once something changed. */
internal fun tripActionEnabled(form: TripForm, isNew: Boolean, hasChanges: Boolean): Boolean =
    if (isNew) form.title.isNotBlank() && form.startDate != null && form.endDate != null else hasChanges

/** The households open at first (formulaire du voyage v1): none, but the creator's when the trip is new. */
internal fun openedHouseholds(groups: List<PickGroup>, locked: Set<String>, isNew: Boolean): Set<String> =
    if (!isNew) emptySet() else groups.filter { group -> group.members.any { it.id in locked } }.map { it.name }.toSet()

private val PillChosen = Fam.TripSky
private val PillChosenBorder = Fam.Accent
private val PillBorder = Fam.Line

/**
 * « Qui part ? » (formulaire du voyage v1): a household per line, folded, its box for the whole
 * household (half ticked when some go), « 2 / 4 » and a chevron. Open, a pill per person: their photo
 * (else their initial on their colour) and their whole first name; a chosen pill is pale blue, edged in brown.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HouseholdFaces(groups: List<PickGroup>, selected: Set<String>, locked: Set<String>, openAtFirst: Set<String>, onChange: (Set<String>) -> Unit) {
    var opened by rememberSaveable { mutableStateOf(openAtFirst.toList()) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        groups.forEach { group ->
            val ids = group.members.map { it.id }
            val free = ids.filter { it !in locked }
            val state = householdState(selected, ids)
            val open = group.name in opened
            val count = ids.count { it in selected }
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .triStateToggleable(state = state, enabled = free.isNotEmpty(), role = Role.Checkbox) { onChange(toggleHousehold(selected, free)) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TriStateCheckbox(state = state, onClick = null, enabled = free.isNotEmpty())
                    Spacer(Modifier.width(12.dp))
                    Text(
                        group.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f).semantics { heading() },
                    )
                    Text(stringResource(R.string.trip_household_count, count, ids.size), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val described = stringResource(if (open) R.string.trip_household_fold else R.string.trip_household_unfold, group.name)
                IconButton(
                    onClick = { opened = if (open) opened - group.name else opened + group.name },
                    modifier = Modifier.size(56.dp).semantics { contentDescription = described },
                ) {
                    Icon(if (open) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown, contentDescription = null)
                }
            }
            if (open) {
                FlowRow(
                    Modifier.fillMaxWidth().padding(start = 8.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    group.members.forEach { member ->
                        PersonPill(member, chosen = member.id in selected, enabled = member.id !in locked) {
                            onChange(toggleMember(selected, member.id))
                        }
                    }
                }
            }
        }
    }
}

/** A person to tick: 56 dp to touch, a pill of 44 dp with a round photo of 34 dp and the whole first name. */
@Composable
private fun PersonPill(member: Member, chosen: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .heightIn(min = 56.dp)
            .toggleable(value = chosen, enabled = enabled, role = Role.Checkbox, onValueChange = { onClick() }),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .heightIn(min = 44.dp)
                .clip(FamRadius.LargeShape)
                .background(if (chosen) PillChosen else Color.White)
                .border(if (chosen) 2.dp else 1.dp, if (chosen) PillChosenBorder else PillBorder, FamRadius.LargeShape)
                .padding(start = 5.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val photo = LocalMemberPhotos.current[member.id]
            if (photo != null) {
                Image(photo, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.size(34.dp).clip(CircleShape))
            } else {
                val color = member.colorIndex?.takeIf { it in MemberColors.indices }?.let { MemberColors[it] }
                    ?: MemberColors[member.id.hashCode().absoluteValue % MemberColors.size]
                Box(Modifier.size(34.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
                    Text(member.firstName.take(1).uppercase(), style = MaterialTheme.typography.titleSmall, color = OnMemberColor)
                }
            }
            Text(
                member.firstName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal,
                color = TripPathColors.Ink,
            )
        }
    }
}

/**
 * « Qui suit le voyage ? », folded on one line (« Toute la famille, 12 personnes, dont les 4 qui
 * partent ») with « Changer », which opens the choice by household. Who leaves always follows.
 */
@Composable
private fun Readers(state: TripEditUiState.Editing, onChange: ((TripForm) -> TripForm) -> Unit) {
    val form = state.form
    var open by rememberSaveable { mutableStateOf(false) }
    val everyone = state.readerGroups.flatMap { group -> group.members.map { it.id } }.toSet()
    val following = (form.readerIds + form.participantIds).intersect(everyone)
    val leaving = form.participantIds.intersect(everyone).size
    val dont = pluralStringResource(R.plurals.trip_readers_leaving, leaving, leaving)
    val summary = if (following.size >= everyone.size) {
        stringResource(R.string.trip_readers_everyone, pluralStringResource(R.plurals.trip_people, everyone.size, everyone.size), dont)
    } else {
        stringResource(R.string.trip_readers_some, following.size, everyone.size, dont)
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(summary, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        TextButton(onClick = { open = !open }, modifier = Modifier.heightIn(min = 56.dp)) {
            Text(stringResource(if (open) R.string.trip_readers_fold else R.string.trip_readers_change), fontWeight = FontWeight.Bold)
        }
    }
    if (open) {
        // A participant always follows the trip: their box stays ticked, and says why.
        val taking = stringResource(R.string.trip_reader_participant)
        HouseholdMemberPicker(
            groups = state.readerGroups,
            selected = form.readerIds + form.participantIds,
            onChange = { picked -> onChange { it.withReaderSet(picked) } },
            label = { member -> if (member.id in form.participantIds) "${member.firstName} · $taking" else member.firstName },
            locked = form.participantIds,
        )
        // Plusieurs familles (DEV-9): the creator's other families, each under its name, by household.
        state.guestGroups.forEach { group ->
            fr.familia.app.feature.families.FamilyMark(group.tag, Modifier.padding(top = 12.dp, bottom = 4.dp))
            HouseholdMemberPicker(
                groups = group.byHousehold.ifEmpty { listOf(PickGroup(group.tag.name, group.members)) },
                selected = form.guestIds,
                onChange = { picked -> onChange { it.copy(guestIds = picked) } },
            )
        }
    }
    FormHint(stringResource(R.string.trip_readers_hidden))
}

@Composable
private fun DeleteTripButton(title: String, enabled: Boolean, onDelete: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    FormDeleteButton(stringResource(R.string.trip_delete), onClick = { confirm = true }, enabled = enabled)
    if (confirm) {
        FamConfirmDialog(
            title = stringResource(R.string.trip_delete_title, title.trim()),
            body = stringResource(R.string.trip_delete_body),
            confirm = stringResource(R.string.dialog_delete_trip),
            dismiss = stringResource(R.string.action_keep),
            danger = true,
            onConfirm = { confirm = false; onDelete() },
            onDismiss = { confirm = false },
        )
    }
}

@Composable
private fun errorMessage(errors: Set<TripFormError>, vararg kinds: TripFormError): String? {
    val error = kinds.firstOrNull { it in errors } ?: return null
    return stringResource(
        when (error) {
            TripFormError.TitleMissing -> R.string.error_trip_title_missing
            TripFormError.TitleTooLong -> R.string.error_event_title_too_long
            TripFormError.StartMissing -> R.string.error_trip_start_missing
            TripFormError.EndMissing -> R.string.error_trip_end_missing
            TripFormError.EndBeforeStart -> R.string.error_trip_end_before_start
            TripFormError.TooManyParticipants -> R.string.error_trip_too_many
        },
    )
}

/** Fictional data for previews and screenshots. */
internal fun previewTripEditState(isNew: Boolean = true, errors: Set<TripFormError> = emptySet()): TripEditUiState.Editing {
    val people = listOf(
        MemberChoice("a", "Camille", "Foyer Martin", locked = true),
        MemberChoice("b", "Inès", "Foyer Bernard"),
        MemberChoice("c", "Noé", "Foyer Martin"),
        MemberChoice("d", "Sam", "Foyer Bernard"),
    )
    fun member(choice: MemberChoice, home: String) =
        Member(choice.id, choice.firstName, null, null, home, MemberProfile.Adult, isAdmin = false, parentIds = emptyList(), uid = null)
    val groups = listOf(
        PickGroup("Foyer Martin", listOf(member(people[0], "h1"), member(people[2], "h1"))),
        PickGroup("Foyer Bernard", listOf(member(people[1], "h2"), member(people[3], "h2"))),
    )
    return TripEditUiState.Editing(
        form = TripForm(
            title = "Corse",
            startDate = LocalDate.of(2027, 8, 2),
            endDate = LocalDate.of(2027, 8, 16),
            participantIds = setOf("a", "b"),
            readerIds = setOf("a", "b", "c"),
            landscape = TripLandscape.Sea,
            // An edited trip shows « Croisière » chosen in the screenshots (demande du 29/11).
            kind = if (isNew) fr.familia.app.core.model.TripKind.Classic else fr.familia.app.core.model.TripKind.Cruise,
        ),
        isNew = isNew,
        participants = people,
        readers = people.map { it.copy(locked = false) },
        participantGroups = groups,
        readerGroups = groups,
        errors = errors,
    )
}

@FamiliaPreviews
@Composable
private fun TripEditScreenPreview() {
    FamiliaTheme { Surface { TripEditScreen(previewTripEditState(isNew = false), {}, {}, {}, {}) } }
}
