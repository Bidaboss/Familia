package fr.familia.app.feature.polls.edit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.PlaceKind
import fr.familia.app.core.model.Poll
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassSection
import fr.familia.app.core.ui.form.ChipGroup
import fr.familia.app.core.ui.form.FormChip
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.feature.polls.detail.frenchTime
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/** « Précisions (facultatif) », under the question of a « coup de main » (récit 129 bis). */
@Composable
internal fun HelpDetailsField(form: PollForm, errors: Set<PollFormError>, onChange: ((PollForm) -> PollForm) -> Unit) {
    OutlinedTextField(
        value = form.help.details,
        onValueChange = { value -> onChange { it.copy(help = it.help.copy(details = value)) } },
        label = { Text(stringResource(R.string.poll_help_details)) },
        placeholder = { Text(stringResource(R.string.poll_help_details_hint)) },
        isError = PollFormError.HelpDetailsTooLong in errors,
        supportingText = errorText(errors, PollFormError.HelpDetailsTooLong),
        minLines = 2,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * The tiles of a « coup de main » (maquette coup-de-main-sondage, page 2): « Quand » (one day and
 * its hours, or « Peu importe »: no day nor time), « Où » (a household, an address or another
 * place) and « De combien de personnes as-tu besoin ? ».
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HelpSections(
    form: PollForm,
    errors: Set<PollFormError>,
    today: LocalDate,
    planned: Map<LocalDate, List<Event>>,
    households: List<Household>,
    modifier: Modifier,
    onChange: ((PollForm) -> PollForm) -> Unit,
) {
    val help = form.help
    fun set(change: (HelpForm) -> HelpForm) = onChange { it.copy(help = change(it.help)) }
    var dayPicker by rememberSaveable { mutableStateOf(false) }
    var timePicker by rememberSaveable { mutableStateOf<String?>(null) }

    GlassSection(stringResource(R.string.poll_help_when), modifier) {
        val tomorrow = today.plusDays(1)
        val saturday = today.with(TemporalAdjusters.next(DayOfWeek.SATURDAY)).takeIf { it != tomorrow }
        val quick = listOfNotNull(today, tomorrow, saturday)
        ChipGroup {
            FormChip(stringResource(R.string.poll_help_today), selected = !help.anyDay && help.day == today, onClick = { set { it.copy(day = today, anyDay = false) } })
            FormChip(stringResource(R.string.poll_help_tomorrow), selected = !help.anyDay && help.day == tomorrow, onClick = { set { it.copy(day = tomorrow, anyDay = false) } })
            if (saturday != null) {
                FormChip(shortDayLabel(saturday), selected = !help.anyDay && help.day == saturday, onClick = { set { it.copy(day = saturday, anyDay = false) } })
            }
            val other = help.day?.takeIf { !help.anyDay && it !in quick }
            FormChip(
                other?.let { shortDayLabel(it) } ?: stringResource(R.string.poll_help_other_day),
                selected = other != null,
                onClick = { dayPicker = true },
            )
            FormChip("🤷 " + stringResource(R.string.poll_help_any), selected = help.anyDay, onClick = { set { it.copy(anyDay = true) } })
        }
        FormHint(stringResource(R.string.poll_help_any_hint))
        if (!help.anyDay && help.day != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassButton(
                    help.start?.let { stringResource(R.string.poll_help_from, frenchTime(it)) } ?: stringResource(R.string.poll_help_from_pick),
                    onClick = { timePicker = "start" },
                    modifier = Modifier.weight(1f),
                )
                GlassButton(
                    help.end?.let { stringResource(R.string.poll_help_to, frenchTime(it)) } ?: stringResource(R.string.poll_help_to_pick),
                    onClick = { timePicker = "end" },
                    enabled = help.start != null,
                    modifier = Modifier.weight(1f),
                )
            }
            planned[help.day]?.let { PlannedLine(it) }
        }
        errorText(errors, PollFormError.HelpDayMissing, PollFormError.DatePast, PollFormError.HelpEndBeforeStart)?.invoke()
    }

    GlassSection(stringResource(R.string.poll_help_where)) {
        ChipGroup {
            FormChip(stringResource(R.string.event_place_household), selected = help.placeKind == PlaceKind.Household, onClick = {
                val first = households.firstOrNull()
                set { it.copy(placeKind = PlaceKind.Household, place = first?.name.orEmpty(), placeHouseholdId = first?.id) }
            })
            FormChip(stringResource(R.string.form_place_address), selected = help.placeKind == PlaceKind.Address, onClick = {
                set { it.copy(placeKind = PlaceKind.Address, place = "", placeHouseholdId = null) }
            })
            FormChip(stringResource(R.string.event_place_other), selected = help.placeKind == PlaceKind.Other, onClick = {
                set { it.copy(placeKind = PlaceKind.Other, place = "", placeHouseholdId = null) }
            })
        }
        if (help.placeKind == PlaceKind.Household) {
            ChipGroup {
                households.forEach { household ->
                    FormChip(household.name, selected = help.placeHouseholdId == household.id, onClick = {
                        set { it.copy(place = household.name, placeHouseholdId = household.id) }
                    })
                }
            }
        } else {
            OutlinedTextField(
                value = help.place,
                onValueChange = { value -> set { it.copy(place = value) } },
                label = { Text(stringResource(if (help.placeKind == PlaceKind.Address) R.string.form_place_address else R.string.poll_help_where)) },
                isError = PollFormError.HelpPlaceTooLong in errors,
                supportingText = errorText(errors, PollFormError.HelpPlaceTooLong),
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    GlassSection(stringResource(R.string.poll_help_how_many)) {
        val count = help.wanted
        val countLabel = stringResource(R.string.poll_help_how_many)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            modifier = Modifier.fillMaxWidth().semantics { stateDescription = "$count" ; contentDescription = countLabel },
        ) {
            StepButton("−", stringResource(R.string.poll_help_less), enabled = count > 1) { set { it.copy(wanted = (it.wanted - 1).coerceAtLeast(1)) } }
            Text("$count", fontWeight = FontWeight.ExtraBold, fontSize = 28.sp, color = GlassColors.Brown)
            StepButton("＋", stringResource(R.string.poll_help_more), enabled = count < Poll.MAX_HELPERS) {
                set { it.copy(wanted = (it.wanted + 1).coerceAtMost(Poll.MAX_HELPERS)) }
            }
        }
        FormHint(stringResource(R.string.poll_help_how_many_hint))
    }

    if (dayPicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = (help.day ?: today).toUtcMillis())
        DatePickerDialog(
            onDismissRequest = { dayPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis -> set { it.copy(day = millis.toUtcDate(), anyDay = false) } }
                    dayPicker = false
                }, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { TextButton(onClick = { dayPicker = false }, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.action_cancel)) } },
        ) { DatePicker(state = pickerState) }
    }
    val which = timePicker
    if (which != null) {
        val initial = (if (which == "start") help.start else help.end ?: help.start?.plusHours(2)) ?: LocalTime.of(18, 0)
        val pickerState = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { timePicker = null },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(onClick = {
                    val time = LocalTime.of(pickerState.hour, pickerState.minute)
                    set { if (which == "start") it.copy(start = time) else it.copy(end = time) }
                    timePicker = null
                }, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = {
                // « Sans heure »: no start means no end either.
                TextButton(onClick = {
                    set { if (which == "start") it.copy(start = null, end = null) else it.copy(end = null) }
                    timePicker = null
                }, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.event_no_time)) }
            },
        )
    }
}

/** « − » or « ＋ » of the number of helpers: a white round of 56 dp. */
@Composable
private fun StepButton(symbol: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(56.dp).semantics { contentDescription = label }) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(52.dp).clip(CircleShape).background(androidx.compose.ui.graphics.Color.White),
        ) {
            Text(symbol, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, color = if (enabled) GlassColors.Brown else GlassColors.Soft)
        }
    }
}
