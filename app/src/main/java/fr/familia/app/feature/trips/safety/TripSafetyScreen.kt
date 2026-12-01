package fr.familia.app.feature.trips.safety

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import fr.familia.app.R
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.ui.BackButton
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.FamiliaTopBar
import fr.familia.app.core.ui.LoadingState
import fr.familia.app.feature.trips.detail.TripDetailUiState
import fr.familia.app.feature.trips.detail.TripDetailViewModel
import fr.familia.app.feature.trips.phrases.rememberAbroadCountries
import java.util.Locale

/**
 * « Sécurité » of [tripId] (récit 105, règle 43): the emergency numbers of each country abroad,
 * never for France, read by anyone who follows the trip (« Prévenir ma famille » was removed on
 * 01/12). From the page of a step (récit 112), [country] keeps only the numbers of that step.
 */
@Composable
fun TripSafetyRoute(container: AppContainer?, currentMember: Member, tripId: String, onBack: () -> Unit, country: String? = null) {
    val detail: TripDetailViewModel = viewModel(
        key = "trip-safety-$tripId",
        factory = viewModelFactory {
            initializer { TripDetailViewModel(container?.tripRepository, container?.memberRepository, currentMember.id, tripId) }
        },
    )
    val state by detail.uiState.collectAsStateWithLifecycle()
    val shown = state as? TripDetailUiState.Success
    val abroad = EmergencyNumbers.abroad(rememberAbroadCountries(container, shown?.steps.orEmpty()))
    val countries = if (country == null) abroad else EmergencyNumbers.abroad(listOf(country))
    TripSafetyScreen(
        loading = shown == null,
        countries = countries,
        onBack = onBack,
    )
}

/** Stateless. */
@Composable
fun TripSafetyScreen(
    loading: Boolean,
    countries: List<String>,
    onBack: () -> Unit,
) {
    Scaffold(topBar = { FamiliaTopBar(title = { Text(stringResource(R.string.safety_title)) }, navigationIcon = { BackButton(onClick = onBack) }) }) { padding ->
        if (loading) {
            LoadingState(Modifier.padding(padding))
            return@Scaffold
        }
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(ClaySpacing.screen),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(R.string.safety_intro), style = MaterialTheme.typography.bodyLarge)
            if (countries.isEmpty()) {
                Text(stringResource(R.string.safety_none), style = MaterialTheme.typography.bodyLarge)
            }
            countries.forEach { code -> CountryBlock(code) }
        }
    }
}

/** The name of a country in French, « Espagne » for ES. */
internal fun frenchCountryName(code: String): String =
    Locale("", code).getDisplayCountry(Locale.FRANCE).replaceFirstChar { it.titlecase(Locale.FRANCE) }

/** The numbers of a country, each one opening the dialer; [titled] false inside a tile that names it. */
@Composable
internal fun CountryBlock(code: String, titled: Boolean = true) {
    val context = LocalContext.current
    if (titled) Text(frenchCountryName(code), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
    EmergencyNumbers.of(code).forEach { line ->
        val description = stringResource(R.string.safety_call, line.kind.label, line.number)
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(role = Role.Button) {
                    // The dialer opens with the number typed: one more tap calls, nothing rings by mistake.
                    try {
                        context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${line.number}")))
                    } catch (_: ActivityNotFoundException) {
                        // A phone without a dialer: the number stays readable on the screen.
                    }
                }
                .semantics(mergeDescendants = true) { contentDescription = description },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(line.kind.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(line.number, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}
