package fr.familia.app.feature.recipes

import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.ui.SkeletonPage
import fr.familia.app.core.theme.FamEmoji
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.Recipe
import fr.familia.app.core.model.RecipeCategory
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.LocalPhotoTheme
import fr.familia.app.core.theme.PhotoTitleShadow
import fr.familia.app.core.theme.inRunningFont
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.FamiliaFab
import fr.familia.app.core.ui.FamiliaFabDefaults
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.FormSubmitButton
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.HouseholdMemberPicker
import fr.familia.app.core.ui.PickGroup
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.isVeryLargeText
import fr.familia.app.core.ui.rememberFabScroll
import fr.familia.app.core.ui.usefulTextMaxLines
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * The recipe book, liste v2 (validée par l'admin le 30/11, design/recettes/v2/): the photo of the
 * theme and the cream glass of the Planning, a search field (name or ingredient) with « 👥 Qui » on
 * its right, the pills of the types of dish, then one card per recipe. All the filters add up; the
 * ✕ of the field clears them all. A recipe is added only with the floating button « ＋ Nouvelle
 * recette » (style D), on the book and on my own list (règle 19 du brief). Also the recipes a
 * member noted, from their profile (R3), without « Qui ». Stateless.
 */
@Composable
fun RecipesScreen(
    state: RecipesUiState,
    onSearch: (String) -> Unit,
    onOpen: (recipeId: String) -> Unit,
    onAdd: () -> Unit,
    onBack: () -> Unit,
    /** « Faire le livre de recettes », with the switch recipeBook (récit 47); null hides it. */
    onMakeBook: (() -> Unit)? = null,
    onCategory: (RecipeCategory?) -> Unit = {},
    /** « ♥ Favorites »: true shows only the recipes I marked. */
    onFavorites: (Boolean) -> Unit = {},
    onAuthors: (Set<String>) -> Unit = {},
    onClear: () -> Unit = {},
    /** The first photo of the dish, for its card; none shows the emoji of its type. */
    photoOf: (recipeId: String) -> Flow<AlbumPhoto?> = { flowOf(null) },
    onRetry: () -> Unit = {},
) {
    val ready = state as? RecipesUiState.Ready
    val member = ready?.memberName
    val fab = rememberFabScroll()
    GlassPage(
        title = if (member != null) elidedStringResource(R.string.recipes_from_title, member) else stringResource(R.string.recipes_family_title),
        onBack = onBack,
        modifier = Modifier.nestedScroll(fab.connection),
        actions = { HelpButton(ScreenHelp.Recipes) },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                RecipesUiState.Loading -> SkeletonPage()
                RecipesUiState.Failed -> ErrorState(
                    onRetry = onRetry,
                    modifier = Modifier.padding(16.dp).creamGlass(),
                    title = stringResource(R.string.recipes_error_title),
                )
                is RecipesUiState.Ready -> if (state.total == 0 && !state.isMemberList) {
                    EmptyBook(Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                } else {
                    RecipeList(state, onSearch, onOpen, onMakeBook, onCategory, onFavorites, onAuthors, onClear, photoOf)
                }
            }
            if (ready != null && ready.canAdd) {
                FamiliaFab(
                    stringResource(R.string.recipes_add),
                    onClick = onAdd,
                    expanded = fab.expanded,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(FamiliaFabDefaults.Margin),
                )
            }
        }
    }
}

