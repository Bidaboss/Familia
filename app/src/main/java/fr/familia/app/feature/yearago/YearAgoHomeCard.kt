package fr.familia.app.feature.yearago

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.ui.LocalIsOwner
import fr.familia.app.core.viewas.LocalViewAs
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

/** The souvenir of the day for the fil (récit 71): the same as the card of the Accueil. */
@Composable
fun rememberYearAgoMemory(container: AppContainer?, currentMember: Member): StateFlow<YearAgoMemory?>? =
    yearAgoViewModel(container, currentMember).memory

/** « Il y a un an », « Il y a 3 ans »… */
@Composable
fun yearAgoTitle(years: Int): String =
    if (years <= 1) stringResource(R.string.year_ago_title) else stringResource(R.string.year_ago_title_years, years)

@Composable
private fun yearAgoViewModel(container: AppContainer?, currentMember: Member): YearAgoViewModel {
    val context = LocalContext.current
    val store = remember(context) { YearAgoPreferences(context.applicationContext) }
    val viewingAs = LocalViewAs.current.viewed != null
    val today = LocalDate.now(YearAgo.ZONE)
    // Each source follows its module: a good news or a trip of a module that is off stays out.
    val owner = LocalIsOwner.current && !viewingAs
    return viewModel(
        key = "yearAgo-$today-${currentMember.id}-$owner",
        factory = viewModelFactory {
            initializer {
                YearAgoViewModel(
                    container?.goodNewsRepository,
                    container?.tripRepository,
                    container?.albumPhotoRepository,
                    currentMember.id,
                    today,
                    store,
                    canDismiss = !viewingAs,
                    events = container?.eventRepository,
                    members = container?.memberRepository,
                    config = container?.appConfigRepository,
                    canHideForAll = owner,
                )
            }
        },
    )
}
