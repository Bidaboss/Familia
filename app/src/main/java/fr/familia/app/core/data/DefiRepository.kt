package fr.familia.app.core.data

import fr.familia.app.core.model.DefiDraft
import fr.familia.app.core.model.DefiItem
import fr.familia.app.core.model.MonthDefi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.YearMonth

/**
 * Les défis du mois (récit 35 ter): the list the admin principal keeps in Administration
 * (defiList). The rules let only them write it; the server launches its défis one a month.
 */
interface DefiRepository {
    fun observeList(): Flow<List<DefiItem>>

    suspend fun add(draft: DefiDraft, rank: Int)

    suspend fun update(id: String, draft: DefiDraft)

    suspend fun delete(id: String)

    /** Writes each id's rank in one go: the order of the waiting défis. */
    suspend fun setRanks(ranks: Map<String, Int>)

    /** « Remettre les défis déjà proposés »: they wait again, at the given ranks. */
    suspend fun putBack(ranks: Map<String, Int>)

    /** The défi of [month] (defis), null until the server launched it. */
    fun observeDefi(month: YearMonth): Flow<MonthDefi?> = flowOf(null)

    /** How many publications [memberId] shared for the défi of [month]: only they see it (« Tu as partagé 2 choses »). */
    fun observeMyShares(memberId: String, month: YearMonth): Flow<Int> = flowOf(0)
}
