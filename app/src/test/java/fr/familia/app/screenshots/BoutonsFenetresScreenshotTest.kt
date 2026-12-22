package fr.familia.app.screenshots

import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import fr.familia.app.core.model.Recipe
import fr.familia.app.core.model.RecipeCategory
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.FamButtonTone
import fr.familia.app.core.ui.FamChoiceDialog
import fr.familia.app.core.ui.FamChoiceRow
import fr.familia.app.core.ui.FamConfirmDialog
import fr.familia.app.core.ui.FamDialogAction
import fr.familia.app.core.ui.FamInfoDialog
import fr.familia.app.core.ui.FamTextButton
import fr.familia.app.core.ui.FamTimePickerDialog
import fr.familia.app.core.ui.LocalFamTone
import fr.familia.app.feature.recipes.RecipeGroup
import fr.familia.app.feature.recipes.RecipePickerContent
import fr.familia.app.feature.recipes.RecipeRow
import fr.familia.app.feature.recipes.RecipesUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalTime

/** The four buttons and the five windows of Familia (planche AUDIT-32), at 100, 130 and 200 %, and on 320 dp. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class BoutonsFenetresScreenshotTest {

    @Composable
    private fun Buttons(tone: FamButtonTone) = CompositionLocalProvider(LocalFamTone provides tone) {
        Column(
            Modifier.fillMaxWidth().background(if (tone == FamButtonTone.Trip) Fam.TripSky else Fam.Cream).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val wide = Modifier.fillMaxWidth()
            FamButton("Enregistrer", {}, wide)
            FamButton("Enregistrer", {}, wide, enabled = false)
            // The wheel turns for ever: only its still words are drawn here.
            FamButton("Ajouter des photos à l’album", {}, wide, kind = FamButtonKind.Secondary, leading = "📷")
            FamButton("Ajouter", {}, wide, kind = FamButtonKind.Secondary, enabled = false)
            FamButton("Supprimer", {}, wide, kind = FamButtonKind.Danger, icon = Icons.Outlined.Delete)
            FamTextButton("En savoir plus", {})
            FamTextButton("Tout le planning", {}, opens = true)
        }
    }

    private fun buttons(name: String, tone: FamButtonTone = FamButtonTone.Family) =
        captureRoboImage("build/outputs/roborazzi/$name.png") { FamiliaTheme(darkTheme = false) { Buttons(tone) } }

    @Test
    fun buttons100() = buttons("boutons_communs")

    @Test
    @Config(fontScale = 1.3f)
    fun buttons130() = buttons("boutons_communs_police_130")

    @Test
    @Config(fontScale = 2f)
    fun buttons200() = buttons("boutons_communs_police_200")

    @Test
    fun buttonsTrip() = buttons("boutons_communs_voyages", FamButtonTone.Trip)

    /** A window is its own screen: the whole screen is captured, from a plain activity (see TaleConfirmScreenshotTest). */
    private fun window(name: String, content: @Composable () -> Unit) {
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent { FamiliaTheme(darkTheme = false) { content() } }
        shadowOf(Looper.getMainLooper()).idle()
        captureScreenRoboImage("build/outputs/roborazzi/$name.png")
    }

    private val question = @Composable {
        FamConfirmDialog("Supprimer « Gâteau aux pommes » ?", "Supprimer la recette", {}, {}, body = "Elle disparaît du carnet pour toute la famille.", danger = true)
    }
    private val info = @Composable { FamInfoDialog("Ça n’a pas marché", "Vérifie ta connexion, puis réessaie.", {}) }
    private val choice = @Composable {
        FamChoiceDialog("Modifier un événement qui revient", {}, body = "Ce changement vaut pour :") {
            FamChoiceRow("Cette fois seulement", {})
            FamChoiceRow("Celle-ci et les suivantes", {}, selected = true)
        }
    }
    private val hour = @Composable { FamTimePickerDialog(LocalTime.of(12, 30), {}, {}, onNone = {}) }
    private val form = @Composable {
        FamConfirmDialog("Budget pour Inès", "Enregistrer le budget", {}, {}, other = FamDialogAction("Retirer le budget", {}, danger = true), content = {
            OutlinedTextField("60", {}, label = { Text("Montant en euros") }, supportingText = { Text("Laisse vide pour ne pas avoir de budget.") }, modifier = Modifier.fillMaxWidth())
        })
    }

    @Test
    fun question100() = window("fenetre_question", question)

    @Test
    @Config(fontScale = 1.3f)
    fun question130() = window("fenetre_question_police_130", question)

    @Test
    @Config(fontScale = 2f)
    fun question200() = window("fenetre_question_police_200", question)

    @Test
    fun info100() = window("fenetre_information", info)

    @Test
    fun choice100() = window("fenetre_choix", choice)

    @Test
    @Config(fontScale = 2f)
    fun choice200() = window("fenetre_choix_police_200", choice)

    @Test
    fun hour100() = window("fenetre_heure", hour)

    @Test
    @Config(fontScale = 2f)
    fun hour200() = window("fenetre_heure_police_200", hour)

    @Test
    @Config(qualifiers = "w320dp-h640dp-xhdpi", fontScale = 1.3f)
    fun hourNarrow() = window("fenetre_heure_320dp_police_130", hour)

    @Test
    fun form100() = window("fenetre_saisie", form)

    @Test
    @Config(fontScale = 2f)
    fun form200() = window("fenetre_saisie_police_200", form)

    /** The recipe picker keeps its own scrolling list inside the window. */
    @Test
    fun recipes() {
        val rows = (1..30).map { RecipeRow(Recipe("r$it", "Recette $it.", "", null, null, "", "", emptyList(), "m1", "", null), null) }
        val state = RecipesUiState.Ready(listOf(RecipeGroup(RecipeCategory.Divers, rows)), "", rows.size)
        captureWindowLooks("fenetre_recettes", looks = listOf(Look.Normal, Look.Text200)) { RecipePickerContent(state, {}, {}, {}) }
    }
}
