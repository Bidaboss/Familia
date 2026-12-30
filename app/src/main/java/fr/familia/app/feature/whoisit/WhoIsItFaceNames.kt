package fr.familia.app.feature.whoisit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.model.WhoIsItName
import fr.familia.app.core.model.WhoIsItPeople
import fr.familia.app.core.model.WhoIsItPost
import fr.familia.app.core.model.whoIsItTyped
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.KinAvatar
import fr.familia.app.core.ui.FormSubmitButton
import fr.familia.app.core.ui.form.FormDeleteButton
import fr.familia.app.core.ui.form.FormHint
import fr.familia.app.core.ui.form.FormOutlineButton

/*
 * Naming the faces of « Qui est-ce ? » (maquette qui-est-ce-tags-FIGE-v2, écrans 1 à 3): the list
 * under the photo, one row per number, and the sheet where one picks or writes a name.
 */

/** One face per row: its number, then [text]. With [onClick] the row opens the names. */
@Composable
fun FaceRow(number: Int, filled: Boolean, text: String, onClick: (() -> Unit)? = null, note: String? = null) {
    if (number > 1) HorizontalDivider(color = GlassColors.Line)
    val spoken = stringResource(R.string.who_is_it_face_named, number, listOfNotNull(text, note).joinToString(", "))
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = stringResource(R.string.who_is_it_face_choose), onClick = onClick) else Modifier)
            .semantics(mergeDescendants = true) { contentDescription = spoken },
    ) {
        FaceNumber(number, filled)
        Column(Modifier.weight(1f).padding(vertical = 6.dp).clearAndSetSemantics {}) {
            Text(text, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Body)
            if (note != null) Text(note, color = GlassColors.Soft, fontSize = FamSize.Note)
        }
        if (onClick != null) Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = GlassColors.Soft)
    }
}

/** The sheet of one face. [onRemove]: its author, before publishing. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FaceNameSheet(
    number: Int,
    current: WhoIsItName?,
    people: List<WhoIsItPeople>,
    unknown: String,
    onName: (WhoIsItName) -> Unit,
    onClose: () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    ModalBottomSheet(
        onDismissRequest = onClose,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GlassColors.Cream,
        contentColor = GlassColors.Brown,
    ) {
        GlassInk {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) { FaceNameContent(number, current, people, unknown, onName, onClose, onRemove) }
        }
    }
}

/** A name to write (80 characters, on as many lines as it takes), then the family by household and the tree. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColumnScope.FaceNameContent(
    number: Int,
    current: WhoIsItName?,
    people: List<WhoIsItPeople>,
    unknown: String,
    onName: (WhoIsItName) -> Unit,
    onClose: () -> Unit,
    onRemove: (() -> Unit)?,
) {
    var text by rememberSaveable(number) { mutableStateOf(current?.takeIf { it.personId == null }?.name.orEmpty()) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        FaceNumber(number, filled = true)
        Text(stringResource(R.string.feature_who_is_it), fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Figure, modifier = Modifier.semantics { heading() })
    }
    OutlinedTextField(
        value = text,
        onValueChange = { text = it.take(WhoIsItPost.MAX_WHO) },
        label = { Text(stringResource(R.string.who_is_it_face_write)) },
        minLines = 2,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
        modifier = Modifier.fillMaxWidth(),
    )
    FormHint(stringResource(R.string.who_is_it_face_write_help, text.length, WhoIsItPost.MAX_WHO))
    val typed = whoIsItTyped(text, people)
    FormSubmitButton(stringResource(R.string.who_is_it_face_keep), onClick = { typed?.let(onName) }, enabled = typed != null)
    people.forEach { group ->
        // Those without a household have no title.
        if (group.name.isNotBlank()) Text(group.name, color = GlassColors.Soft, fontWeight = FontWeight.Bold, fontSize = FamSize.Text, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            group.people.forEach { person -> PersonPill(person, person.personId == current?.personId, { onName(person) }) }
        }
    }
    FormOutlineButton(unknown, { onName(WhoIsItName.Unknown) }, Modifier.padding(top = 8.dp))
    if (onRemove != null) FormDeleteButton(stringResource(R.string.who_is_it_face_remove), onRemove)
    FormOutlineButton(stringResource(R.string.who_is_it_face_close), onClose)
}

/** Someone of the family or the tree, with their photo. */
@Composable
private fun PersonPill(person: WhoIsItName, chosen: Boolean, onClick: () -> Unit) {
    Surface(
        shape = FamRadius.ButtonShape,
        color = if (chosen) GlassColors.Brown else Fam.Surface,
        contentColor = if (chosen) Fam.OnDark else GlassColors.Brown,
        border = BorderStroke(1.5.dp, Fam.Edge),
        modifier = Modifier.selectable(selected = chosen, role = Role.RadioButton, onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.heightIn(min = 56.dp).padding(start = 8.dp, end = 16.dp),
        ) {
            KinAvatar(person.personId.orEmpty(), person.name, size = 36.dp)
            Text(person.name, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Text)
        }
    }
}
