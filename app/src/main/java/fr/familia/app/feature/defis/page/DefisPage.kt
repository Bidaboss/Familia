package fr.familia.app.feature.defis.page

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.DefiRepository
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.data.TreeRepository
import fr.familia.app.core.model.DefiItem
import fr.familia.app.core.model.DefiSections
import fr.familia.app.core.model.DefiYear
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MonthDefi
import fr.familia.app.core.model.defiMembers
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.feature.defis.tree.DefiAnimal
import fr.familia.app.feature.defis.tree.DefiTreeDrawing
import fr.familia.app.feature.defis.tree.DefiTreeSpecies
import fr.familia.app.feature.defis.tree.iconRes
import fr.familia.app.feature.defis.tree.nameRes
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** What the page Défis shows: the tree of the year, the défi of the month, and the next one. */
data class DefisPageState(
    val year: DefiYear,
    val defi: MonthDefi?,
    val members: List<Member>,
    /** « Le mois prochain »: the first défi of the list after this month; null when the list is exhausted. */
    val next: Pair<DefiItem, YearMonth>?,
    /** « Notre forêt »: the years over, the oldest first; empty the first year (no button then). */
    val forest: List<DefiYear> = emptyList(),
) {
    val species: DefiTreeSpecies get() = DefiTreeSpecies.ofYear(year.index)
}

class DefisPageViewModel(
    defis: DefiRepository?,
    tree: TreeRepository?,
    members: MemberRepository?,
    private val month: YearMonth = YearMonth.now(ZoneId.of("Europe/Paris")),
) : ViewModel() {
    val state: StateFlow<DefisPageState?> = combine(
        defis?.observeDefi(month)?.catch { emit(null) } ?: flowOf(null),
        defis?.observeList()?.catch { emit(emptyList()) } ?: flowOf(emptyList()),
        tree?.observeTree()?.catch { } ?: flowOf(null),
        members?.observeFamily()?.catch { } ?: flowOf(null),
    ) { defi, list, familyTree, family ->
        DefisPageState(
            year = DefiYear.of(month, familyTree?.bloomedMonths.orEmpty()),
            defi = defi?.takeIf { !it.ended },
            members = family?.let(::defiMembers).orEmpty(),
            next = DefiSections.of(list, month).upcoming.firstOrNull { it.second.isAfter(month) },
            forest = DefiYear.pastYears(month, familyTree?.bloomedMonths.orEmpty()),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/**
 * La page « Défis » (récit 35 ter, spec « Page Défis épurée »): only the tree of the family, the card
 * of the défi of the month and the tile « Le mois prochain ». No explanation, no route of the tree,
 * no list of the animals nor of the trees to come: they are a surprise. A touch on an animal tells
 * its funny name.
 */
@Composable
fun DefisRoute(container: AppContainer?, onBack: () -> Unit, onShare: () -> Unit, readOnly: Boolean) {
    val viewModel: DefisPageViewModel = viewModel(
        key = "defisPage-${LocalDate.now(ZoneId.of("Europe/Paris")).withDayOfMonth(1)}",
        factory = viewModelFactory {
            initializer { DefisPageViewModel(container?.defiRepository, container?.treeRepository, container?.memberRepository) }
        },
    )
    val state by viewModel.state.collectAsStateWithLifecycle()
    DefisScreen(state, onBack, onShare = if (readOnly) null else onShare)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DefisScreen(
    state: DefisPageState?,
    onBack: () -> Unit,
    onShare: (() -> Unit)?,
    today: LocalDate = LocalDate.now(ZoneId.of("Europe/Paris")),
) {
    var animal by rememberSaveable { mutableStateOf<DefiAnimal?>(null) }
    var forestOpen by rememberSaveable { mutableStateOf(false) }
    var forestTree by rememberSaveable { mutableStateOf<Int?>(null) }
    GlassPage(title = stringResource(R.string.defis_page_title), onBack = onBack) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ClaySpacing.screen, vertical = 8.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(ClaySpacing.between),
        ) {
            if (state == null) return@Column
            TreeCard(state) { animal = it }
            state.defi?.let { DefiCard(it, state.members, today, onShare) }
            // « 🌲 Notre forêt » (l'admin, 30/11 22 h 58): only once a year is over.
            if (state.forest.isNotEmpty()) {
                androidx.compose.material3.OutlinedButton(
                    onClick = { forestOpen = true },
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                ) { Text("🌲 " + stringResource(R.string.defis_page_forest), fontSize = FamSize.Lead, fontWeight = FontWeight.Bold) }
            }
            state.next?.let { (item, month) -> NextMonthTile(item, month) }
        }
    }
    // One sheet whose content changes, with « ← » to go back (audit design, 03/12): never a sheet over
    // a sheet. Forest → tree of a year → animal; an animal of the page opens alone, without « ← ».
    if (state != null && (forestOpen || forestTree != null || animal != null)) {
        val closeAll = {
            animal = null
            forestTree = null
            forestOpen = false
        }
        val year = forestTree?.let { index -> state.forest.firstOrNull { it.index == index } }
        val back: (() -> Unit)? = when {
            animal != null && (year != null || forestOpen) -> ({ animal = null })
            animal == null && year != null && forestOpen -> ({ forestTree = null })
            else -> null
        }
        ModalBottomSheet(onDismissRequest = closeAll) {
            BackHandler(enabled = back != null) { back?.invoke() }
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 24.dp)) {
                if (back != null) {
                    IconButton(onClick = back, modifier = Modifier.padding(start = 8.dp).size(56.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                }
                val shown = animal
                when {
                    shown != null -> AnimalContent(shown)
                    year != null -> YearTreeContent(year, onAnimal = { animal = it })
                    else -> ForestContent(state, onTree = { forestTree = it })
                }
            }
        }
    }
}

/** An animal of the tree, big, with its funny name. */
@Composable
private fun AnimalContent(shown: DefiAnimal) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Image(painterResource(shown.iconRes), contentDescription = null, modifier = Modifier.size(96.dp))
        Text(
            stringResource(shown.nameRes),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
    }
}

/** The tree of a year of « Notre forêt », whole, its animals to touch. */
@Composable
private fun YearTreeContent(year: DefiYear, onAnimal: (DefiAnimal) -> Unit) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val species = DefiTreeSpecies.ofYear(year.index)
        Text(
            stringResource(R.string.defis_forest_year, stringResource(species.nameRes), year.start.year, year.end.year),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 24.dp).semantics { heading() },
        )
        DefiTreeDrawing(species, 12, year.fruitedStages, year.animals, onAnimalTap = onAnimal, modifier = Modifier.fillMaxWidth())
    }
}

