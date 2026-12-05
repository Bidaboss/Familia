package fr.familia.app.feature.gifts

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.GiftOccasion
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.NotebookOccasion
import fr.familia.app.core.navigation.GiftItemEditDestination
import fr.familia.app.core.navigation.GiftListDestination
import fr.familia.app.core.navigation.GiftListEditDestination
import fr.familia.app.core.navigation.GiftsRoute as GiftsTab
import fr.familia.app.core.navigation.MemberProfileDestination
import fr.familia.app.core.navigation.NotebookDestination
import fr.familia.app.core.navigation.NotebookIdeaDestination
import fr.familia.app.core.navigation.ProposeIdeaDestination
import fr.familia.app.core.navigation.SurpriseDestination
import fr.familia.app.core.navigation.SurpriseEditDestination
import fr.familia.app.core.navigation.SurprisePickDestination
import fr.familia.app.feature.gifts.detail.GiftListRoute
import fr.familia.app.feature.gifts.edit.GiftListEditRoute
import fr.familia.app.feature.gifts.item.GiftItemEditRoute
import fr.familia.app.feature.gifts.notebook.NotebookIdeaRoute
import fr.familia.app.feature.gifts.notebook.NotebookRoute
import fr.familia.app.feature.gifts.notebook.ProposeIdeaRoute
import fr.familia.app.feature.gifts.share.SharedWish
import fr.familia.app.feature.gifts.surprise.SurpriseEditRoute
import fr.familia.app.feature.gifts.surprise.SurprisePickRoute
import fr.familia.app.feature.gifts.surprise.SurpriseRoute