/** Écran 1: the empty book, one cream card; « Nouvelle recette » is the floating button. */
@Composable
private fun EmptyBook(modifier: Modifier = Modifier) {
    GlassInk {
        Column(
            modifier = modifier.fillMaxWidth().creamGlass().padding(horizontal = 20.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(88.dp).clip(CircleShape).background(DishTile).clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) { Text("🍽️", fontSize = FamEmoji.Tile) }
            Text(
                stringResource(R.string.recipes_empty_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.recipes_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = GlassColors.Soft,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun RecipeList(
    state: RecipesUiState.Ready,
    onSearch: (String) -> Unit,
    onOpen: (String) -> Unit,
    onMakeBook: (() -> Unit)?,
    onCategory: (RecipeCategory?) -> Unit,
    onFavorites: (Boolean) -> Unit,
    onAuthors: (Set<String>) -> Unit,
    onClear: () -> Unit,
    photoOf: (String) -> Flow<AlbumPhoto?>,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val rows = state.rows
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        // Room at the bottom so the add button never hides the last recipe.
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = FamiliaFabDefaults.ListBottomSpace),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "search") {
            if (isVeryLargeText()) {
                // The field keeps the whole width: its hint took 3 lines beside « Par qui » (FAM-115).
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchField(state, onSearch, onClear, Modifier.fillMaxWidth())
                    if (state.people.isNotEmpty()) WhoButton(state.authorIds.size) { picking = true }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SearchField(state, onSearch, onClear, Modifier.weight(1f))
                    if (state.people.isNotEmpty()) WhoButton(state.authorIds.size) { picking = true }
                }
            }
        }
        item(key = "pills") { CategoryPills(state.categories, state.category, state.favorites, onCategory, onFavorites) }
        if (state.isFiltered && state.total > 0) {
            item(key = "count") {
                // White and shadowed on the photo, as the title; the usual ink on a plain theme.
                val onPhoto = LocalPhotoTheme.current != null
                Text(
                    pluralStringResource(R.plurals.recipes_found, rows.size, rows.size),
                    color = if (onPhoto) Fam.OnDark else MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.bodyMedium.copy(shadow = if (onPhoto) PhotoTitleShadow else null),
                    modifier = Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
        if (state.total == 0) {
            item(key = "empty") { MemberEmpty(state) }
        }
        items(rows, key = { row -> row.family?.let { "${it.id}/${row.recipe.id}" } ?: row.recipe.id }) { row -> RecipeCard(row, photoOf) { onOpen(row.recipe.id) } }
        if (state.isFiltered && state.total > 0) {
            item(key = "none") {
                val note = when {
                    rows.isNotEmpty() -> R.string.recipes_nothing_else
                    state.favorites && state.query.isBlank() && state.authorIds.isEmpty() -> R.string.recipes_favorites_empty
                    else -> R.string.recipes_none_found_clear
                }
                Note(stringResource(note))
            }
        }
        if (onMakeBook != null && state.total > 0) {
            item(key = "book") { BookCard(onMakeBook) }
        }
    }
    if (picking) {
        WhoSheet(state, onDismiss = { picking = false }, onConfirm = { ids -> onAuthors(ids); picking = false })
    }
}

/** « 🔍 Chercher une recette… », 56 dp (the touch rule of the app), and ✕ to see everything again. */
@Composable
private fun SearchField(state: RecipesUiState.Ready, onSearch: (String) -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier) {
    val focus = LocalFocusManager.current
    val hint = stringResource(if (state.isMemberList) R.string.recipes_search_member else R.string.recipes_search_hint)
    Row(
        modifier = modifier
            .heightIn(min = 56.dp)
            .shadow(4.dp, FamRadius.ButtonShape, clip = false)
            .clip(FamRadius.ButtonShape)
            .background(GlassColors.Cream)
            .padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Outlined.Search, contentDescription = null, tint = GlassColors.Soft, modifier = Modifier.size(22.dp))
        Box(Modifier.weight(1f).padding(horizontal = 10.dp), contentAlignment = Alignment.CenterStart) {
            if (state.query.isEmpty()) {
                Text(hint, color = GlassColors.Soft, fontWeight = FontWeight.Bold, fontSize = FamSize.Body, maxLines = usefulTextMaxLines(), overflow = TextOverflow.Ellipsis, modifier = Modifier.clearAndSetSemantics {})
            }
            BasicTextField(
                value = state.query,
                onValueChange = onSearch,
                singleLine = true,
                textStyle = TextStyle(color = GlassColors.Brown, fontWeight = FontWeight.Bold, fontSize = FamSize.Body).inRunningFont(),
                cursorBrush = SolidColor(GlassColors.Brown),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
            )
        }
        if (state.isFiltered) {
            val clear = stringResource(R.string.recipes_clear)
            IconButton(onClick = { onClear(); focus.clearFocus() }, modifier = Modifier.size(56.dp)) {
                Icon(Icons.Outlined.Close, contentDescription = clear, tint = GlassColors.Brown)
            }
        } else {
            // The square is kept only for ✕: empty, it cut the hint « Chercher une rec… » (AUDIT-25, FAM-07).
            Spacer(Modifier.width(16.dp))
        }
    }
}

/** « 👥 Qui », always beside the search; brown with « Qui · N » when some are ticked. */
@Composable
private fun WhoButton(count: Int, onClick: () -> Unit) {
    val on = count > 0
    val label = if (on) stringResource(R.string.recipes_who_count, count) else stringResource(R.string.recipes_who)
    val description = stringResource(R.string.recipes_who_description)
    Column(
        modifier = Modifier
            .heightIn(min = 56.dp)
            .widthIn(min = 56.dp)
            .shadow(4.dp, FamRadius.ButtonShape, clip = false)
            .clip(FamRadius.ButtonShape)
            .background(if (on) GlassColors.Brown else GlassColors.Cream)
            .clickable(role = Role.Button, onClickLabel = description, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = "$description, $label" }
            .padding(horizontal = 14.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("👥", fontSize = FamSize.Body)
        Text(label, color = if (on) Fam.OnDark else GlassColors.Brown, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Note)
    }
}

/** « Toutes », then one pill per type of dish (44 dp, side by side); the one chosen is brown. */
@Composable
private fun CategoryPills(
    categories: List<RecipeCategory>,
    chosen: RecipeCategory?,
    favorites: Boolean,
    onCategory: (RecipeCategory?) -> Unit,
    onFavorites: (Boolean) -> Unit,
) {
    // The pill chosen is always on screen, also when it was chosen before (FAM-06, AUDIT-36).
    val list = rememberLazyListState()
    val at = when {
        favorites -> categories.size + 1
        chosen != null -> categories.indexOf(chosen) + 1
        else -> 0
    }
    LaunchedEffect(at) {
        val shown = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == at }
        val whole = shown != null && shown.offset >= 0 && shown.offset + shown.size <= list.layoutInfo.viewportEndOffset
        if (!whole) list.animateScrollToItem(at)
    }
    LazyRow(state = list, horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = PaddingValues(vertical = 2.dp)) {
        item(key = "all") { Pill(stringResource(R.string.recipes_all), chosen == null && !favorites) { onCategory(null) } }
        items(categories, key = { it.key }) { category ->
            Pill(stringResource(category.pillRes), chosen == category) { onCategory(if (chosen == category) null else category) }
        }
        item(key = "favorites") { Pill(stringResource(R.string.recipes_favorites), favorites) { onFavorites(!favorites) } }
    }
}

/** The short names of the pills: « Apéros » as on the mock-up, then the chapters of the book. */
private val RecipeCategory.pillRes: Int
    get() = if (this == RecipeCategory.Aperitif) R.string.recipe_pill_aperitif else look.chapterRes

@Composable
private fun Pill(text: String, on: Boolean, onClick: () -> Unit) {
    // 44 dp drawn as on the mock-up, in a touch area of 56 dp (the rule of the app).
    Box(
        modifier = Modifier
            .heightIn(min = 56.dp)
            .clip(FamRadius.ButtonShape)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics { selected = on },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(if (on) GlassColors.Brown else GlassColors.Cream.copy(alpha = 0.94f))
                // On the cream page the pill had no edge at all (1,01:1).
                .then(if (on) Modifier else Modifier.border(1.5.dp, Fam.Edge, RoundedCornerShape(22.dp)))
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(text, color = if (on) Fam.OnDark else GlassColors.Brown, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Note)
        }
    }
}

/** A recipe: the photo of the dish (or the emoji of its type), its title, « 6 personnes », « Ajoutée par … ». */
@Composable
private fun RecipeCard(row: RecipeRow, photoOf: (String) -> Flow<AlbumPhoto?>, onClick: () -> Unit) {
    val recipe = row.recipe
    val photoFlow = remember(recipe.id, photoOf) { photoOf(recipe.id) }
    val photo by photoFlow.collectAsStateWithLifecycle(initialValue = null)
    val servings = recipe.servings?.let { pluralStringResource(R.plurals.recipe_servings, it, it) }
    val minutes = recipe.minutes?.let { recipeDuration(it) }
    // The tags are on its page: here they read like parts (« Pour 4 personnes · hiver », FAM-22).
    val details = listOfNotNull(servings, minutes).joinToString(" · ")
    GlassInk {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .creamGlass(20.dp)
                .clickable(onClickLabel = stringResource(R.string.recipes_open), onClick = onClick)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(72.dp).clip(FamRadius.CardShape).background(DishTile).clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                val current = photo
                if (current != null) {
                    StorageImage(current.thumbnailPath, null, Modifier.fillMaxSize())
                } else {
                    Text(recipe.category.look.emoji, fontSize = FamEmoji.Row)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(recipe.title, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Lead, color = GlassColors.Brown)
                if (details.isNotEmpty()) Text(details, fontWeight = FontWeight.Bold, fontSize = FamSize.Note, color = GlassColors.Soft)
                row.addedBy?.let { Text(stringResource(R.string.recipes_added_by, it), fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Note, color = GlassColors.Orange) }
                row.family?.let { fr.familia.app.feature.families.FamilyMark(it) }
            }
        }
    }
}

/** A short line on the glass (« Rien d'autre ne correspond… »). */
@Composable
private fun Note(text: String) {
    GlassInk {
        Text(
            text,
            fontWeight = FontWeight.Bold,
            fontSize = FamSize.Text,
            color = GlassColors.Soft,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().creamGlass(20.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
}

/** R3b: a member who has not noted any recipe yet, or myself. */
@Composable
private fun MemberEmpty(state: RecipesUiState.Ready) {
    val title = if (state.isMine) stringResource(R.string.recipes_mine_empty_title) else stringResource(R.string.recipes_member_empty_title, state.memberName.orEmpty())
    val body = if (state.isMine) stringResource(R.string.recipes_mine_empty_body) else stringResource(R.string.recipes_member_empty_body)
    GlassInk {
        Column(
            Modifier.fillMaxWidth().creamGlass().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text("📖", style = MaterialTheme.typography.headlineLarge, modifier = Modifier.clearAndSetSemantics {})
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = GlassColors.Soft, textAlign = TextAlign.Center)
        }
    }
}

/** « Faire le livre de recettes », at the end of the list (R2, R3). */
@Composable
private fun BookCard(onClick: () -> Unit) {
    GlassInk {
        Row(
            modifier = Modifier.fillMaxWidth().creamGlass(20.dp).clickable(role = Role.Button, onClickLabel = stringResource(R.string.recipe_book_open), onClick = onClick).padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                Modifier.size(72.dp).clip(FamRadius.CardShape).background(DishTile).clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) { Text("📚", fontSize = FamEmoji.Row) }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.recipe_book_open), fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Lead)
                Text(stringResource(R.string.recipe_book_open_body), fontSize = FamSize.Note, color = GlassColors.Soft)
            }
        }
    }
}

