package fr.familia.app.feature.recipes

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.feature.recipes.book.RecipeBookDestination
import fr.familia.app.feature.recipes.book.RecipeBookRoute

/** The recipes: the list, the book, a recipe and its form. Called by the NavHost of FamiliaApp. */
fun NavGraphBuilder.recipesGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
) {
    composable<RecipesDestination> { entry ->
        RecipesRoute(
            container = container,
            memberId = entry.toRoute<RecipesDestination>().memberId,
            currentMemberId = currentMember.id,
            onOpen = { id -> navController.navigate(RecipeDetailDestination(id)) },
            onAdd = { navController.navigate(RecipeEditDestination()) },
            onBack = { navController.popBackStack() },
            onMakeBook = { navController.navigate(RecipeBookDestination) },
        )
    }
    composable<RecipeBookDestination> {
        RecipeBookRoute(container = container, currentMember = currentMember, onBack = { navController.popBackStack() })
    }
    composable<RecipeDetailDestination> { entry ->
        val recipeId = entry.toRoute<RecipeDetailDestination>().recipeId
        RecipeDetailRoute(
            container = container,
            currentMember = currentMember,
            recipeId = recipeId,
            onEdit = { navController.navigate(RecipeEditDestination(recipeId)) },
            onBack = { navController.popBackStack() },
        )
    }
    composable<RecipeEditDestination> { entry ->
        val recipeId = entry.toRoute<RecipeEditDestination>().recipeId
        RecipeEditRoute(
            container = container,
            currentMember = currentMember,
            recipeId = recipeId,
            onSaved = { id ->
                // A new recipe opens at once; a changed one goes back to itself.
                if (recipeId == null) {
                    navController.navigate(RecipeDetailDestination(id)) { popUpTo<RecipeEditDestination> { inclusive = true } }
                } else {
                    navController.popBackStack()
                }
            },
            onBack = { navController.popBackStack() },
        )
    }
}
