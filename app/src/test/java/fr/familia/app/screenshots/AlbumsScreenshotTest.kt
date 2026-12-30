package fr.familia.app.screenshots

import androidx.compose.runtime.Composable
import fr.familia.app.core.album.AlbumKind
import fr.familia.app.core.album.IndexedAlbum
import fr.familia.app.feature.albums.AlbumListUiState
import fr.familia.app.feature.albums.AlbumsByMonthScreen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate
import java.time.YearMonth

/** « Albums » with the tag of the « Qui est-ce ? » (l'admin, 30/12). Fictional data. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w360dp-h780dp-xxhdpi")
class AlbumsScreenshotTest {
    private val month = YearMonth.of(2026, 11)

    private fun album(key: String, kind: AlbumKind, title: String, day: Int, count: Int) =
        IndexedAlbum(key, kind, key.substringAfter(':'), title, month.atDay(day), month, count, coverAuthor = "Camille")

    private val albums = listOf(
        album("moments:2026-11", AlbumKind.Moments, "", 1, 14),
        album("whoisit:all", AlbumKind.WhoIsIt, "", 12, 6),
        album("events:e1", AlbumKind.Event, "Pique-nique au lac", 4, 12),
    )

    @Composable
    private fun Albums(query: String = "") {
        AlbumsByMonthScreen(AlbumListUiState(loading = false, albums = albums, query = query), LocalDate.of(2026, 11, 20), {}, {}, {}, {}, {}, {}, onNewAlbum = {}, onOpenYear = {})
    }

    @Test
    fun list() = captureLooks("albums_liste", height = 900) { Albums() }

    @Test
    fun searchWhoIsIt() = captureLooks("albums_recherche_qui_est_ce", height = 700) { Albums("qui est-ce") }
}
