package fr.familia.app.feature.recipes

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.data.RecipeRepository
import fr.familia.app.core.data.Reloads
import fr.familia.app.core.family.FamilyTag
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.onStart
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Recipe
import fr.familia.app.core.model.RecipeCategory
import fr.familia.app.core.ui.PickGroup
import fr.familia.app.core.ui.pickGroups
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * A recipe of the list, with whose recipe it is (« De … »: its origin, or who noted it) and
 * [addedBy], who noted it by today's first name (« Ajoutée par … », liste v2).
 */
data class RecipeRow(
    val recipe: Recipe,
    val origin: String?,
    val addedBy: String? = null,
    /** Plusieurs familles (récit 145): the family of the recipe, for a member of several; null otherwise. */
    val family: FamilyTag? = null,
)

/** Another family of a member of several (récit 145): its recipes and members. */
class RecipesSource(val tag: FamilyTag, val recipes: RecipeRepository, val members: MemberRepository)

/** The recipes of another family as read, with its members for « De … » and the search. */
class OtherRecipes(val tag: FamilyTag, val family: Family, val recipes: List<Recipe>)

sealed interface RecipesUiState {
    data object Loading : RecipesUiState
    data object Failed : RecipesUiState

    /**
     * [groups] already filtered by [query], [category] and [authorIds], by category; [total] counts
     * the whole book, or the recipes [memberName] noted when the list comes from the profile of a
     * member. [isMine]: the list of my own recipes. [canAdd]: « Nouvelle recette », only on the
     * book and on my own list (règle 19 du brief).
     *
     * Liste v2 (30/11): [categories] are the pills after « Toutes »; [people], the members by
     * household for « 👥 Qui » (empty on a member's list), with [recipeCounts] by member;
     * [candidates], the recipes found before « Qui », so its window counts « Voir N recettes ».
     */
    data class Ready(
        val groups: List<RecipeGroup>,
        val query: String,
        val total: Int,
        val memberName: String? = null,
        val isMine: Boolean = false,
        val canAdd: Boolean = true,
        val category: RecipeCategory? = null,
        val authorIds: Set<String> = emptySet(),
        val categories: List<RecipeCategory> = PILL_CATEGORIES,
        val people: List<PickGroup> = emptyList(),
        val recipeCounts: Map<String, Int> = emptyMap(),
        val candidates: List<RecipeRow>? = null,
        /** « ♥ Favorites » chosen instead of a type: only the recipes I marked. */
        val favorites: Boolean = false,
    ) : RecipesUiState {
        val rows: List<RecipeRow> get() = groups.flatMap { it.rows }
        val isMemberList: Boolean get() = memberName != null

        /** Something narrows the list: a word, a type of dish or someone. */
        val isFiltered: Boolean get() = query.isNotBlank() || category != null || favorites || authorIds.isNotEmpty()

        /** How many recipes « Qui » would show with [ids] ticked. */
        fun countFor(ids: Set<String>): Int = (candidates ?: rows).count { ids.isEmpty() || it.recipe.authorId in ids }
    }
}

/**
 * The pills of the mock-up (Apéros, Entrées, Plats, Sauces, Desserts, Boissons); Accompagnements
 * and Divers come after, only when the book has some, so no recipe is out of reach.
 */
val PILL_CATEGORIES: List<RecipeCategory> = listOf(
    RecipeCategory.Aperitif, RecipeCategory.Entree, RecipeCategory.Plat,
    RecipeCategory.Sauce, RecipeCategory.Dessert, RecipeCategory.Boisson,
)

fun pillCategories(book: List<Recipe>): List<RecipeCategory> {
    val used = book.mapTo(HashSet()) { it.category }
    return PILL_CATEGORIES + listOf(RecipeCategory.Accompagnement, RecipeCategory.Divers).filter { it in used }
}

/** What narrows the list, besides the words typed. */
private data class RecipeFilters(
    val category: RecipeCategory? = null,
    val authorIds: Set<String> = emptySet(),
    val favorites: Boolean = false,
)

/**
 * The recipe book, grouped by category and filtered as the member types (PRD, récit 38; récit 114),
 * or only the recipes [memberId] noted, from their profile (DESIGN-171). The search of the book
 * also finds a first name; the one of a member's list does not (all are theirs).
 */
