package fr.familia.app.core.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp

/**
 * The card of the glass pages (Administration v2, 01/12): the cream glass of [GlassPage] in place of
 * a [ClayCard], with the brown ink of [GlassInk]. Clickable as a whole when [onClick] is set.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxWidth()
            .creamGlass()
            .then(if (onClick != null) Modifier.clip(RoundedCornerShape(24.dp)).clickable(onClickLabel = onClickLabel, onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        GlassInk { Column(verticalArrangement = Arrangement.spacedBy(6.dp), content = content) }
    }
}

/** [EmptyState] on a glass card, so it reads on the photo of the theme. */
@Composable
fun GlassEmptyState(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    Box(modifier.fillMaxSize().padding(horizontal = ClaySpacing.screen, vertical = 24.dp), contentAlignment = Alignment.Center) {
        // EmptyState fills its height: the card takes only what its lines need.
        Box(Modifier.fillMaxWidth().height(IntrinsicSize.Min).creamGlass()) {
            GlassInk { EmptyState(icon, title, body, action = action) }
        }
    }
}
