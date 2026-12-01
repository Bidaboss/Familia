package fr.familia.app.screenshots

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.FamilyTree
import fr.familia.app.core.model.TreeSeason
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.tree.TreeDrawing
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The clay tree drawing (still used by the family tree screen) in light and dark. Fictional data. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class TreeScreenshotTest {

    private fun tree(leaves: Int, season: TreeSeason, bloomed: Boolean): @Composable () -> Unit = {
        Surface { TreeDrawing(FamilyTree(leaves), season, bloomed = bloomed, modifier = Modifier.size(160.dp)) }
    }

    @Test
    fun treeLight() = capture("arbre_clair", content = tree(74, TreeSeason.Winter, bloomed = false))

    @Test
    @Config(qualifiers = "+night")
    fun treeDark() = capture("arbre_sombre", darkTheme = true, content = tree(74, TreeSeason.Winter, bloomed = false))

    /** The tallest tree, in summer: both rows of tufts. */
    @Test
    fun treeTallSummer() = capture("arbre_grand_ete", content = tree(1000, TreeSeason.Summer, bloomed = false))

    @Test
    fun treeBloomedLight() = capture("arbre_fleuri_clair", content = tree(74, TreeSeason.Winter, bloomed = true))

    private fun capture(name: String, darkTheme: Boolean = false, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = darkTheme) { content() }
        }
    }
}
