package fr.familia.app.feature.feed

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import fr.familia.app.core.album.AlbumPhoto
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.yearago.MemoryAlbum
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate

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
        compose.onNodeWithText("Noé a ajouté 23 photos").assertIsDisplayed()
        compose.onNodeWithText("Album · Repas de fête · 19\u00A0h\u00A054").assertIsDisplayed()
        compose.onNodeWithContentDescription("23 photos").assertIsDisplayed()
    }

    @Test
    fun `six wishes show 2, the link unfolds the 4 others in place, then folds them`() {
        compose.setContent { FamiliaTheme { wishes(six).Content(context) } }
        compose.onNodeWithText("Noé a ajouté 6 envies").assertIsDisplayed()
        compose.onNodeWithText("Toupie lumineuse").assertIsDisplayed()
        compose.onNodeWithText("Bateau pirate").assertDoesNotExist()
        compose.onNodeWithContentDescription("+ 4 autres envies").performClick()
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
}