class RecipesViewModel(
    recipes: RecipeRepository?,
    members: MemberRepository?,
    private val memberId: String? = null,
    currentMemberId: String? = null,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val filters = MutableStateFlow(RecipeFilters())

    /** Plusieurs familles (récit 145): the open family's mark and the member's other families. */
    private val others = MutableStateFlow<Pair<FamilyTag?, List<RecipesSource>>>(null to emptyList())

    /** The other families of a member of several, found once signed in; never for a member of one. */
    fun setOtherFamilies(open: FamilyTag, sources: List<RecipesSource>) {
        if (memberId == null) others.value = open to sources
    }

    /** The recipes of each other family; a family that cannot be read is left out. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun otherRecipes(): kotlinx.coroutines.flow.Flow<Pair<FamilyTag?, List<OtherRecipes>>> =
        others.flatMapLatest { (openTag, sources) ->
            if (sources.isEmpty()) {
                flowOf(openTag to emptyList())
            } else {
                combine(
                    sources.map { source ->
                        combine(source.recipes.observeRecipes(), source.members.observeFamily()) { list, family -> OtherRecipes(source.tag, family, list) }
                            .onStart<OtherRecipes?> { emit(null) }
                            .catch { e -> if (e is CancellationException) throw e else emit(null) }
                    },
                ) { parts -> openTag to parts.filterNotNull() }
            }
        }

    private val reloads = Reloads()

    /** « Réessayer », or the network is back: a failed read is over, so this starts a new one. */
    fun retry() = reloads.again()

    val uiState: StateFlow<RecipesUiState> =
        if (recipes == null || members == null) {
            MutableStateFlow(RecipesUiState.Ready(emptyList(), "", 0)) // Firebase not configured (previews).
        } else {
            // My hearts; none in « Voir comme » (the rules keep them to their owner) or when unknown.
            val favorites = currentMemberId?.let { me -> recipes.observeFavorites(me).catch { e -> if (e is CancellationException) throw e else emit(emptySet()) } } ?: flowOf(emptySet())
            reloads.states<RecipesUiState>(RecipesUiState.Loading) {
                combine(combine(recipes.observeRecipes(), otherRecipes()) { a, b -> a to b }, members.observeFamily(), query, filters, favorites) { (all, extra), family, q, f, hearts ->
                    val (openTag, elsewhere) = extra
                    val tag = openTag.takeIf { elsewhere.isNotEmpty() }
                    val book = if (memberId == null) all else all.filter { it.authorId == memberId }
                    val memberName = memberId?.let { id -> family.members.firstOrNull { it.id == id }?.firstName ?: book.firstOrNull()?.authorName ?: "" }
                    val isMine = memberId != null && memberId == currentMemberId
                    // « Qui » is only on the whole book: a member's list is already one person.
                    val authorIds = if (memberId == null) f.authorIds else emptySet()
                    val candidates = book
                        .filter { f.category == null || it.category == f.category }
                        .filter { !f.favorites || it.id in hearts }
                        .filter { matches(it, q, family, withNames = memberId == null) }
                        .map { RecipeRow(it, fromLabel(it, family), authorLabel(it, family), tag) } +
                        // Plusieurs familles: the recipes of the other families, without a selector.
                        elsewhere.flatMap { other ->
                            other.recipes
                                .filter { f.category == null || it.category == f.category }
                                .filter { !f.favorites && f.authorIds.isEmpty() }
                                .filter { matches(it, q, other.family) }
                                .map { RecipeRow(it, fromLabel(it, other.family), authorLabel(it, other.family), other.tag) }
                        }
                    val rows = candidates.filter { authorIds.isEmpty() || it.recipe.authorId in authorIds }
                    val me = family.members.firstOrNull { it.id == currentMemberId }
                    val ready: RecipesUiState = RecipesUiState.Ready(
                        groups = groupByCategory(rows),
                        query = q,
                        total = book.size + elsewhere.sumOf { it.recipes.size },
                        memberName = memberName,
                        isMine = isMine,
                        canAdd = memberId == null || isMine,
                        category = f.category,
                        authorIds = authorIds,
                        categories = pillCategories(book + elsewhere.flatMap { it.recipes }),
                        people = if (memberId == null) pickGroups(family.members, family, me?.householdId) else emptyList(),
                        recipeCounts = book.groupingBy { it.authorId }.eachCount(),
                        candidates = candidates,
                        favorites = f.favorites,
                    )
                    ready
                }
                    .catch { e -> if (e is CancellationException) throw e else emit(RecipesUiState.Failed) }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecipesUiState.Loading)
        }

    fun search(text: String) {
        query.value = text
    }

    /** One type of dish, or null for « Toutes ». */
    fun pickCategory(category: RecipeCategory?) {
        filters.value = filters.value.copy(category = category, favorites = false)
    }

    /** « ♥ Favorites », a pill like the types: it takes their place, and again leaves « Toutes ». */
    fun pickFavorites(on: Boolean) {
        filters.value = filters.value.copy(category = null, favorites = on)
    }

    /** The members ticked in « Qui »: only their recipes; none, everyone's. */
    fun pickAuthors(ids: Set<String>) {
        filters.value = filters.value.copy(authorIds = ids)
    }

    /** The ✕ of the search field: the words, the type and « Qui », all at once. */
    fun clearFilters() {
        query.value = ""
        filters.value = RecipeFilters()
    }
}