/**
 * Écran 4, « Recettes de qui ? »: the members by household (règle de l'admin du 17/11), ticking a
 * household ticks all of its members, then « Voir N recettes ». Nothing ticked: everyone's.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WhoSheet(state: RecipesUiState.Ready, onDismiss: () -> Unit, onConfirm: (Set<String>) -> Unit) {
    var ticked by rememberSaveable { mutableStateOf(state.authorIds.toList()) }
    val selected = ticked.toSet()
    val count = state.countFor(selected)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = GlassColors.Cream,
        contentColor = GlassColors.Brown,
    ) {
        GlassInk {
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp)) {
                Text(
                    stringResource(R.string.recipes_who_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                )
                Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                    WhoPicker(state.people, state.recipeCounts, selected) { ticked = it.toList() }
                }
                FormSubmitButton(
                    pluralStringResource(R.plurals.recipes_who_see, count, count),
                    onClick = { onConfirm(selected) },
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun WhoPicker(people: List<PickGroup>, counts: Map<String, Int>, selected: Set<String>, onChange: (Set<String>) -> Unit) {
    val none = stringResource(R.string.recipes_who_none)
    val labels = people.flatMap { it.members }.associate { member ->
        val n = counts[member.id] ?: 0
        member.id to if (n == 0) "${member.firstName} · $none" else pluralStringResource(R.plurals.recipes_who_member, n, member.firstName, n)
    }
    HouseholdMemberPicker(groups = people, selected = selected, onChange = onChange, label = { labels[it.id] ?: it.firstName })
}

/** The soft caramel behind the emoji or photo of a dish (maquette .ph2). */
private val DishTile = Color(0xFFF0D9B8)

