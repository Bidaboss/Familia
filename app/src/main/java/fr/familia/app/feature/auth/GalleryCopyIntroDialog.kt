package fr.familia.app.feature.auth

import fr.familia.app.core.ui.FamDialogAction
import fr.familia.app.core.ui.FamConfirmDialog
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import fr.familia.app.R

/**
 * Récit 148: said once, at the first opening, that the photos of the others now go in the gallery
 * by themselves (on by default); « Éteindre » turns it off at once.
 */
@Composable
fun GalleryCopyIntroDialog(onOk: () -> Unit, onTurnOff: () -> Unit) {
    FamConfirmDialog(
        title = stringResource(R.string.gallery_copy_intro_title),
        body = stringResource(R.string.gallery_copy_intro_text),
        confirm = stringResource(R.string.gallery_copy_intro_ok),
        onConfirm = onOk,
        onDismiss = onOk,
        other = FamDialogAction(stringResource(R.string.gallery_copy_intro_off), onTurnOff),
        dismiss = null,
        content = {
            // Audit métier: the photos are of the family, often children; they stay in it.
            Text(stringResource(R.string.gallery_copy_keep_private), fontWeight = FontWeight.Bold)
        },
    )
}
