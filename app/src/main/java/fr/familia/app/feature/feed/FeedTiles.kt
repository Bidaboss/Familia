package fr.familia.app.feature.feed

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.model.Member
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.theme.FamGazette
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamTiles
import fr.familia.app.core.ui.MemberAvatar

/* The wishes of the gazette, a « ticket » v2 (spec-tuiles-gazette-v2, 04/12). */

/** How many photos the last of the 4 of a mosaic adds: « +19 » for 23, nothing up to 4. */
internal fun photoTileMore(count: Int): Int = (count - 4).coerceAtLeast(0)

/** Up to 2 wishes, all of them; past that, the first 2 and « + n autres envies ». */
internal const val WISHES_SHOWN = 2

/** The wishes a ticket shows, folded or not. */
internal fun wishesShown(titles: List<String>, open: Boolean): List<String> =
    if (open || titles.size <= WISHES_SHOWN) titles else titles.take(WISHES_SHOWN)

/**
 * The wishes as a « ticket » v2 (spec-tuiles-gazette-v2 §5): the terracotta band, one wish per line
 * with a gold dot, cut by « … », and over 2 a discreet link « + n autres envies » that unfolds them in
 * place. A touch elsewhere opens [onOpen].
 */
@Composable
internal fun FeedWishesTicket(
    key: String,
    titles: List<String>,
    member: Member?,
    name: String,
    subtitle: String,
    onOpen: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable(key) { mutableStateOf(false) }
    GazetteMemberTicket(member = member, name = name, subtitle = subtitle, emoji = "🎁", onOpen = onOpen, modifier = modifier) {
        wishesShown(titles, open).forEachIndexed { index, wish -> WishLine(wish, first = index == 0) }
        if (titles.size > WISHES_SHOWN) {
            WishesToggle(more = titles.size - WISHES_SHOWN, open = open) { open = !open }
        }
    }
}

/** One wish: a gold dot and its name on one line, a thin line over it except on the first. */
@Composable
private fun WishLine(wish: String, first: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .then(if (first) Modifier else Modifier.topLine(LocalGazettePalette.current.thinRule)),
    ) {
        Box(Modifier.size(9.dp).clip(CircleShape).background(FamGazette.Bullet))
        Box(Modifier.size(10.dp))
        Text(wish, color = LocalGazettePalette.current.text, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

private fun Modifier.topLine(color: Color, width: Dp = 1.dp): Modifier = drawBehind {
    drawLine(color, Offset(0f, 0f), Offset(size.width, 0f), width.toPx())
}

/** « + 4 autres envies ˅ », then « Voir moins ˄ »: small, brown, underlined, no frame, 56 dp of touch. */
@Composable
private fun WishesToggle(more: Int, open: Boolean, onToggle: () -> Unit) {
    val label = if (open) stringResource(R.string.feed_wishes_less) else pluralStringResource(R.plurals.feed_wishes_more, more, more)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onToggle)
            .padding(start = 19.dp, end = 12.dp)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
            },
    ) {
        Text(label, color = LocalGazettePalette.current.link, fontSize = 14.sp, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)
        Text(if (open) " ˄" else " ˅", color = LocalGazettePalette.current.link, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}
