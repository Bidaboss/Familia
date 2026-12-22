package fr.familia.app.feature.members

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.navigation.EventDetailDestination
import fr.familia.app.core.navigation.GiftListDestination
import fr.familia.app.core.navigation.MemberEditDestination
import fr.familia.app.core.navigation.MemberProfileDestination
import fr.familia.app.core.navigation.MembersRoute as MembersTab
import fr.familia.app.core.navigation.NotebookIdeaDestination
import fr.familia.app.core.navigation.SurpriseEditDestination
import fr.familia.app.feature.genealogy.GenealogyTab
import fr.familia.app.feature.members.edit.MemberEditRoute
import fr.familia.app.feature.members.manage.ManageFamilyDestination
import fr.familia.app.feature.members.manage.ManageFamilyRoute
import fr.familia.app.feature.members.profile.MemberProfileRoute
import fr.familia.app.feature.members.profile.ProfileGiftActions
import fr.familia.app.feature.recipes.RecipeEditDestination
import fr.familia.app.feature.recipes.RecipesDestination

/**
 * Famille: the tab, a member's page, « Gérer la famille » and the member form. Called by the NavHost of FamiliaApp.
 * [onMemberRemoved]: the message once a member is removed, by first name.
 */
fun NavGraphBuilder.membersGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
    onMemberRemoved: (String) -> Unit,
) {
    composable<MembersTab> {
        MembersRoute(
            container = container,
            currentMember = currentMember,
            onOpenProfile = ({ id -> navController.navigate(MemberProfileDestination(id)) }),
            onManage = { navController.navigate(ManageFamilyDestination) { launchSingleTop = true } },
            // Famille > Arbre (brief Famille-recettes, règle 1), while the module Arbre is on.
            tree = {
                GenealogyTab(
                    container = container,
                    currentMember = currentMember,
                    onOpenProfile = ({ id -> navController.navigate(MemberProfileDestination(id)) }),
                )
            },
        )
    }
    composable<MemberProfileDestination> { entry ->
        val route = entry.toRoute<MemberProfileDestination>()
        val memberId = route.memberId
        MemberProfileRoute(
            container = container,
            currentMember = currentMember,
            memberId = memberId,
            onBack = { navController.popBackStack() },
            startEditing = route.edit,
            onRemoved = { name ->
                navController.popBackStack()
                onMemberRemoved(name)
            },
            onOpenRecipes = ({ navController.navigate(RecipesDestination(memberId)) }),
            onAddRecipe = ({ navController.navigate(RecipeEditDestination()) }),
            giftActions = ProfileGiftActions(
                onOpenList = { id -> navController.navigate(GiftListDestination(id)) },
                onPrepareSurprise = { id -> navController.navigate(SurpriseEditDestination(beneficiaryId = id)) },
                onMakeIdea = { id, note -> navController.navigate(NotebookIdeaDestination(personId = id, note = note)) },
            ),
            onOpenEvent = { id -> navController.navigate(EventDetailDestination(id)) },
        )
    }
    composable<ManageFamilyDestination> {
        ManageFamilyRoute(
            container = container,
            currentMember = currentMember,
            onBack = { navController.popBackStack() },
            onAdd = { navController.navigate(MemberEditDestination) },
            onEdit = { id -> navController.navigate(MemberProfileDestination(id, edit = true)) },
        )
    }
    composable<MemberEditDestination> {
        MemberEditRoute(
            container = container,
            currentMember = currentMember,
            onBack = { navController.popBackStack() },
        )
    }
}
