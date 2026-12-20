package fr.familia.app.feature.all

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import fr.familia.app.R
import java.text.Normalizer
import java.util.Locale

/*
 * What « Tout Familia » holds. Since the feuille v2 (19/12) the menu is a sheet over the screen
 * (AllFamiliaSheet.kt); its modules, groups and order stay here.
 */

/**
 * The three groups of « Tout Familia » (récit 120), each with the color of its rounds and the dot
 * before its title (refonte en tuiles, 01/12).
 */
enum class ModuleFamily(@StringRes val labelRes: Int, val round: Color, val dot: Color) {
    Organise(R.string.all_family_organise, Color(0xFFE3EEF8), Color(0xFF7FB0E0)),
    Treat(R.string.all_family_treat, Color(0xFFFBE3EE), Color(0xFFF29BC0)),
    Remember(R.string.all_family_remember, Color(0xFFE4F0DA), Color(0xFF8CCB6B)),
}

/**
 * What « Tout Familia » may show, in its exact order (récit 120, brief §3): its picto, its name, the
 * phrase under it (what it is for, kept in strings.xml so the words change easily), its group. Which ones show depends on the modules switched on (FamiliaApp.allModules).
 */
enum class ModuleSpec(
    val key: String,
    @StringRes val labelRes: Int,
    @StringRes val phraseRes: Int,
    val emoji: String,
    val family: ModuleFamily,
    val double: Boolean = false,
    /** A picto drawn for Familia in place of the emoji (the dragon of « L'histoire sans fin »). */
    @DrawableRes val icon: Int? = null,
) {
    Planning("planning", R.string.all_planning, R.string.all_planning_phrase, "🗓️", ModuleFamily.Organise),
    // Entraide, Bons plans and On se prête are gone (récit 129 bis): a coup de main is a sondage.
    Polls("polls", R.string.all_polls, R.string.all_polls_phrase, "📊", ModuleFamily.Organise),
    /** Until « Dire où je suis » of the gazette (récit 117): then it leaves the menu. */
    Gifts("gifts", R.string.all_gifts, R.string.all_gifts_phrase, "🎁", ModuleFamily.Treat, double = true),
    Trips("trips", R.string.all_trips, R.string.all_trips_phrase, "🧳", ModuleFamily.Treat, double = true),
    Recipes("recipes", R.string.all_recipes, R.string.all_recipes_phrase, "📖", ModuleFamily.Treat),
    Challenges("challenges", R.string.all_challenges, R.string.all_challenges_phrase, "🏆", ModuleFamily.Treat),
    Albums("albums", R.string.all_albums, R.string.all_albums_phrase, "🖼️", ModuleFamily.Remember),
    Capsule("capsule", R.string.all_capsule, R.string.all_capsule_phrase, "⏳", ModuleFamily.Remember),
    // « Notre année » left the menu for the head of Albums (récit 143, AUDIT-4).
    WhoIsIt("whoIsIt", R.string.all_who_is_it, R.string.all_who_is_it_phrase, "🧐", ModuleFamily.Remember),
    // 4th round of « Se souvenir » (maquette FIGE-v6, T): the row fills, the sheet does not grow.
    Tales("tales", R.string.all_tales, R.string.all_tales_phrase, "🐉", ModuleFamily.Remember, icon = R.drawable.ic_histoire_sans_fin),
}

/** One round of the menu: only the modules on for me, each opening its screen. */
class AllModule(
    val spec: ModuleSpec,
    val badge: Int = 0,
    val onOpen: () -> Unit,
) {
    val key: String get() = spec.key
    val family: ModuleFamily get() = spec.family
}

/** The modules whose name matches [query], accents and capitals aside; all of them for a blank query. */
fun filterModules(modules: List<Pair<AllModule, String>>, query: String): List<AllModule> {
    val wanted = plain(query.trim())
    return modules.filter { (_, name) -> wanted.isEmpty() || plain(name).contains(wanted) }.map { it.first }
}

private fun plain(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "")
        // « Qui est-ce ? » keeps its words together (word joiners, non-breaking hyphen and space): typed plainly, it is found.
        .replace('\u2011', '-')
        .replace("\u2060", "")
        .replace('\u00A0', ' ')
        .replace('\u202F', ' ')
        .lowercase(Locale.FRANCE)
