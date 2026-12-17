package fr.familia.app.feature.update

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.theme.titleFontFamily
import fr.familia.app.core.ui.FamiliaPreviews

/** The cream of the screen and its inks, the same on every theme (maquette mise-a-jour v2, D). */
private val REQUIRED_CREAM = Color(0xFFFBF4EA)
private val REQUIRED_INK = Color(0xFF2A211B)
private val REQUIRED_SOFT = Color(0xFF6B5E54)
private val REQUIRED_KICKER = Color(0xFF1F5C3C)
private val REQUIRED_BLUE = Color(0xFF2F6486)
private val REQUIRED_BUTTON = Color(0xFF1B1B1B)

/**
 * « Cette version de Familia ne peut plus marcher » (maquette mise-a-jour v2, D): the whole screen,
 * without « Plus tard » nor back, only when config/app names a minimum above this version (a case
 * the admin ticks in « APK de publication »). Nothing is lost: « Mettre à jour », or the Drive.
 */
@Composable
fun UpdateRequiredScreen(
    installedVersionName: String,
    minVersionName: String,
    onUpdate: () -> Unit,
    onOpenDrive: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Back does not leave it for the app: the old version may break the data.
    BackHandler {}
    Column(
        modifier
            .fillMaxSize()
            .background(REQUIRED_CREAM)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.heightIn(min = 40.dp))
        UpdateOlive(size = 104)
        Text(
            stringResource(R.string.update_required_kicker),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = REQUIRED_KICKER,
            textAlign = TextAlign.Center,
        )
        Text(
            stringResource(R.string.update_required_title),
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = titleFontFamily, fontSize = FamSize.Large, lineHeight = 30.sp),
            fontWeight = FontWeight.SemiBold,
            color = REQUIRED_INK,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.update_required_line),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = REQUIRED_SOFT,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.heightIn(min = 48.dp))
        Button(
            onClick = onUpdate,
            colors = ButtonDefaults.buttonColors(containerColor = REQUIRED_BUTTON, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Text(stringResource(R.string.update_action), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
        }
        TextButton(
            onClick = onOpenDrive,
            colors = ButtonDefaults.textButtonColors(contentColor = REQUIRED_BLUE),
            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        ) {
            Text(stringResource(R.string.update_required_drive), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
        }
        Text(
            stringResource(R.string.update_required_versions, installedVersionName, minVersionName),
            fontWeight = FontWeight.Bold,
            fontSize = FamSize.Note,
            color = REQUIRED_SOFT,
            textAlign = TextAlign.Center,
        )
    }
}

@FamiliaPreviews
@Composable
private fun UpdateRequiredPreview() {
    FamiliaTheme { UpdateRequiredScreen("1.0.3", "1.0.8", {}, {}) }
}
