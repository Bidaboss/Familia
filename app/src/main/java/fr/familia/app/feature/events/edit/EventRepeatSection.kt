package fr.familia.app.feature.events.edit

import fr.familia.app.core.ui.FamDialogButton
import fr.familia.app.core.ui.FamConfirmDialog
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.model.RepeatChoice
import fr.familia.app.core.model.RepeatEnd
import fr.familia.app.core.model.offersLastDay
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.ui.form.ChipGroup
import fr.familia.app.core.ui.form.ChoiceTile
import fr.familia.app.core.ui.form.FormChip
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.core.ui.form.FormLabel
import fr.familia.app.core.ui.frenchDate
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * « Se répète » in pills (DESIGN-50): « Une seule fois » (the default), « Chaque semaine », « Chaque
 * mois » and « Autre… », which opens every rhythm, « Une seule fois » first. Once it repeats, a soft
 * line says the rule and its end, with « Changer » for « Se termine ». An event of a series becomes a
 * one-off with « Une seule fois » (l'admin, 30/11), then « Celui-ci » or « Celui-ci et les suivants ».
 */
@Composable
internal fun RepeatSection(
    form: EventForm,
    isOccurrence: Boolean,
    endInvalid: Boolean,
    onChange: ((EventForm) -> EventForm) -> Unit,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    var ending by rememberSaveable { mutableStateOf(false) }
    val date = form.date
    // « Le dernier jour du mois » only from a 29, 30 or 31 (audit 21/12, F14).
    val choices = RepeatChoice.entries.filter { it != RepeatChoice.MonthlyLast || (date != null && offersLastDay(date)) }
    val quick = listOf(
        RepeatChoice.None to R.string.event_repeat_once,
        RepeatChoice.Weekly to R.string.event_repeat_each_week,
        RepeatChoice.MonthlyDate to R.string.event_repeat_each_month,
    ).filter { (choice, _) -> choice in choices }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            FormLabel(stringResource(R.string.event_repeat))
        }
        ChipGroup {
            quick.forEach { (choice, label) ->
                FormChip(
                    stringResource(label),
                    selected = form.repeat == choice,
                    enabled = date != null,
                    onClick = { onChange { it.copy(repeat = choice) } },
                    description = if (date != null) repeatLabel(choice, date) else null,
                )
            }
            FormChip(
                stringResource(R.string.event_repeat_other),
                selected = quick.none { it.first == form.repeat },
                enabled = date != null,
                onClick = { picking = true },
            )
        }
        if (date == null) FormHint(stringResource(R.string.event_repeat_date_first))
        if (form.repeat != RepeatChoice.None && date != null) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(FamRadius.SmallShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .padding(start = 14.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    repeatSummary(form.repeat, form.end, date),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f).padding(vertical = 10.dp),
                )
                TextButton(onClick = { ending = !ending }, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.event_for_whom_change), color = MaterialTheme.colorScheme.onSecondaryContainer)
                }
            }
            if (ending || endInvalid) EndSection(form, endInvalid, onChange)
            if (form.repeat == RepeatChoice.MonthlyDate && offersLastDay(date)) {
                FormHint(stringResource(R.string.event_repeat_skips_short, date.dayOfMonth))
            }
            FormHint(stringResource(R.string.event_repeat_each_own))
        }
    }
    if (picking && date != null) {
        FamConfirmDialog(
            title = stringResource(R.string.event_repeat),
            confirm = stringResource(R.string.action_close),
            dismiss = null,
            onConfirm = { picking = false },
            onDismiss = { picking = false },
            content = {
                Column(
                    Modifier.selectableGroup().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    choices.forEach { choice ->
                        ChoiceTile(
                            title = repeatLabel(choice, date),
                            selected = form.repeat == choice,
                            onClick = {
                                onChange { it.copy(repeat = choice) }
                                picking = false
                            },
                            modifier = Modifier.fillMaxWidth(),
                            titleStyle = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            },
        )
    }
}

/** « Chaque semaine, le mercredi, jusqu'au 1er juillet », « Chaque mois, le 2, 10 fois »… */
@Composable
internal fun repeatSummary(choice: RepeatChoice, end: RepeatEnd, date: LocalDate): String {
    val rule = repeatLabel(choice, date)
    return when (end) {
        RepeatEnd.Never -> rule
        is RepeatEnd.OnDay -> stringResource(R.string.event_repeat_summary_until, rule, frenchDate(end.day, "d MMMM"))
        is RepeatEnd.After -> pluralStringResource(R.plurals.event_repeat_summary_times, end.times, rule, end.times)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EndSection(form: EventForm, invalid: Boolean, onChange: ((EventForm) -> EventForm) -> Unit) {
    var datePicker by rememberSaveable { mutableStateOf(false) }
    val start = form.date ?: return
    val end = form.end
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.event_repeat_ends),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Refonte (DESIGN-57): pills like « Se répète » above, no more radio buttons.
        ChipGroup {
            FormChip(
                stringResource(R.string.event_repeat_end_never),
                selected = end == RepeatEnd.Never,
                onClick = { onChange { it.copy(end = RepeatEnd.Never) } },
            )
            FormChip(
                if (end is RepeatEnd.OnDay) stringResource(R.string.event_repeat_end_on, end.day.format(dateFormatter))
                else stringResource(R.string.event_repeat_end_on_pick),
                selected = end is RepeatEnd.OnDay,
                onClick = { datePicker = true },
            )
            FormChip(
                stringResource(R.string.event_repeat_end_after_pick),
                selected = end is RepeatEnd.After,
                onClick = { if (end !is RepeatEnd.After) onChange { it.copy(end = RepeatEnd.After(DEFAULT_TIMES)) } },
            )
        }
        if (end is RepeatEnd.After) {
            OutlinedTextField(
                value = end.times.takeIf { it > 0 }?.toString().orEmpty(),
                onValueChange = { text ->
                    val times = text.filter(Char::isDigit).take(3).toIntOrNull() ?: 0
                    onChange { it.copy(end = RepeatEnd.After(times)) }
                },
                label = { Text(stringResource(R.string.event_repeat_end_times)) },
                singleLine = true,
                shape = FamRadius.SmallShape,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (invalid) {
            Text(
                stringResource(R.string.error_event_repeat_end),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
    if (datePicker) {
        val initial = (end as? RepeatEnd.OnDay)?.day ?: start.plusMonths(3)
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initial.toUtcMillis())
        DatePickerDialog(
            onDismissRequest = { datePicker = false },
            confirmButton = {
                FamDialogButton(stringResource(R.string.action_choose), onClick = {
                    pickerState.selectedDateMillis?.let { millis -> onChange { it.copy(end = RepeatEnd.OnDay(millis.toUtcDate())) } }
                    datePicker = false
                }, strong = true)
            },
            dismissButton = { FamDialogButton(stringResource(R.string.action_cancel), onClick = { datePicker = false }) },
        ) { DatePicker(state = pickerState) }
    }
}

/**
 * « Cette fois seulement » or « Celle-ci et les suivantes », before saving or deleting one event of
 * a series. Two large buttons of 56 dp, then « Annuler ».
 */
@Composable
internal fun SeriesScopeDialog(
    @StringRes title: Int,
    @StringRes body: Int,
    onPick: (SeriesScope) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(body), style = MaterialTheme.typography.bodyMedium)
                Button(onClick = { onPick(SeriesScope.ThisOnly) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.event_scope_this))
                }
                OutlinedButton(onClick = { onPick(SeriesScope.ThisAndFollowing) }, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.event_scope_following))
                }
            }
        },
        confirmButton = {},
        dismissButton = { FamDialogButton(stringResource(R.string.action_cancel), onClick = onDismiss) },
    )
}

