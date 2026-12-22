package fr.familia.app.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import fr.familia.app.R
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import java.time.LocalTime

/*
 * The five windows of Familia (planche AUDIT-32, DESIGN-2 du 22/12), all in one [FamWindow]: a question
 * ([FamConfirmDialog]), a form (the same with `content`), an information ([FamInfoDialog]), a choice
 * ([FamChoiceDialog]) and an hour ([FamTimePickerDialog]). The action is on top, « Annuler » under it.
 */

/** Another action of a window, between the main one and « Annuler » (« Retirer le budget », « Sans heure »). */
class FamDialogAction(val text: String, val onClick: () -> Unit, val danger: Boolean = false)

/**
 * The window that asks before an action (audit design du 17/12, AUDIT-2), the same in every module:
 * the title read as a heading by TalkBack, an optional [body], then [confirm] and [dismiss]
 * (« Annuler »). [confirm] names the action (« Supprimer la photo », « Quitter sans enregistrer »),
 * never « OK », « Oui » or « Confirmer » alone; with [danger] it is red, always for a deletion.
 * [dismiss] null: a single button (a reminder that only says « Continuer »). [content] goes under the
 * body (a field, a choice) when the window needs one; it scrolls with it, so it has no scroll of its own.
 * [dirty] (AUDIT-35): the window holds a form with something typed in it; a touch beside it does
 * nothing and Retour asks « Abandonner ? » before [onDismiss]. « Annuler » still leaves at once.
 */
@Composable
fun FamConfirmDialog(
    title: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    body: String? = null,
    dismiss: String? = stringResource(R.string.action_cancel),
    danger: Boolean = false,
    confirmEnabled: Boolean = true,
    other: FamDialogAction? = null,
    content: (@Composable () -> Unit)? = null,
    dirty: Boolean = false,
) {
    val guard = rememberLeaveGuard(dirty = dirty, onLeave = onDismiss, handleBack = false)
    ConfirmWindow(
        title, confirm, onConfirm, onDismiss, body, dismiss, danger, confirmEnabled, other, content,
        onDismissRequest = guard::leave,
        properties = DialogProperties(dismissOnClickOutside = !dirty),
    )
}

/** The window of [FamConfirmDialog], also the question « Abandonner ? » of [rememberLeaveGuard]. */
@Composable
internal fun ConfirmWindow(
    title: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    body: String?,
    dismiss: String?,
    danger: Boolean,
    confirmEnabled: Boolean = true,
    other: FamDialogAction? = null,
    content: (@Composable () -> Unit)? = null,
    onDismissRequest: () -> Unit = onDismiss,
    properties: DialogProperties = DialogProperties(),
) {
    FamWindow(
        title,
        onDismissRequest,
        properties = properties,
        buttons = {
            FamButton(confirm, onConfirm, Modifier.fillMaxWidth(), kind = if (danger) FamButtonKind.Danger else FamButtonKind.Primary, enabled = confirmEnabled)
            other?.let { FamButton(it.text, it.onClick, Modifier.fillMaxWidth(), kind = if (it.danger) FamButtonKind.Danger else FamButtonKind.Secondary) }
            dismiss?.let { FamTextButton(it, onDismiss, Modifier.fillMaxWidth()) }
        },
        content = if (body == null && content == null) null else {
            {
                if (body != null) Text(body)
                content?.invoke()
            }
        },
    )
}

/** Something to know, with one « Fermer » (« Ça n'a pas marché »): always a title. */
@Composable
fun FamInfoDialog(title: String, body: String, onDismiss: () -> Unit, close: String = stringResource(R.string.action_close)) {
    FamWindow(
        title,
        onDismiss,
        buttons = { FamButton(close, onDismiss, Modifier.fillMaxWidth(), kind = FamButtonKind.Secondary) },
        content = { Text(body) },
    )
}

/** One choice among several: the [choices] are [FamChoiceRow], a touch chooses and closes. */
@Composable
fun FamChoiceDialog(
    title: String,
    onDismiss: () -> Unit,
    body: String? = null,
    dismiss: String = stringResource(R.string.action_cancel),
    choices: @Composable ColumnScope.() -> Unit,
) {
    FamWindow(
        title,
        onDismiss,
        buttons = { FamTextButton(dismiss, onDismiss, Modifier.fillMaxWidth()) },
        content = {
            if (body != null) Text(body)
            choices()
        },
    )
}

