package fr.familia.app.core.text

import org.junit.Assert.assertEquals
import org.junit.Test

class FrenchAtTest {
    @Test
    fun `the article joins the preposition`() {
        assertEquals("au Val-de-Brume", frenchAt(" Le Val-de-Brume "))
        assertEquals("aux Lilas", frenchAt("Les Lilas"))
        assertEquals("à la mer", frenchAt("La mer"))
        assertEquals("à l’Île", frenchAt("L’Île"))
        assertEquals("à Montclair", frenchAt("Montclair"))
        assertEquals("à Lecourbe", frenchAt("Lecourbe"))
    }

    @Test
    fun `chez and a name that already says it are left alone`() {
        assertEquals("chez Mamie", frenchAt("Chez Mamie"))
        assertEquals("au bord du lac", frenchAt("Au bord du lac"))
        assertEquals("Au Val", frenchAt("Le Val").startingUpper())
    }
}
