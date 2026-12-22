package fr.familia.app.core.text

import java.util.Locale

/**
 * « à » in front of the name of a [place] typed by the family: « au Val », « aux Lilas », « à la
 * mer », « chez Mamie » (PLA-105: « À Le Val » was read aloud on every day).
 */
fun frenchAt(place: String): String {
    val name = place.trim()
    val lower = name.lowercase(Locale.FRANCE)
    return when {
        lower.startsWith("le ") -> "au " + name.drop(3)
        lower.startsWith("les ") -> "aux " + name.drop(4)
        lower.startsWith("la ") || lower.startsWith("l’") || lower.startsWith("l'") -> "à " + name.take(1).lowercase(Locale.FRANCE) + name.drop(1)
        lower.startsWith("chez ") -> "chez " + name.drop(5)
        lower.startsWith("à ") || lower.startsWith("au ") || lower.startsWith("aux ") -> name.replaceFirstChar { it.lowercase(Locale.FRANCE) }
        else -> "à $name"
    }
}

/** The same at the start of a line: « Au Val ». */
fun String.startingUpper(): String = replaceFirstChar { it.uppercase(Locale.FRANCE) }