/** Fictional recipes for previews and screenshots. */
internal fun previewRecipes(): List<Recipe> = listOf(
    Recipe("1", "Gâteau aux pommes", "Mamie Jeanne", null, 6, "4 pommes\n150 g de farine\n3 œufs\n100 g de sucre", "Préchauffer le four à 180 °C.\nCouper les pommes en lamelles.\nMélanger la farine, les œufs et le sucre.\nAjouter les pommes et cuire 40 minutes.", listOf("dessert", "goûter"), "a", "Camille", null, category = RecipeCategory.Dessert, minutes = 45),
    Recipe("2", "Soupe de potiron", "", null, 4, "1 potiron\n2 pommes de terre\n1 oignon", "Couper les légumes.\nCuire 30 minutes.\nMixer.", listOf("hiver"), "b", "Inès", null, category = RecipeCategory.Entree),
    Recipe("3", "Crêpes de la Chandeleur", "", null, null, "250 g de farine\n4 œufs\n50 cl de lait", "Mélanger.\nLaisser reposer une heure.\nCuire à la poêle.", emptyList(), "a", "Camille", null, category = RecipeCategory.Dessert, minutes = 45),
    Recipe("4", "Gratin dauphinois", "", null, 6, "1 kg de pommes de terre\n50 cl de crème", "Trancher.\nCuire 1 h.", listOf("dimanche"), "c", "Noé", null, category = RecipeCategory.Plat),
)

