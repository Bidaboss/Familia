package fr.familia.app.feature.whoisit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.model.WhoIsItAnswer
import fr.familia.app.core.model.WhoIsItBadge
import fr.familia.app.core.model.WhoIsItGuess
import fr.familia.app.core.model.whoIsItBadges
import fr.familia.app.core.ui.KinAvatar
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/*
 * « Qui est-ce ? » v2 (récit 131): the pieces of the reveal, shared by the page of a photo and the
 * form. Who answered as pastilles (never what), the date picker of the reveal, the early reveal,
 * and the soft badges once revealed: never a score.
 */

/** « 3 sur 12 ont répondu », with the faces of those who answered. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WhoIsItAnswered(answered: List<WhoIsItPlayer>, players: Int) {
    if (answered.isEmpty()) {
        Text(stringResource(R.string.who_is_it_nobody_yet), style = MaterialTheme.typography.bodyMedium)
        return
    }
    val total = maxOf(players, answered.size)
    val count = pluralStringResource(R.plurals.who_is_it_answered_count, answered.size, answered.size, total)
    val names = answered.joinToString(", ") { it.name }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "$count : $names" },
    ) {
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            answered.forEach { KinAvatar(it.id, it.name, size = 32.dp) }
        }
        Spacer(Modifier.width(8.dp))
        Text(count, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
    }
}

/** « ✓ Trouvé », « 🎯 Bonne année », « Ne sait pas »: soft, never a score nor a ranking. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WhoIsItBadges(guess: WhoIsItGuess, answer: WhoIsItAnswer?) {
    val badges = whoIsItBadges(guess, answer)
    if (badges.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        badges.forEach { badge ->
            Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    stringResource(
                        when (badge) {
                            WhoIsItBadge.Found -> R.string.who_is_it_badge_found
                            WhoIsItBadge.GoodYear -> R.string.who_is_it_badge_year
                            WhoIsItBadge.DontKnow -> R.string.who_is_it_badge_dont_know
                        },
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

/** « Dévoiler plus tôt si tout le monde a répondu », a box of 56 dp. */
@Composable
fun WhoIsItRevealEarlyRow(checked: Boolean, onChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = onChange),
    ) {
        Checkbox(checked = checked, onCheckedChange = null, enabled = enabled)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            Text(stringResource(R.string.who_is_it_reveal_early), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** The day of the reveal, within [days] only (at most 30 days ahead). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WhoIsItRevealDayDialog(days: ClosedRange<LocalDate>, initial: LocalDate?, onPick: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val selectable = remember(days) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcDay(utcTimeMillis) in days
            override fun isSelectableYear(year: Int): Boolean = year in days.start.year..days.endInclusive.year
        }
    }
    val state = rememberDatePickerState(
        initialSelectedDateMillis = (initial ?: days.start).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        selectableDates = selectable,
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let(::utcDay)?.takeIf { it in days }?.let(onPick)
                    onDismiss()
                },
                modifier = Modifier.heightIn(min = 56.dp),
            ) { Text(stringResource(R.string.action_choose)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 56.dp)) { Text(stringResource(R.string.action_cancel)) }
        },
    ) { DatePicker(state = state) }
}

private fun utcDay(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
