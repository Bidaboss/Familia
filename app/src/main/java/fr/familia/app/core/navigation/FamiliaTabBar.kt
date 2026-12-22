package fr.familia.app.core.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.core.model.Member
import fr.familia.app.core.theme.LocalClayStyle
import fr.familia.app.core.ui.FamiliaPicto
import fr.familia.app.core.ui.ModuleEmoji
import fr.familia.app.core.ui.Picto
import fr.familia.app.core.ui.widthFor

/**
 * The bottom bar: two tabs on each side of the round « Tout Familia », which the caller lays over the
 * empty place in the middle. Out of [FamiliaApp] so the captures show the real bar (ACC-119).
 */
@Composable
internal fun FamiliaTabBar(
    tabs: List<TopLevelDestination>,
    member: Member,
    selected: (TopLevelDestination) -> Boolean,
    onTab: (TopLevelDestination) -> Unit,
) {
    // The names that do not fit. Once none does, the pictos take the middle of the bar: the room kept
    // for the names pushed them over its top, where they were cut (DEV-1, 22/12).
    val names = MaterialTheme.typography.labelMedium
    var unfit by remember(tabs, names, LocalDensity.current) { mutableStateOf(emptySet<TopLevelDestination>()) }
    val pictosAlone = unfit.containsAll(tabs)
    CompactNavigationBar {
        tabs.forEachIndexed { index, destination ->
            val name = stringResource(destination.labelFor(member))
            // « Tout Familia » takes the center: 2 tabs on each side (DESIGN-55, variante A).
            if (index == tabs.size / 2) Box(Modifier.weight(1f))
            NavigationBarItem(
                selected = selected(destination),
                onClick = { onTab(destination) },
                // R1 bis: the tab on shows in a yellow pill, its icon dark on it.
                colors = NavigationBarItemDefaults.colors(indicatorColor = LocalClayStyle.current.tabPill, selectedIconColor = Color(0xFF1B1B1B)),
                // The label below already names the tab: the picto is decorative. Without it, TalkBack reads the tab.
                modifier = if (pictosAlone) Modifier.semantics { contentDescription = name } else Modifier,
                icon = { TabPicto(destination) },
                label = if (pictosAlone) null else ({ TabLabel(name, onHidden = { unfit = unfit + destination }) }),
            )
        }
    }
}

/**
 * A tab name always on one line and always whole: with a large font setting, a wide theme font or a
 * narrow phone, « Planning » used to break into « Plannin / g » and « Cadeaux » ended in « Cadea… ».
 * The text shrinks a little until it fits, never under 14 sp (AUDIT-25, TRA-02); past that, the tab
 * keeps its picto alone and TalkBack still says the whole name (audit design 19/12, AUDIT-1); [onHidden]
 * tells the bar.
 */
@Composable
internal fun TabLabel(text: String, onHidden: () -> Unit = {}) {
    val base = MaterialTheme.typography.labelMedium
    var size by remember(text, base) { mutableStateOf(base.fontSize) }
    var hidden by remember(text, base) { mutableStateOf(false) }
    Text(
        text = text,
        style = base.copy(fontSize = size),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        modifier = if (hidden) Modifier.alpha(0f) else Modifier,
        onTextLayout = { layout ->
            if (layout.hasVisualOverflow) {
                if (size.value > MIN_TAB_LABEL_SP) {
                    size = maxOf(size.value * 0.9f, MIN_TAB_LABEL_SP).sp
                } else if (!hidden) {
                    hidden = true
                    onHidden()
                }
            }
        },
    )
}

/** The smallest text of the app (FamSize.Note), also on the bottom bar. */
private const val MIN_TAB_LABEL_SP = 14f

/** The picto of a tab in the rail of a tablet (récit 120): an emoji in color, 24 sp, or the double one of Cadeaux and Voyages. */
@Composable
internal fun TabEmoji(destination: TopLevelDestination) {
    ModuleEmoji(destination.emoji, size = if (destination.double) 20.sp else 24.sp, double = destination.double)
}

/**
 * The picto of a tab of the bottom bar: an image of the app, the same on every phone, a little bigger
 * than the emoji was (TAB_PICTO_HEIGHT, rectificatif de l'admin 29/11). It still takes the place of an
 * icon of 24 dp, so the pill, the label and the round « Tout Familia » stay exactly where they were.
 */
@Composable
private fun TabPicto(destination: TopLevelDestination) {
    val picto = Picto.of(destination.emoji) ?: return TabEmoji(destination)
    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
        FamiliaPicto(
            picto,
            TAB_PICTO_HEIGHT,
            Modifier.requiredSize(picto.widthFor(TAB_PICTO_HEIGHT, destination.double), TAB_PICTO_HEIGHT).testTag(TAB_PICTO_TAG),
            double = destination.double,
        )
    }
}

private val TAB_PICTO_HEIGHT = 32.dp

/** For the test that no picto is cut. */
internal const val TAB_PICTO_TAG = "tab_picto"

/**
 * The bottom bar of Material, shorter (retouche de l'admin 29/11, « moins d'espace blanc sous les
 * pictos »): 64 dp instead of 80, the labels right under the pictos, and under them only 8 dp when the
 * phone is swiped (gesture navigation lets the app be touched there). With the 3 buttons of Android,
 * the bar stays above them ([WindowInsets.tappableElement]).
 */
@Composable
private fun CompactNavigationBar(content: @Composable RowScope.() -> Unit) {
    val density = LocalDensity.current
    val buttons = with(density) { WindowInsets.tappableElement.getBottom(density).toDp() }
    Surface(color = NavigationBarDefaults.containerColor, tonalElevation = NavigationBarDefaults.Elevation) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
                .padding(bottom = maxOf(buttons, 8.dp))
                .height(64.dp)
                .selectableGroup(),
            // No gap between the tabs: each takes a fifth of the width, so « Cadeaux » keeps its whole
            // word at 14 sp on 360 dp (audit design 19/12, AUDIT-1); the 64 dp pills stay apart.
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}
