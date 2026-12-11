package fr.familia.app.feature.families

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.theme.FamSize

/**
 * Plusieurs familles (récit 145): « ● Famille 2 », in its color, on a card of a member of several
 * families. Never shown to a member of one family.
 */
@Composable
fun FamilyMark(tag: FamilyTag, modifier: Modifier = Modifier) {
    val color = familyColor(tag.colorIndex)
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(9.dp).background(color, CircleShape))
        Text(tag.name, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, color = color)
    }
}
