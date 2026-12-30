package fr.familia.app.screenshots

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import fr.familia.app.core.data.CommentPage
import fr.familia.app.core.data.EventCommentRepository
import fr.familia.app.core.data.GazetteLastComment
import fr.familia.app.core.data.GazetteThread
import fr.familia.app.core.data.GazetteThreadRepository
import fr.familia.app.core.model.Birthday
import fr.familia.app.core.model.EventComment
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.GazettePost
import fr.familia.app.core.model.Household
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.MemberProfile
import fr.familia.app.core.model.WhoIsItPost
import dev.chrisbanes.haze.HazeState
import fr.familia.app.core.theme.FamiliaThemeId
import fr.familia.app.core.theme.LocalPhotoHaze
import fr.familia.app.core.theme.PaperTheme
import fr.familia.app.core.theme.PhotoBackdrop
import fr.familia.app.core.theme.PhotoScroll
import fr.familia.app.core.ui.SkeletonFeed
import fr.familia.app.feature.feed.BirthdayFeedCard
import fr.familia.app.feature.feed.FeedCard
import fr.familia.app.feature.feed.FeedCardDetail
import fr.familia.app.feature.feed.FeedContext
import fr.familia.app.feature.feed.FeedFailure
import fr.familia.app.feature.feed.FeedList
import fr.familia.app.feature.feed.FeedSocialEnv
import fr.familia.app.feature.feed.FeedState
import fr.familia.app.feature.feed.LocalFeedSocialEnv
import fr.familia.app.feature.feed.PostFeedCard
import fr.familia.app.feature.feed.ReactionCream
import fr.familia.app.feature.feed.ReactionPickerPill
import fr.familia.app.feature.feed.WhoIsItFeedCard
import fr.familia.app.feature.feed.WhoReacted
import fr.familia.app.feature.feed.YearTileFeedCard
import fr.familia.app.feature.feed.publish.PostEditScreen
import fr.familia.app.feature.feed.publish.PostEditUiState
import fr.familia.app.feature.feed.publish.PostForm
import fr.familia.app.feature.feed.publish.SheetCream
import fr.familia.app.feature.photothrow.CatchLanding
import fr.familia.app.feature.photothrow.CaughtPhoto
import fr.familia.app.feature.photothrow.LocalPhotoThrow
import fr.familia.app.feature.photothrow.NearbyPermissions
import fr.familia.app.feature.photothrow.PhotoThrow
import fr.familia.app.feature.photothrow.PhotoThrowLink
import fr.familia.app.feature.photothrow.PhotoThrowStage
import fr.familia.app.feature.photothrow.ThrowPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/**
 * The gazette in the states no capture showed (audit design du 21/12, « Captures manquantes » de la
 * gazette): whole tiles with their foot, the detail of a card with its comments, who reacted, the
 * picker, « Publier », the skeleton, the empty gazette and its total error. Fictional family.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class GazetteEtatsScreenshotTest {

    private fun adult(id: String, name: String) = Member(id, name, null, null, "h1", MemberProfile.Adult, false, emptyList(), null)
    private val me = adult("a", "Camille")
    private val people = listOf(me, adult("b", "Noé"), adult("c", "Inès"), adult("d", "Jules"), adult("e", "Lou"))
    private val sam = Member("s", "Sam", null, null, "h1", MemberProfile.ChildWithoutApp, false, emptyList(), null)
    private val family = Family(listOf(Household("h1", "Foyer Un")), people + sam)
    private val today = LocalDate.of(2026, 12, 19)
    private val context = FeedContext(me, family, today, false)

    private val thread = GazetteThread(
        reactions = mapOf("a" to "😂", "b" to "❤️", "c" to "❤️", "d" to "👏", "e" to "❤️"),
        commentCount = 3,
        last = listOf(GazetteLastComment("c1", "b", "Noé", "Trop beau !", null)),
    )

    private inner class Threads(private val shown: GazetteThread) : GazetteThreadRepository {
        override fun observe(threadId: String): Flow<GazetteThread> = flowOf(shown)
        override suspend fun react(threadId: String, memberId: String, reaction: String?) = Unit
    }

    private object Comments : EventCommentRepository {
        private val at = Instant.parse("2026-12-19T10:00:00Z")
        override fun observe(eventId: String, limit: Int): Flow<CommentPage> = flowOf(
            CommentPage(
                listOf(
                    EventComment("c1", "Trop beau ! On y retourne au printemps avec les enfants ?", "b", "Noé", at),
                    EventComment("c2", "Oui, avec plaisir", "a", "Camille", at.plusSeconds(600)),
                    EventComment("c3", "J'apporte le goûter, les jumelles et le jeu de cartes.", "c", "Inès", at.plusSeconds(1200)),
                ),
                hasMore = false,
            ),
        )
        override suspend fun add(eventId: String, text: String, me: Member, mentionIds: List<String>) = Unit
        override suspend fun edit(eventId: String, commentId: String, text: String, mentionIds: List<String>) = Unit
        override suspend fun delete(eventId: String, commentId: String) = Unit
        override fun observeMuted(eventId: String, memberId: String): Flow<Boolean> = flowOf(false)
        override suspend fun setMuted(eventId: String, memberId: String, muted: Boolean) = Unit
    }

    private fun state(cards: List<FeedCard>, thread: GazetteThread = this.thread, failure: FeedFailure = FeedFailure.None, familyFailed: Boolean = false) = FeedState(
        cards = cards,
        context = context,
        unseen = 0,
        canLoadMore = false,
        onMore = {},
        onSeen = {},
        social = FeedSocialEnv(Threads(thread), Comments, me, false),
        failure = failure,
        familyFailed = familyFailed,
        onRetry = {},
    )

    private fun gazette(name: String, state: FeedState, height: Int = 780) = captureLooks(name, height) {
        Surface { FeedList(state, onPublish = {}) }
    }

    @Test
    fun birthday() = gazette("gazette_etat_anniversaire", state(listOf(BirthdayFeedCard(Birthday(sam, today, 11), wishes = true)), GazetteThread()))

    @Test
    fun whoIsIt() = gazette(
        "gazette_etat_qui_est_ce",
        state(
            listOf(
                WhoIsItFeedCard(
                    WhoIsItPost(
                        "w1", "b", "Noé", "Un mariage, au printemps", Instant.now().minus(Duration.ofHours(2)),
                        revealAt = Instant.now().plus(Duration.ofDays(3)), guessers = listOf("c", "d"),
                    ),
                ),
            ),
        ),
    )

    @Test
    fun yearTile() = gazette("gazette_etat_notre_annee", state(listOf(YearTileFeedCard(2026))))

    @Test
    fun nothingNew() = gazette("gazette_etat_vide", state(emptyList()))

    @Test
    fun totalError() = gazette("gazette_etat_erreur", state(emptyList(), failure = FeedFailure.All))

    @Test
    fun skeleton() = captureLooks("gazette_etat_squelette", looks = listOf(Look.Text130, Look.Narrow)) { Surface { SkeletonFeed() } }

    @Test
    fun detailWithComments() {
        val card = PostFeedCard(
            GazettePost("p1", "a", "Camille", "Balade au bord du lac", createdAt = Instant.parse("2026-12-18T07:12:00Z")),
            posts = null,
        )
        val env = FeedSocialEnv(Threads(thread), Comments, me, false, containerOf(family))
        captureWindowLooks("gazette_etat_detail_commentaires", height = 1200) {
            CompositionLocalProvider(LocalFeedSocialEnv provides env) { FeedCardDetail(card, card.social, context, env, onClose = {}) }
        }
    }

    /** On a photo theme the tile of the detail stays the opaque cream of the maquette, never the grey of the photo behind (retour du 30/12). */
    @Test
    fun whoIsItDetailOnPhotoTheme() {
        val card = WhoIsItFeedCard(
            WhoIsItPost("w1", "b", "Noé", "", Instant.now().minus(Duration.ofHours(2)), revealAt = Instant.now().plus(Duration.ofDays(3)).plusSeconds(60)),
        )
        val env = FeedSocialEnv(Threads(GazetteThread()), Comments, me, false, containerOf(family))
        captureLooks("gazette_etat_detail_qui_est_ce_photo", height = 900, looks = listOf(Look.Normal, Look.Text130), theme = FamiliaThemeId.Lake) {
            CompositionLocalProvider(LocalFeedSocialEnv provides env, LocalPhotoHaze provides remember { HazeState() }) {
                Box(Modifier.fillMaxSize()) {
                    PhotoBackdrop(FamiliaThemeId.Lake, remember { PhotoScroll() })
                    FeedCardDetail(card, card.social, context, env, onClose = {})
                }
            }
        }
    }

    @Test
    fun reactions() = captureLooks("gazette_etat_reactions") {
        val everyone = family.members.associateBy { it.id }
        Column(Modifier.fillMaxSize().background(Color(0xFF4A5A4A))) {
            ReactionPickerPill(mine = "😂", onPick = {})
            Box(Modifier.padding(top = 12.dp).fillMaxWidth().background(ReactionCream)) { WhoReacted(thread, { everyone[it] }) }
        }
    }

    @Test
    fun publish() = captureLooks("publier_etat_mot_simple", looks = listOf(Look.Text200, Look.Narrow)) {
        Sheet {
            PostEditScreen(
                PostEditUiState.Editing(PostForm(text = "Qui est partant pour une raclette dimanche soir chez nous ?"), null, me, people.drop(1)),
                {}, {}, {}, {}, {}, {}, {}, onClose = {}, onLocate = {}, onPoll = {},
            )
        }
    }

    /** Lancer une photo, écran E: the photo caught, over what was open. No photo is loaded here. */
    @Test
    fun caughtPhoto() = captureWindowLooks("lancer_etat_e_attrapee") { CatchLanding(CaughtPhoto("b", "x", "Repas de fête"), people[1], onClose = {}) }

    /** Écran D/F: the Bluetooth is off, and what to do about it. */
    @Test
    fun throwWithoutBluetooth() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(*NearbyPermissions.required().toTypedArray())
        val toss = PhotoThrow("m", me, people, PhotoThrowLink.of(app), ThrowPreferences(app))
        captureWindowLooks("lancer_etat_f_bluetooth_eteint") {
            CompositionLocalProvider(LocalPhotoThrow provides toss) { PhotoThrowStage("x", "Repas de fête", onClose = {}) }
        }
    }

    @Composable
    private fun Sheet(content: @Composable () -> Unit) {
        Box(Modifier.fillMaxSize().background(SheetCream)) { PaperTheme { content() } }
    }
}
