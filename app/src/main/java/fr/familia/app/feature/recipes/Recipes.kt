package fr.familia.app.feature.recipes

import fr.familia.app.core.album.AlbumRights
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.data.RecipeRepository
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Recipe
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.serialization.Serializable
import java.text.Normalizer

/*
 * The recipe book (PRD, récit 38): every member reads every recipe and writes their own. Only
 * its author edits and removes it (récit 114); the rules check the same
 * (firestore.rules, « Carnet de recettes »). Hidden behind Feature.Recipes.
 */

/** [memberId] set: only the recipes this member noted, from their profile (DESIGN-171). */
@Serializable
data class RecipesDestination(val memberId: String? = null)

@Serializable
data class RecipeDetailDestination(val recipeId: String)

/** [recipeId] null: a new recipe. */
@Serializable
data class RecipeEditDestination(val recipeId: String? = null)

/** Only its author changes or removes a recipe; the admin principal has no right on it (récit 114, DESIGN-173). */
fun canManageRecipe(recipe: Recipe, me: Member): Boolean = recipe.authorId == me.id

/** The photos of the dish: records in recipes/{id}/photos, files in Storage under the same folder. */
fun recipePhotoFolder(recipeId: String): String = "recipes/$recipeId"

/** Three photos of the dish are enough; the rules allow places 1 to 3. */
const val RECIPE_PHOTOS = 3

/** Whoever may change the recipe adds and removes its photos; everyone sees them. */
fun recipePhotoRights(recipes: RecipeRepository, members: MemberRepository, recipeId: String, currentMemberId: String): Flow<AlbumRights> =
    combine(recipes.observeRecipe(recipeId), members.observeFamily()) { recipe, family ->
        val me = family.members.firstOrNull { it.id == currentMemberId }
        val manages = recipe != null && me != null && canManageRecipe(recipe, me)
        AlbumRights(me = me.takeIf { recipe != null }, canAdd = manages, canManage = manages)
    }

/** Whose recipe it is: the first name of the member, or the free origin. */
fun originLabel(recipe: Recipe, family: Family): String? =
    recipe.originMemberId?.let { id -> family.members.firstOrNull { it.id == id }?.firstName }
        ?: recipe.origin.trim().takeIf { it.isNotEmpty() }

/** Lower case, without accents, so « creme » finds « Crème ». */
fun searchKey(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()

/** Who noted the recipe: their first name today, or the name saved with it. */
fun authorLabel(recipe: Recipe, family: Family): String =
    family.members.firstOrNull { it.id == recipe.authorId }?.firstName ?: recipe.authorName

/** « De … » on a recipe (règle 17 du brief): its origin, or else who noted it. */
fun fromLabel(recipe: Recipe, family: Family): String = originLabel(recipe, family) ?: authorLabel(recipe, family)

/**
 * True when every word of [query] is in the title, the tags or the ingredients, and with
 * [withNames] also the origin (« De … ») or who noted it (« Notée par … »): a first name finds the
 * recipes of that member. A member's own list searches without names (all are theirs).
 */
fun matches(recipe: Recipe, query: String, family: Family, withNames: Boolean = true): Boolean {
    val words = searchKey(query).split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return true
    val names = if (withNames) listOfNotNull(originLabel(recipe, family), authorLabel(recipe, family)) else emptyList()
    val parts = listOf(recipe.title, recipe.ingredients) + names
    val haystack = searchKey(parts.plus(recipe.tags).joinToString(" "))
    return words.all { it in haystack }
}

/**
 * The recipe as a plain text for the share sheet: title, origin, parts, ingredients and numbered
 * steps. Never the photos, so no child appears outside the app (carte EXPERT-6).
 */
fun recipeShareText(recipe: Recipe, origin: String?, labels: RecipeShareLabels): String = buildString {
    appendLine(recipe.title)
    origin?.let { appendLine(labels.from(it)) }
    recipe.servings?.let { appendLine(labels.servings(it)) }
    appendLine()
    appendLine(labels.ingredients)
    recipe.ingredientLines.forEach { appendLine("• $it") }
    appendLine()
    appendLine(labels.steps)
    recipe.stepLines.forEachIndexed { i, step -> appendLine("${i + 1}. $step") }
}.trimEnd()

/** The words of [recipeShareText], read from the resources by the screen. */
data class RecipeShareLabels(
    val ingredients: String,
    val steps: String,
    val from: (String) -> String,
    val servings: (Int) -> String,
)

/** « dessert, Noël , dessert » → [dessert, Noël]: trimmed, without doubles, six at most. */
fun parseTags(text: String): List<String> = text.split(',')
    .map { it.trim().take(24) }
    .filter { it.isNotEmpty() }
    .distinctBy { searchKey(it) }
    .take(Recipe.MAX_TAGS)

/**
 * The steps of « Durée » in the form (liste v2): 5 minutes up to an hour, then a quarter of an hour
 * up to 3 h, half an hour up to 8 h, an hour up to a day ([Recipe.MAX_MINUTES]).
 */
val RECIPE_MINUTE_STEPS: List<Int> =
    (5..60 step 5) + (75..180 step 15) + (210..480 step 30) + (540..Recipe.MAX_MINUTES step 60)

/** « + »: the next step, from nothing to 5 minutes; a typed-in time goes to the step after it. */
fun moreMinutes(minutes: Int?): Int = RECIPE_MINUTE_STEPS.firstOrNull { it > (minutes ?: 0) } ?: Recipe.MAX_MINUTES

/** « − »: the step before, and nothing again below 5 minutes (the time stays optional). */
fun lessMinutes(minutes: Int?): Int? = minutes?.let { m -> RECIPE_MINUTE_STEPS.lastOrNull { it < m } }

/** 45 → (0, 45), 90 → (1, 30): the hours and minutes the screens write « 1 h 30 ». */
fun hoursAndMinutes(minutes: Int): Pair<Int, Int> = minutes / 60 to minutes % 60
