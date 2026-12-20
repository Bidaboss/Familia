package fr.familia.app.core.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import fr.familia.app.R

/**
 * The pictos drawn by the app itself, the same on every phone (spec « pictos identiques partout », 29/11):
 * images of one set, Noto Emoji v2.038 (© Google LLC, Apache License 2.0, assets/licences), instead of
 * the emoji of each brand. Famille and Voyages are drawn for Familia (choix de l'admin 29/11): a family
 * in color, two travel cases of a backpacker.
 * [emoji] is the character it replaces, to find it from the old texts. The emojis the members type in their posts stay those of their phone.
 */
enum class Picto(
    val emoji: String,
    @DrawableRes val image: Int,
    /** Its width for a height of 1 (the drawn ones are 120 × 100). */
    val ratio: Float = 1f,
    /** It already shows two things (the two cases of Voyages): never doubled. */
    val alreadyTwo: Boolean = false,
) {
    House("🏡", R.drawable.picto_maison),
    // The spiral calendar, with no date: the old 📅 of Noto showed « July 17 » everywhere (audit design 19/12, AUDIT-4).
    Calendar("🗓️", R.drawable.picto_calendrier),
    Gift("🎁", R.drawable.picto_cadeau),
    Handshake("🤝", R.drawable.picto_poignee_de_main),
    Luggage("🧳", R.drawable.picto_voyages_familia, ratio = 1.2f, alreadyTwo = true),
    Family("👪", R.drawable.picto_famille_familia, ratio = 1.2f),
    Label("🏷️", R.drawable.picto_etiquette),
    Package("📦", R.drawable.picto_colis),
    Chart("📊", R.drawable.picto_graphique),
    Book("📖", R.drawable.picto_livre),
    Trophy("🏆", R.drawable.picto_trophee),
    Frame("🖼️", R.drawable.picto_tableau),
    Hourglass("⏳", R.drawable.picto_sablier),
    Sparkles("✨", R.drawable.picto_etincelles),
    Monocle("🧐", R.drawable.picto_monocle),
    Sun("☀️", R.drawable.picto_soleil),
    Camera("📷", R.drawable.picto_appareil_photo),
    Pin("📍", R.drawable.picto_epingle),
    // J'aime and Commenter of the gazette (récit 157): the six reactions, the bubble and the lock.
    Heart("❤️", R.drawable.picto_coeur),
    Laugh("😂", R.drawable.picto_rire),
    Clap("👏", R.drawable.picto_bravo),
    Wow("😮", R.drawable.picto_waouh),
    Sad("😢", R.drawable.picto_triste),
    Party("🎉", R.drawable.picto_fete),
    Speech("💬", R.drawable.picto_bulle),
    Lock("🔒", R.drawable.picto_cadenas),
    // The thin band of the members' tiles (AUDIT-2, 19/12): a word, a recipe, a Qui est-ce ?, a film.
    Write("✍️", R.drawable.picto_ecrire),
    Pan("🍳", R.drawable.picto_poele),
    Detective("🕵️", R.drawable.picto_detective),
    Clapper("🎬", R.drawable.picto_clap),
    // « L'histoire sans fin » (récit 158): the dragon drawn for Familia, its round in Tout Familia.
    Dragon("🐉", R.drawable.ic_histoire_sans_fin),
    ;

    companion object {
        private fun plain(emoji: String): String = emoji.replace("\uFE0F", "")

        /** 📅, the calendar of the old texts, still finds the calendar. */
        private val byEmoji: Map<String, Picto> = entries.associateBy { plain(it.emoji) } + (plain("\uD83D\uDCC5") to Calendar)

        /** The picto of an emoji, with or without its variation selector; null when the set has none. */
        fun of(emoji: String): Picto? = byEmoji[plain(emoji)]
    }
}

/** The width a picto of [height] takes, doubled or not ([FamiliaPicto]). */
fun Picto.widthFor(height: Dp, double: Boolean = false): Dp =
    if (double && !alreadyTwo) height * DOUBLE_RATIO else height * ratio

private const val DOUBLE_RATIO = 1.75f / 1.2f

/**
 * A picto [height] high, decorative: the label beside it is what TalkBack reads. [double]: the same
 * picto twice, a small one tilted -10° behind, a big one tilted 8° in front (Cadeaux, « .dv »); Voyages
 * already shows its two cases.
 */
@Composable
fun FamiliaPicto(picto: Picto, height: Dp, modifier: Modifier = Modifier, double: Boolean = false) {
    val painter = painterResource(picto.image)
    if (!double || picto.alreadyTwo) {
        Image(painter, contentDescription = null, modifier = modifier.size(picto.widthFor(height), height).clearAndSetSemantics { })
        return
    }
    // The proportions of ModuleEmoji: a box 1.75 × 1.2 the size, the pictos at 0.8 and 1.05 of it.
    val unit = height / 1.2f
    Box(modifier.size(picto.widthFor(height, double = true), height).clearAndSetSemantics { }) {
        Image(painter, contentDescription = null, modifier = Modifier.align(Alignment.TopStart).size(unit * 0.8f).rotate(-10f))
        Image(painter, contentDescription = null, modifier = Modifier.align(Alignment.BottomEnd).size(unit * 1.05f).rotate(8f))
    }
}
