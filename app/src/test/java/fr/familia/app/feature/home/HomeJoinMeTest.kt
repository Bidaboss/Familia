package fr.familia.app.feature.home

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.core.ui.ClayCard
import fr.familia.app.core.ui.ClayCardTitle
import fr.familia.app.feature.joinme.JoinMeHomeContent
import fr.familia.app.feature.joinme.previewJoinMe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant

/** « Rejoignez-moi » back on the Accueil (l'admin, 20/11): a place I was sent, in the banner « À la une ». */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h1600dp-xxhdpi")
class HomeJoinMeTest {

    @get:Rule
    val compose = createComposeRule()

    private fun show(withShares: Boolean) = compose.setContent {
        FamiliaTheme {
            HomeR1bisScreen(
                previewHome(), HomeActions(), HomeR1bisActions(),
                feed = { banner, _ -> banner() },
                myDayOpen = true,
                joinMe = if (withShares) {
                    {
                        ClayCard {
                            ClayCardTitle("Rejoignez-moi")
                            JoinMeHomeContent(previewJoinMe(Instant.parse("2026-11-21T16:00:00Z")), false, {})
                        }
                    }
                } else {
                    null
                },
            )
        }
    }

    @Test
    fun `a place I was sent is in the banner, with Itinéraire, and my own share with Ne plus partager`() {
        show(withShares = true)
        compose.onAllNodesWithText("Plage des Sables", substring = true).assertCountEquals(1)
        compose.onAllNodesWithText("Itinéraire").assertCountEquals(1)
        compose.onAllNodesWithText("Ne plus partager").assertCountEquals(1)
    }

    @Test
    fun `without a share the Accueil has no Rejoignez-moi`() {
        show(withShares = false)
        compose.onAllNodesWithText("Rejoignez-moi").assertCountEquals(0)
    }
}
