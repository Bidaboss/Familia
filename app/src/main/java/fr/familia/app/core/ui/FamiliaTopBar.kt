package fr.familia.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import fr.familia.app.core.theme.LocalClayColors

/** The most a title of a bar grows with the font size: 24 sp × 1,5, so that a long word stays whole on 360 dp (AUDIT-25, TRA-01). */
const val TOP_BAR_TITLE_MAX_SCALE = 1.5f

/** The lines of a title of a bar: 2, and 3 in large text, where it has the whole width. */
@Composable
fun topBarTitleMaxLines(): Int = if (isLargeText()) 3 else 2

/**
 * The top bar of every screen (récit 83, DESIGN-57), drawn like the bar of the redone forms: no
 * band of color (the screen's own background shows through), the round « Retour », the title in
 * the title font of the theme, on 2 lines at most, and the [actions] (the « ? », « Modifier »…) on
 * a white round at the end. [scrolled] draws a thin line under it once the content passes below.
 * [containerColor] only for a page whose colored band starts under the bar (a member's page, the
 * sky of the illustrated trip), with its [contentColor] for the title.
 *
 * In large text ([isLargeText]) the title goes on its own line under « Retour » and the actions, on
 * the whole width and on 3 lines at most, breaking between words ([LineBreak.Heading]); it grows
 * up to × [TOP_BAR_TITLE_MAX_SCALE] only. « Administratio / n » was cut at 200 % (AUDIT-25, TRA-01).
 */
@Composable
fun FamiliaTopBar(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    scrolled: Boolean = false,
    containerColor: Color = Color.Transparent,
    contentColor: Color = Color.Unspecified,
    /** The title under the bar whatever the size of the text, when the actions leave it no room on a narrow phone. */
    titleBelow: Boolean = false,
) {
    val card = LocalClayColors.current.card
    val content = if (contentColor == Color.Unspecified) LocalContentColor.current else contentColor
    val large = isLargeText() || titleBelow
    val titleBox: @Composable (Modifier) -> Unit = { boxModifier ->
        Box(boxModifier.semantics(mergeDescendants = true) { heading() }) {
            CompositionLocalProvider(LocalContentColor provides content, LocalDensity provides cappedTitleDensity()) {
                ProvideTextStyle(topBarTitleStyle()) { title() }
            }
        }
    }
    Column(modifier.fillMaxWidth().background(containerColor).statusBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (navigationIcon != null) {
                Surface(shape = CircleShape, color = card, shadowElevation = 2.dp) { navigationIcon() }
            } else {
                Box(Modifier.padding(start = 8.dp))
            }
            if (large) Spacer(Modifier.weight(1f)) else titleBox(Modifier.weight(1f))
            Surface(shape = CircleShape, color = card, shadowElevation = 2.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, content = actions)
            }
        }
        if (large) titleBox(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp))
        if (scrolled) HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

/** The title font of the theme, breaking between words, never in the middle of one. */
@Composable
private fun topBarTitleStyle(): TextStyle =
    MaterialTheme.typography.headlineSmall.copy(
        fontWeight = FontWeight.SemiBold,
        lineBreak = LineBreak.Heading,
        hyphens = Hyphens.Auto,
    )

/** The density of the phone with its font scale held at [TOP_BAR_TITLE_MAX_SCALE], for the title only. */
@Composable
private fun cappedTitleDensity(): Density {
    val density = LocalDensity.current
    return if (density.fontScale <= TOP_BAR_TITLE_MAX_SCALE) density else Density(density.density, TOP_BAR_TITLE_MAX_SCALE)
}

/** The usual case: a [title] on 2 lines at most (3 in large text), and « Retour » when [onBack] is given. */
@Composable
fun FamiliaTopBar(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    scrolled: Boolean = false,
    actions: @Composable RowScope.() -> Unit = {},
) {
    FamiliaTopBar(
        title = { Text(title, maxLines = topBarTitleMaxLines(), overflow = TextOverflow.Ellipsis) },
        modifier = modifier,
        navigationIcon = onBack?.let { back -> { BackButton(onClick = back) } },
        actions = actions,
        scrolled = scrolled,
    )
}

/**
 * « Modifier » in a bar: the word up to 130 % of text, then a pencil of 56 dp that says [label] to
 * TalkBack, so that the title keeps its room (AUDIT-25, TRA-01, FAM-03). [word] draws the word.
 */
@Composable
fun TopBarEditAction(label: String, onClick: () -> Unit, word: @Composable () -> Unit) {
    if (isLargeText()) {
        IconButton(onClick = onClick, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Outlined.Edit, contentDescription = label)
        }
    } else {
        word()
    }
}
