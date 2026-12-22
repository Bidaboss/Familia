package fr.familia.app.feature.defis.admin

import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamEmoji
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.FamiliaApplication
import fr.familia.app.R
import fr.familia.app.core.model.DefiDraft
import fr.familia.app.core.model.DefiItem
import fr.familia.app.core.model.DefiSections
import fr.familia.app.core.model.defiLabel
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.AppMessages
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.FormSubmitButton
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.SectionLabel
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.isLargeText
import java.time.YearMonth
import kotlin.math.roundToInt

/**
 * Administration > Défis (récit 35 ter, maquette design/accueil/defis/defis-v1.png, écrans 4 à 8):
 * the one list of the défis of the month. Self-contained, with its own ViewModel, in the scrolling
 * page of the tile « Défis » (it does not scroll itself): « ＋ Nouveau défi » leads it, as the page
 * has no room for a floating button.
 */
@Composable
fun DefiListSection(modifier: Modifier = Modifier) {
    val repository = (LocalContext.current.applicationContext as? FamiliaApplication)
        ?.takeIf { runCatching { it.container }.isSuccess }?.container?.defiRepository
    val viewModel: DefiListViewModel = viewModel(
        key = "defiList",
        factory = viewModelFactory { initializer { DefiListViewModel(repository) } },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val failed by viewModel.failed.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(viewModel) { viewModel.said.collect { AppMessages.say(context, it) } }
    DefiListContent(
        state = state,
        failed = failed,
        actions = DefiListActions(
            onSave = viewModel::save,
            onDelete = viewModel::delete,
            onMove = viewModel::move,
            onReorder = viewModel::reorder,
            onPutBack = viewModel::putBack,
            onDismissFailure = viewModel::dismissFailure,
        ),
        modifier = modifier,
    )
}

data class DefiListActions(
    val onSave: (String?, DefiDraft) -> Unit = { _, _ -> },
    val onDelete: (String) -> Unit = {},
    val onMove: (String, Int) -> Unit = { _, _ -> },
    val onReorder: (Int, Int) -> Unit = { _, _ -> },
    val onPutBack: () -> Unit = {},
    val onDismissFailure: () -> Unit = {},
)

/** What is open over the list: the menu ⋯, the form, or the confirmation of a removal. */
private sealed interface DefiSheet {
    data class Menu(val id: String) : DefiSheet
    data class Edit(val id: String?) : DefiSheet
    data class Delete(val id: String) : DefiSheet
}

@Composable
internal fun DefiListContent(
    state: DefiListUiState,
    failed: Boolean,
    actions: DefiListActions,
    modifier: Modifier = Modifier,
) {
    var sheetKey by rememberSaveable { mutableStateOf<String?>(null) }
    val sheet = sheetKey?.let(::sheetOf)
    Column(modifier.fillMaxWidth()) {
        when (state) {
            DefiListUiState.Loading -> Message(stringResource(R.string.defis_admin_loading))
            DefiListUiState.Unavailable -> Message(stringResource(R.string.defis_admin_unavailable))
            is DefiListUiState.Ready -> {
                Lists(state.sections, failed, actions, onMenu = { sheetKey = "menu:$it" }, onNew = { sheetKey = "edit:" })
                val all = listOfNotNull(state.sections.current) + state.sections.upcoming.map { it.first } + state.sections.done
                val waiting = state.sections.upcoming.map { it.first.id }
                when (sheet) {
                    is DefiSheet.Menu -> all.firstOrNull { it.id == sheet.id }?.let { item ->
                        DefiMenuSheet(
                            item = item,
                            canMoveUp = waiting.indexOf(item.id) > 0,
                            canMoveDown = item.id in waiting && waiting.indexOf(item.id) < waiting.lastIndex,
                            onEdit = { sheetKey = "edit:${item.id}" },
                            onMove = { delta -> actions.onMove(item.id, delta); sheetKey = null },
                            onDelete = { sheetKey = "delete:${item.id}" },
                            onDismiss = { sheetKey = null },
                        )
                    }
                    is DefiSheet.Edit -> DefiEditSheet(
                        initial = sheet.id?.let { id -> all.firstOrNull { it.id == id }?.draft },
                        onSave = { draft -> actions.onSave(sheet.id, draft); sheetKey = null },
                        onDismiss = { sheetKey = null },
                    )
                    is DefiSheet.Delete -> all.firstOrNull { it.id == sheet.id }?.let { item ->
                        DefiDeleteSheet(
                            title = item.draft.title,
                            onConfirm = { actions.onDelete(item.id); sheetKey = null },
                            onDismiss = { sheetKey = null },
                        )
                    }
                    null -> Unit
                }
            }
        }
    }
}

private fun sheetOf(key: String): DefiSheet? {
    val (kind, id) = key.split(":", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
    return when (kind) {
        "menu" -> DefiSheet.Menu(id)
        "edit" -> DefiSheet.Edit(id.ifEmpty { null })
        "delete" -> DefiSheet.Delete(id)
        else -> null
    }
}

@Composable
private fun Message(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(ClaySpacing.screen),
    )
}

@Composable
private fun Lists(sections: DefiSections, failed: Boolean, actions: DefiListActions, onMenu: (String) -> Unit, onNew: () -> Unit) {
    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FormSubmitButton(text = "＋ " + stringResource(R.string.defis_admin_new), onClick = onNew, modifier = Modifier.fillMaxWidth())
        if (failed) {
            // It stays until it is closed or a change goes through (CAD-45): 8 seconds were easy to miss.
            Column(Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
                Banner(stringResource(R.string.defis_admin_failed))
                FamTextButton(stringResource(R.string.defis_admin_close), onClick = actions.onDismissFailure, modifier = Modifier.align(Alignment.End))
            }
        }
        if (sections.isExhausted) {
            val from = sections.current?.proposedMonth?.plusMonths(1) ?: YearMonth.now()
            Banner(elidedStringResource(R.string.defis_admin_exhausted, from.defiLabel().lowercase()))
        }
        sections.current?.let { current ->
            Block {
                SectionLabel(stringResource(R.string.defis_admin_current))
                Spacer(Modifier.height(8.dp))
                DefiRow(
                    item = current,
                    month = current.proposedMonth,
                    badge = null,
                    onMenu = { onMenu(current.id) },
                )
            }
        }
        if (sections.upcoming.isNotEmpty()) {
            Block {
                SectionLabel(stringResource(R.string.defis_admin_upcoming))
                Spacer(Modifier.height(8.dp))
                Upcoming(sections.upcoming, actions.onReorder, onMenu)
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.defis_admin_drag_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            Block {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🏆", fontSize = FamEmoji.Face)
                    Text(
                        stringResource(R.string.defis_admin_empty_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        stringResource(R.string.defis_admin_empty_text),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (sections.done.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        FamButton(
                            "↻ " + stringResource(R.string.defis_admin_put_back),
                            onClick = actions.onPutBack,
                            modifier = Modifier.fillMaxWidth(),
                            kind = FamButtonKind.Secondary,
                        )
                    }
                }
            }
        }
        if (sections.done.isNotEmpty()) {
            // AUDIT-29 (CAD-25): no more opacity on the whole block (its grey line fell to 3,4:1); full inks, the emoji alone greyed.
            Block {
                SectionLabel(stringResource(R.string.defis_admin_done))
                Spacer(Modifier.height(8.dp))
                sections.done.forEach { item ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(item.draft.emoji, fontSize = FamSize.Large, modifier = Modifier.alpha(0.6f))
                        Column(Modifier.weight(1f)) {
                            Text(item.draft.title, style = MaterialTheme.typography.titleSmall, color = Fam.Ink)
                            item.proposedMonth?.let {
                                Text(
                                    stringResource(R.string.defis_admin_done_month, it.defiLabel()),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Fam.InkSoft,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A block on the cream glass of the Administration, its ink brown whatever the theme. */
@Composable
private fun Block(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().creamGlass().padding(16.dp)) {
        GlassInk { Column(content = content) }
    }
}

@Composable
private fun Banner(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer, FamRadius.CardShape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

/**
 * The waiting défis, in order. A long press on ⋮⋮ then a drag moves one; the rows it passes make
 * room on release. The menu ⋯ doubles it with Monter and Descendre (TalkBack, small hands).
 */
@Composable
private fun Upcoming(upcoming: List<Pair<DefiItem, YearMonth>>, onReorder: (Int, Int) -> Unit, onMenu: (String) -> Unit) {
    val heights = remember { mutableStateMapOf<String, Int>() }
    var dragged by remember { mutableStateOf<String?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    upcoming.forEachIndexed { index, (item, month) ->
        val dragging = dragged == item.id
        Box(
            Modifier
                .onSizeChanged { heights[item.id] = it.height }
                .zIndex(if (dragging) 1f else 0f)
                .graphicsLayer {
                    translationY = if (dragging) offset else 0f
                    shadowElevation = if (dragging) 12f else 0f
                }
                .background(
                    if (dragging) MaterialTheme.colorScheme.surface else androidx.compose.ui.graphics.Color.Transparent,
                    FamRadius.CardShape,
                ),
        ) {
            DefiRow(
                item = item,
                month = month,
                rank = index + 1,
                badge = if (index == 0) stringResource(R.string.defis_admin_next) else null,
                onMenu = { onMenu(item.id) },
                handle = Modifier.pointerInput(item.id, upcoming.size) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = {
                            dragged = item.id
                            offset = 0f
                        },
                        onDrag = { change, amount ->
                            change.consume()
                            offset += amount.y
                        },
                        onDragEnd = {
                            val row = (heights[item.id] ?: 1).coerceAtLeast(1)
                            val target = (index + (offset / row).roundToInt()).coerceIn(0, upcoming.lastIndex)
                            dragged = null
                            offset = 0f
                            onReorder(index, target)
                        },
                        onDragCancel = {
                            dragged = null
                            offset = 0f
                        },
                    )
                },
            )
        }
    }
}

@Composable
private fun DefiRow(
    item: DefiItem,
    month: YearMonth?,
    badge: String?,
    onMenu: () -> Unit,
    rank: Int? = null,
    handle: Modifier? = null,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (handle != null) {
            val label = stringResource(R.string.defis_admin_drag_handle, item.draft.title)
            Box(
                handle.size(56.dp).semantics { contentDescription = label },
                contentAlignment = Alignment.Center,
            ) { Text("⋮⋮", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold) }
        }
        // In large text the rank goes (the order already says it) to give its room to the title (AUDIT-25, CAD-07).
        if (rank != null && !isLargeText()) {
            val rankLabel = stringResource(R.string.defis_admin_rank, rank)
            Box(
                Modifier
                    .size(28.dp)
                    .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                    .semantics { contentDescription = rankLabel },
                contentAlignment = Alignment.Center,
            ) { Text("$rank", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
        }
        // In large text the emoji goes before the title, to give its column to the words (CAD-106).
        if (!isLargeText()) Text(item.draft.emoji, fontSize = FamSize.Hero)
        Column(Modifier.weight(1f)) {
            // The badge under the title: beside it, it broke the title syllable by syllable (AUDIT-25, CAD-07).
            Text(
                if (isLargeText()) "${item.draft.emoji} ${item.draft.title}" else item.draft.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            if (badge != null) {
                Box(Modifier.padding(top = 2.dp)) {
                    Text(
                        badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.tertiaryContainer, RoundedCornerShape(8.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
            }
            month?.let {
                Text(it.defiLabel().replace(' ', '\u00A0'), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        val more = stringResource(R.string.defis_admin_more, item.draft.title)
        Box(
            Modifier
                .size(56.dp)
                .clickable(onClickLabel = more, onClick = onMenu)
                .semantics { contentDescription = more },
            contentAlignment = Alignment.Center,
        ) { Text("⋯", fontSize = FamSize.Heading, fontWeight = FontWeight.Bold) }
    }
}
