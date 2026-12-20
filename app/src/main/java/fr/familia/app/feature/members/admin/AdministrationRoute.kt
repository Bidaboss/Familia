package fr.familia.app.feature.members.admin

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import fr.familia.app.feature.custody.rememberCustody
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.crashGroups
import fr.familia.app.core.model.newCount
import fr.familia.app.core.share.hasInstallLink
import fr.familia.app.core.share.shareApp
import fr.familia.app.core.viewas.LocalViewAs
import fr.familia.app.core.family.FamilyAccess
import fr.familia.app.core.family.allFamilies
import fr.familia.app.core.family.allFamiliesCrashes
import fr.familia.app.core.family.allFamiliesFeedback
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import fr.familia.app.R
import fr.familia.app.core.ui.LocalSay
import fr.familia.app.feature.secrets.ShakeShowChoice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.text.Collator
import java.util.Locale

/** Connects the Administration menu to its ViewModel. */
@Composable
fun AdministrationRoute(
    container: AppContainer?,
    currentMember: Member,
    onOpenExport: () -> Unit,
    onBack: () -> Unit,
    onOpenUsage: (() -> Unit)? = null,
    /** « Retours » (récit 6 sexies). */
    onOpenFeedback: (() -> Unit)? = null,
    /** « Plantages » (récit 6 sexies, rév. 220). */
    onOpenCrashes: (() -> Unit)? = null,
    /** « Envoyer une notification » (récit 69). */
    onOpenAnnouncements: (() -> Unit)? = null,
    /** « Surprises offertes récemment » (brief cadeaux § 9). */
    onOpenOfferedSurprises: (() -> Unit)? = null,
    /** « Familles » (récit 145). */
    onOpenFamilies: (() -> Unit)? = null,
) {
    val viewModel: AdministrationViewModel = viewModel(
        factory = viewModelFactory {
            initializer { AdministrationViewModel(
                    container?.memberRepository,
                    currentMember.id,
                    container?.appConfigRepository,
                    container?.consumptionRepository,
                    container?.capsuleRepository,
                ) }
        },
    )
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val failed by viewModel.actionFailed.collectAsStateWithLifecycle()
    val consumption by viewModel.consumption.collectAsStateWithLifecycle()
    val leftovers by viewModel.capsuleLeftovers.collectAsStateWithLifecycle()
    // « Voir comme » (PRD, rôles): every other member, by first name.
    val startViewAs = LocalViewAs.current.start
    val families = remember(container) { container?.memberRepository?.observeFamily()?.catch { } ?: flowOf(null) }
    val family by families.collectAsStateWithLifecycle(initialValue = null)
    val viewAsMembers = family?.members.orEmpty()
        .filter { it.id != currentMember.id }
        .sortedWith(compareBy(Collator.getInstance(Locale.FRENCH)) { it.firstName })
    val context = LocalContext.current
    val feedbacks = remember(container) { container?.allFamiliesFeedback()?.observeAll()?.catch { emit(emptyList()) } ?: flowOf(emptyList()) }
    val feedback by feedbacks.collectAsStateWithLifecycle(initialValue = emptyList())
    // Each kind still there is to look at: « Marquer comme réglé » removes it.
    val crashKinds = remember(container) {
        container?.allFamiliesCrashes()?.observeAll()?.map { crashGroups(it).size }?.catch { emit(0) } ?: flowOf(0)
    }
    val crashCount by crashKinds.collectAsStateWithLifecycle(initialValue = 0)
    AdministrationScreen(
        state = state,
        onBack = onBack,
        onRetry = viewModel::retry,
        onSetChef = viewModel::setChef,
        onAddHousehold = viewModel::addHousehold,
        onDeleteHousehold = viewModel::deleteHousehold,
        onOpenExport = onOpenExport,
        onOpenUsage = onOpenUsage,
        actionFailed = failed,
        onFailureShown = viewModel::failureShown,
        onRenameHousehold = viewModel::renameHousehold,
        consumption = consumption,
        capsuleLeftovers = leftovers,
        onDeleteCapsuleLeftovers = viewModel::deleteCapsuleLeftovers,
        viewAsMembers = viewAsMembers,
        onViewAs = startViewAs,
        // Only the admin principal opens Administration: the name in the message is their own.
        onShareApp = if (hasInstallLink()) { { shareApp(context, currentMember.firstName) } } else null,
        onOpenFeedback = onOpenFeedback,
        feedbackUnseen = newCount(feedback),
        onOpenCrashes = onOpenCrashes.takeIf { container?.crashRepository != null },
        crashCount = crashCount,
        onOpenAnnouncements = onOpenAnnouncements.takeIf { container?.announcementRepository != null },
        onOpenOfferedSurprises = onOpenOfferedSurprises.takeIf { container?.surpriseRepository != null },
        // No « Ordre d'À découvrir » any more (l'admin, 1/12): the section hides without its callback.
        calendarLinks = dataCards(container, currentMember, family),
        appVersions = appVersionsCard(container, family),
        shakeShow = shakeShowCard(container),
        onOpenFamilies = onOpenFamilies.takeIf { container?.familiesRepository != null },
    )
}

