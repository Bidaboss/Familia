package fr.familia.app.feature.trips.detail

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CardTravel
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.ui.EmptyState
import fr.familia.app.core.ui.ErrorState
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.SkeletonList

/**
 * What a page of the trip (Valise, À savoir, Phrases, Monnaie, Stories, Enrichir) shows before it
 * has the trip (VOB-04): the skeleton while it loads, the error and « Réessayer » when it could not be
 * read, « Ce voyage n'est plus disponible » and « Retour » when it is gone. Before, all three stayed
 * a skeleton forever.
 */
@Composable
fun TripNotLoaded(state: TripDetailUiState, onRetry: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    when (state) {
        TripDetailUiState.Error -> Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
            ErrorState(onRetry = onRetry, title = stringResource(R.string.trip_error_title))
            FamTextButton(stringResource(R.string.action_back), onClick = onBack)
        }
        TripDetailUiState.Missing -> EmptyState(
            icon = Icons.Outlined.CardTravel,
            title = stringResource(R.string.trip_missing_title),
            body = stringResource(R.string.trip_missing_body),
            modifier = modifier,
            action = { GlassButton(stringResource(R.string.action_back), onBack, strong = true) },
        )
        else -> SkeletonList(modifier.padding(16.dp))
    }
}
