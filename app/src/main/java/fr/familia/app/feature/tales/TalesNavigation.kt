package fr.familia.app.feature.tales

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.familyToday
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Tale
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.LoadingState
import fr.familia.app.core.ui.LocalIsOwner
import fr.familia.app.core.viewas.LocalViewAs
import fr.familia.app.feature.feed.FeedCardDetail
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedSocialEnv
import fr.familia.app.feature.feed.TaleArchiveFeedCard
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

/** The menu « L'histoire sans fin » (U, V). */
@Serializable
data object TalesDestination

/** A past story read again (W). */
@Serializable
data class TaleArchiveDestination(val taleId: String)

/** The stories kept in the menu: a family writes one a week at most, 60 is years of them. */
private const val MENU_TALES = 60

/** « L'histoire sans fin », its menu and its past stories. [onWriteTale] opens the volet of Publier. */
fun NavGraphBuilder.talesGraph(
    navController: NavHostController,
    container: AppContainer?,
    currentMember: Member,
    onWriteTale: () -> Unit,
) {
    composable<TalesDestination> {
        TalesMenuRoute(
            container = container,
            currentMember = currentMember,
            onBack = { navController.popBackStack() },
            onWrite = onWriteTale,
            onOpen = { id -> navController.navigate(TaleArchiveDestination(id)) },
        )
    }
    composable<TaleArchiveDestination> { entry ->
        TaleArchiveRoute(
            container = container,
            currentMember = currentMember,
            taleId = entry.toRoute<TaleArchiveDestination>().taleId,
            onBack = { navController.popBackStack() },
        )
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@Composable
private fun TalesMenuRoute(container: AppContainer?, currentMember: Member, onBack: () -> Unit, onWrite: () -> Unit, onOpen: (String) -> Unit) {
    val tales = container?.taleRepository
    val stateFlow = remember(tales, currentMember.id) {
        tales?.observeLatest(MENU_TALES)
            ?.catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
            ?.flatMapLatest { list ->
                val open = list.firstOrNull { !it.revealed }
                if (open == null) {
                    flowOf(talesMenuState(list, null))
                } else {
                    tales.observeMine(open.id, currentMember.id)
                        .catch { e -> if (e is CancellationException) throw e else emit(null) }
                        .map { mine -> talesMenuState(list, mine) }
                }
            }
            ?: flowOf(TalesMenuState(null, null, emptyList()))
    }
    val state by stateFlow.collectAsStateWithLifecycle(initialValue = null)
    val family by rememberFamily(container)
    TalesMenuScreen(
        state = state,
        me = currentMember,
        family = family,
        today = familyToday(),
        readOnly = LocalViewAs.current.viewed != null,
        tales = tales,
        onBack = onBack,
        onWrite = onWrite,
        onOpen = onOpen,
    )
}

@Composable
private fun rememberFamily(container: AppContainer?) = remember(container) {
    container?.memberRepository?.observeFamily()?.catch { e -> if (e is CancellationException) throw e } ?: flowOf<Family?>(null)
}.collectAsStateWithLifecycle(initialValue = null)

/** W, inside the detail of the gazette: the story, its J'aime and its comments. */
@Composable
private fun TaleArchiveRoute(container: AppContainer?, currentMember: Member, taleId: String, onBack: () -> Unit) {
    val tales = container?.taleRepository
    val taleFlow = remember(tales, taleId) {
        tales?.observeTale(taleId)?.catch { e -> if (e is CancellationException) throw e else emit(null) } ?: flowOf<Tale?>(null)
    }
    val tale by taleFlow.collectAsStateWithLifecycle(initialValue = null)
    val family by rememberFamily(container)
    val readOnly = LocalViewAs.current.viewed != null
    val env = remember(container, currentMember, readOnly) {
        container?.gazetteThreadRepository?.let { FeedSocialEnv(it, container.gazetteCommentRepository, currentMember, readOnly, container) }
    }
    val owner = LocalIsOwner.current
    val shown = tale?.takeIf { it.revealed }
    if (shown == null || env == null) {
        GlassPage(title = stringResource(R.string.tale_title), onBack = onBack) { padding ->
            Box(Modifier.padding(padding).fillMaxSize()) { LoadingState(Modifier.align(Alignment.Center)) }
        }
        return
    }
    val card = remember(shown, owner, readOnly) { TaleArchiveFeedCard(shown, tales, canBringBack = shown.starterId == currentMember.id || owner) }
    val context = FeedContext(currentMember, family ?: Family(emptyList(), listOf(currentMember)), familyToday(), readOnly)
    FeedCardDetail(card, card.social, context, env, onClose = onBack)
}
