package fr.familia.app.feature.recipes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.os.bundleOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.album.AlbumPhotosSection
import fr.familia.app.core.album.AlbumPhotosViewModel
import fr.familia.app.core.album.AlbumSends
import fr.familia.app.core.album.rememberPhotoActions
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.family.openInFamily
import fr.familia.app.core.family.otherFamiliesOf
import fr.familia.app.core.mention.mentionGroups
import fr.familia.app.core.model.Member
import fr.familia.app.core.notifications.FamiliaMessagingService
import fr.familia.app.core.photo.backgroundPhotoSender
import fr.familia.app.core.share.shareText
import fr.familia.app.core.ui.elide
import fr.familia.app.core.viewas.LocalViewAs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

@Composable
fun RecipesRoute(
    container: AppContainer?,
    memberId: String?,
    currentMemberId: String,
    onOpen: (String) -> Unit,
    onAdd: () -> Unit,
    onBack: () -> Unit,
    onMakeBook: () -> Unit = {},
) {
    val viewModel: RecipesViewModel = viewModel(
        key = "recipes-$memberId",
        factory = viewModelFactory {
            initializer { RecipesViewModel(container?.recipeRepository, container?.memberRepository, memberId, currentMemberId) }
        },
    )
    // Plusieurs familles (récit 145): the recipes of the member's other families too, on the whole book.
    LaunchedEffect(container, currentMemberId, memberId) {
        if (memberId == null) loadOtherRecipes(container, currentMemberId)?.let { (open, sources) -> viewModel.setOtherFamilies(open, sources) }
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val elsewhere = recipesElsewhere(state as? RecipesUiState.Ready, container?.openFamilyId)
    // Also on a member's list, as in the prototype (R3): the book always offers the whole carnet.
    // Not in « Voir comme »: the book would leave with the photo rights of the member looked at.
    val bookOn = LocalViewAs.current.viewed == null
    val photos = container?.albumPhotoRepository
    val photoOf = remember(photos) {
        { recipeId: String ->
            photos?.observePhotos(recipePhotoFolder(recipeId))?.map { it.firstOrNull() }?.catch { emit(null) } ?: flowOf(null)
        }
    }
    RecipesScreen(
        state,
        viewModel::search,
        { id ->
            val familyId = elsewhere[id]
            if (familyId == null) onOpen(id) else openInFamily(context, container, familyId, bundleOf(FamiliaMessagingService.EXTRA_RECIPE_ID to id))
        },
        onAdd,
        onBack,
        onMakeBook = if (bookOn) onMakeBook else null,
        onCategory = viewModel::pickCategory,
        onFavorites = viewModel::pickFavorites,
        onAuthors = viewModel::pickAuthors,
        onClear = viewModel::clearFilters,
        photoOf = photoOf,
        onRetry = viewModel::retry,
    )
}

/** A removed recipe closes its page. */
@Composable
fun RecipeDetailRoute(container: AppContainer?, currentMember: Member, recipeId: String, onEdit: () -> Unit, onBack: () -> Unit) {
    val viewModel: RecipeDetailViewModel = viewModel(
        key = "recipe-$recipeId",
        factory = viewModelFactory {
            initializer { RecipeDetailViewModel(container?.recipeRepository, container?.memberRepository, currentMember.id, recipeId) }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state) { if (state == RecipeDetailUiState.Removed) onBack() }
    val appContext = LocalContext.current.applicationContext
    val album: AlbumPhotosViewModel = viewModel(
        key = "recipe-photos-$recipeId",
        factory = viewModelFactory {
            initializer {
                val recipes = container?.recipeRepository
                val members = container?.memberRepository
                AlbumPhotosViewModel(
                    photos = container?.albumPhotoRepository,
                    rights = if (recipes != null && members != null) recipePhotoRights(recipes, members, recipeId, currentMember.id) else null,
                    uploader = container?.photoUploader,
                    storage = container?.photoStorage,
                    currentMemberId = currentMember.id,
                    folder = recipePhotoFolder(recipeId),
                    maxPerMember = RECIPE_PHOTOS,
                    savedState = createSavedStateHandle(),
                    sends = AlbumSends.shared,
                    background = backgroundPhotoSender(container, appContext),
                )
            }
        },
    )
    val photos by album.uiState.collectAsStateWithLifecycle()
    val actions = rememberPhotoActions(album)
    val commentsViewModel: RecipeCommentsViewModel = viewModel(
        key = "recipe-comments-$recipeId",
        factory = viewModelFactory {
            initializer {
                RecipeCommentsViewModel(
                    container?.recipeRepository,
                    container?.memberRepository,
                    currentMember.id,
                    recipeId,
                    savedState = createSavedStateHandle(),
                )
            }
        },
    )
    val comments by commentsViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val labels = RecipeShareLabels(
        ingredients = stringResource(R.string.recipe_ingredients),
        steps = stringResource(R.string.recipe_steps),
        from = { elide(context.getString(R.string.recipe_from, it)) },
        servings = { context.resources.getQuantityString(R.plurals.recipe_servings, it, it) },
    )
    val chooser = stringResource(R.string.recipe_share_chooser)
    RecipeDetailScreen(
        state = state,
        onEdit = onEdit,
        onRemove = viewModel::remove,
        onRetry = viewModel::retry,
        onBack = onBack,
        photos = if (!photos.canAdd && photos.photos.isEmpty()) null else ({
            val empty = if (photos.canAdd) R.string.recipe_photos_empty_author else R.string.recipe_photos_empty
            AlbumPhotosSection(photos, actions, stringResource(empty), showSeeAll = false)
        }),
        comments = { RecipeCommentsSection(comments, commentsViewModel::type, commentsViewModel::send, commentsViewModel::remove, mentionGroups(currentMember)) },
        onShare = {
            (state as? RecipeDetailUiState.Ready)?.let { ready -> shareText(context, recipeShareText(ready.recipe, ready.origin, labels), chooser) }
        },
        bookOn = true,
        onFavorite = viewModel::toggleFavorite,
    )
}

@Composable
fun RecipeEditRoute(container: AppContainer?, currentMember: Member, recipeId: String?, onSaved: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val viewModel: RecipeEditViewModel = viewModel(
        key = "recipe-edit-$recipeId",
        factory = viewModelFactory {
            initializer {
                RecipeEditViewModel(
                    container?.recipeRepository,
                    container?.memberRepository,
                    currentMember.id,
                    recipeId,
                    savedState = createSavedStateHandle(),
                    photos = container?.albumPhotoRepository,
                    uploader = container?.photoUploader,
                    background = backgroundPhotoSender(container, context),
                )
            }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state) { (state as? RecipeEditUiState.Done)?.let { onSaved(it.recipeId) } }
    RecipeEditScreen(
        state,
        viewModel::update,
        viewModel::save,
        onBack,
        showStory = true,
        photos = RecipeEditPhotoActions(viewModel::addPhotos, viewModel::removePhoto),
    )
}

/** The other families of the member, with their recipes; null for a member of one family. */
private suspend fun loadOtherRecipes(container: AppContainer?, currentMemberId: String): Pair<FamilyTag, List<RecipesSource>>? {
    val me = try {
        container?.memberRepository?.observeFamily()?.first()?.members?.firstOrNull { it.id == currentMemberId }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    } ?: return null
    val (open, others) = otherFamiliesOf(container, me) ?: return null
    val sources = others.mapNotNull { other ->
        val recipes = other.container.recipeRepository ?: return@mapNotNull null
        val members = other.container.memberRepository ?: return@mapNotNull null
        RecipesSource(other.tag, recipes, members)
    }
    return if (sources.isEmpty()) null else open to sources
}

/**
 * Plusieurs familles (récit 145): the recipes of another family than [openFamilyId], by id, with
 * their family; a tap opens that family, then the recipe. Empty for a member of one family.
 */
internal fun recipesElsewhere(state: RecipesUiState.Ready?, openFamilyId: String?): Map<String, String> =
    state?.rows.orEmpty()
        .mapNotNull { row -> row.family?.id?.takeIf { it != openFamilyId }?.let { row.recipe.id to it } }
        .toMap()
