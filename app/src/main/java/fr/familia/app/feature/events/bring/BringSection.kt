package fr.familia.app.feature.events.bring

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.BringItem
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.feature.recipes.RecipePickerDialog

/**
 * « À apporter » inside an event (PRD, récit 4 bis, récit 155), with its own ViewModel: the same lines
 * as the card of the gazette. [access] comes from my answer to the event; [careChildren] are the
 * children without the app I answer for who come (« Pour qui ? »). Set [onOpenRecipe] while the
 * Recettes module is on: a line may then join a recipe of the book.
 */
@Composable
fun BringSection(
    container: AppContainer?,
    currentMember: Member,
    eventId: String,
    canManageEvent: Boolean,
    access: BringAccess = BringAccess.Open,
    isOrganizer: Boolean = false,
    careChildren: List<Member> = emptyList(),
    onOpenRecipe: ((recipeId: String) -> Unit)? = null,
) {
    val viewModel: BringViewModel = viewModel(
        key = "bring-$eventId-$canManageEvent",
        factory = viewModelFactory {
            initializer { BringViewModel(container?.bringRepository, container?.memberRepository, currentMember.id, eventId, canManageEvent) }
        },
    )
    val careIds = careChildren.map { it.id }.toSet()
    LaunchedEffect(careIds) { viewModel.setCareIds(careIds) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BringContent(
        state = state,
        me = currentMember,
        access = access,
        isOrganizer = isOrganizer,
        careChildren = careChildren,
        onAdd = viewModel::add,
        onTake = viewModel::take,
        onRelease = viewModel::release,
        onJoin = viewModel::join,
        onLeave = viewModel::leave,
        onDelete = viewModel::delete,
        onSetOut = viewModel::setOut,
        onDismissError = viewModel::dismissError,
        recipePicker = if (onOpenRecipe != null) recipePicker(container) else null,
        onOpenRecipe = onOpenRecipe,
    )
}

private fun recipePicker(
    container: AppContainer?,
): @Composable (onPick: (id: String, title: String) -> Unit, onDismiss: () -> Unit) -> Unit = { onPick, onDismiss ->
    RecipePickerDialog(container, onPick = { recipe -> onPick(recipe.id, recipe.title) }, onDismiss = onDismiss)
}

/** Stateless: every change goes through the callbacks. */
@Composable
fun BringContent(
    state: BringUiState,
    me: Member,
    access: BringAccess,
    isOrganizer: Boolean,
    careChildren: List<Member>,
    onAdd: (label: String, take: Boolean, recipeId: String?, many: Boolean) -> Boolean,
    onTake: (itemId: String, forId: String) -> Unit,
    onRelease: (String) -> Unit,
    onJoin: (itemId: String, forId: String) -> Unit,
    onLeave: (itemId: String, forId: String) -> Unit,
    onDelete: (String) -> Unit,
    onDismissError: () -> Unit,
    /** « Non concerné » (19/12); null: not offered (previews). */
    onSetOut: ((Boolean) -> Unit)? = null,
    /** « Joindre une recette »: shows the picker, which gives back the recipe's id and title. */
    recipePicker: (@Composable (onPick: (id: String, title: String) -> Unit, onDismiss: () -> Unit) -> Unit)? = null,
    /** « Voir la recette » on a line that has one. */
    onOpenRecipe: ((recipeId: String) -> Unit)? = null,
) {
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    var recipeId by rememberSaveable { mutableStateOf<String?>(null) }
    var recipeTitle by rememberSaveable { mutableStateOf("") }
    var picking by rememberSaveable { mutableStateOf(false) }
    val items = state.rows.map { it.item }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🧺", fontSize = FamSize.Title, modifier = Modifier.clearAndSetSemantics { })
            Spacer(Modifier.width(8.dp))
            Text(
                stringResource(R.string.bring_title),
                color = Fam.Ink,
                fontSize = FamSize.Title,
                fontWeight = FontWeight.Black,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
        }
        if (!state.isLoading && state.rows.isEmpty()) {
            Text(stringResource(R.string.bring_empty), color = Fam.InkSoft, fontSize = FamSize.Text)
        } else if (state.rows.isNotEmpty()) {
            BringProgress(bringTaken(items), items.size)
        }
        BringPanel(
            rows = state.rows,
            access = access,
            me = me,
            members = state.members,
            isOrganizer = isOrganizer,
            enabled = !state.isBusy,
            actions = BringActions(
                take = onTake,
                release = onRelease,
                join = onJoin,
                leave = onLeave,
                add = { label, take, many ->
                    onAdd(label, take, recipeId, many).also { added -> if (added) recipeId = null }
                },
                setOut = onSetOut,
            ),
            outIds = state.outIds,
            careChildren = careChildren,
            onOpenRecipe = onOpenRecipe,
            onDelete = { row -> deleting = row.item.id },
            addExtra = if (recipePicker != null) {
                {
                    val joined = recipeId
                    if (joined == null) {
                        TextButton(onClick = { picking = true }, modifier = Modifier.heightIn(min = 56.dp)) {
                            Text("🍳  " + stringResource(R.string.bring_join_recipe))
                        }
                    } else {
                        Text(stringResource(R.string.bring_recipe_joined, recipeTitle), color = Fam.Ink, fontSize = FamSize.Text)
                        // A written label for every action, never an icon alone.
                        TextButton(onClick = { recipeId = null }, modifier = Modifier.heightIn(min = 56.dp)) {
                            Text(stringResource(R.string.bring_recipe_remove))
                        }
                    }
                    if (picking) {
                        recipePicker(
                            { id, title ->
                                recipeId = id
                                recipeTitle = title
                                picking = false
                            },
                            { picking = false },
                        )
                    }
                }
            } else {
                null
            },
        )
    }

    val id = deleting
    if (id != null) {
        val name = state.rows.firstOrNull { it.item.id == id }?.item?.label.orEmpty()
        FamConfirmDialog(
            title = stringResource(R.string.bring_delete_title, name),
            confirm = stringResource(R.string.bring_delete_confirm),
            onConfirm = { deleting = null; onDelete(id) },
            onDismiss = { deleting = null },
            danger = true,
        )
    }
    if (state.failed) {
        FamConfirmDialog(
            title = stringResource(R.string.bring_failed),
            confirm = stringResource(R.string.action_back),
            onConfirm = onDismissError,
            onDismiss = onDismissError,
            dismiss = null,
        )
    }
}