/** A line of [FamChoiceDialog], or a choice of a form, 56 dp at least. [selected]: null when nothing is chosen yet; [lead]: an avatar before the words. */
@Composable
fun FamChoiceRow(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    detail: String? = null,
    selected: Boolean? = null,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    lead: (@Composable () -> Unit)? = null,
) {
    val touch = if (selected == null) {
        Modifier.clickable(enabled = enabled, role = Role.Button, onClickLabel = onClickLabel, onClick = onClick)
    } else {
        Modifier.selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
    }
    Surface(
        color = if (selected == true) Fam.Sand else Fam.Surface,
        contentColor = Fam.Ink,
        shape = FamRadius.CardShape,
        border = if (selected == true) BorderStroke(2.dp, Fam.Ink) else BorderStroke(1.5.dp, Fam.AnswerEdge),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            touch.heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            lead?.invoke()
            Column(Modifier.weight(1f)) {
                Text(text, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
                if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = Fam.InkSoft)
            }
            // The choice is said by TalkBack, the arrow is a drawing.
            if (selected == true) {
                Icon(Icons.Filled.Check, contentDescription = null)
            } else if (selected == null) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = Fam.AnswerEdge)
            }
        }
    }
}

/**
 * The hour to choose: the dial of Android in the common window, « Choisir », « Sans heure » when
 * [onNone] is given, « Annuler ». On a screen too narrow or too low for the dial, or
 * in very large text, where its hours overlap, two fields.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamTimePickerDialog(
    initial: LocalTime,
    onPick: (LocalTime) -> Unit,
    onDismiss: () -> Unit,
    onNone: (() -> Unit)? = null,
    title: String = stringResource(R.string.time_dialog_title),
) {
    val state = rememberTimePickerState(initialHour = initial.hour, initialMinute = initial.minute, is24Hour = true)
    val screen = LocalConfiguration.current
    FamWindow(
        title,
        onDismiss,
        buttons = {
            FamButton(stringResource(R.string.action_choose), { onPick(LocalTime.of(state.hour, state.minute)) }, Modifier.fillMaxWidth())
            onNone?.let { FamButton(stringResource(R.string.event_no_time), it, Modifier.fillMaxWidth(), kind = FamButtonKind.Secondary) }
            FamTextButton(stringResource(R.string.action_cancel), onDismiss, Modifier.fillMaxWidth())
        },
        content = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val colors = TimePickerDefaults.colors(
                    clockDialColor = Fam.Sand,
                    timeSelectorSelectedContainerColor = Fam.Ink,
                    timeSelectorSelectedContentColor = Fam.Surface,
                    timeSelectorUnselectedContainerColor = Fam.Sand,
                    timeSelectorUnselectedContentColor = Fam.Ink,
                )
                val tight = screen.screenWidthDp < DIAL_MIN_WIDTH || screen.screenHeightDp < DIAL_MIN_HEIGHT || isVeryLargeText()
                if (tight) TimeInput(state, colors = colors) else TimePicker(state, colors = colors)
            }
        },
    )
}

private const val DIAL_MIN_WIDTH = 350
private const val DIAL_MIN_HEIGHT = 640

/**
 * The common window: cream, corners of 24 dp, the title in the font of the buttons, then the
 * [buttons] one under the other. When it is taller than the screen, the title and the [content]
 * scroll and the buttons stay in sight.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FamWindow(
    title: String,
    onDismissRequest: () -> Unit,
    properties: DialogProperties = DialogProperties(),
    buttons: @Composable ColumnScope.() -> Unit,
    content: (@Composable ColumnScope.() -> Unit)?,
) {
    BasicAlertDialog(onDismissRequest = onDismissRequest, properties = properties) {
        GlassInk {
            Surface(color = Fam.Cream, contentColor = Fam.Ink, shape = FamRadius.LargeShape, shadowElevation = 6.dp) {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 20.dp)) {
                    // A finite height for what a caller puts here (a lazy list), inside a scroll.
                    val tallest = LocalConfiguration.current.screenHeightDp.dp
                    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            title,
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = MaterialTheme.typography.labelLarge.fontFamily, fontSize = FamSize.Heading),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.semantics { heading() },
                        )
                        if (content != null) {
                            ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                                Column(Modifier.fillMaxWidth().heightIn(max = tallest), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
                            }
                        }
                    }
                    Column(Modifier.fillMaxWidth().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = buttons)
                }
            }
        }
    }
}

/**
 * A button of a window, 56 dp high (AUDIT-2): for the windows of Android that keep their own layout
 * (a day to choose, a recorder). [danger]: red, for a deletion.
 */
@Composable
fun FamDialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    enabled: Boolean = true,
) {
    FamTextButton(text, onClick, modifier, enabled = enabled, danger = danger)
}
