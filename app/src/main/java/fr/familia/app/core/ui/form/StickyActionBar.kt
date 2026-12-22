package fr.familia.app.core.ui.form

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fr.familia.app.core.ui.FormSubmitButton

/**
 * The main button of a form, fixed at the bottom (DESIGN-50): a [FormSubmitButton],
 * 56 dp, over the navigation bar and the keyboard. [busy] shows a wheel while it sends.
 */
@Composable
fun StickyActionBar(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    busy: Boolean = false,
    /** The sign before the words, silent. */
    leading: String? = null,
) {
    Box(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        FormSubmitButton(text, onClick = onClick, enabled = enabled, busy = busy, leading = leading)
    }
}