/** « Chaque semaine, le mardi », « Chaque mois, le 2e dimanche », « Chaque année, le 12 mars »… */
@Composable
internal fun repeatLabel(choice: RepeatChoice, date: LocalDate?): String {
    if (date == null || choice == RepeatChoice.None) return stringResource(R.string.event_repeat_none)
    val weekday = date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.FRANCE)
    return when (choice) {
        RepeatChoice.None -> stringResource(R.string.event_repeat_none)
        RepeatChoice.Weekly -> stringResource(R.string.event_repeat_weekly, weekday)
        RepeatChoice.Biweekly -> stringResource(R.string.event_repeat_biweekly, weekday)
        RepeatChoice.MonthlyDate -> stringResource(R.string.event_repeat_monthly_date, date.dayOfMonth)
        RepeatChoice.MonthlyWeekday -> {
            val nth = (date.dayOfMonth + 6) / 7
            val rank = if (nth == 1) stringResource(R.string.event_repeat_first) else stringResource(R.string.event_repeat_nth, nth)
            stringResource(R.string.event_repeat_monthly_weekday, rank, weekday)
        }
        RepeatChoice.MonthlyLast -> stringResource(R.string.event_repeat_monthly_last)
        RepeatChoice.Yearly -> stringResource(R.string.event_repeat_yearly, frenchDate(date, "d MMMM"))
    }
}

private const val DEFAULT_TIMES = 10
