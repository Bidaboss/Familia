package fr.familia.app.core.ui.form

import androidx.compose.ui.graphics.Color
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.FormSubmitButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * The main button of a form, fixed at the bottom (DESIGN-50): a [FormSubmitButton], style D
 * « verre crème », 56 dp, over the navigation bar and the keyboard. [busy] shows a wheel while it sends.
 */
@Composable
fun StickyActionBar(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    /** The edge of the button (see [FormSubmitButton]). */
    edge: Color = FamiliaFabDefaults.Edge,
    ink: Color = FamiliaFabDefaults.Content,
) {
    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        FormSubmitButton(text, onClick = onClick, enabled = enabled, busy = busy, edge = edge, ink = ink)
    }
}
