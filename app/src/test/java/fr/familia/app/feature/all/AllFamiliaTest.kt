package fr.familia.app.feature.all

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AllFamiliaTest {

    private fun module(key: String) = AllModule(ModuleSpec.entries.first { it.key == key }) {}

    private val modules = listOf(module("polls") to "Sondages", module("recipes") to "Recettes", module("whoIsIt") to "Qui est-ce ?")

    @Test
    fun `a blank search shows every module`() {
        assertEquals(listOf("polls", "recipes", "whoIsIt"), filterModules(modules, "  ").map { it.key })
    }

    @Test
    fun `the search forgets accents and capitals`() {
        assertEquals(listOf("whoIsIt"), filterModules(modules, "QUI EST").map { it.key })
        assertEquals(listOf("recipes"), filterModules(modules, "RECET").map { it.key })
        assertEquals(emptyList<String>(), filterModules(modules, "zzz").map { it.key })
    }

    @Test
    fun `the menu holds 9 modules, in the order of the brief, without the gazette, « Où je suis », Entraide nor « Notre année » (récits 117, 120, 129 bis et 143)`() {
        assertEquals(
            listOf(
                "planning", "polls",
                "gifts", "trips", "recipes", "challenges",
                "albums", "capsule", "whoIsIt",
            ),
            ModuleSpec.entries.map { it.key },
        )
        val keys = ModuleSpec.entries.map { it.key }
        assertTrue(keys.none { it in listOf("feed", "goodNews", "souvenirs", "where", "help", "goodDeals", "lending", "yearInReview") })
    }

    @Test
    fun `three groups, « Qui est-ce ? » always in « Se souvenir », last`() {
        assertEquals(ModuleFamily.Remember, ModuleSpec.WhoIsIt.family)
        assertEquals(ModuleSpec.WhoIsIt, ModuleSpec.entries.last())
        assertEquals(
            listOf(2, 4, 3),
            ModuleFamily.entries.map { family -> ModuleSpec.entries.count { it.family == family } },
        )
    }

    @Test
    fun `Cadeaux and Voyages have the double picto`() {
        assertEquals(setOf(ModuleSpec.Gifts, ModuleSpec.Trips), ModuleSpec.entries.filter { it.double }.toSet())
    }

    @Test
    fun `2 tiles a line, 1 at full width from a text at 130 %`() {
        assertEquals(2, modulesPerLine(1f))
        assertEquals(2, modulesPerLine(1.15f))
        assertEquals(1, modulesPerLine(1.3f))
        assertEquals(1, modulesPerLine(2f))
    }

    @Test
    fun `each module has its own phrase`() {
        assertEquals(ModuleSpec.entries.size, ModuleSpec.entries.map { it.phraseRes }.toSet().size)
        assertTrue(ModuleSpec.entries.none { it.phraseRes == it.labelRes })
    }

    @Test
    fun `the lines of tiles share the free height, up to the maximum`() {
        assertEquals(listOf(100, 100), stretchedRowHeights(listOf(76, 76), free = 48, max = 120))
        assertEquals(listOf(120, 120), stretchedRowHeights(listOf(76, 76), free = 400, max = 120))
        // A taller line (a phrase on 3 lines) keeps its height; nothing free: no change.
        assertEquals(listOf(130, 96), stretchedRowHeights(listOf(130, 76), free = 40, max = 120))
        assertEquals(listOf(76, 90), stretchedRowHeights(listOf(76, 90), free = -10, max = 120))
    }
}
