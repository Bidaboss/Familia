package fr.familia.app.core.ui.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import fr.familia.app.core.ui.isVeryLargeText
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamButton
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * A second action of a page or a tile (plan de refonte du 21/11, §7): a 56 dp button with a contour,
 * on the card color of the theme, beside the filled button of [StickyActionBar]. « Supprimer » is [FormDeleteButton].
 */
@Composable
fun FormOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    FamButton(text, onClick, modifier.fillMaxWidth(), kind = FamButtonKind.Secondary, enabled = enabled, icon = icon)
}

/**
 * The heading of a [FormTile] on its own: [icon] in its pale square, then [title]. For a section
 * that draws its own tile (the sections of an event page in EventSectionTile).
 */
@Composable
fun FormTileHeading(icon: ImageVector, title: String, modifier: Modifier = Modifier, accent: Color = MaterialTheme.colorScheme.primary) {
    val picture = @Composable {
        Box(
            Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
        }
    }
    val words = @Composable { place: Modifier ->
        Text(
            title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            modifier = place.semantics { heading() },
        )
    }
    if (isVeryLargeText()) {
        // The picture above, so the title keeps the whole width: no « ? » alone on its line (REG-105).
        Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            picture()
            words(Modifier)
        }
    } else {
        Row(modifier, verticalAlignment = Alignment.CenterVertically) {
            picture()
            words(Modifier.padding(start = 12.dp))
        }
    }
}
