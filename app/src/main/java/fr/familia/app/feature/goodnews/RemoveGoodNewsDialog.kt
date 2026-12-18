package fr.familia.app.feature.goodnews

import fr.familia.app.core.ui.FamConfirmDialog
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import fr.familia.app.R

/** « Retirer cette Bonne nouvelle ? », asked before anything is removed. */
@Composable
fun RemoveGoodNewsDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    FamConfirmDialog(
        title = stringResource(R.string.goodnews_remove_title),
        body = stringResource(R.string.goodnews_remove_body),
        confirm = stringResource(R.string.dialog_remove_good_news),
        dismiss = stringResource(R.string.action_keep),
        danger = true,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/** « Ça n'a pas marché », after a reaction or a removal that failed. */
@Composable
fun GoodNewsActionFailedDialog(onDismiss: () -> Unit) {
    FamConfirmDialog(
        title = stringResource(R.string.goodnews_action_failed_title),
        body = stringResource(R.string.goodnews_action_failed_body),
        confirm = stringResource(R.string.action_close),
        dismiss = null,
        onConfirm = onDismiss,
        onDismiss = onDismiss,
    )
}
