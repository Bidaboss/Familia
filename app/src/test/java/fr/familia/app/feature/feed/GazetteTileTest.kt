package fr.familia.app.feature.feed

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
 * yellow label stays whole, the foot keeps its icons with a large font, the pill opens who reacted,
 * dark mode takes the brown body. Fictional names only.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-xxhdpi")
class GazetteTileTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `the pill says the two first reactions, their count and the comments`() {
        assertEquals("❤️😮 4 · 💬 2", gazetteReactionsText(listOf("❤️", "😮", "😂"), 4, 2))
        assertEquals("❤️ 1", gazetteReactionsText(listOf("❤️"), 1, 0))
        assertEquals("💬 3", gazetteReactionsText(emptyList(), 0, 3))
        assertEquals("", gazetteReactionsText(emptyList(), 0, 0))
    }

    @Test
    fun `a pastel stays the same for a member`() {
        assertEquals(gazettePastel("m1"), gazettePastel("m1"))
    }

    private fun foot(scale: Float, onWho: () -> Unit = {}, onLike: () -> Unit = {}) {
        compose.setContent {
            FamiliaTheme {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, scale)) {
                    GazetteTile(
                        band = { GazetteMemberBand(null, "Camille", "a écrit · il y a 2 h", "✍️") },
                        onOpen = {},
                        foot = {
                            GazetteMemberFoot(
                                mine = null, likeLabel = "J'aime", spoken = "J'aime", readOnly = false, comment = {},
                                reactions = listOf("❤️", "😮"), reactionCount = 4, commentCount = 2,
                                onLike = onLike, onChoose = {}, onWho = onWho,
                            )
                        },
                    ) { GazetteBody { Text("Premier bain de mer") } }
                }
            }
        }
    }

    @Test
    fun `the foot says J aime and Commenter at the normal font`() {
        foot(1f)
        compose.onNodeWithText("J'aime", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Commenter", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun `at 130 percent the foot keeps its icons, their names stay spoken`() {
        foot(1.3f)
        assertEquals(0, compose.onAllNodesWithText("Commenter", useUnmergedTree = true).fetchSemanticsNodes().size)
        compose.onNodeWithContentDescription("Commenter").assertIsDisplayed()
        compose.onNodeWithContentDescription("J'aime").assertIsDisplayed()
    }

    @Test
    fun `the pill opens who reacted, J aime gives a reaction`() {
        var who = 0
        var likes = 0
        foot(1f, onWho = { who++ }, onLike = { likes++ })
        compose.onNodeWithContentDescription("❤️😮 4 · 💬 2. Qui a réagi").performClick()
        compose.onNodeWithContentDescription("J'aime").performClick()
        assertEquals(1, who)
        assertEquals(1, likes)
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
                        GazetteLightBand("Image du jour du vendredi", "VEN. 4 DÉC.", "🖼️", GazetteBand.Auto)
                    }
                }
            }
        }
        val height = compose.onNodeWithTag("member").fetchSemanticsNode().size.height / compose.density.density
        assertTrue("band of $height dp", height > 68f)
        compose.onNodeWithText("VEN. 4 DÉC.", substring = false, useUnmergedTree = true).assertIsDisplayed()
        val label = compose.onNodeWithText("VEN. 4 DÉC.", useUnmergedTree = true).fetchSemanticsNode()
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
    fun `dark mode takes the brown body, light the cream`() {
        var dark: GazettePalette? = null
        var light: GazettePalette? = null
        compose.setContent {
            FamiliaTheme(darkTheme = true) { dark = gazettePalette() }
            FamiliaTheme(darkTheme = false) { light = gazettePalette() }
        }
        compose.waitForIdle()
        assertEquals(GazettePalette.Dark, dark)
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
        compose.onNodeWithText("a publié un mot · 18\u00A0h\u00A012").assertIsDisplayed()
        compose.onNodeWithText("Premier bain de mer").assertIsDisplayed()
        compose.onNodeWithText("Noé Trop beau !", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("❤️ 1 · 💬 1. Qui a réagi").assertIsDisplayed()
    }

    @Test
    fun `the yellow labels say the day, the month, a day of another year`() {
        assertEquals("VEN. 4 DÉC.", gazetteDayLabel(java.time.LocalDate.of(2026, 12, 4)))
        assertEquals("DÉCEMBRE", gazetteMonthLabel(java.time.YearMonth.of(2026, 12)))
        assertEquals("3 DÉC. 2025", gazetteDateLabel(java.time.LocalDate.of(2025, 12, 3)))
    }
}