/**
 * The cards of « Données » before the backup: « Agenda de garde des enfants » (récit 135), then
 * « Liens d'agenda ».
 */
private fun dataCards(container: AppContainer?, me: Member, family: Family?): (@Composable () -> Unit)? {
    val links = calendarLinksCard(container, family)
    val custody = container?.custodyRepository ?: return links
    return {
        Column {
            CustodyAdminSection(rememberCustody(container), me, family, custody)
            links?.invoke()
        }
    }
}

/** « Versions de l'appli » (l'admin, 20/12): each member's version against the one announced in config/app. */
private fun appVersionsCard(container: AppContainer?, family: Family?): (@Composable () -> Unit)? {
    val versions = container?.appVersionRepository ?: return null
    if (family == null) return null
    return {
        val seenFlow = remember(versions) { versions.observeAll().catch { emit(emptyList()) } }
        val seen by seenFlow.collectAsStateWithLifecycle(initialValue = emptyList())
        val configFlow = remember(container) { container.appConfigRepository?.observeAppConfig()?.catch { } ?: flowOf(null) }
        val config by configFlow.collectAsStateWithLifecycle(initialValue = null)
        // Plusieurs familles (l'admin, 20/12): every family at once, without changing family.
        val allFlow = remember(container) { allFamilyVersions(container) }
        val all by allFlow.collectAsStateWithLifecycle(initialValue = emptyList())
        if (all.size > 1) {
            AllAppVersionsSection(allAppVersionRows(all, config?.latestVersionCode))
        } else {
            AppVersionsSection(family, appVersionRows(family.members, seen, config?.latestVersionCode))
        }
    }
}

/** « Quand on secoue l'Accueil » (récit 159 ter): the show of a shake, for every family. */
private fun shakeShowCard(container: AppContainer?): (@Composable () -> Unit)? {
    val repository = container?.appConfigRepository ?: return null
    return {
        val configFlow = remember(repository) { repository.observeAppConfig().catch { } }
        val config by configFlow.collectAsStateWithLifecycle(initialValue = null)
        val scope = rememberCoroutineScope()
        val say = LocalSay.current
        val failed = stringResource(R.string.secrets_admin_show_failed)
        ShakeShowSection(ShakeShowChoice.fromKey(config?.shakeShow)) { choice ->
            scope.launch {
                runCatching { repository.setShakeShow(choice.key) }.onFailure { if (it is CancellationException) throw it; say(failed) }
            }
        }
    }
}

/** Each family's members and versions, live; empty with one family only (the open one shows as before). */
@OptIn(ExperimentalCoroutinesApi::class)
private fun allFamilyVersions(container: AppContainer): Flow<List<FamilyVersions>> =
    flow { emit(allFamilies(container)) }.flatMapLatest { families ->
        if (families.size <= 1) flowOf(emptyList()) else combine(families.map(::familyVersions)) { it.filterNotNull() }
    }.catch { emit(emptyList()) }

/** One family; null when it cannot be read, so the others still show. */
private fun familyVersions(access: FamilyAccess): Flow<FamilyVersions?> {
    val members = access.container.memberRepository ?: return flowOf(null)
    val versions = access.container.appVersionRepository?.observeAll()?.catch { emit(emptyList()) } ?: flowOf(emptyList())
    val read: Flow<FamilyVersions?> = combine(members.observeFamily(), versions) { family, seen -> FamilyVersions(access.tag.name, family, seen) }
    return read.catch { emit(null) }
}

/** « Liens d'agenda »: cut an adult's calendar link. */
private fun calendarLinksCard(container: AppContainer?, family: Family?): (@Composable () -> Unit)? {
    val repository = container?.calendarFeedRepository ?: return null
    if (family == null) return null
    return { CalendarLinksSection(family, repository) }
}
