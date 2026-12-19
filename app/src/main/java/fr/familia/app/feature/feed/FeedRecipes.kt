package fr.familia.app.feature.feed

import fr.familia.app.core.theme.FamGazetteShapes
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.theme.FamSize
import fr.familia.app.feature.recipes.recipeDuration
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.album.AlbumPhotoRepository
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.data.RecipeRepository
import fr.familia.app.core.data.gazetteThreadId
import fr.familia.app.core.model.Recipe
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.ui.formatTime
import fr.familia.app.feature.recipes.recipePhotoFolder
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/** The recipes added since [since], newest first, [limit] at most; one just sent waits for its server time. */
fun newRecipes(recipes: List<Recipe>, since: Instant, limit: Int): List<Recipe> =
    recipes.filter { it.createdAt?.isBefore(since) == false }
        .sortedWith(compareByDescending<Recipe> { it.createdAt }.thenBy { it.id })
        .take(limit)

/**
 * « Nouvelle recette » (récit 67): the recipes added to the book, read like the Recettes screen
 * (every member reads every recipe), with the photo of the dish and the last comment.
 */
class RecipeFeedSource(
    private val recipes: RecipeRepository,
    private val photos: AlbumPhotoRepository?,
) : FeedSource {
    override fun cards(window: FeedWindow): Flow<List<FeedCard>> =
        recipes.observeRecipes()
            .map { list -> newRecipes(list, window.since, window.limit).map { RecipeFeedCard(it, recipes, photos) } }
            .catch { emit(emptyList()) }
}

class RecipeFeedCard(
    val recipe: Recipe,
    private val recipes: RecipeRepository,
    private val photos: AlbumPhotoRepository?,
) : FeedCard {
    override val key: String = "recipe:${recipe.id}"
    override val at: Instant = recipe.createdAt ?: Instant.EPOCH
    override val authorId: String = recipe.authorId

    /** J'aime on its thread; its comments stay those of the recipe (récit 66). */
    override val social: FeedSocial = FeedSocial(gazetteThreadId(key), own = RecipeOwnComments(recipes, recipe.id), commentable = false)

    @Composable
    override fun Content(context: FeedContext) {
        val navigation = LocalFeedNavigation.current
        val tone = FeedTone.Peach
        val photoFlow = remember(recipe.id, photos) {
            photos?.observePhotos(recipePhotoFolder(recipe.id))?.map { it.firstOrNull() }?.catch { emit(null) } ?: flowOf(null)
        }
        val photo by photoFlow.collectAsStateWithLifecycle(initialValue = null)
        // The « ticket » v2 (spec-tuiles-gazette-v2 §5, 04/12) with the thin band (AUDIT-2, 19/12): the title in serif 20, then the photo rounded 16.
        GazetteMemberTicket(
            member = context.member(recipe.authorId),
            name = context.member(recipe.authorId)?.firstName ?: recipe.authorName,
            subtitle = stringResource(R.string.feed_action_recipe) + " · " + formatTime(at.atZone(FAMILY_ZONE).toLocalTime()),
            emoji = "🍳",
            onOpen = { navigation.onOpenRecipe(recipe.id) },
        ) {
            Text(
                recipe.title,
                style = GazettePostStyle,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val origin = recipe.origin.trim().takeIf { it.isNotEmpty() }?.let { elidedStringResource(R.string.feed_recipe_origin, it) }
            val minutes = recipe.minutes?.let { recipeDuration(it) }
            listOfNotNull(origin, minutes).joinToString(" · ").takeIf { it.isNotEmpty() }?.let { line ->
                Text(line, color = LocalGazettePalette.current.softText, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            // AUDIT-2 (19/12): the title first, under the thin band; the photo keeps its corners 16 and its margins.
            photo?.let {
                Spacer(Modifier.height(10.dp))
                StorageImage(
                    it.thumbnailPath,
                    null,
                    Modifier.fillMaxWidth().height(160.dp).clip(FamGazetteShapes.Photo),
                    contentScale = ContentScale.Crop,
                )
            }
        }
    }
}
