package fr.familia.app.core.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import fr.familia.app.core.theme.LocalClayStyle

/** The height of a picto of the bar: all the height it has (choix de l'admin 29/11, 44 dp instead of 24 sp). */
val TAB_PICTO_HEIGHT = 44.dp

/**
 * One tab of the bottom bar (spec « pictos identiques partout », 29/11): its picto on all the height
 * of the bar, in a yellow pill of 52 × 48 dp while it is on, its name below; the tabs and the round
 * « Tout Familia » keep their places. It replaces the
 * NavigationBarItem of Material, whose pill and icon (24 dp) are too small for these pictos. The whole
 * tab is one target, read « Cadeaux, onglet, sélectionné » by TalkBack.
 */
@Composable
fun RowScope.FamiliaTabItem(
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
    label: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .padding(top = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        // Every tab stays where it was (l'admin 29/11, « changer l'apparence, pas l'emplacement »): the
        // middle of the pill at 28 dp from the top of the bar, as the pill of Material, the label below.
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier
                .height(48.dp)
                .widthIn(min = 52.dp)
                .background(if (selected) LocalClayStyle.current.tabPill else Color.Transparent, RoundedCornerShape(24.dp))
                .padding(horizontal = 4.dp),
            contentAlignment = Alignment.Center,
        ) { icon() }
        label()
    }
}
