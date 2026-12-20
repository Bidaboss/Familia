package fr.familia.app.feature.usage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import fr.familia.app.core.data.GoodNewsRepository
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.data.UsageRepository
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.isOwner
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** One family the admin principal's report reads (plusieurs familles): its name and its repositories. */
class UsageSource(
    val name: String,
    val members: MemberRepository?,
    val usage: UsageRepository?,
    val goodNews: GoodNewsRepository?,
)

/**
 * « Utilisation » (PRD, récit 1 nonies): read once when the screen opens, and again on « Réessayer ».
 * The admin principal sees everyone, every family added up when there are several ([families],
 * l'admin 20/12: no change of family needed); any other adult sees their children's totals in the
 * open family only (carte EXPERT-5).
 */
class UsageViewModel(
    private val members: MemberRepository?,
    private val usage: UsageRepository?,
    private val goodNews: GoodNewsRepository?,
    private val currentMemberId: String,
    private val today: () -> LocalDate = LocalDate::now,
    /** Every family, for the admin principal only; empty or null: the open family alone. */
    private val families: (suspend () -> List<UsageSource>)? = null,
) : ViewModel() {

    private val _uiState = MutableStateFlow<UsageUiState>(UsageUiState.Loading)
    val uiState: StateFlow<UsageUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun retry() {
        _uiState.value = UsageUiState.Loading
        load()
    }

    private fun load() {
        val memberRepo = members
        val usageRepo = usage
        if (memberRepo == null || usageRepo == null) {
            _uiState.value = UsageUiState.Error
            return
        }
        viewModelScope.launch {
            _uiState.value = try {
                val day = today()
                val family = memberRepo.observeFamily().first()
                val me = family.members.firstOrNull { it.id == currentMemberId } ?: error("Not in the family")
                if (!family.isOwner(me)) {
                    val shown = UsageReport.childrenOf(family.members, currentMemberId)
                    val days = coroutineScope {
                        shown.map { m -> async { usageRepo.fetchDays(m.id, UsageReport.since(day)) } }.awaitAll().flatten()
                    }
                    UsageReport.build(shown, days, emptyMap(), emptyList(), day, full = false)
                } else {
                    val sources = allSources()
                    if (sources.size <= 1) {
                        // One family: as before, and a failure shows « Réessayer ».
                        val read = readFamily("", family.members, usageRepo, goodNews, day)
                        UsageReport.buildAll(listOf(read), emptyList(), day)
                    } else {
                        val reads = coroutineScope { sources.map { async { it to readOrNull(it, day) } }.awaitAll() }
                        val found = reads.mapNotNull { it.second }
                        if (found.isEmpty()) error("No family read")
                        UsageReport.buildAll(found, reads.filter { it.second == null }.map { it.first.name }, day)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UsageUiState.Error
            }
        }
    }

    private suspend fun allSources(): List<UsageSource> = try {
        families?.invoke().orEmpty()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        emptyList()
    }

    /** One family of several: null when it cannot be read, so the others still show. */
    private suspend fun readOrNull(source: UsageSource, day: LocalDate): FamilyRead? = try {
        val memberRepo = source.members
        val usageRepo = source.usage
        if (memberRepo == null || usageRepo == null) {
            null
        } else {
            withTimeoutOrNull(FAMILY_TIMEOUT_MILLIS) {
                readFamily(source.name, memberRepo.observeFamily().first().members, usageRepo, source.goodNews, day)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    private suspend fun readFamily(
        name: String,
        all: List<Member>,
        usageRepo: UsageRepository,
        news: GoodNewsRepository?,
        day: LocalDate,
    ): FamilyRead = coroutineScope {
        val shown = UsageReport.counted(all)
        val days = shown.map { m -> async { usageRepo.fetchDays(m.id, UsageReport.since(day)) } }.awaitAll().flatten()
        val recentIds = days.map { it.memberId }.toSet()
        val older = shown.filter { it.id !in recentIds }.map { m -> async { m.id to usageRepo.fetchLastDay(m.id) } }.awaitAll().toMap()
        // The good news are only a part of the page: without them, the rest still shows.
        val latest = try {
            withTimeoutOrNull(NEWS_TIMEOUT_MILLIS) { news?.observeLatest(NEWS_READ)?.first() }.orEmpty()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            emptyList()
        }
        FamilyRead(name, shown, days, older, latest)
    }

    private companion object {
        /** More than four weeks of good news for 13 people. */
        const val NEWS_READ = 200
        const val NEWS_TIMEOUT_MILLIS = 10_000L
        /** One family of several, its good news included. */
        const val FAMILY_TIMEOUT_MILLIS = 20_000L
    }
}
