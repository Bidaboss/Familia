package fr.familia.app.feature.update

import fr.familia.app.feature.help.ScreenHelp
import fr.familia.app.feature.help.HelpButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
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
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.ui.FamiliaPreviews
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.GlassSection
import fr.familia.app.core.ui.OnNetworkBack
import fr.familia.app.core.ui.form.StickyActionBar

/**
 * "Vérifier les mises à jour", opened from the head of « Quoi de neuf ? » (menu compte v1, 01/12). Stateless. Habillage « photo + verre »
 * (brief du 01/12, lot 4): the photo of the theme, « ← » in a cream round, the version and the result
 * on the cream glass, « Mettre à jour » in the button of the page (style D).
 */
@Composable
fun UpdateCheckScreen(
    state: UpdateCheckUiState,
    installedVersion: String,
    onCheck: () -> Unit,
    onUpdate: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassPage(
        title = stringResource(R.string.update_check_title),
        onBack = onBack,
        modifier = modifier,
        actions = { HelpButton(ScreenHelp.Updates) },
        bottomBar = {
            if (state is UpdateCheckUiState.Available) {
                StickyActionBar(stringResource(R.string.update_action), onClick = onUpdate)
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ClaySpacing.screen, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            GlassSection(title = null) {
                Text(stringResource(R.string.update_check_installed, installedVersion), fontSize = FamSize.Body)
                when (state) {
                    UpdateCheckUiState.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp, color = GlassColors.Brown)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.update_check_in_progress), fontSize = FamSize.Body)
                    }
                    UpdateCheckUiState.UpToDate ->
                        Outcome(Icons.Outlined.CheckCircle, GlassColors.Green, stringResource(R.string.update_check_up_to_date))
                    is UpdateCheckUiState.Available -> {
                        Outcome(Icons.Outlined.SystemUpdate, GlassColors.Brown, stringResource(R.string.update_available, state.update.versionName))
                        Text(stringResource(R.string.update_help), style = MaterialTheme.typography.bodyMedium, color = GlassColors.Soft)
                    }
                    UpdateCheckUiState.Offline -> {
                        // Calm, like everywhere else without a network (REG-111), and true: it checks by itself.
                        OnNetworkBack(onCheck)
                        Outcome(Icons.Outlined.CloudOff, GlassColors.Soft, stringResource(R.string.update_check_offline))
                    }
                    UpdateCheckUiState.Failed ->
                        Outcome(Icons.Outlined.ErrorOutline, GlassColors.Danger, stringResource(R.string.update_check_failed))
                }
                GlassButton(
                    stringResource(R.string.update_check_again),
                    onClick = onCheck,
                    enabled = state != UpdateCheckUiState.Checking,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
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
        Text(text, style = MaterialTheme.typography.titleMedium, color = color)
    }
}

@FamiliaPreviews
@Composable
private fun UpdateCheckScreenPreview() {
    FamiliaTheme {
        Surface {
            UpdateCheckScreen(
                UpdateCheckUiState.Available(AppUpdate("0.2.0")),
                installedVersion = "0.1.0",
                onCheck = {},
                onUpdate = {},
                onBack = {},
            )
        }
    }
}
