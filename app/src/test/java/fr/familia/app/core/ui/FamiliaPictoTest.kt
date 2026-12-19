package fr.familia.app.core.ui

import fr.familia.app.core.navigation.TopLevelDestination
import fr.familia.app.feature.all.ModuleSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** The pictos of the bar and of Tout Familia are drawn by the app, the same on every phone (29/11). */
class FamiliaPictoTest {

    @Test
    fun `every tab of the bar has its image`() {
        TopLevelDestination.entries.forEach { assertNotNull(it.name, Picto.of(it.emoji)) }
    }

    @Test
    fun `every module of Tout Familia has its image`() {
        ModuleSpec.entries.forEach { assertNotNull(it.name, Picto.of(it.emoji)) }
    }

    @Test
    fun `an emoji is found with or without its variation selector`() {
        assertEquals(Picto.Label, Picto.of("🏷"))
        assertEquals(Picto.Label, Picto.of("🏷️"))
        assertEquals(Picto.Sun, Picto.of("☀"))
    }

    @Test
    fun `the calendar has no date, and the old one of the texts still finds it`() {
        assertEquals(Picto.Calendar, Picto.of("🗓️"))
        assertEquals(Picto.Calendar, Picto.of("\uD83D\uDCC5"))
    }

    @Test
    fun `an emoji out of the set stays the one of the phone`() {
        assertNull(Picto.of("🦄"))
    }
}
