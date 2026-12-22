package fr.familia.app.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.background
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.feed.GazetteActionFoot
import fr.familia.app.feature.feed.GazetteBand
import fr.familia.app.feature.feed.GazetteBody
import fr.familia.app.feature.feed.GazetteLightBand
import fr.familia.app.feature.feed.GazetteMemberBand
import fr.familia.app.feature.feed.FamSocialFoot
import fr.familia.app.feature.feed.FootComments
import fr.familia.app.feature.feed.FootState
import fr.familia.app.feature.feed.GazetteTile
import fr.familia.app.feature.feed.GazetteTileGap
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The socle of the tiles « ticket » v2 (spec-tuiles-gazette-v2, maquette gazette-2jours-v10): a
 * member's tile, an automatic one and a memory, in light, in dark and with the font at 130 %.
 * Fictional names only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h900dp-xxhdpi")
class GazetteTileScreenshotTest {

    @Composable
    private fun Tiles() {
        Column(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(GazetteTileGap),
        ) {
            GazetteTile(
                band = { GazetteMemberBand(null, "Camille", "a écrit · il y a 2 h", "✍️") },
                onOpen = {},
                foot = {
                    FamSocialFoot(
                        FootState(null, false, listOf("❤️", "😮"), "Noé et 3 autres", 4, 2, FootComments.Open, readOnly = false),
                        onReact = {}, onComment = {}, onWho = {}, onComments = {},
                    )
                },
            ) { GazetteBody { Text("Premier bain de mer de l'hiver, l'eau était à 12 degrés et personne n'a reculé.") } }
            GazetteTile(
                band = { GazetteLightBand("Image du jour", "VEN. 4 DÉC.", "🖼️", GazetteBand.Auto) },
                onOpen = {},
                foot = { GazetteActionFoot("📜 Ce jour-là · 3 dates", onClick = {}, unfolded = false) },
            ) { GazetteBody { Text("Un phare sous la neige, au petit matin.") } }
            GazetteTile(
                band = { GazetteLightBand("Il y a un an", "4 DÉC. 2025", "⏳", GazetteBand.Memory) },
                onOpen = {},
                foot = { GazetteActionFoot("📷 Revoir l'album", onClick = {}) },
            ) { GazetteBody { Text("Le sapin de l'an dernier, avant les boules.") } }
        }
    }

    @Test
    fun light() = capture("gazette_v2_socle_clair", dark = false, scale = 1f)

    @Test
    fun dark() = capture("gazette_v2_socle_sombre", dark = true, scale = 1f)

    @Test
    fun bigFont() = capture("gazette_v2_socle_police_130", dark = false, scale = 1.3f)

    private fun capture(name: String, dark: Boolean, scale: Float) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = dark) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) { Tiles() }
            }
        }
    }
}
