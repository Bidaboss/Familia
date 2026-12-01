package fr.familia.app.feature.defis

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.MonthDefi
import fr.familia.app.core.model.defiMembers
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import java.time.LocalDate
import java.time.YearMonth

/** The line of « Ma journée » for the défi of the month: « Défi du mois : Le mois de Noël », « 3 / 9 · encore 21 jours ». */
data class DefiDayLine(val title: String, val detail: String)

/**
 * The défi of this month for « Ma journée » (récit 35 ter): its line stays the whole month, and
 * goes when the month is over or when no défi was launched (an empty list). Null then.
 */
@Composable
fun rememberDefiDayLine(container: AppContainer?, today: LocalDate): DefiDayLine? {
    val month = YearMonth.from(today)
    val flow = remember(container, month) {
        val defis = container?.defiRepository
        val members = container?.memberRepository
        if (defis == null || members == null) {
            flowOf(null)
        } else {
            combine(defis.observeDefi(month), members.observeFamily()) { defi, family ->
                defi?.takeIf { !it.ended }?.let { it to defiMembers(family) }
            }.catch { emit(null) }
        }
    }
    val shown by flow.collectAsStateWithLifecycle(initialValue = null)
    val (defi, members) = shown ?: return null
    return DefiDayLine(
        title = stringResource(R.string.defi_myday_line, defi.draft.title),
        detail = stringResource(R.string.defi_myday_detail, defi.took(members), members.size, daysLeftLabel(defi, today)),
    )
}

@Composable
fun daysLeftLabel(defi: MonthDefi, today: LocalDate): String {
    val days = defi.daysLeft(today)
    return if (days <= 1) stringResource(R.string.defi_card_last_day) else pluralStringResource(R.plurals.defi_card_days_left, days, days)
}
