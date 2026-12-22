package fr.familia.app.feature.export

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.GlassCard
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.feature.help.HelpButton
import fr.familia.app.feature.help.ScreenHelp

/** Admin backup screen, opened from the Famille tab (PRD, récit 6 ter). Stateless. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(state: ExportUiState, onExport: () -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier) {
    GlassPage(
        title = stringResource(R.string.export_title),
        onBack = onBack,
        modifier = modifier,
        actions = { HelpButton(ScreenHelp.Export) },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(ClaySpacing.screen),
        ) { GlassCard {
            Text(stringResource(R.string.export_body), style = MaterialTheme.typography.bodyLarge)
            val exporting = state == ExportUiState.Exporting
            FamButton(
                stringResource(if (exporting) R.string.export_in_progress else R.string.export_action),
                onClick = onExport,
                enabled = state != ExportUiState.Picking && state !is ExportUiState.AwaitingDestination,
                busy = exporting,
                modifier = Modifier.fillMaxWidth(),
            )
            when (state) {
                is ExportUiState.Done ->
                    Outcome(Icons.Outlined.CheckCircle, MaterialTheme.colorScheme.primary, stringResource(R.string.export_done, state.fileName))
                ExportUiState.Failed -> Outcome(Icons.Outlined.ErrorOutline, MaterialTheme.colorScheme.error, stringResource(R.string.export_failed))
                ExportUiState.Offline -> Outcome(Icons.Outlined.CloudOff, MaterialTheme.colorScheme.error, stringResource(R.string.export_offline))
                else -> Unit
            }
        } }
    }
}

/** The result, read aloud by TalkBack as soon as it appears. */
@Composable
private fun Outcome(icon: ImageVector, color: Color, text: String) {
    Row(
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color)
        Spacer(Modifier.width(12.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge, color = color)
    }
}

@FamiliaPreviews
@Composable
private fun ExportScreenPreview() {
    FamiliaTheme { Surface { ExportScreen(ExportUiState.Done("familia-2026-11-30.json"), onExport = {}, onBack = {}) } }
}
