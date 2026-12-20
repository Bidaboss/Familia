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
    fun `the menu holds 10 modules, in the order of the brief, without the gazette, « Où je suis », Entraide nor « Notre année » (récits 117, 120, 129 bis, 143 et 158)`() {
        assertEquals(
            listOf(
                "planning", "polls",
                "gifts", "trips", "recipes", "challenges",
                "albums", "capsule", "whoIsIt", "tales",
            ),
            ModuleSpec.entries.map { it.key },
        )
        val keys = ModuleSpec.entries.map { it.key }
        assertTrue(keys.none { it in listOf("feed", "goodNews", "souvenirs", "where", "help", "goodDeals", "lending", "yearInReview") })
    }

    @Test
    fun `three groups, « Qui est-ce ? » and « L'histoire sans fin » in « Se souvenir », the story last`() {
        assertEquals(ModuleFamily.Remember, ModuleSpec.WhoIsIt.family)
        assertEquals(ModuleFamily.Remember, ModuleSpec.Tales.family)
        assertEquals(ModuleSpec.Tales, ModuleSpec.entries.last())
        assertEquals(
            listOf(2, 4, 4),
            ModuleFamily.entries.map { family -> ModuleSpec.entries.count { it.family == family } },
        )
    }

    @Test
    fun `Cadeaux and Voyages have the double picto`() {
        assertEquals(setOf(ModuleSpec.Gifts, ModuleSpec.Trips), ModuleSpec.entries.filter { it.double }.toSet())
    }

    @Test
    fun `4 columns, 3 from a text at 130 %, one line per module from 200 % (feuille v2)`() {
        assertEquals(SheetLayout.Grid, sheetLayoutFor(1f))
        assertEquals(SheetLayout.Grid, sheetLayoutFor(1.15f))
        assertEquals(SheetLayout.Large, sheetLayoutFor(1.3f))
        assertEquals(SheetLayout.Lines, sheetLayoutFor(2f))
        assertEquals(listOf(4, 3, 1), SheetLayout.entries.map { it.columns })
    }

    @Test
    fun `« Qui est-ce ? » with its non-breaking hyphen and space is found with plain ones`() {
        val named = listOf(module("whoIsIt") to "Qui est\u2011ce\u202F?")
        assertEquals(listOf("whoIsIt"), filterModules(named, "qui est-ce ?").map { it.key })
        assertEquals(listOf("whoIsIt"), filterModules(named, "est-ce").map { it.key })
        val joined = listOf(module("whoIsIt") to "Qui est\u2060-\u2060ce\u202F?")
        assertEquals(listOf("whoIsIt"), filterModules(joined, "qui est-ce ?").map { it.key })
    }

    @Test
    fun `each module has its own phrase`() {
        assertEquals(ModuleSpec.entries.size, ModuleSpec.entries.map { it.phraseRes }.toSet().size)
        assertTrue(ModuleSpec.entries.none { it.phraseRes == it.labelRes })
    }
}
