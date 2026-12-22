package fr.familia.app.feature.recipes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Article
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.model.Recipe
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ClayLink
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.FormSubmitButton
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassCard
import fr.familia.app.core.ui.GlassEmptyState
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.GlassSection
import fr.familia.app.core.ui.creamGlass
import fr.familia.app.core.ui.elidedStringResource
import fr.familia.app.core.ui.form.FormTile
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp

/**
 * One recipe (R4, R5): its card (title, « De … », category and tags, story), the photos of the
 * dish, its ingredients, then its steps, numbered. Only its author changes or removes it
 * (DESIGN-173). Stateless.
 */
@Composable
fun RecipeDetailScreen(
    state: RecipeDetailUiState,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    onBack: () -> Unit,
    /** The photos of the dish, given by the route (none in previews). */
    photos: (@Composable () -> Unit)? = null,
    /** The comments under the recipe, given by the route. */
    comments: @Composable () -> Unit = {},
    onShare: () -> Unit = {},
    /** The switch recipeBook (récit 47): the little story. */
    bookOn: Boolean = false,
    /** « ♥ » in the bar (liste v2): marks the recipe for the pill « ♥ Favorites ». */
    onFavorite: () -> Unit = {},
    onRetry: () -> Unit = {},
) {
    // The photo of the theme behind, the cream rounds and glass tiles (habillage verre, l'admin 01/12).
    GlassPage(
        title = stringResource(R.string.recipe_title),
        onBack = onBack,
        actions = {
            val favorite = (state as? RecipeDetailUiState.Ready)?.isFavorite
            if (favorite != null) FavoriteButton(favorite, onFavorite)
            // At hand on a long recipe too (FAM-21).
            if ((state as? RecipeDetailUiState.Ready)?.canManage == true) {
                IconButton(onClick = onEdit, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Outlined.Edit, contentDescription = stringResource(R.string.recipe_edit))
                }
            }
            HelpButton(ScreenHelp.Recipes)
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state) {
                RecipeDetailUiState.Loading, RecipeDetailUiState.Removed -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                RecipeDetailUiState.Error -> ErrorState(
                    onRetry = onRetry,
                    modifier = Modifier.padding(ClaySpacing.screen).creamGlass(),
                    title = stringResource(R.string.recipe_error_title),
                )
                RecipeDetailUiState.Missing -> GlassEmptyState(
                    icon = Icons.Outlined.Restaurant,
                    title = stringResource(R.string.recipe_missing_title),
                    body = stringResource(R.string.recipe_missing_body),
                )
                is RecipeDetailUiState.Ready -> Content(state, onEdit, onRemove, onShare, photos, comments, bookOn)
            }
        }
    }
}

/** « ♥ »: a toggle read « Favorite, on/off » by TalkBack, red when marked. */
@Composable
private fun FavoriteButton(on: Boolean, onClick: () -> Unit) {
    IconToggleButton(checked = on, onCheckedChange = { onClick() }, modifier = Modifier.size(56.dp)) {
        Icon(
            if (on) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
            contentDescription = stringResource(R.string.recipe_favorite),
            tint = if (on) MaterialTheme.colorScheme.error else LocalContentColor.current,
        )
    }
}