sealed interface RecipeDetailUiState {
    data object Loading : RecipeDetailUiState

    /** Removed meanwhile. */
    data object Missing : RecipeDetailUiState

    /** Not read (no network, a server error): it may well still be there. */
    data object Error : RecipeDetailUiState

    /** [origin]: « De … », its origin or who noted it; [authorName]: who noted it, by today's first name. */
    data class Ready(
        val recipe: Recipe,
        val origin: String?,
        val canManage: Boolean,
        val removeFailed: Boolean = false,
        val authorName: String? = null,
        /** « ♥ » marked by me; null hides the heart (« Voir comme », or my hearts unreadable). */
        val isFavorite: Boolean? = null,
    ) : RecipeDetailUiState

    data object Removed : RecipeDetailUiState
}

/** One recipe; only its author may change or remove it (DESIGN-173). */
class RecipeDetailViewModel(
    private val recipes: RecipeRepository?,
    members: MemberRepository?,
    private val currentMemberId: String,
    private val recipeId: String,
    private val writeTimeoutMillis: Long = 4_000,
) : ViewModel() {

    private val removal = MutableStateFlow<Boolean?>(null) // null: nothing asked; true: removed; false: failed.

    private val reloads = Reloads()

    /** « Réessayer », or the network is back: a failed read is over, so this starts a new one. */
    fun retry() = reloads.again()

    val uiState: StateFlow<RecipeDetailUiState> =
        if (recipes == null || members == null) {
            MutableStateFlow(RecipeDetailUiState.Missing)
        } else {
            val hearts = recipes.observeFavorites(currentMemberId)
                .map<Set<String>, Set<String>?> { it }
                .catch { e -> if (e is CancellationException) throw e else emit(null) }
            reloads.states<RecipeDetailUiState>(RecipeDetailUiState.Loading) {
                combine(recipes.observeRecipe(recipeId), members.observeFamily(), removal, hearts) { recipe, family: Family, removed, favorites ->
                    val me = family.members.firstOrNull { it.id == currentMemberId }
                    val state: RecipeDetailUiState = when {
                        removed == true -> RecipeDetailUiState.Removed
                        recipe == null || me == null -> RecipeDetailUiState.Missing
                        else -> RecipeDetailUiState.Ready(
                            recipe,
                            fromLabel(recipe, family),
                            canManageRecipe(recipe, me),
                            removed == false,
                            authorLabel(recipe, family),
                            isFavorite = favorites?.let { recipeId in it },
                        )
                    }
                    state
                }
                    .catch { e -> if (e is CancellationException) throw e else emit(RecipeDetailUiState.Error) }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RecipeDetailUiState.Loading)
        }

    /** « ♥ »: marks or unmarks the recipe; offline, Firestore sends it later and shows it at once. */
    fun toggleFavorite() {
        val repo = recipes ?: return
        val ready = uiState.value as? RecipeDetailUiState.Ready ?: return
        val now = ready.isFavorite ?: return
        viewModelScope.launch {
            try {
                withTimeoutOrNull(writeTimeoutMillis) { repo.setFavorite(currentMemberId, recipeId, !now) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Refused (« Voir comme »): the heart stays as the server has it.
            }
        }
    }

    /** Removes the recipe, after the screen asked for confirmation. */
    fun remove() {
        val repo = recipes ?: return
        val ready = uiState.value as? RecipeDetailUiState.Ready ?: return
        if (!ready.canManage) return
        viewModelScope.launch {
            removal.value = try {
                // Offline, the removal waits in Firestore and is sent later.
                withTimeoutOrNull(writeTimeoutMillis) { repo.deleteRecipe(recipeId) }
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                false
            }
        }
    }
}
