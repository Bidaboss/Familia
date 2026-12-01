package fr.familia.app.screenshots

import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.DefiColor
import fr.familia.app.core.model.DefiDraft
import fr.familia.app.core.model.DefiItem
import fr.familia.app.core.model.DefiSections
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.defis.admin.DefiListActions
import fr.familia.app.feature.defis.admin.DefiListContent
import fr.familia.app.feature.defis.admin.DefiListUiState
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.YearMonth

/** Administration > Défis (récit 35 ter, defis-v1.png écrans 4 et 8). Fictional data. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class DefiListScreenshotTest {

    private val december = YearMonth.of(2026, 12)

    private fun item(id: String, emoji: String, title: String, rank: Int, month: YearMonth? = null) =
        DefiItem(id, DefiDraft(emoji, title, "", "Partager", DefiColor.Forest), rank, month)

    private val full = DefiSections.of(
        listOf(
            item("noel", "🎄", "Le mois de Noël", 0, december),
            item("a", "🌟", "Le mois des souhaits", 0),
            item("b", "🍲", "Le mois de la cuisine", 1),
            item("c", "🌱", "Le mois de la nature", 2),
            item("d", "🎲", "Le mois du jeu", 3),
            item("old", "📜", "Le mois du souvenir", 0, YearMonth.of(2026, 11)),
        ),
        december,
    )

    private val empty = DefiSections.of(
        listOf(item("noel", "🎄", "Le mois de Noël", 0, december), item("old", "📜", "Le mois du souvenir", 0, YearMonth.of(2026, 11))),
        december,
    )

    private fun list(sections: DefiSections): @Composable () -> Unit = {
        Surface { DefiListContent(DefiListUiState.Ready(sections), failed = false, actions = DefiListActions()) }
    }

    @Test
    fun listLight() = capture("defis_admin_liste_clair", content = list(full))

    @Test
    @Config(qualifiers = "+night")
    fun listDark() = capture("defis_admin_liste_sombre", darkTheme = true, content = list(full))

    @Test
    @Config(fontScale = 2f)
    fun listFontScale200() = capture("defis_admin_liste_police_200", content = list(full))

    @Test
    fun exhaustedLight() = capture("defis_admin_liste_epuisee_clair", content = list(empty))

    private fun capture(name: String, darkTheme: Boolean = false, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = darkTheme) { content() }
        }
    }
}
