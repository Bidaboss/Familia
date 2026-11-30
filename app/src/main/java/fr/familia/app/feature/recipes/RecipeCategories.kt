package fr.familia.app.feature.recipes

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import fr.familia.app.R
import fr.familia.app.core.model.RecipeCategory

/**
 * How a category shows (DESIGN-170): its emoji, its name (« Entrée »), its group title in the list
 * (« Entrées (2) ») and its chapter in the book (« Entrées »).
 */
data class RecipeCategoryLook(val emoji: String, @StringRes val labelRes: Int, @PluralsRes val groupRes: Int, @StringRes val chapterRes: Int)

val RecipeCategory.look: RecipeCategoryLook
    get() = when (this) {
        RecipeCategory.Aperitif -> RecipeCategoryLook("🥂", R.string.recipe_category_aperitif, R.plurals.recipe_group_aperitif, R.string.recipe_chapter_aperitif)
        RecipeCategory.Entree -> RecipeCategoryLook("🥗", R.string.recipe_category_entree, R.plurals.recipe_group_entree, R.string.recipe_chapter_entree)
        RecipeCategory.Plat -> RecipeCategoryLook("🍽", R.string.recipe_category_plat, R.plurals.recipe_group_plat, R.string.recipe_chapter_plat)
        RecipeCategory.Accompagnement -> RecipeCategoryLook("🥕", R.string.recipe_category_accompagnement, R.plurals.recipe_group_accompagnement, R.string.recipe_chapter_accompagnement)
        RecipeCategory.Dessert -> RecipeCategoryLook("🍰", R.string.recipe_category_dessert, R.plurals.recipe_group_dessert, R.string.recipe_chapter_dessert)
        RecipeCategory.Boisson -> RecipeCategoryLook("🍹", R.string.recipe_category_boisson, R.plurals.recipe_group_boisson, R.string.recipe_chapter_boisson)
        RecipeCategory.Sauce -> RecipeCategoryLook("🥣", R.string.recipe_category_sauce, R.plurals.recipe_group_sauce, R.string.recipe_chapter_sauce)
        RecipeCategory.Divers -> RecipeCategoryLook("🧺", R.string.recipe_category_divers, R.plurals.recipe_group_divers, R.string.recipe_chapter_divers)
    }

/** The recipes of one category, already in the order of the book. */
data class RecipeGroup(val category: RecipeCategory, val rows: List<RecipeRow>)

/**
 * The rows grouped by category (règle 20 du brief), in the order of [RecipeCategory]: Apéritifs
 * first, Divers last; an empty category has no group. Inside a group the rows keep their order.
 */
fun groupByCategory(rows: List<RecipeRow>): List<RecipeGroup> {
    val byCategory = rows.groupBy { it.recipe.category }
    return RecipeCategory.entries.mapNotNull { category -> byCategory[category]?.let { RecipeGroup(category, it) } }
}


/** « 45 min », « 1 h », « 1 h 30 » (liste v2). */
@androidx.compose.runtime.Composable
fun recipeDuration(minutes: Int): String {
    val (h, m) = hoursAndMinutes(minutes)
    return when {
        h == 0 -> androidx.compose.ui.res.stringResource(R.string.recipe_minutes, m)
        m == 0 -> androidx.compose.ui.res.stringResource(R.string.recipe_hours, h)
        else -> androidx.compose.ui.res.stringResource(R.string.recipe_hours_minutes, h, m)
    }
}
