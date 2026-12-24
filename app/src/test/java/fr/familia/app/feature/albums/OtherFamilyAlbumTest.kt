package fr.familia.app.feature.albums

import android.content.Context
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.captureRoboImage
import fr.familia.app.core.album.AlbumIndexRepository
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.AlbumPhotoPage
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.core.album.IndexedPhoto
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.data.MemberRepository
import fr.familia.app.core.family.FamilyTag
import fr.familia.app.core.model.Family
import fr.familia.app.core.model.Member
import fr.familia.app.core.theme.FamiliaTheme
import fr.familia.app.feature.events.FakeMembers
import fr.familia.app.feature.events.TestFamily
import fr.familia.app.feature.photothrow.LocalPhotoThrow
import fr.familia.app.feature.photothrow.PhotoThrow
import fr.familia.app.feature.photothrow.PhotoThrowLink
import fr.familia.app.feature.photothrow.ThrowPreferences
import java.lang.reflect.Proxy
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Plusieurs familles (retour d'essai du 23/12): an album of the other family opens over the open one,
 * as the member they are there, to look at, never to sort. Fictional data.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class OtherFamilyAlbumTest {

    @get:Rule
    val compose = createComposeRule()

    private val here = TestFamily.adult

    /** The same person in the other family: the same address, another id. */
    private val there = here.copy(id = "there1", householdId = "h9")

    private fun album(key: String, title: String = "Les cousins", family: String? = null) = IndexedAlbum(
        key, AlbumKind.ofKey(key)!!, key.substringAfter(':'), title, LocalDate.of(2026, 12, 6), YearMonth.of(2026, 12), 4,
        creatorId = there.id, family = family?.let { FamilyTag(it, "Famille 2", 5) },
    )

    private class Index(private val album: IndexedAlbum) : AlbumIndexRepository {
        val readers = mutableListOf<String>()
        override fun observeAlbums(memberId: String): Flow<List<IndexedAlbum>> = flowOf(listOf(album))
        override fun observeAlbum(albumKey: String): Flow<IndexedAlbum?> = flowOf(album.takeIf { it.key == albumKey })
        override suspend fun photoPage(album: IndexedAlbum, memberId: String, after: Any?, size: Int): AlbumPhotoPage {
            readers += memberId
            // Photos of the member themself: at home they could move and remove them.
            return AlbumPhotoPage((1..4).map { IndexedPhoto("p$it", album.key, "p$it.jpg", "p$it-thumb.jpg", memberId, "Camille", null, "") }, null)
        }
        override suspend fun movePhotos(moves: Map<String, String>, memberId: String) = error("never sorted from here")
        override suspend fun createAlbum(title: String, memberId: String, today: LocalDate) = error("never sorted from here")
        override suspend fun renameAlbum(albumKey: String, title: String) = error("never sorted from here")
        override suspend fun deleteAlbum(albumKey: String) = error("never sorted from here")
        override suspend fun deletePhotos(photos: List<IndexedPhoto>) = error("never sorted from here")
    }

    private class Members(family: Family, private val me: Member, private val families: List<String>) : MemberRepository by FakeMembers(family) {
        override suspend fun findByEmail(email: String): Member? = me.takeIf { it.email == email }
        override suspend fun familiesOf(email: String): List<String> = families
    }

    private fun container(id: String, members: MemberRepository, index: AlbumIndexRepository? = null, other: AppContainer? = null): AppContainer =
        Proxy.newProxyInstance(AppContainer::class.java.classLoader, arrayOf(AppContainer::class.java)) { self, method, args ->
            when (method.name) {
                "getOpenFamilyId" -> id
                "getMemberRepository" -> members
                "getAlbumIndexRepository" -> index
                "forFamily" -> other?.takeIf { it.openFamilyId == args?.firstOrNull() }
                "text" -> "Autre famille"
                "equals" -> self === args?.firstOrNull()
                "hashCode" -> System.identityHashCode(self)
                "toString" -> "container $id"
                else -> null
            }
        } as AppContainer

    private fun twoFamilies(index: AlbumIndexRepository, families: List<String> = listOf("racine", "f2")): AppContainer {
        val second = Family(households = emptyList(), members = listOf(there))
        val other = container("f2", Members(second, there, families), index)
        return container("racine", Members(TestFamily.family, here, families), other = other)
    }

    @Test
    fun `an album of any kind opens in its own family, one of the open family as before`() {
        listOf("moments:2026-12", "custom:a1", "events:e1", "trips:t1").forEach { key ->
            assertEquals(AlbumGridDestination(key, "f2"), albumGridDestination(album(key, family = "f2"), "racine"))
            assertEquals(AlbumGridDestination(key), albumGridDestination(album(key, family = "racine"), "racine"))
            assertEquals(AlbumGridDestination(key), albumGridDestination(album(key), "racine"))
        }
    }

    @Test
    fun `the member of the other family, never a family that is not theirs`() = runTest {
        val index = Index(album("custom:a1"))
        assertEquals("there1", otherFamilyMember(twoFamilies(index), here, "f2")?.second?.id)
        assertNull(otherFamilyMember(twoFamilies(index), here, "f3"))
        assertNull(otherFamilyMember(twoFamilies(index, families = listOf("racine")), here, "f2"))
    }

    @Test
    fun `its photos show without leaving the open family, with nothing to sort`() {
        val index = Index(album("custom:a1"))
        val container = twoFamilies(index)
        compose.setContent { FamiliaTheme(darkTheme = false) { Surface { OtherFamilyAlbumRoute(container, here, "f2", "custom:a1", onBack = {}) } } }
        compose.waitUntil(5_000) { index.readers.isNotEmpty() }
        compose.waitForIdle()
        assertEquals(listOf("there1"), index.readers.distinct())
        compose.onNodeWithText("Les cousins").assertIsDisplayed()
        // The mark of the family it is of.
        compose.onNodeWithText("Autre famille").assertIsDisplayed()
        // Their own album and photos: no menu, no « Ajouter des photos » all the same.
        compose.onNodeWithContentDescription("Plus d’actions sur l’album").assertDoesNotExist()
        compose.onNodeWithText("Ajouter des photos").assertDoesNotExist()
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/album_autre_famille.png")
    }

    @Test
    fun `five touches on one of its photos show Lancer, as in the open family`() {
        val index = Index(album("custom:a1"))
        val container = twoFamilies(index)
        val context = ApplicationProvider.getApplicationContext<Context>()
        val toss = PhotoThrow("racine", here, TestFamily.family.members, PhotoThrowLink.of(context), ThrowPreferences(context))
        compose.setContent {
            FamiliaTheme(darkTheme = false) {
                CompositionLocalProvider(LocalPhotoThrow provides toss) {
                    Surface { OtherFamilyAlbumRoute(container, here, "f2", "custom:a1", onBack = {}) }
                }
            }
        }
        compose.waitUntil(5_000) { index.readers.isNotEmpty() }
        compose.waitForIdle()
        compose.onAllNodesWithContentDescription("Camille", substring = true).onFirst().performClick()
        compose.onNode(isDialog()).performTouchInput {
            repeat(5) {
                click(Offset(width / 2f, height / 3f))
                advanceEventTime(150)
            }
        }
        compose.onNodeWithText("Lancer", substring = true).assertIsDisplayed()
    }

    @Test
    fun `an album that cannot be read says so and offers to try again`() {
        val container = container("racine", Members(TestFamily.family, here, listOf("racine")))
        compose.setContent { FamiliaTheme(darkTheme = false) { Surface { OtherFamilyAlbumRoute(container, here, "f2", "custom:a1", onBack = {}) } } }
        compose.onNodeWithText("Réessayer").assertIsDisplayed().performClick()
        compose.onNodeWithText("Réessayer").assertIsDisplayed()
    }
}