/** The screens of « Cadeaux » (V2): the tab, the lists, the surprises and the notebook. Called by the NavHost of FamiliaApp. */
fun NavGraphBuilder.giftsGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
) {
    composable<GiftsTab> {
        GiftsRoute(
            container = container,
            currentMember = currentMember,
            onOpenList = { id -> navController.navigate(GiftListDestination(id)) },
            onOpenMyPage = { navController.navigate(MemberProfileDestination(currentMember.id)) },
            onOpenSurprisePicker = { navController.navigate(SurprisePickDestination) },
            onOpenSurprise = { id -> navController.navigate(SurpriseDestination(id)) },
            onAddWish = { id -> navController.navigate(GiftItemEditDestination(id)) },
        )
    }
    composable<SurprisePickDestination> {
        SurprisePickRoute(
            container = container,
            currentMember = currentMember,
            onBack = { navController.popBackStack() },
            // « Nouvelle surprise » for this person (brief §3), in place of the picker.
            onPick = { id ->
                navController.popBackStack()
                navController.navigate(SurpriseEditDestination(beneficiaryId = id))
            },
        )
    }
    composable<SurpriseEditDestination> { entry ->
        val args = entry.toRoute<SurpriseEditDestination>()
        SurpriseEditRoute(
            container = container,
            currentMember = currentMember,
            beneficiaryId = args.beneficiaryId,
            surpriseId = args.surpriseId,
            onDone = { id ->
                if (id == null) {
                    // Deleted: the surprise behind closes too.
                    navController.popBackStack<SurpriseDestination>(inclusive = true)
                } else if (args.surpriseId == null) {
                    // Created or joined: the surprise opens in place of the form.
                    navController.popBackStack()
                    navController.navigate(SurpriseDestination(id))
                } else {
                    navController.popBackStack()
                }
            },
            onBack = { navController.popBackStack() },
        )
    }
    composable<SurpriseDestination> { entry ->
        val args = entry.toRoute<SurpriseDestination>()
        SurpriseRoute(
            container = container,
            currentMember = currentMember,
            surpriseId = args.surpriseId,
            onBack = { navController.popBackStack() },
            onSettings = { navController.navigate(SurpriseEditDestination(surpriseId = args.surpriseId)) },
            onAddIdea = { personId -> navController.navigate(NotebookIdeaDestination(personId = personId, fromSurprise = true)) },
        )
    }
    composable<NotebookDestination> {
        NotebookRoute(
            container = container,
            currentMember = currentMember,
            onBack = { navController.popBackStack() },
            onOpenList = { id -> navController.navigate(GiftListDestination(id)) },
            onAddIdea = { at -> navController.navigate(NotebookIdeaDestination(occasion = at?.occasion?.name, year = at?.year)) },
            onEditIdea = { id -> navController.navigate(NotebookIdeaDestination(entryId = id)) },
            onProposeIdea = { id -> navController.navigate(ProposeIdeaDestination(id)) },
            onAddPurchase = { at -> navController.navigate(NotebookIdeaDestination(occasion = at.occasion?.name, year = at.year, bought = true)) },
        )
    }
    composable<ProposeIdeaDestination> { entry ->
        ProposeIdeaRoute(
            container = container,
            currentMember = currentMember,
            entryId = entry.toRoute<ProposeIdeaDestination>().entryId,
            onBack = { navController.popBackStack() },
            onDone = { listId ->
                navController.popBackStack()
                navController.navigate(GiftListDestination(listId))
            },
        )
    }
    composable<NotebookIdeaDestination> { entry ->
        val route = entry.toRoute<NotebookIdeaDestination>()
        NotebookIdeaRoute(
            container = container,
            currentMember = currentMember,
            entryId = route.entryId,
            startOccasion = NotebookOccasion(GiftOccasion.entries.firstOrNull { it.name == route.occasion }, route.year),
            onDone = { navController.popBackStack() },
            startBought = route.bought,
            startPersonId = route.personId,
            startNote = route.note,
            fromSurprise = route.fromSurprise,
        )
    }
    composable<GiftListDestination> { entry ->
        val listId = entry.toRoute<GiftListDestination>().listId
        GiftListRoute(
            container = container,
            currentMember = currentMember,
            listId = listId,
            onEditList = { navController.navigate(GiftListEditDestination(listId)) },
            onAddItem = { navController.navigate(GiftItemEditDestination(listId)) },
            onEditItem = { itemId -> navController.navigate(GiftItemEditDestination(listId, itemId)) },
            onBack = { navController.popBackStack() },
            onOpenList = { other -> navController.navigate(GiftListDestination(other)) },
            onOpenSurprise = { id -> navController.navigate(SurpriseDestination(id)) },
            onPrepareSurprise = { id -> navController.navigate(SurpriseEditDestination(beneficiaryId = id)) },
            // « Mes idées » of a list of wishes (correctif E4): my notebook, for that person.
            onAddIdea = ({ id -> navController.navigate(NotebookIdeaDestination(personId = id)) }),
            onOpenIdea = { id -> navController.navigate(NotebookIdeaDestination(entryId = id)) },
            showClaimOccasion = true,
            onOpenBeneficiary = { id -> navController.navigate(MemberProfileDestination(id)) },
        )
    }
    composable<GiftListEditDestination> { entry ->
        val route = entry.toRoute<GiftListEditDestination>()
        GiftListEditRoute(
            container = container,
            currentMember = currentMember,
            listId = route.listId,
            forMemberId = route.forMemberId,
            nearestOccasion = route.nearestOccasion,
            onDone = { deleted ->
                // A deleted list closes its screen too.
                if (deleted) navController.popBackStack(GiftsTab, inclusive = false) else navController.popBackStack()
            },
            onBack = { navController.popBackStack() },
        )
    }
    composable<GiftItemEditDestination> { entry ->
        val route = entry.toRoute<GiftItemEditDestination>()
        GiftItemEditRoute(
            container = container,
            currentMember = currentMember,
            listId = route.listId,
            itemId = route.itemId,
            shared = route.sharedUrl?.let { url -> SharedWish(url, route.sharedTitle.orEmpty()) },
            fromShare = route.fromShare,
            onDone = { navController.popBackStack() },
        )
    }
}
