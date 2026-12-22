package fr.familia.app.feature.feed

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.Modifier
import fr.familia.app.core.theme.FamiliaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The socle of the tiles « ticket » v2 (spec-tuiles-gazette-v2): the band grows with the font, the
 * yellow label stays whole, the tile stays cream. The foot: FamSocialFootTest. Fictional names only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class GazetteTileTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `a pastel stays the same for a member`() {
        assertEquals(gazettePastel("m1"), gazettePastel("m1"))
    }

    @Test
    fun `at 130 percent the band grows and the yellow label stays whole`() {
        compose.setContent {
            FamiliaTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, 1.3f)) {
                    androidx.compose.foundation.layout.Column {
                        androidx.compose.foundation.layout.Box(Modifier.testTag("member")) {
                            GazetteMemberBand(null, "Camille", "a écrit un long message pour toute la famille", "✍️")
                        }
                        GazetteLightBand("Image du jour du vendredi", "VEN. 4\u00A0DÉC.", "🖼️", GazetteBand.Auto)
                    }
                }
            }
        }
        // The thin band (AUDIT-2, 19/12): 52 at least, it grows with the font and never cuts « … ».
        val height = compose.onNodeWithTag("member").fetchSemanticsNode().size.height / compose.density.density
        assertTrue("band of $height dp", height > 52f)
        val sub = compose.onNodeWithText("a écrit un long message pour toute la famille", useUnmergedTree = true).fetchSemanticsNode()
        val subLayout = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        sub.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(subLayout)
        val lines = subLayout.first()
        assertTrue("subtitle on ${lines.lineCount} lines", lines.lineCount >= 2)
        assertTrue((0 until lines.lineCount).none { lines.isLineEllipsized(it) })
        compose.onNodeWithText("VEN. 4\u00A0DÉC.", substring = false, useUnmergedTree = true).assertIsDisplayed()
        val label = compose.onNodeWithText("VEN. 4\u00A0DÉC.", useUnmergedTree = true).fetchSemanticsNode()
        val layout = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
        label.config[androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult].action?.invoke(layout)
        // One line, not cut: the label is drawn as wide as its whole text.
        val text = layout.first()
        assertEquals(1, text.lineCount)
        assertEquals(false, text.isLineEllipsized(0))
        val whole = kotlin.math.ceil(text.multiParagraph.intrinsics.maxIntrinsicWidth).toInt()
        assertTrue("label of ${label.size.width} px for a text of $whole px", label.size.width >= whole)
    }

    @Test
    fun `the tile stays cream, even under a dark theme`() {
        var dark: GazettePalette? = null
        var light: GazettePalette? = null
        compose.setContent {
            FamiliaTheme(darkTheme = true) { dark = gazettePalette() }
            FamiliaTheme(darkTheme = false) { light = gazettePalette() }
        }
        compose.waitForIdle()
        assertEquals(GazettePalette.Light, dark)
        assertEquals(GazettePalette.Light, light)
    }

    @Test
    fun `a word of a member is a ticket with its last comment over the foot`() {
        val me = fr.familia.app.core.model.Member("a", "Camille", null, null, "h1", fr.familia.app.core.model.MemberProfile.Adult, false, emptyList(), null)
        val family = fr.familia.app.core.model.Family(listOf(fr.familia.app.core.model.Household("h1", "Foyer Un")), listOf(me))
        val threads = object : fr.familia.app.core.data.GazetteThreadRepository {
            override fun observe(threadId: String) = kotlinx.coroutines.flow.flowOf(
                fr.familia.app.core.data.GazetteThread(
                    reactions = mapOf("b" to "❤️"),
                    commentCount = 1,
                    last = listOf(fr.familia.app.core.data.GazetteLastComment("c1", "b", "Noé", "Trop beau !", null)),
                ),
            )
            override suspend fun react(threadId: String, memberId: String, reaction: String?) = Unit
        }
        val post = fr.familia.app.core.model.GazettePost("p1", "a", "Camille", "Premier bain de mer", createdAt = java.time.Instant.parse("2026-12-04T17:12:00Z"))
        val state = FeedState(
            cards = listOf(PostFeedCard(post, posts = null)),
            context = FeedContext(me, family, java.time.LocalDate.of(2026, 12, 4), false),
            unseen = 0,
            canLoadMore = false,
            onMore = {},
            onSeen = {},
            social = FeedSocialEnv(threads, null, me, false),
        )
        compose.setContent { FamiliaTheme { FeedList(state, onPublish = {}) } }
        compose.onNodeWithText("a publié un mot\u00A0· 18\u00A0h\u00A012").assertIsDisplayed()
        // TalkBack reads the thin band at once (AUDIT-2, rule 7).
        compose.onNodeWithContentDescription("Camille a publié un mot, 18\u00A0h\u00A012").assertIsDisplayed()
        compose.onNodeWithText("Premier bain de mer").assertIsDisplayed()
        compose.onNodeWithText("Noé Trop beau !", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Qui a réagi", substring = true).assertExists()
        compose.onNodeWithContentDescription("Ouvrir les commentaires", substring = true).assertExists()
    }

    @Test
    fun `the menu of my publication is a touch of 56`() {
        compose.setContent { FamiliaTheme { GazetteMemberBand(null, "Camille", "a publié un mot\u00A0· 18 h 12", "✍️", onMenu = {}) } }
        val node = compose.onNodeWithContentDescription("Options de la publication").fetchSemanticsNode()
        val side = minOf(node.size.width, node.size.height) / compose.density.density
        assertTrue("touch of $side dp", side >= 56f)
    }

    @Test
    fun `TalkBack reads the thin band at once, a comma for each dot`() {
        assertEquals("Camille a publié un mot, 18\u00A0h\u00A012", gazetteBandSpoken("Camille", "a publié un mot\u00A0· 18\u00A0h\u00A012"))
        assertEquals("Noé a ajouté 23 photos à l’album, 14 h 30", gazetteBandSpoken("Noé", "a ajouté 23 photos à l’album · 14 h 30"))
    }

    @Test
    fun `the yellow labels say the day, the month, a day of another year`() {
        assertEquals("VEN. 4\u00A0DÉC.", gazetteDayLabel(java.time.LocalDate.of(2026, 12, 4)))
        assertEquals("DÉCEMBRE", gazetteMonthLabel(java.time.YearMonth.of(2026, 12)))
        assertEquals("3\u00A0DÉC.\u00A02025", gazetteDateLabel(java.time.LocalDate.of(2025, 12, 3)))
    }
}
