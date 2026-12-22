package fr.familia.app.core.ui

import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.Fam
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fr.familia.app.core.theme.FamSize

/**
 * [GlassButton] with an icon before its text (« ↻ Revoir la présentation », « 💡 Une idée ? »): white
 * with a light edge, brown ink, 56 dp high. Habillage « photo + verre » (brief du 01/12, lot 4).
 */
@Composable
fun GlassIconButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = FamRadius.ButtonShape,
        border = BorderStroke(1.5.dp, GlassColors.Line),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Fam.Surface,
            contentColor = GlassColors.Brown,
            disabledContainerColor = Fam.Surface,
            disabledContentColor = GlassColors.Soft,
        ),
        modifier = modifier.heightIn(min = 56.dp),
    ) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(text, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Body, textAlign = TextAlign.Center)
    }
}
