package fr.familia.app.core.navigation

import fr.familia.app.core.theme.Fam
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.wrapContentWidth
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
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
    val names = tabs.map { stringResource(it.labelFor(member)) }
    CompactNavigationBar { width ->
        // Each tab has a fifth of the width, the round the one in the middle.
        val shown = tabNames(names, width / (tabs.size + 1))
        // Once no name fits, the pictos take the middle of the bar: the room kept for the names pushed
        // them over its top, where they were cut (DEV-1, 22/12).
        val pictosAlone = shown.whole.isEmpty()
        tabs.forEachIndexed { index, destination ->
            val name = names[index]
            // « Tout Familia » takes the center: 2 tabs on each side (DESIGN-55, variante A).
            if (index == tabs.size / 2) Box(Modifier.weight(1f))
            NavigationBarItem(
                selected = selected(destination),
                onClick = { onTab(destination) },
                // R1 bis: the tab on shows in a yellow pill, its icon dark on it.
                colors = NavigationBarItemDefaults.colors(indicatorColor = LocalClayStyle.current.tabPill, selectedIconColor = Fam.TabInk),
                // The label below already names the tab: the picto is decorative. Without it, TalkBack reads the tab.
                modifier = if (pictosAlone) Modifier.semantics { contentDescription = name } else Modifier,
                icon = { TabPicto(destination) },
                label = if (pictosAlone) null else ({ BarName(name, shown.style, visible = name in shown.whole) }),
            )
        }
    }
}

/** The names of the bar: their one [style], and those that are [whole] with it. */
private class TabNames(val style: TextStyle, val whole: Set<String>)

/**
 * One size for all the names, bigger with the text setting of the phone as long as every name keeps a
 * gap with its neighbour and its line stays under the picto, and never under [tabNameFloor]. At that
 * size a name may take the whole [width] of its tab; a longer one is not shown.
 */
@Composable
private fun tabNames(names: List<String>, width: Dp): TabNames {
    val base = MaterialTheme.typography.labelMedium
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    return remember(names, width, base, density, measurer) {
        with(density) {
            val wanted = base.fontSize.toDp()
            val line = base.lineHeight.toDp() / wanted
            val floor = tabNameFloor(base)
            val room = (width - TAB_NAME_GAP).roundToPx()
            fun at(size: Dp) = base.copy(fontSize = size.toSp(), lineHeight = (size * line).toSp())
            fun measure(name: String, size: Dp) = measurer.measure(name, at(size), softWrap = false, maxLines = 1).size
            fun fits(size: Dp) = names.all { name ->
                measure(name, size).let { it.width <= room && it.height <= TAB_NAME_ROOM.roundToPx() }
            }
            var size = wanted
            while (size > floor && !fits(size)) size = maxOf(size - 0.5.dp, floor)
            TabNames(at(size), names.filterTo(mutableSetOf()) { measure(it, size).width <= width.roundToPx() })
        }
    }
}

/**
 * A name under its picto, already sized by [tabNames]. It may go over the 4 dp that Material keeps on each
 * side. Not [visible], it keeps its room, so the pictos stay in line, and TalkBack still says it.
 */
@Composable
private fun BarName(text: String, style: TextStyle, visible: Boolean) {
    Text(
        text = text,
        style = style,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.wrapContentWidth(unbounded = true).alpha(if (visible) 1f else 0f),
    )
}

/**
 * The smallest size of a tab name: the one it has at the normal text setting, 14 dp (FamSize.Note, the
 * smallest text of the app). In sp, this floor grew with the setting and the names were hidden as soon
 * as the text was big (retour d'essai, 26/12).
 */
private fun Density.tabNameFloor(base: TextStyle): Dp = minOf(MIN_TAB_NAME, base.fontSize.toDp())

/**
 * A tab name of the rail of a tablet, always on one line and always whole: with a large font setting or a
 * wide theme font, « Planning » used to break into « Plannin / g » and « Cadeaux » ended in « Cadea… ».
 * The text shrinks a little until it fits, never under [tabNameFloor] (AUDIT-25, TRA-02); past that, the
 * tab keeps its picto alone and TalkBack still says the whole name (audit design 19/12, AUDIT-1).
 */
@Composable
internal fun TabLabel(text: String) {
    val style = MaterialTheme.typography.labelMedium
    val density = LocalDensity.current
    val floor = with(density) { tabNameFloor(style).toSp() }
    var size by remember(text, style, density) { mutableStateOf(style.fontSize) }
    var hidden by remember(text, style, density) { mutableStateOf(false) }
    Text(
        text = text,
        style = style.copy(fontSize = size),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        modifier = if (hidden) Modifier.alpha(0f) else Modifier,
        onTextLayout = { layout ->
            if (layout.hasVisualOverflow) {
                if (size.value > floor.value) {
                    size = maxOf(size.value * 0.9f, floor.value).sp
                } else {
                    hidden = true
                }
            }
        },
    )
}

private val MIN_TAB_NAME = 14.dp

/** Between two names, when the text is bigger than at the normal setting. */
private val TAB_NAME_GAP = 8.dp

/** What the bar of 64 dp leaves for the line of a name under its picto; more would push the picto over the top. */
private val TAB_NAME_ROOM = 24.dp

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
private fun CompactNavigationBar(content: @Composable RowScope.(width: Dp) -> Unit) {
    val density = LocalDensity.current
    val buttons = with(density) { WindowInsets.tappableElement.getBottom(density).toDp() }
    Surface(color = NavigationBarDefaults.containerColor, tonalElevation = NavigationBarDefaults.Elevation) {
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
                .padding(bottom = maxOf(buttons, 8.dp)),
        ) {
            val width = maxWidth
            Row(
                modifier = Modifier.fillMaxWidth().height(64.dp).selectableGroup(),
                // No gap between the tabs: each takes a fifth of the width, so « Cadeaux » keeps its whole
                // word at 14 sp on 360 dp (audit design 19/12, AUDIT-1); the 64 dp pills stay apart.
                verticalAlignment = Alignment.CenterVertically,
            ) { content(width) }
        }
    }
}
