package fr.familia.app.feature.auth

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.theme.FamSize

/**
 * Récit 148: said once, at the first opening, that the photos of the others now go in the gallery
 * by themselves (on by default); « Éteindre » turns it off at once.
 */
@Composable
fun GalleryCopyIntroDialog(onOk: () -> Unit, onTurnOff: () -> Unit) {
    AlertDialog(
        onDismissRequest = onOk,
        title = { Text(stringResource(R.string.gallery_copy_intro_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.gallery_copy_intro_text), fontSize = FamSize.Body)
                // Audit métier: the photos are of the family, often children; they stay in it.
                Text(stringResource(R.string.gallery_copy_keep_private), fontSize = FamSize.Body, fontWeight = FontWeight.Bold)
            }
        },
        confirmButton = {
            TextButton(onClick = onOk, modifier = Modifier.heightIn(min = 56.dp)) {
                Text(stringResource(R.string.gallery_copy_intro_ok), fontSize = FamSize.Body)
            }
        },
        dismissButton = {
            TextButton(onClick = onTurnOff, modifier = Modifier.heightIn(min = 56.dp)) {
                Text(stringResource(R.string.gallery_copy_intro_off), fontSize = FamSize.Body)
            }
        },
    )
}
