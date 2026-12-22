package fr.familia.app.core.ui.form

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.isLargeText
import fr.familia.app.core.ui.isVeryLargeText
import java.util.Locale

/**
 * One question of a form (DESIGN-50, habillage v2 du 30/11 : maquette formulaire-evenement-v2),
 * shared by every form: a tile of cream glass ([creamGlass], [FamRadius.Large] corners, AUDIT-12), [icon] in a small
 * lilac round and [title] in small capitals, then the [content] in the brown ink of the glass
 * ([GlassInk]: white fields, brown chosen pills), even in a dark theme.
 */
@Composable
fun FormTile(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    /** Kept for the callers: the tiles no longer have a colored edge (habillage v2). */
    @Suppress("UNUSED_PARAMETER") accent: Color = GlassColors.Lilac,
    /** The small round of the icon and the icon: lilac, like the maquette. */
    iconBackground: Color = GlassColors.LilacPale,
    iconTint: Color = GlassColors.Lilac,
    /** At the end of the title row (a pencil, a pill); the title then takes the room left. */
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .creamGlass(FamRadius.Large)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        GlassInk {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // A drawing only: it leaves its width to the title in very large text (REG-105).
                    if (!isVeryLargeText()) {
                        Box(
                            Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(iconBackground),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
                        }
                    }
                    val large = isLargeText()
                    Text(
                        if (large) title else title.uppercase(Locale.FRANCE),
                        color = GlassColors.Soft,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = FamSize.Text,
                        letterSpacing = if (large) 0.sp else 0.6.sp,
                        modifier = Modifier
                            .padding(start = if (isVeryLargeText()) 0.dp else 12.dp)
                            .then(if (trailing != null) Modifier.weight(1f) else Modifier)
                            .semantics { heading() },
                    )
                    trailing?.invoke(this)
                }
                content()
            }
        }
    }
}

/** How much a small icon grows beside its words: with the text, up to 1.5 times (PLA-119). */
@Composable
internal fun iconScale(): Float = LocalDensity.current.fontScale.coerceIn(1f, 1.5f)

/** A small label above a field of a tile (« Le titre », « Adresse »…). */
@Composable
fun FormLabel(text: String, modifier: Modifier = Modifier) {
    Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = modifier)
}

/** The help or the error under a field: the error wins, in the error color. */
@Composable
fun FormHint(text: String, modifier: Modifier = Modifier, isError: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}
