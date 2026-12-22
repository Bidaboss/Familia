package fr.familia.app.feature.feed

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.performClick
import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.model.Event
import fr.familia.app.core.model.EventTarget
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.yearago.MemoryAlbum
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * Les tuiles photos et envies de la gazette (maquettes tuiles-membres-v2 et tuiles-envies-v4, 04/12):
 * the photos fill the tile with « 📷 Photos · +n », the wishes are one per line, 2 shown and the rest
 * unfolded in place. Fictional names only.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class FeedTilesTest {

    @get:Rule
    val compose = createComposeRule()

    private val me = Member("a", "Camille", null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val noe = Member("b", "Noé", null, null, "h1", MemberProfile.ChildWithApp, false, emptyList(), null)
    private val context = FeedContext(me, Family(listOf(Household("h1", "Foyer Un")), listOf(me, noe)), LocalDate.of(2026, 12, 4), false)
    private val six = listOf("Fusée en briques", "Toupie lumineuse", "Camion de pompiers", "Ambulance avec son hélicoptère de secours", "Bateau pirate", "Casque de vélo")

    private fun wishes(titles: List<String>) = WishesFeedCard(WishesDay("l1", "b", LocalDate.of(2026, 12, 4), titles, Instant.parse("2026-12-04T17:48:00Z")))

    @Test
    fun `the pill counts the photos past the 4 of the tile`() {
        assertEquals(0, photoTileMore(1))
        assertEquals(0, photoTileMore(4))
        assertEquals(19, photoTileMore(23))
    }

    @Test
    fun `up to 2 wishes all show, past that the first 2 until unfolded`() {
        assertEquals(listOf("a", "b"), wishesShown(listOf("a", "b"), open = false))
        assertEquals(listOf("a", "b"), wishesShown(listOf("a", "b", "c"), open = false))
        assertEquals(listOf("a", "b", "c"), wishesShown(listOf("a", "b", "c"), open = true))
    }

    @Test
    fun `the photo tile says who, the album and how many photos`() {
        val album = FeedAlbum(MemoryAlbum(MemoryAlbum.Kind.Event, "e1", "Repas de fête"), "events/e1", LocalDate.of(2026, 12, 4))
        val photos = (1..23).map { AlbumPhoto("events/e1", "b", "Noé", it, Instant.parse("2026-12-04T18:54:00Z")) }
        compose.setContent { FamiliaTheme { AlbumFeedCard(album, LocalDate.of(2026, 12, 4), photos).Content(context) } }
        compose.onNodeWithText("Noé").assertIsDisplayed()
        // AUDIT-2 (19/12): the name of the album once, under the band; the band says what was done and when.
        compose.onNodeWithText("a ajouté 23\u00A0photos à l’album · 19\u00A0h\u00A054").assertIsDisplayed()
        compose.onNodeWithContentDescription("Noé a ajouté 23\u00A0photos à l’album, 19\u00A0h\u00A054").assertIsDisplayed()
        compose.onNodeWithText("Repas de fête").assertIsDisplayed()
        // The number is said once, in the band (GAZ-129).
        compose.onNodeWithText("23\u00A0photos ajoutées").assertDoesNotExist()
        compose.onNodeWithContentDescription("23\u00A0photos").assertIsDisplayed()
    }

    @Test
    fun `six wishes show 2, the link unfolds the 4 others in place, then folds them`() {
        compose.setContent { FamiliaTheme { wishes(six).Content(context) } }
        compose.onNodeWithText("Noé").assertIsDisplayed()
        compose.onNodeWithText("a ajouté 6\u00A0envies · 18\u00A0h\u00A048").assertIsDisplayed()
        compose.onNodeWithText("Toupie lumineuse").assertIsDisplayed()
        compose.onNodeWithText("Bateau pirate").assertDoesNotExist()
        compose.onNodeWithContentDescription("+ 4\u00A0autres envies").performClick()
        compose.onNodeWithText("Bateau pirate").assertIsDisplayed()
        compose.onNodeWithContentDescription("Voir moins").performClick()
        compose.onNodeWithText("Bateau pirate").assertDoesNotExist()
    }

    @Test
    fun `two wishes show whole, with no link`() {
        compose.setContent { FamiliaTheme { wishes(six.take(2)).Content(context) } }
        compose.onNodeWithText("Fusée en briques").assertIsDisplayed()
        compose.onNodeWithText("Toupie lumineuse").assertIsDisplayed()
        compose.onNodeWithContentDescription("Voir moins").assertDoesNotExist()
        compose.onNodeWithText("+", substring = true).assertDoesNotExist()
    }

    @Test
    fun `the event ticket says who planned it in its band, its title once and when`() {
        val event = Event(
            "e1", "Goûter du dimanche", LocalDate.of(2026, 12, 6), LocalTime.of(15, 30), null, null,
            EventTarget.ForFamily, "b", "Noé", createdAt = Instant.parse("2026-12-04T21:59:00Z"),
        )
        compose.setContent { FamiliaTheme { EventFeedCard(event, canAnswer = false, rsvps = null, comments = null).Content(context) } }
        compose.onNodeWithText("Noé").assertIsDisplayed()
        compose.onNodeWithText("a planifié un événement\u00A0· 22\u00A0h\u00A059").assertIsDisplayed()
        assertEquals(1, compose.onAllNodesWithText("Goûter du dimanche", substring = true, useUnmergedTree = true).fetchSemanticsNodes().size)
        compose.onNodeWithText("Dimanche 6\u00A0décembre\u00A0· 15\u00A0h\u00A030").assertIsDisplayed()
    }

    @Test
    fun `the line of who reacted takes 32 dp, its touch 56`() {
        compose.setContent {
            FamiliaTheme {
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier
                        .slimLine(REACTORS_LINE, 56.dp)
                        .testTag("line"),
                )
            }
        }
        val node = compose.onNodeWithTag("line").fetchSemanticsNode()
        assertEquals(56f, node.size.height / compose.density.density, 0.5f)
    }

    @Test
    fun `a touch 4 dp from the edges of the 56 dp zone opens who reacted, not the pills above`() {
        var opened = 0
        var pills = 0
        compose.setContent {
            FamiliaTheme {
                androidx.compose.foundation.layout.Column {
                    androidx.compose.foundation.layout.Row {
                        repeat(2) {
                            androidx.compose.foundation.layout.Box(
                                androidx.compose.ui.Modifier
                                    .size(width = 120.dp, height = 56.dp)
                                    .clickable { pills++ },
                            )
                        }
                    }
                    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.testTag("slot")) {
                        ReactorsSummary(GazetteThread(), meId = "me", ink = androidx.compose.ui.graphics.Color.Black) { opened++ }
                    }
                    androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(40.dp))
                }
            }
        }
        val slot = compose.onNodeWithTag("slot").fetchSemanticsNode().boundsInRoot
        val dp = compose.density.density
        assertEquals(32f, slot.height / dp, 0.5f)
        val zoneTop = slot.center.y - 28f * dp
        val zoneBottom = slot.center.y + 28f * dp
        compose.onRoot().performTouchInput { click(Offset(slot.left + 20f * dp, zoneTop + 4f * dp)) }
        compose.onRoot().performTouchInput { click(Offset(slot.left + 20f * dp, zoneBottom - 4f * dp)) }
        assertEquals(2, opened)
        assertEquals(0, pills)
    }
}
