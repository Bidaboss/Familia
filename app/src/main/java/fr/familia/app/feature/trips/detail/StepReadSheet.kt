package fr.familia.app.feature.trips.detail

import fr.familia.app.core.model.StepType
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.model.TripStep
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.ui.formatDay
import fr.familia.app.core.ui.formatTime
import fr.familia.app.feature.trips.stepTypeIcon
import fr.familia.app.feature.trips.stepTypeLabel
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

/**
 * AUDIT-30 (VOA-04): a transport read by who follows the trip without going, instead of its form
 * (which said « Cette étape n'est plus disponible »): its kind, its way, the departure and the
 * arrival with their hours, and its note (the flight number, the seat…). Nothing to change here.
 * AUDIT-31: also what a « rappel du départ » opens, for who goes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StepReadSheet(step: TripStep, today: LocalDate, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Fam.Cream) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(stepTypeIcon(step.type), contentDescription = null, tint = Fam.Ink)
                Spacer(Modifier.width(10.dp))
                Text(stepTypeLabel(step.type), style = MaterialTheme.typography.titleMedium, color = Fam.InkSoft)
            }
            Text(
                step.place,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Fam.Ink,
                modifier = Modifier.semantics { heading() },
            )
            Text(stringResource(stepStartLabel(step.type), readWhen(step.departDate, step.departTime, today)), style = MaterialTheme.typography.bodyLarge, color = Fam.Ink)
            if (step.arriveDate != null || step.arriveTime != null) {
                Text(
                    stringResource(stepEndLabel(step.type), readWhen(step.arriveDate ?: step.departDate, step.arriveTime, today)),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Fam.Ink,
                )
            }
            step.note?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyLarge, color = Fam.InkSoft) }
        }
    }
}

/** « samedi 10 juillet, 8 h 15 », or the day alone. */
@Composable
private fun readWhen(day: LocalDate, time: LocalTime?, today: LocalDate): String {
    val date = formatDay(day, today).lowercase(Locale.FRANCE)
    return if (time == null) date else stringResource(R.string.trip_day_time, date, formatTime(time))
}

/** A transport leaves then arrives; at a lodging one arrives first, then leaves (VOA-10). */
internal fun stepStartLabel(type: StepType): Int = if (type == StepType.Lodging) R.string.trip_stay_arrive else R.string.trip_step_depart

internal fun stepEndLabel(type: StepType): Int = if (type == StepType.Lodging) R.string.trip_step_depart else R.string.trip_step_arrive
