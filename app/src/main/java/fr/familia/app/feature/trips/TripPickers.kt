package fr.familia.app.feature.trips

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamDialogButton
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.FamTimePickerDialog
import fr.familia.app.core.ui.formatTime
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/*
 * The date, time and check rows of the trip forms: pickers in a dialog, never free text, and rows
 * 56 dp high that toggle as a whole (design checklist).
 */

/** A button that shows [date] in full, or [placeholder], and opens a date picker. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripDateButton(date: LocalDate?, placeholder: String, onPick: (LocalDate) -> Unit, initial: LocalDate? = null) {
    var open by rememberSaveable { mutableStateOf(false) }
    FamButton(date?.format(fullDate) ?: placeholder, onClick = { open = true }, modifier = Modifier.fillMaxWidth(), kind = FamButtonKind.Secondary)
    if (open) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = (date ?: initial ?: familyToday()).toUtcMillis())
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                FamDialogButton(stringResource(R.string.action_choose), onClick = {
                    pickerState.selectedDateMillis?.let { onPick(it.toUtcDate()) }
                    open = false
                })
            },
            dismissButton = { FamDialogButton(stringResource(R.string.action_cancel), onClick = { open = false }) },
        ) { DatePicker(state = pickerState) }
    }
}

/** A button that shows [time] or [placeholder] and opens a time picker, with « Sans heure » to clear it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripTimeButton(time: LocalTime?, placeholder: String, onPick: (LocalTime?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FamButton(time?.let(::formatTime) ?: placeholder, onClick = { open = true }, kind = FamButtonKind.Secondary)
        if (time != null) {
            FamTextButton(stringResource(R.string.event_no_time), onClick = { onPick(null) })
        }
    }
    if (open) {
        val initial = time ?: LocalTime.of(12, 0)
        FamTimePickerDialog(
            initial = initial,
            onPick = { time -> onPick(time); open = false },
            onDismiss = { open = false },
        )
    }
}

private val fullDate = DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(Locale.FRANCE)

// The date picker works in UTC milliseconds.
private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
private fun Long.toUtcDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()