/** Fictional data for previews and screenshots. */
internal fun previewBringMembers(): Map<String, Member> = listOf("me" to "Noé", "ines" to "Inès", "jules" to "Jules", "lou" to "Lou")
    .map { (id, name) -> Member(id, name, null, null, "h1", MemberProfile.Adult, false, emptyList(), null) }
    .associateBy { it.id }

internal fun previewBring(): BringUiState = BringUiState(
    rows = bringRows(
        listOf(
            BringItem("b1", "Le pain", "me", "me", "Noé"),
            BringItem("b2", "Le dessert", "ines", null, null, recipeId = "r1"),
            BringItem("b3", "Les boissons", "me", null, null, many = true, takerIds = listOf("jules", "lou")),
            BringItem("b4", "Le fromage", "ines", "ines", "Inès"),
            BringItem("b5", "Les cornichons", "me", null, null),
        ),
        meId = "me",
        canManage = true,
    ),
    members = previewBringMembers(),
    isLoading = false,
)

@FamiliaPreviews
@Composable
private fun BringContentPreview() {
    FamiliaTheme {
        Surface {
            BringContent(
                previewBring(), previewBringMembers().getValue("me"), BringAccess.Open, isOrganizer = true, careChildren = emptyList(),
                { _, _, _, _ -> true }, { _, _ -> }, {}, { _, _ -> }, { _, _ -> }, {}, {}, recipePicker = { _, _ -> }, onOpenRecipe = {},
            )
        }
    }
}
