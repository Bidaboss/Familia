package fr.familia.app.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.FamiliaTopBar
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.core.ui.SideBySide
import fr.familia.app.core.ui.TopBarEditAction
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The shared pieces of AUDIT-25 (texte à 100, 130 et 200 %) on 360 dp: two bars (a long word, a
 * long title with « Modifier »), a pair of buttons and an avatar beside a name. At 200 %, the title
 * goes under « Retour », « Modifier » becomes a pencil, the buttons stack and the avatar stays × 1,3.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class CoreTextScreenshotTest {

    private val camille = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)

    @Test
    fun core() = capture("socle_texte")

    @Test
    @Config(fontScale = 1.3f)
    fun coreFontScale130() = capture("socle_texte_police_130")

    @Test
    @Config(fontScale = 2f)
    fun coreFontScale200() = capture("socle_texte_police_200")

    private fun capture(name: String) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme {
                Column(Modifier.fillMaxSize().background(Fam.Cream), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    FamiliaTopBar(title = "Administration", onBack = {})
                    FamiliaTopBar(title = "Surprises offertes récemment", onBack = {}) {
                        TopBarEditAction("Modifier la fiche", onClick = {}) {
                            Text("Modifier la fiche", fontSize = FamSize.Body, modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp))
                        }
                    }
                    SideBySide(Modifier.padding(horizontal = 16.dp), spacing = 12.dp) { item ->
                        GlassButton("Annuler", onClick = {}, modifier = item)
                        GlassButton("Enregistrer", onClick = {}, modifier = item, strong = true)
                    }
                    Row(
                        Modifier.padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MemberAvatar(camille, size = 44.dp)
                        Text("Camille, anniversaire le 4 mai", fontSize = FamSize.Body)
                    }
                }
            }
        }
    }
}
