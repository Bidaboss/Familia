package fr.familia.app.screenshots

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.model.DefiColor
import fr.familia.app.core.model.DefiDraft
import fr.familia.app.core.model.MonthDefi
import fr.familia.app.core.model.defiMembers
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.LocalMemberPhotos
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.feed.DefiTicket
import fr.familia.app.feature.members.photo.previewPicture
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth

/** « Le ticket joyeux » (carte-defi-v2.png): the new défi, then after a share. Fictional family. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class DefiTicketScreenshotTest {

    private val noel = MonthDefi(
        YearMonth.of(2026, 12),
        DefiDraft("🎄", "Le mois de Noël", "Décorations, traditions, recettes de Noël : montrez Noël chez vous.", "Partager Noël chez moi", DefiColor.Forest),
        participantIds = setOf("adult1"),
    )
    private val cuisine = MonthDefi(
        YearMonth.of(2027, 2),
        DefiDraft("🍲", "Le mois de la cuisine", "Cuisinez une recette d'un autre foyer.", "Je partage mon plat", DefiColor.Rust),
        participantIds = setOf("adult1", "admin1"),
    )

    private val tickets: @Composable () -> Unit = {
        Surface {
            Column(Modifier.padding(16.dp)) {
                DefiTicket(noel, defiMembers(TestFamily.family), LocalDate.of(2026, 12, 1), myShares = 0, onOpen = {}, onShare = {})
                DefiTicket(cuisine, defiMembers(TestFamily.family), LocalDate.of(2027, 2, 8), myShares = 2, onOpen = {}, onShare = {}, modifier = Modifier.padding(top = 16.dp))
            }
        }
    }

    @Test
    fun ticketsLight() = capture("defi_ticket_clair", content = tickets)

    @Test
    @Config(qualifiers = "+night")
    fun ticketsDark() = capture("defi_ticket_sombre", darkTheme = true, content = tickets)

    @Test
    @Config(fontScale = 2f)
    fun ticketsFontScale200() = capture("defi_ticket_police_200", content = tickets)

    /** With photos: adult1 took part (photo framed), adult2 not yet (photo in grey), the others an initial. */
    @Test
    fun ticketWithPhotos() = capture("defi_ticket_photos") {
        CompositionLocalProvider(LocalMemberPhotos provides mapOf("adult1" to previewPicture(), "adult2" to previewPicture())) {
            Surface {
                DefiTicket(noel, defiMembers(TestFamily.family), LocalDate.of(2026, 12, 1), myShares = 0, onOpen = {}, onShare = {}, modifier = Modifier.padding(16.dp))
            }
        }
    }

    private fun capture(name: String, darkTheme: Boolean = false, content: @Composable () -> Unit) {
        captureRoboImage("build/outputs/roborazzi/$name.png") {
            FamiliaTheme(darkTheme = darkTheme) { content() }
        }
    }
}