/** The tree on a pastel card: « L'olivier de la famille ». */
@Composable
private fun TreeCard(state: DefisPageState, onAnimal: (DefiAnimal) -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFFE6F2FA), Color(0xFFF3F8E8), Color(0xFFFFF6E3))))
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.defis_page_tree_title, stringResource(state.species.nameRes)),
            color = Color(0xFF3A2A1A),
            fontSize = FamSize.Heading,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
        )
        DefiTreeDrawing(
            species = state.species,
            stage = state.year.stage,
            fruitedStages = state.year.fruitedStages,
            animals = state.year.animals,
            onAnimalTap = onAnimal,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        )
    }
}

/** The défi of the month: emoji, title, « 3 / 9 ont participé », its sentence, its button. */
@Composable
private fun DefiCard(defi: MonthDefi, members: List<Member>, today: LocalDate, onShare: (() -> Unit)?) {
    val color = defi.draft.color
    Column(
        Modifier.fillMaxWidth().creamGlass(24.dp).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(defi.draft.emoji, fontSize = 34.sp, modifier = Modifier.clearAndSetSemantics { })
            Column(Modifier.weight(1f)) {
                Text(defi.draft.title, color = Color(0xFF3A2A1A), fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    defi.took(members).let { took -> pluralStringResource(R.plurals.defi_card_took, took, took, members.size) } + " · " +
                        fr.familia.app.feature.defis.daysLeftLabel(defi, today),
                    color = Color(0xFF6B5A48),
                    fontSize = FamSize.Note,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        if (defi.draft.sentence.isNotBlank()) {
            // The page is where the rule is read in full: no line limit, the size of a text (AUDIT-25, CAD-08).
            Text(defi.draft.sentence, color = Color(0xFF3A2A1A), fontSize = FamSize.Text, lineHeight = 22.sp)
        }
        if (onShare != null) {
            Button(
                onClick = onShare,
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = color.top, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
            ) { Text(defi.draft.button, fontSize = FamSize.Lead, fontWeight = FontWeight.ExtraBold) }
        }
    }
}

/** « LE MOIS PROCHAIN · JANVIER » (l'admin, 30/11 22 h 59): 96 dp at least, a colored band of 84 dp at least, no description, no button. */
@Composable
private fun NextMonthTile(item: DefiItem, month: YearMonth) {
    val color = item.draft.color
    val monthName = month.month.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.FRENCH)
    Box(
        Modifier.fillMaxWidth().heightIn(min = 96.dp).creamGlass(24.dp).padding(6.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                // At least, not exactly: a title on 2 lines at 200 % is not cut (AUDIT-25, CAD-24).
                .heightIn(min = 84.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(color.top, color.bottom)))
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(item.draft.emoji, fontSize = 44.sp, modifier = Modifier.clearAndSetSemantics { })
            Box(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.defis_page_next_month, monthName).uppercase(),
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = FamSize.Note,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                )
                Text(item.draft.title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * « Notre forêt » (l'admin, 30/11 22 h 58): a full tree for each year over, side by side, the oldest
 * on the left, and the tree of this year below. A touch opens a tree as it was at the end of its year.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ForestContent(state: DefisPageState, onTree: (Int) -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            "🌲 " + stringResource(R.string.defis_page_forest),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() },
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            state.forest.forEach { year ->
                val species = DefiTreeSpecies.ofYear(year.index)
                val label = stringResource(R.string.defis_forest_year, stringResource(species.nameRes), year.start.year, year.end.year)
                Column(
                    Modifier.width(150.dp).clip(RoundedCornerShape(20.dp)).clickable(onClickLabel = label) { onTree(year.index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    DefiTreeDrawing(species, 12, year.fruitedStages, year.animals, onAnimalTap = { onTree(year.index) }, modifier = Modifier.fillMaxWidth())
                    Text("${year.start.year}-${year.end.year}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(stringResource(R.string.defis_forest_now), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        DefiTreeDrawing(state.species, state.year.stage, state.year.fruitedStages, state.year.animals, onAnimalTap = {}, modifier = Modifier.fillMaxWidth(0.6f))
    }
}