@Composable
private fun Content(
    state: RecipeDetailUiState.Ready,
    onEdit: () -> Unit,
    onRemove: () -> Unit,
    onShare: () -> Unit,
    photos: (@Composable () -> Unit)?,
    comments: @Composable () -> Unit,
    bookOn: Boolean,
) {
    val recipe = state.recipe
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ClaySpacing.screen, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(ClaySpacing.between),
    ) {
        // R4: the title, « De … · Pour 6 personnes », the category then the tags, and the little story.
        GlassCard {
            val muted = MaterialTheme.colorScheme.onSurfaceVariant
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(recipe.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.semantics { heading() })
                val servings = recipe.servings?.let { pluralStringResource(R.plurals.recipe_servings, it, it) }
                val minutes = recipe.minutes?.let { recipeDuration(it) }
                val line = listOfNotNull(state.origin?.let { elidedStringResource(R.string.recipe_from, it) }, servings, minutes).joinToString(" · ")
                if (line.isNotEmpty()) Text(line, style = MaterialTheme.typography.bodyLarge, color = muted)
                RecipeChips(recipe)
                if (bookOn && recipe.story.isNotBlank()) {
                    Text(stringResource(R.string.recipe_story_quote, recipe.story.trim()), style = MaterialTheme.typography.bodyLarge, fontStyle = FontStyle.Italic, color = muted)
                }
            }
        }
        // Nothing to see and nothing to add: no empty card (FAM-30).
        if (photos != null) GlassSection(stringResource(R.string.recipe_photos_title)) { photos() }
        // What to buy comes first in the kitchen: the point of the screen (DESIGN-11).
        // Tiles with an icon, as in the form (refonte lot 4).
        FormTile(Icons.AutoMirrored.Outlined.FormatListBulleted, stringResource(R.string.recipe_ingredients), Modifier.fillMaxWidth()) {
            recipe.ingredientLines.forEach { line -> Line("•", line) }
        }
        FormTile(Icons.AutoMirrored.Outlined.Article, stringResource(R.string.recipe_steps), Modifier.fillMaxWidth()) {
            recipe.stepLines.forEachIndexed { index, line -> Line("${index + 1}.", line) }
        }
        GlassCard {
            Text(stringResource(R.string.recipe_written_by, state.authorName ?: recipe.authorName), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            // Sent as a text, never with the photos (carte EXPERT-6).
            ClayLink(stringResource(R.string.recipe_share), onClick = onShare)
        }
        GlassSection(stringResource(R.string.recipe_comments_title)) { comments() }
        if (state.canManage) {
            // The one button of the screen, style D (verre crème, 56 dp), like the forms (l'admin 01/12).
            FormSubmitButton(stringResource(R.string.recipe_edit), onClick = onEdit)
            if (state.removeFailed) GlassCard {
                Text(stringResource(R.string.recipe_remove_failed), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }
            RemoveButton(recipe.title, onRemove)
        } else {
            // R5: nobody else, not even the admin principal, changes it (DESIGN-173).
            AuthorOnlyNote()
        }
    }
}

/** The category first, filled, then the free tags (règle 16 du brief); read as one line by TalkBack. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipeChips(recipe: Recipe) {
    val category = stringResource(recipe.category.look.labelRes)
    // « Dessert » then « dessert » said the same thing twice (FAM-20).
    val tags = recipe.tags.filterNot { it.equals(category, ignoreCase = true) }
    val all = listOf(category) + tags
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.clearAndSetSemantics { contentDescription = all.joinToString(", ") },
    ) {
        Chip(category, filled = true)
        tags.forEach { Chip(it, filled = false) }
    }
}

@Composable
private fun Chip(text: String, filled: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(50),
        color = if (filled) colors.primary else colors.secondaryContainer,
        contentColor = if (filled) colors.onPrimary else colors.onSecondaryContainer,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
    }
}

/** « 🔒 Seule la personne qui l'a notée peut la modifier ou la retirer. » */
@Composable
private fun AuthorOnlyNote() {
    GlassCard {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(R.string.recipe_author_only), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun Line(mark: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(mark, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.widthIn(min = 24.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun RemoveButton(title: String, onRemove: () -> Unit) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    // At the very bottom, white with the red edge of the glass pages (habillage verre).
    GlassButton(stringResource(R.string.recipe_remove), onClick = { confirm = true }, danger = true, modifier = Modifier.fillMaxWidth())
    if (confirm) {
        FamConfirmDialog(
            title = stringResource(R.string.recipe_remove_title, title),
            body = stringResource(R.string.recipe_remove_body),
            confirm = stringResource(R.string.dialog_remove_recipe),
            danger = true,
            onConfirm = { confirm = false; onRemove() },
            onDismiss = { confirm = false },
        )
    }
}

internal fun previewRecipeDetail(canManage: Boolean = true) =
    RecipeDetailUiState.Ready(previewRecipes().first(), "Mamie Jeanne", canManage, authorName = "Camille")

@FamiliaPreviews
@Composable
private fun RecipeDetailPreview() {
    FamiliaTheme { Surface { RecipeDetailScreen(previewRecipeDetail(), {}, {}, {}, bookOn = true) } }
}

@FamiliaPreviews
@Composable
private fun RecipeDetailOtherPreview() {
    FamiliaTheme { Surface { RecipeDetailScreen(previewRecipeDetail(canManage = false), {}, {}, {}) } }
}
