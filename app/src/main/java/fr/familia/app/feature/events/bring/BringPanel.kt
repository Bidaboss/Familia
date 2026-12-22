package fr.familia.app.feature.events.bring

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.ui.FamDialogButton
import fr.familia.app.core.model.BringItem
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.RsvpStatus
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.core.ui.form.RsvpChoices
import fr.familia.app.core.ui.form.oneLineField
import fr.familia.app.core.ui.form.onOneLine
import fr.familia.app.core.ui.form.oneLineFieldMaxLines
import fr.familia.app.core.ui.isLargeText
import kotlinx.coroutines.delay

/*
 * « À apporter » (récit 155, maquette a-apporter-v1 validée par l'admin le 17/12, DESIGN-1): the
 * same lines in the card of the gazette and in the event. Free lines first (orange dot, « Je
 * l'apporte »), then the taken ones (face, name, « Je ne l’apporte plus » on mine, « Moi aussi » on a line
 * « plusieurs possibles »), « ＋ Je rajoute… » at the bottom. One touch is enough; the line I just
 * took says so for 5 s with « Annuler ».
 */

/** What a touch does; every write goes through these. [answer] null: no « Je viens » here (the event has its own). */
class BringActions(
    val take: (itemId: String, forId: String) -> Unit,
    val release: (itemId: String) -> Unit,
    val join: (itemId: String, forId: String) -> Unit,
    val leave: (itemId: String, forId: String) -> Unit,
    val add: (label: String, take: Boolean, many: Boolean) -> Boolean,
    val answer: ((RsvpStatus) -> Unit)? = null,
    /** « Non concerné » (19/12), or taken back with false; null: not offered. */
    val setOut: ((Boolean) -> Unit)? = null,
)

/** « 3 sur 7 pris » and its terracotta bar, 10 high. */
@Composable
fun BringProgress(taken: Int, total: Int, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .weight(1f)
                .height(10.dp)
                .clip(FamRadius.Circle)
                .background(Fam.Line)
                .clearAndSetSemantics { },
        ) {
            val fraction = if (total == 0) 0f else taken.toFloat() / total
            Box(Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).fillMaxHeight().background(if (taken == total && total > 0) Fam.BandGreen else Fam.BandTerracotta))
        }
        Spacer(Modifier.width(10.dp))
        Text(pluralStringResource(R.plurals.bring_count, taken, taken, total), color = Fam.Ink, fontSize = FamSize.Text, fontWeight = FontWeight.Black)
    }
}

/**
 * The list itself. [maxLines]: the card shows that many, then « Voir les n autres › » ([onMore]).
 * [careChildren]: « Pour qui ? » before taking. [onDelete]: the event's own menu (retirer), not in the card.
 */
