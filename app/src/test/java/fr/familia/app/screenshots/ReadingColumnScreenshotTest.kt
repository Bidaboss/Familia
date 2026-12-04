package fr.familia.app.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassPage
import fr.familia.app.core.ui.SkeletonListRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The reading column (DESIGN-4): 640 dp at most, centered on a tablet in landscape; unchanged on a phone. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class ReadingColumnScreenshotTest {

    private val page: @Composable () -> Unit = {
        GlassPage(
            title = "Sondage",
            onBack = {},
            bottomBar = { GlassButton("Enregistrer", {}, Modifier.fillMaxWidth().padding(16.dp), strong = true) },
        ) { padding ->
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(padding)) {
                items(4) { SkeletonListRow() }
            }
        }
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-land-mdpi")
    fun tabletLandscape() = capture("colonne_tablette_paysage")

    @Test
    @Config(qualifiers = "w360dp-h780dp-xxhdpi")
    fun phone() = capture("colonne_telephone")

    private fun capture(name: String) {
        captureRoboImage("build/outputs/roborazzi/$name.png") { FamiliaTheme { page() } }
    }
}
