package fr.familia.app.core.whatsnew

import fr.familia.app.core.theme.Fam
import androidx.compose.ui.graphics.Color

/**
 * The screens « Essayer » can open, by the key written in the field `open` of a card
 * (docs/whats-new/README.md). Each one has the emoji and the pale color of the card's round tile
 * (maquette design/quoi-de-neuf/quoi-de-neuf-v1, 01/12). FamiliaApp does the navigation.
 */
enum class WhatsNewTarget(val key: String, val emoji: String, val tint: Color) {
    Home("home", "🏡", WhatsNewTints.Yellow),
    Planning("planning", fr.familia.app.core.ui.Picto.Calendar.emoji, WhatsNewTints.Blue),
    Gifts("gifts", "🎁", WhatsNewTints.Pink),
    HelpRequests("helpRequests", "🤝", WhatsNewTints.Peach),
    Members("members", "👪", WhatsNewTints.Green),
    Recipes("recipes", "🍲", WhatsNewTints.Peach),
    Trips("trips", "🧳", WhatsNewTints.Blue),
    Polls("polls", "🗳️", WhatsNewTints.Peach),
    Capsules("capsules", "🕰️", WhatsNewTints.Lilac),
    Genealogy("genealogy", "🌳", WhatsNewTints.Green),
    WeeklyQuestion("weeklyQuestion", "💬", WhatsNewTints.Lilac),
    GoodNews("goodNews", "🎉", WhatsNewTints.Yellow),
    JoinMe("joinMe", "📍", WhatsNewTints.Pink),
    Appearance("appearance", "🎨", WhatsNewTints.Lilac),
    WhoIsIt("whoIsIt", "🧐", WhatsNewTints.Blue),
    ;

    companion object {
        fun of(key: String?): WhatsNewTarget? = entries.firstOrNull { it.key == key }

        /** The tile of a card without a screen to open. */
        const val DEFAULT_EMOJI = "✨"
        val defaultTint: Color = WhatsNewTints.Yellow

        /** The tile of the corrections: a wrench on pale green. */
        const val FIXES_EMOJI = "🔧"
        val fixesTint: Color = WhatsNewTints.Green
    }
}

/** The pale colors of the tiles (maquette du 01/12), always on the light cream glass. */
object WhatsNewTints {
    val Lilac = Fam.LilacPale
    val Peach = Color(0xFFFDE3C8)
    val Green = Fam.GreenPale
    val Blue = Color(0xFFDDEBF7)
    val Pink = Color(0xFFFBE0E6)
    val Yellow = Fam.YellowPale
}
