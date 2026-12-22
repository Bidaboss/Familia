package fr.familia.app.core.ui.form

import androidx.compose.ui.platform.LocalDensity
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.FamTimePickerDialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.ui.formatTime
import java.time.LocalTime

/**
 * The hour of a form (DESIGN-50): a box « À / 14 h 00 » that opens the clock, and « Sans heure »
 * beside it, chosen while there is no hour. [label] says what the hour is (« À », « De », « Jusqu'à »);
 * [onPick] gets null for « Sans heure ». [clearLabel] null hides « Sans heure » (an hour required).
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun TimeBox(
    time: LocalTime?,
    onPick: (LocalTime?) -> Unit,
    modifier: Modifier = Modifier,
    label: String = stringResource(R.string.form_time_at),
    clearLabel: String? = stringResource(R.string.event_no_time),
    initial: LocalTime = LocalTime.of(12, 0),
) {
    var clock by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val value = time?.let(::formatTime) ?: stringResource(R.string.form_time_pick)
    val spoken = "$label $value"
    // The two boxes share a line while their words fit; in large text, one under the other (« 19 h 3 » was cut).
    val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Surface(
            shape = FamRadius.CardShape,
            color = colors.surface,
            border = BorderStroke(1.5.dp, if (time != null) colors.outline else colors.outlineVariant),
            modifier = Modifier
                .weight(1f)
                .widthIn(min = 140.dp * scale)
                .heightIn(min = 64.dp)
                .clickable(role = Role.Button) { clock = true }
                .clearAndSetSemantics {
                    contentDescription = spoken
                    role = Role.Button
                    onClick { clock = true; true }
                },
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                Text(
                    value,
                    fontSize = if (time != null) FamSize.Figure else FamSize.Body,
                    fontWeight = FontWeight.Bold,
                    color = if (time != null) colors.onSurface else colors.onSurfaceVariant,
                )
            }
        }
        if (clearLabel != null) {
            FormChip(
                clearLabel,
                selected = time == null,
                onClick = { onPick(null) },
                modifier = Modifier.weight(1f).widthIn(min = 120.dp * scale).heightIn(min = 64.dp),
            )
        }
    }
    if (clock) {
        FamTimePickerDialog(
            initial = time ?: initial,
            onPick = { picked -> onPick(picked); clock = false },
            onDismiss = { clock = false },
        )
    }
}