@Composable
fun BringPanel(
    rows: List<BringRow>,
    access: BringAccess,
    me: Member,
    members: Map<String, Member>,
    isOrganizer: Boolean,
    enabled: Boolean,
    actions: BringActions,
    modifier: Modifier = Modifier,
    careChildren: List<Member> = emptyList(),
    maxLines: Int? = null,
    onMore: (() -> Unit)? = null,
    onOpenRecipe: ((String) -> Unit)? = null,
    onDelete: ((BringRow) -> Unit)? = null,
    /** Under the field of « Je rajoute… »: « Joindre une recette » in the event. */
    addExtra: (@Composable () -> Unit)? = null,
    /** Who said « Non concerné » (19/12). */
    outIds: Set<String> = emptySet(),
) {
    var justTook by rememberSaveable { mutableStateOf<String?>(null) }
    var forWho by rememberSaveable { mutableStateOf<Pair<String, Boolean>?>(null) }
    val careIds = careChildren.map { it.id }.toSet()
    val ordered = bringOrder(rows)
    val shown = if (maxLines != null) ordered.take(maxLines) else ordered
    val took = justTook?.let { id -> rows.firstOrNull { it.item.id == id } }
    LaunchedEffect(justTook) {
        if (justTook != null) {
            delay(5_000)
            justTook = null
        }
    }
    // Taking for me, or asking for whom when I answer for children who come.
    fun take(row: BringRow, join: Boolean) {
        if (careChildren.isEmpty()) {
            if (join) actions.join(row.item.id, me.id) else actions.take(row.item.id, me.id)
            justTook = row.item.id
        } else {
            forWho = row.item.id to join
        }
    }
    Column(modifier.fillMaxWidth()) {
        if (took != null && took.isMine) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.bring_took, took.item.label), color = Fam.Success, fontSize = FamSize.Text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(
                    onClick = {
                        if (took.item.many) actions.leave(took.item.id, me.id) else actions.release(took.item.id)
                        justTook = null
                    },
                    modifier = Modifier.heightIn(min = 56.dp),
                ) { Text(stringResource(R.string.bring_undo), color = Fam.Ink, fontSize = FamSize.Text, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline) }
            }
        }
        shown.forEach { row ->
            BringLine(
                row = row,
                me = me,
                members = members,
                careIds = careIds,
                access = access,
                enabled = enabled,
                onTake = { take(row, join = false) },
                onJoin = { take(row, join = true) },
                onLeave = { actions.leave(row.item.id, me.id) },
                onRelease = { actions.release(row.item.id) },
                onOpenRecipe = onOpenRecipe,
                onDelete = onDelete,
            )
        }
        val rest = ordered.size - shown.size
        if (rest > 0 && onMore != null) {
            Text(
                pluralStringResource(R.plurals.bring_more, rest, rest) + " ›",
                color = Fam.Accent,
                fontSize = FamSize.Text,
                fontWeight = FontWeight.Bold,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(role = Role.Button, onClick = onMore)
                    .padding(vertical = 16.dp),
            )
        }
        val setOut = actions.setOut
        // « Non concerné » (19/12): offered while I bring nothing; it takes the list out of my « Ma journée ».
        if (access == BringAccess.Open && setOut != null && !bringsSomething(rows.map { it.item }, me.id, careIds)) {
            BringNotConcerned(out = me.id in outIds, enabled = enabled, onSet = setOut)
        }
        when (access) {
            BringAccess.AnswerFirst -> BringAnswerFirst(actions.answer)
            BringAccess.Open -> BringAddForm(isOrganizer, enabled, actions.add, addExtra)
            BringAccess.ReadOnly -> Unit
        }
        val outNames = bringOutNames(outIds, rows.map { it.item }, me.id, members.mapValues { it.value.firstName })
        if (outNames.isNotEmpty()) {
            Text(
                pluralStringResource(R.plurals.bring_out_names, outNames.size, outNames.joinToString(", ")),
                color = Fam.InkSoft,
                fontSize = FamSize.Note,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
    val asked = forWho
    if (asked != null) {
        val (itemId, join) = asked
        AlertDialog(
            onDismissRequest = { forWho = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.bring_for_who)) },
            text = {
                Column {
                    (listOf(me) + careChildren).forEach { who ->
                        Text(
                            if (who.id == me.id) stringResource(R.string.bring_for_me) else who.firstName,
                            fontSize = FamSize.Body,
                            fontWeight = FontWeight.Bold,
                            color = Fam.Ink,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable(role = Role.Button) {
                                    if (join) actions.join(itemId, who.id) else actions.take(itemId, who.id)
                                    if (who.id == me.id) justTook = itemId
                                    forWho = null
                                }
                                .padding(vertical = 16.dp),
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = { FamDialogButton(stringResource(R.string.action_cancel), { forWho = null }) },
        )
    }
}

@Composable
private fun BringLine(
    row: BringRow,
    me: Member,
    members: Map<String, Member>,
    careIds: Set<String>,
    access: BringAccess,
    enabled: Boolean,
    onTake: () -> Unit,
    onJoin: () -> Unit,
    onLeave: () -> Unit,
    onRelease: () -> Unit,
    onOpenRecipe: ((String) -> Unit)?,
    onDelete: ((BringRow) -> Unit)?,
) {
    val item = row.item
    val open = access == BringAccess.Open
    val big = isLargeText()
    val names = members.mapValues { it.value.firstName }
    val sub: String? = when {
        item.many -> listOf(bringTakerNames(item, names).takeIf { it.isNotEmpty() }, stringResource(R.string.bring_many)).filterNotNull().joinToString(" · ")
        row.isMine -> stringResource(R.string.bring_you)
        item.isTaken -> bringTakerNames(item, names)
        else -> null
    }
    val button = bringLineAction(row, careIds, open)
    val drawButton = @Composable {
        when (button) {
            // Outlined, like « Moi aussi »: the one filled button of the card is « Je viens » (audit design 20/12).
            BringLineAction.Take -> FamButton(stringResource(R.string.bring_take), onTake, kind = FamButtonKind.Secondary, enabled = enabled)
            BringLineAction.Join -> FamButton(stringResource(R.string.bring_join), onJoin, kind = FamButtonKind.Secondary, enabled = enabled)
            BringLineAction.Leave -> FamButton(stringResource(R.string.bring_release_mine), onLeave, kind = FamButtonKind.Secondary, enabled = enabled)
            BringLineAction.LetGo -> FamButton(stringResource(R.string.bring_release_mine), onRelease, kind = FamButtonKind.Secondary, enabled = enabled)
            null -> Unit
        }
    }
    val mineBackground = if (row.isMine) Modifier.background(Fam.BringMine) else Modifier
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    // The button goes under the label in large text, on a very narrow line, or when, beside it, it would leave
    // less room than the longest word of the label (« Les / cornichons ») (AUDIT-25, GAZ-23).
    val buttonText = when (button) {
        BringLineAction.Take -> stringResource(R.string.bring_take)
        BringLineAction.Join -> stringResource(R.string.bring_join)
        BringLineAction.Leave, BringLineAction.LetGo -> stringResource(R.string.bring_release_mine)
        null -> ""
    }
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labelStyle = LocalTextStyle.current.merge(TextStyle(fontSize = FamSize.Lead, fontWeight = FontWeight.Bold))
    val buttonStyle = LocalTextStyle.current.merge(TextStyle(fontSize = FamSize.Body, fontWeight = FontWeight.ExtraBold))
    val crowded = button != null && with(density) {
        val word = item.label.split(' ').maxOfOrNull {
            measurer.measure(it, labelStyle).size.width
        } ?: 0
        val buttonWidth = measurer.measure(buttonText, buttonStyle).size.width
        // The faces and their gap (10), the word, the gap (8), the button and its padding (48), the bin (56) when shown.
        val shownFaces = item.takers.count { it in members }.coerceIn(1, 3)
        val faces = (if (item.many) 28 + 21 * (shownFaces - 1) else 34).dp + 10.dp
        val bin = if (onDelete != null && row.canDelete) 56.dp else 0.dp
        (faces + word.toDp() + 8.dp + buttonWidth.toDp() + 48.dp + bin) > maxWidth
    }
    val under = big || maxWidth < BRING_BUTTON_BESIDE_MIN || crowded
    Column(
        Modifier
            .fillMaxWidth()
            .then(mineBackground)
            .heightIn(min = 56.dp)
            .padding(vertical = 6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
            BringFaces(item, members)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).semantics(mergeDescendants = true) { }) {
                Text(item.label, color = Fam.Ink, fontSize = FamSize.Lead, fontWeight = FontWeight.Bold, maxLines = if (big) 4 else 2, overflow = TextOverflow.Ellipsis)
                if (sub != null) {
                    Text(
                        sub,
                        color = if (row.isMine && !item.many) Fam.Success else Fam.InkSoft,
                        fontSize = FamSize.Note,
                        fontWeight = FontWeight.Bold,
                        // « Camille, Noé · plusieurs possibles » needs its 3 lines on a narrow phone (GAZ-23).
                        maxLines = if (big) 4 else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (button != null && !under) {
                Spacer(Modifier.width(8.dp))
                drawButton()
            }
            if (onDelete != null && row.canDelete) {
                val deleteLabel = stringResource(R.string.bring_delete, item.label)
                TextButton(onClick = { onDelete(row) }, enabled = enabled, modifier = Modifier.heightIn(min = 56.dp).semantics { contentDescription = deleteLabel }) {
                    Text("🗑", fontSize = FamSize.Title, modifier = Modifier.clearAndSetSemantics { })
                }
            }
        }
        if (button != null && under) {
            Box(Modifier.padding(start = if (big) 0.dp else 44.dp, top = 6.dp)) { drawButton() }
        }
        val recipe = item.recipeId
        if (recipe != null && onOpenRecipe != null) {
            Text(
                "🍳 " + stringResource(R.string.bring_open_recipe),
                color = Fam.Accent,
                fontSize = FamSize.Note,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .heightIn(min = 56.dp)
                    .clickable(role = Role.Button) { onOpenRecipe(recipe) }
                    .padding(start = 44.dp, top = 16.dp, bottom = 16.dp),
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Fam.Line))
    }
    }
}

/** Below this width, a line puts its button under the label rather than beside it. */
private val BRING_BUTTON_BESIDE_MIN = 300.dp

/**
 * « Non concerné » (19/12): a secondary button under the lines; once said, « Tu n'es pas concerné »
 * with « Annuler », so a wrong touch is undone at once.
 */
@Composable
private fun BringNotConcerned(out: Boolean, enabled: Boolean, onSet: (Boolean) -> Unit) {
    if (out) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.bring_out_said), color = Fam.InkSoft, fontSize = FamSize.Text, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { onSet(false) }, enabled = enabled, modifier = Modifier.heightIn(min = 56.dp)) {
                Text(stringResource(R.string.bring_undo), color = Fam.Ink, fontSize = FamSize.Text, fontWeight = FontWeight.Bold, textDecoration = TextDecoration.Underline)
            }
        }
    } else {
        FamButton(stringResource(R.string.bring_out), { onSet(true) }, kind = FamButtonKind.Secondary, enabled = enabled, modifier = Modifier.padding(top = 8.dp))
    }
}