private fun previewMember(id: String, name: String, home: String) =
    Member(id, name, null, null, home, MemberProfile.Adult, isAdmin = false, parentIds = emptyList(), uid = null)

internal fun previewRecipesState(): RecipesUiState.Ready = previewRecipes().let { list ->
    val rows = list.map { RecipeRow(it, it.origin.ifBlank { it.authorName }, it.authorName) }
    RecipesUiState.Ready(
        groupByCategory(rows),
        "",
        list.size,
        people = listOf(
            PickGroup("Les Martin", listOf(previewMember("a", "Camille", "h1"), previewMember("b", "Inès", "h1"))),
            PickGroup("Les Bernard", listOf(previewMember("c", "Noé", "h2"))),
        ),
        recipeCounts = mapOf("a" to 2, "b" to 1, "c" to 1),
    )
}

/** Écran 3: « gâteau » typed, Desserts chosen and one member ticked. */
internal fun previewRecipesFilteredState(): RecipesUiState.Ready = previewRecipesState().let { all ->
    val rows = all.rows.filter { it.recipe.id == "1" }
    all.copy(groups = groupByCategory(rows), query = "gâteau", category = RecipeCategory.Dessert, authorIds = setOf("a"))
}

/** Écran 1: the empty book. */
internal fun previewEmptyBookState(): RecipesUiState.Ready = RecipesUiState.Ready(emptyList(), "", 0)

/** R3b: the list of a member who has not noted any recipe. */
internal fun previewMemberEmptyState(): RecipesUiState.Ready = RecipesUiState.Ready(emptyList(), "", 0, memberName = "Inès", canAdd = false)

@FamiliaPreviews
@Composable
private fun RecipesScreenPreview() {
    FamiliaTheme { Surface { RecipesScreen(previewRecipesState(), {}, {}, {}, {}, onMakeBook = {}) } }
}

@FamiliaPreviews
@Composable
private fun RecipesFilteredPreview() {
    FamiliaTheme { Surface { RecipesScreen(previewRecipesFilteredState(), {}, {}, {}, {}) } }
}

@FamiliaPreviews
@Composable
private fun RecipesEmptyBookPreview() {
    FamiliaTheme { Surface { RecipesScreen(previewEmptyBookState(), {}, {}, {}, {}) } }
}

@FamiliaPreviews
@Composable
private fun RecipesMemberEmptyPreview() {
    FamiliaTheme { Surface { RecipesScreen(previewMemberEmptyState(), {}, {}, {}, {}, onMakeBook = {}) } }
}
