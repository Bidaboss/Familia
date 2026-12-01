package fr.familia.app.feature.all

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AllFamiliaTest {

    private fun module(key: String) = AllModule(ModuleSpec.entries.first { it.key == key }) {}

    private val modules = listOf(module("polls") to "Sondages", module("recipes") to "Recettes", module("yearInReview") to "Notre année")

    @Test
    fun `a blank search shows every module`() {
        assertEquals(listOf("polls", "recipes", "yearInReview"), filterModules(modules, "  ").map { it.key })
    }

    @Test
    fun `the search forgets accents and capitals`() {
        assertEquals(listOf("yearInReview"), filterModules(modules, "NOTRE ANNEE").map { it.key })
        assertEquals(listOf("recipes"), filterModules(modules, "RECET").map { it.key })
        assertEquals(emptyList<String>(), filterModules(modules, "zzz").map { it.key })
    }

    @Test
    fun `the menu holds 10 modules, in the order of the brief, without the gazette, « Où je suis » nor Entraide (récits 117, 120 et 129 bis)`() {
        assertEquals(
            listOf(
                "planning", "polls",
                "gifts", "trips", "recipes", "challenges",
                "albums", "capsule", "yearInReview", "whoIsIt",
            ),
            ModuleSpec.entries.map { it.key },
        )
        val keys = ModuleSpec.entries.map { it.key }
        assertTrue(keys.none { it in listOf("feed", "goodNews", "souvenirs", "where", "help", "goodDeals", "lending") })
    }

    @Test
    fun `three groups, « Qui est-ce ? » always in « Se souvenir », last`() {
        assertEquals(ModuleFamily.Remember, ModuleSpec.WhoIsIt.family)
        assertEquals(ModuleSpec.WhoIsIt, ModuleSpec.entries.last())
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
}