/** The one button of a line. */
enum class BringLineAction { Take, Join, Leave, LetGo }

/**
 * Which button [row] shows, when the list is [open] to me: « Je l'apporte » on a free line, « Moi
 * aussi » / « Je ne l’apporte plus » on a line « plusieurs possibles », « Je ne l’apporte plus » on mine (or my child's).
 * Nobody else lets a line go (l'admin, 19/12: « seul un membre ayant sélectionné un article peut le libérer »).
 */
fun bringLineAction(row: BringRow, careIds: Set<String>, open: Boolean): BringLineAction? {
    val item = row.item
    return when {
        !open -> null
        item.many && row.isMine -> BringLineAction.Leave
        item.many -> if (item.takers.size < BringItem.MAX_TAKERS) BringLineAction.Join else null
        !item.isTaken -> BringLineAction.Take
        row.isMine || item.takerId in careIds -> BringLineAction.LetGo
        else -> null
    }
}

/** The orange dot of a free line, the face of its taker (34), or the faces of « plusieurs possibles » (28, 7 over each other). */
@Composable
private fun BringFaces(item: BringItem, members: Map<String, Member>) {
    val takers = item.takers.mapNotNull { members[it] }
    when {
        takers.isEmpty() -> Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(10.dp).clip(CircleShape).background(Fam.BringFree))
        }
        !item.many -> MemberAvatar(takers.first(), Modifier.border(2.dp, Fam.Cream, CircleShape), size = 34.dp)
        else -> Box(Modifier.width((28 + 21 * (takers.take(3).size - 1)).dp).height(34.dp), contentAlignment = Alignment.CenterStart) {
            takers.take(3).forEachIndexed { i, m ->
                MemberAvatar(m, Modifier.offset(x = (21 * i).dp).border(2.dp, Fam.Cream, CircleShape), size = 28.dp)
            }
        }
    }
}

