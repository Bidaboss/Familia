package fr.familia.app.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import fr.familia.app.R
import fr.familia.app.core.theme.Fam

/**
 * The window that asks before an action (audit design du 17/12, AUDIT-2), the same in every module:
 * the title read as a heading by TalkBack, an optional [body], then [dismiss] (« Annuler ») and
 * [confirm], both 56 dp high. [confirm] names the action (« Supprimer la photo », « Quitter sans
 * enregistrer »), never « OK », « Oui » or « Confirmer » alone; with [danger] it is red, always for
 * a deletion. [dismiss] null: a single button (a reminder that only says « Continuer »). [content]
 * goes under the body (a field, a choice) when the window needs one. [filled]: [confirm] filled in
 * terracotta, for an action that cannot be undone and is not a deletion (« Dévoiler » a story).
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
    filled: Boolean = false,
    content: (@Composable () -> Unit)? = null,
    dirty: Boolean = false,
) {
    val guard = rememberLeaveGuard(dirty = dirty, onLeave = onDismiss, handleBack = false)
    ConfirmWindow(
        title, confirm, onConfirm, onDismiss, body, dismiss, danger, confirmEnabled, filled, content,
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
    confirmEnabled: Boolean,
    filled: Boolean,
    content: (@Composable () -> Unit)?,
    onDismissRequest: () -> Unit = onDismiss,
    properties: DialogProperties = DialogProperties(),
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        properties = properties,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(title, modifier = Modifier.semantics { heading() }) },
        text = when {
            content != null -> {
                {
                    Column {
                        if (body != null) Text(body)
                        content()
                    }
                }
            }
            body != null -> { { Text(body) } }
            else -> null
        },
        confirmButton = { FamDialogButton(confirm, onConfirm, danger = danger, enabled = confirmEnabled, strong = true, filled = filled && !danger) },
        dismissButton = dismiss?.let { { FamDialogButton(it, onDismiss) } },
    )
}

/**
 * A button of a window, 56 dp high (AUDIT-2): for the windows that keep their own layout (a date or
 * an hour to choose, several choices) and for [FamConfirmDialog]. [danger]: red, for a deletion.
 */
@Composable
fun FamDialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    enabled: Boolean = true,
    strong: Boolean = false,
    /** Filled in terracotta, white words (see [FamConfirmDialog]). */
    filled: Boolean = false,
) {
    if (filled) {
        Button(
            onClick = onClick,
            enabled = enabled,
            colors = ButtonDefaults.buttonColors(containerColor = Fam.Accent, contentColor = Color.White, disabledContainerColor = Fam.Sand, disabledContentColor = Fam.InkSoft),
            modifier = modifier.heightIn(min = 56.dp),
        ) {
            Text(text, fontWeight = FontWeight.Bold)
        }
        return
    }
    TextButton(
        onClick = onClick,
        enabled = enabled,
        colors = if (danger) ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error) else ButtonDefaults.textButtonColors(),
        modifier = modifier.heightIn(min = 56.dp),
    ) {
        Text(text, fontWeight = if (strong) FontWeight.Bold else null)
    }
}
