package fr.familia.app.core.grimace

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import fr.familia.app.R

/**
 * Where a grimace sits on a face (récit 160). A face wears at most one grimace per place: choosing
 * another one at the same place replaces the first.
 */
enum class GrimacePlace { NOSE, MOUTH, EYES, HEAD }

/**
 * The 8 grimaces drawn for Familia (design/accueil/grimaces/grimaces-FIGE-v2.html), in the order of
 * the editor. Each drawing is a home-made vector in a 100 × 100 box: nothing copied from elsewhere,
 * the repository is public.
 */
enum class Grimace(
    val place: GrimacePlace,
    @DrawableRes val drawing: Int,
    @StringRes val label: Int,
) {
    RED_NOSE(GrimacePlace.NOSE, R.drawable.ic_grimace_nez_rouge, R.string.grimace_nez_rouge),
    PIG_NOSE(GrimacePlace.NOSE, R.drawable.ic_grimace_nez_cochon, R.string.grimace_nez_cochon),
    MOUSTACHE(GrimacePlace.MOUTH, R.drawable.ic_grimace_moustache, R.string.grimace_moustache),
    GIANT_GLASSES(GrimacePlace.EYES, R.drawable.ic_grimace_lunettes_geantes, R.string.grimace_lunettes_geantes),
    STAR_GLASSES(GrimacePlace.EYES, R.drawable.ic_grimace_lunettes_etoiles, R.string.grimace_lunettes_etoiles),
    CAT_EARS(GrimacePlace.HEAD, R.drawable.ic_grimace_oreilles_chat, R.string.grimace_oreilles_chat),
    BUNNY_EARS(GrimacePlace.HEAD, R.drawable.ic_grimace_oreilles_lapin, R.string.grimace_oreilles_lapin),
    PARTY_HAT(GrimacePlace.HEAD, R.drawable.ic_grimace_chapeau_fete, R.string.grimace_chapeau_fete),
}