/** Not answered yet (spec « En plus »): « Tu viens ? Réponds d'abord… », then Je viens, Peut-être, Non. */
@Composable
private fun BringAnswerFirst(answer: ((RsvpStatus) -> Unit)?) {
    Column(Modifier.fillMaxWidth().padding(top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.bring_answer_first),
            color = Fam.Ink,
            fontSize = FamSize.Text,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .fillMaxWidth()
                .clip(FamRadius.SmallShape)
                .background(Fam.BringMine)
                .padding(horizontal = 12.dp, vertical = 10.dp),
        )
        if (answer != null) {
            // The same track as the event, À la une and Ma journée: one way of answering (audit design 20/12).
            RsvpChoices(null, onChoose = answer)
        }
    }
}

/**
 * « ＋ Je rajoute… » (spec d): the field opens right there, 60 characters, « C'est moi qui l'apporte »
 * ticked for a guest and not for the organizer, « Plusieurs personnes peuvent en apporter ».
 */
@Composable
private fun BringAddForm(isOrganizer: Boolean, enabled: Boolean, onAdd: (String, Boolean, Boolean) -> Boolean, extra: (@Composable () -> Unit)?) {
    var opened by rememberSaveable { mutableStateOf(false) }
    var label by rememberSaveable { mutableStateOf("") }
    var takeIt by rememberSaveable(isOrganizer) { mutableStateOf(!isOrganizer) }
    var many by rememberSaveable { mutableStateOf(false) }
    if (!opened) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button, enabled = enabled) { opened = true },
        ) {
            Box(Modifier.size(34.dp).border(1.5.dp, Fam.Accent, CircleShape), contentAlignment = Alignment.Center) {
                Text("＋", color = Fam.Accent, fontSize = FamSize.Body, fontWeight = FontWeight.Black, modifier = Modifier.clearAndSetSemantics { })
            }
            Spacer(Modifier.width(10.dp))
            Text(stringResource(R.string.bring_add_open), color = Fam.Accent, fontSize = FamSize.Body, fontWeight = FontWeight.Bold)
        }
        return
    }
    val tooLong = label.trim().length > BringItem.MAX_LABEL
    val add = {
        if (onAdd(label, takeIt, many)) {
            label = ""
            many = false
            opened = false
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = label,
            onValueChange = { label = it.onOneLine() },
            placeholder = { Text(stringResource(R.string.bring_add_hint)) },
            isError = tooLong,
            supportingText = { Text(stringResource(R.string.bring_too_long)) },
            singleLine = oneLineField(),
            maxLines = oneLineFieldMaxLines(),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add() }),
            modifier = Modifier.fillMaxWidth(),
        )
        BringCheck(stringResource(R.string.bring_add_take), takeIt) { takeIt = it }
        BringCheck(stringResource(R.string.bring_add_many), many) { many = it }
        extra?.invoke()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            FamButton(stringResource(R.string.action_cancel), { opened = false; label = "" }, kind = FamButtonKind.Secondary)
            FamButton(stringResource(R.string.bring_add), add, enabled = enabled && label.isNotBlank() && !tooLong)
        }
    }
}

@Composable
private fun BringCheck(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Spacer(Modifier.width(12.dp))
        Text(text, color = Fam.Ink, fontSize = FamSize.Text, fontWeight = FontWeight.Bold)
    }
}
