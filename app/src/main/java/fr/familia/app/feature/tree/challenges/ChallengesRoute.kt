package fr.familia.app.feature.tree.challenges

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.feature.tree.TreeViewModel
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Connects « Défis » to the tree and to the question of the week, each behind its own switch. */
@Composable
fun ChallengesRoute(
    container: AppContainer?,
    currentMember: Member,
    onBack: () -> Unit,
    onJoinChallenge: () -> Unit,
    onPrepareChallenge: (YearMonth) -> Unit,
    onShareGoodNews: (() -> Unit)? = null,
) {
    val today = LocalDate.now(ZoneId.of("Europe/Paris"))
    val treeModel: TreeViewModel = viewModel(
        key = "challenges-tree-$today-${currentMember.householdId}",
        factory = viewModelFactory { initializer { TreeViewModel(container?.treeRepository, today, currentMember.householdId) } },
    )
    val tree by treeModel.uiState.collectAsStateWithLifecycle()
    ChallengesScreen(
        tree = tree,
        // The question of the week is gone (l'admin, 30/11): no card.
        weekly = null,
        onBack = onBack,
        onJoinChallenge = onJoinChallenge,
        onPrepareChallenge = onPrepareChallenge,
        onOpenWeekly = {},
        onShareGoodNews = onShareGoodNews,
        // Récit 65: « Comment ça marche », read for the whole family (off, even the admin keeps the screen of before).
        details = true,
        today = today,
        loadChallenge = { month -> container?.treeRepository?.observeChallenge(month) ?: flowOf(null) },
    )
}
