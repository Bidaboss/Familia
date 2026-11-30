package fr.familia.app.feature.lending

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import fr.familia.app.R
import fr.familia.app.core.data.FAMILY_ZONE
import fr.familia.app.core.model.LendCategory
import fr.familia.app.core.model.LendItem
import fr.familia.app.core.model.LendStatus
import fr.familia.app.core.ui.frenchDate

/** The name of a category of things to lend, as the chips and cards show it. */
@Composable
fun lendCategoryLabel(category: LendCategory): String = stringResource(
    when (category) {
        LendCategory.Kitchen -> R.string.lend_category_kitchen
        LendCategory.Diy -> R.string.lend_category_diy
        LendCategory.Baby -> R.string.lend_category_baby
        LendCategory.Sport -> R.string.lend_category_sport
        LendCategory.Travel -> R.string.lend_category_travel
        LendCategory.Other -> R.string.lend_category_other
    },
)

/** « Chez Inès depuis le 12 décembre », « Demandé par Inès », « Disponible ». */
@Composable
fun lendWhereLabel(item: LendItem, iHaveIt: Boolean): String = when (item.status) {
    LendStatus.Available -> stringResource(R.string.lend_status_available)
    LendStatus.Asked -> stringResource(R.string.lend_status_asked, item.borrowerName.orEmpty())
    LendStatus.Lent -> {
        val since = item.lentAt?.let { frenchDate(it.atZone(FAMILY_ZONE).toLocalDate(), "d MMMM") }
        when {
            // Neither the owner nor the borrower: only « Prêté », no name, no date (EXPERT-9).
            item.borrowerName == null && !iHaveIt -> stringResource(R.string.lend_status_lent_hidden)
            iHaveIt && since != null -> stringResource(R.string.lend_status_mine_since, since)
            iHaveIt -> stringResource(R.string.lend_status_mine)
            since != null -> stringResource(R.string.lend_status_lent_since, item.borrowerName.orEmpty(), since)
            else -> stringResource(R.string.lend_status_lent, item.borrowerName.orEmpty())
        }
    }
}
