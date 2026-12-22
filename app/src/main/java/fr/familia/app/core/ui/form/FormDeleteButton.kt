package fr.familia.app.core.ui.form

import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamButton
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * « Supprimer » at the very bottom of a form being edited (refonte globale, recette 7): the
 * red [FamButton]. The confirmation stays with the
 * screen that calls it.
 */
@Composable
fun FormDeleteButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    FamButton(text, onClick, modifier.fillMaxWidth().padding(top = 16.dp), kind = FamButtonKind.Danger, enabled = enabled, icon = Icons.Outlined.Delete)
}
