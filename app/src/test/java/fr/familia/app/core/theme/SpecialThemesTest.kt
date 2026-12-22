package fr.familia.app.core.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Les thèmes spéciaux (DESIGN-3 du 20/12, brief-dev-themes-speciaux.md): keys, choices, colors, credits. */
class SpecialThemesTest {

    private fun contrast(a: Color, b: Color): Double {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test
    fun `five special themes, Animaux one thumbnail with four animals`() {
        assertEquals(
            listOf("s_animaux_renard", "s_animaux_panda_roux", "s_animaux_loutre", "s_animaux_renard_neige"),
            FamiliaThemeId.animals.map { it.key },
        )
        assertEquals(
            listOf(FamiliaThemeId.Dbz, FamiliaThemeId.Manga, FamiliaThemeId.AnimalFox, FamiliaThemeId.Toothless, FamiliaThemeId.Pirate),
            FamiliaThemeId.specials,
        )
        assertTrue(FamiliaThemeId.photos.none { it.isSpecial })
        FamiliaThemeId.entries.filter { it.isSpecial }.forEach { assertTrue(it.name, it.isPhoto && it.picture != null) }
    }

    @Test
    fun `a special theme is kept and read back like a photo`() {
        assertEquals(ThemeChoice.Photo(FamiliaThemeId.Pirate), ThemeChoice.fromKey("s_piraterie"))
        assertEquals(ThemeChoice.Photo(FamiliaThemeId.AnimalOtter), ThemeChoice.fromKey("s_animaux_loutre"))
        assertEquals(ThemeChoice.Season, ThemeChoice.fromKey("s_animaux"))
        assertEquals(ThemeChoice.specials + ThemeChoice.animals.drop(1), ThemeChoice.all.drop(ThemeChoice.photos.size))
        ThemeChoice.all.forEach { assertEquals(it, ThemeChoice.fromKey(it.key)) }
    }

    @Test
    fun `the colors of the brief`() {
        assertEquals(0xFF1E1A16, FamiliaThemeId.Pirate.dark)
        assertEquals(0xFFC9A24A, FamiliaThemeId.Pirate.accent)
        assertEquals(0xFF2A1611, FamiliaThemeId.AnimalRedPanda.dark)
        assertEquals(Color(0xFF7A1F1F), specialLook(FamiliaThemeId.Pirate)!!.badge)
        assertEquals(Color(0xFFD4603A), specialLook(FamiliaThemeId.AnimalRedPanda)!!.done.edge)
        assertEquals(Color(0xFFEE8A3C), specialLook(FamiliaThemeId.AnimalSnowFox)!!.done.edge)
        assertEquals(Color(0xFF141414), specialLook(FamiliaThemeId.Manga)!!.ink)
        assertNull(specialLook(FamiliaThemeId.Dbz)!!.ink)
        assertTrue(specialLook(FamiliaThemeId.Manga)!!.dayFont)
        // Its capitals and its small letters mixed two heights in the day bubbles (ACC-109).
        assertTrue(!specialLook(FamiliaThemeId.Dbz)!!.dayFont)
        assertTrue(!specialLook(FamiliaThemeId.Toothless)!!.dayFont && !specialLook(FamiliaThemeId.Pirate)!!.dayFont)
        assertEquals(Color(0xFF3F7A12), specialLook(FamiliaThemeId.Toothless)!!.badge)
        assertNull(specialLook(FamiliaThemeId.Lake))
        assertNull(specialLook(FamiliaThemeId.HighContrast))
        assertNull(specialLook(FamiliaThemeId.Classic))
    }

    @Test
    fun `a white figure on the pill holds 5 to 1, the ink of J'aime done 4,5 to 1`() {
        FamiliaThemeId.entries.mapNotNull { id -> specialLook(id)?.let { id to it } }.forEach { (id, look) ->
            assertTrue("${id.name} pill", contrast(Color.White, look.badge) >= 5.0)
            assertTrue("${id.name} J'aime", contrast(look.done.ink, look.done.fill) >= 4.5)
            assertTrue("${id.name} J'aime pressed", contrast(look.done.ink, look.done.pressed) >= 4.5)
            assertTrue("${id.name} day bubble", contrast(Color.White, Color(id.dark!!)) >= 4.5)
        }
    }

    @Test
    fun `every special picture credits its photo or the owners of its characters`() {
        FamiliaThemeId.entries.filter { it.isSpecial }.forEach { id ->
            val credit = ThemePhotos.credit(id)
            val owners = specialLook(id)!!.owners
            assertTrue(id.name, (credit != null) != (owners != null))
            if (credit != null) assertTrue(credit.page.startsWith("https://unsplash.com/photos/"))
            // Never downloaded: the picture is in the app.
            assertNull(ThemePhotos.url(id))
        }
        assertEquals(
            listOf(FamiliaThemeId.Dbz, FamiliaThemeId.Manga, FamiliaThemeId.Toothless),
            FamiliaThemeId.entries.filter { specialLook(it)?.owners != null },
        )
        assertEquals(ThemePhotos.credited.size, ThemePhotos.credited.toSet().size)
        assertEquals(8, ThemePhotos.urls.size)
    }

    @Test
    fun `a thumbnail reads the picture smaller, the whole screen at its size`() {
        assertEquals(1, SpecialPictures.sampleFor(1080, 1080))
        assertEquals(1, SpecialPictures.sampleFor(1080, 0))
        assertEquals(1, SpecialPictures.sampleFor(1080, 720))
        assertEquals(2, SpecialPictures.sampleFor(1080, 500))
        assertEquals(4, SpecialPictures.sampleFor(1080, 260))
    }
}
