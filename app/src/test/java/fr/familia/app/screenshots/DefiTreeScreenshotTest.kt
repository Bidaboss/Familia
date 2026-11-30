package fr.familia.app.screenshots

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.defis.tree.DefiTreeDrawing
import fr.familia.app.feature.defis.tree.DefiTreeSpecies
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The challenge tree: four stages per species (seed, young tree, mid-year, November) and the
 * full tree on its own. Won months: all but April and July, as in the mock-up.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class DefiTreeScreenshotTest {
    private val won = setOf(1, 2, 3, 5, 6, 8, 9, 10, 11, 12)
    private fun guests(stage: Int) = (1..stage).count { it in won }

    @Test
    fun olive() = stages(DefiTreeSpecies.OLIVE)

    @Test
    fun oak() = stages(DefiTreeSpecies.OAK)

    @Test
    fun cherry() = stages(DefiTreeSpecies.CHERRY)

    @Test
    fun maple() = stages(DefiTreeSpecies.MAPLE)

    @Test
    fun apple() = stages(DefiTreeSpecies.APPLE)

    @Test
    fun oliveFullTree() = capture("defis_arbre_olivier_complet") {
        Card { DefiTreeDrawing(DefiTreeSpecies.OLIVE, 12, won, guests(12), onAnimalTap = {}) }
    }

    @Test
    fun oliveNoSuccess() = capture("defis_arbre_olivier_sans_reussite") {
        Card { DefiTreeDrawing(DefiTreeSpecies.OLIVE, 8, emptySet(), 0, onAnimalTap = {}) }
    }

    private fun stages(species: DefiTreeSpecies) = capture("defis_arbre_${species.name.lowercase()}") {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(listOf(1, 3), listOf(6, 9), listOf(11, 12)).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { stage ->
                        Column(Modifier.weight(1f)) {
                            Card {
                                DefiTreeDrawing(species, stage, won, guests(stage), onAnimalTap = {})
                                Text("Étape $stage", fontSize = 12.sp, color = Color(0xFF3A2A1A))
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Card(content: @Composable () -> Unit) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color(0xFFEAF6E4), Color(0xFFFFF6E8))), RoundedCornerShape(26.dp))
                .padding(8.dp),
        ) { content() }
    }

    private fun capture(name: String, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme { content() }
        }
    }
}
