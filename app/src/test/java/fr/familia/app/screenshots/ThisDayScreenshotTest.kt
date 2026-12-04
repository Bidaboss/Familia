package fr.familia.app.screenshots

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.ThisDay
import fr.familia.app.core.model.ThisDayEvent
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.feed.ThisDayTicket
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * L'image du jour (récit 139), to compare with image-du-jour-FIGE-v1: folded, unfolded, at 200 %
 * and in the dark theme (the card stays the same). The image does not load in the tests: its place
 * shows empty. Illustrative texts.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class ThisDayScreenshotTest {

    private val day = ThisDay(
        day = LocalDate.of(2026, 12, 2),
        imageUrl = "https://upload.wikimedia.org/wikipedia/commons/thumb/a/ab/Lac.jpg/1280px-Lac.jpg",
        imageWidth = 4000,
        imageHeight = 2667,
        caption = "Un lac de montagne au lever du soleil, dans un parc national du Canada.",
        author = "Jean Exemple",
        license = "CC BY-SA 4.0",
        pageUrl = "https://commons.wikimedia.org/wiki/File:Lac.jpg",
        events = listOf(
            ThisDayEvent(1804, "Napoléon Ier est sacré empereur à Notre-Dame de Paris."),
            ThisDayEvent(1805, "Victoire de Napoléon à Austerlitz."),
            ThisDayEvent(1997, "Signature à Ottawa de la convention sur l’interdiction de l’emploi, du stockage, de la production et du transfert des mines antipersonnel et sur leur destruction."),
        ),
        eventsUrl = "https://fr.wikipedia.org/wiki/2_d%C3%A9cembre",
    )

    private fun ticket(open: Boolean): @Composable () -> Unit = {
        Surface { ThisDayTicket(day, open, onEvents = {}, onImage = {}, modifier = Modifier.padding(12.dp)) }
    }

    @Test
    fun folded() = capture("image_du_jour_replie", ticket(false))

    @Test
    fun unfolded() = capture("image_du_jour_deplie", ticket(true))

    @Test
    @Config(fontScale = 2f)
    fun unfolded200() = capture("image_du_jour_deplie_200", ticket(true))

    @Test
    fun foldedDark() = capture("image_du_jour_replie_sombre", ticket(false), darkTheme = true)

    private fun capture(name: String, content: @Composable () -> Unit, darkTheme: Boolean = false) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = darkTheme) { content() }
        }
    }
}
