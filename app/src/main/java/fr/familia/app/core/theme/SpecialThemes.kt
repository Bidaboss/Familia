package fr.familia.app.core.theme

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import fr.familia.app.R

/*
 * Les thèmes spéciaux (DESIGN-3, validés le 20/12, brief-dev-themes-speciaux.md). The rule of l'admin:
 * the navigation and the shape of every element stay strictly the same; a special theme changes only
 * the colors, the background, the title font and a few words. So a special theme is a photo theme
 * (FamiliaThemeId: picture, accent, dark) plus this look, read by the few places that draw these
 * colors: the count pill, the day bubble, « J'aime » done, the edge of « ＋ Publier », the greeting
 * and the title « À la une ». Nothing here adds, moves or redraws a component.
 */

/** « J'aime » and « Commenter » already used (FamSocialFoot): fill, edge and text. */
@Immutable
data class DoneColors(val fill: Color, val edge: Color, val ink: Color) {
    /** The fill while pressed: a step darker, toward the edge. */
    val pressed: Color get() = androidx.compose.ui.graphics.lerp(fill, edge, 0.25f)
}

/**
 * What a special theme adds to its photo theme. [titleFont] is for the greeting and « À la une »
 * (the text stays Nunito or Atkinson), and the day bubble too when [dayFont]. [greeting] takes the
 * first name of the member. [calm] replaces « Rien d'urgent » of the banner, where the app already
 * says it; null keeps it.
 */
@Immutable
data class SpecialLook(
    @StringRes val greeting: Int,
    val titleFont: FontFamily,
    val titleWeight: FontWeight = FontWeight.Normal,
    val dayFont: Boolean = false,
    /** The pill of a count (« 1 à répondre »): a white figure on it, at least 5:1. */
    val badge: Color,
    val done: DoneColors,
    @StringRes val calm: Int? = null,
    /**
     * Manga: a light paper without the veil of the photos. The greeting, the date, the lines of the
     * days and the titles of section are then in this ink, without their shadow, instead of white.
     */
    val ink: Color? = null,
    /** Who owns the characters drawn in the picture, for « Crédits des photos »; null without any. */
    @StringRes val owners: Int? = null,
)

/** Luckiest Guy (Apache 2.0), for Dragon Ball Z. */
internal val LuckiestGuy = FontFamily(Font(R.font.luckiest_guy, FontWeight.Normal))

/** Bangers (OFL), the lettering of the comics, for Manga. */
internal val Bangers = FontFamily(Font(R.font.bangers, FontWeight.Normal))

/** Cinzel (OFL) at its heaviest, 900, for Krokmou. */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
internal val Cinzel = FontFamily(
    Font(
        R.font.cinzel,
        FontWeight.Black,
        variationSettings = androidx.compose.ui.text.font.FontVariation.Settings(androidx.compose.ui.text.font.FontVariation.weight(FontWeight.Black.weight)),
    ),
)

/** IM Fell English SC (OFL), printing types of the 18th century, for Piraterie. */
internal val ImFellEnglishSc = FontFamily(Font(R.font.im_fell_english_sc, FontWeight.Normal))

/** The four animals share their pill and their greeting; only the edge of « J'aime » follows the animal. */
private fun animals(edge: Color) = SpecialLook(
    greeting = R.string.theme_greeting_animals,
    titleFont = Fredoka,
    titleWeight = FontWeight.SemiBold,
    badge = FamSpecial.AnimalBadge,
    done = DoneColors(FamSpecial.AnimalDoneFill, edge, FamSpecial.AnimalDoneInk),
)

/** The look of [id], or null for a theme that is not special. */
fun specialLook(id: FamiliaThemeId): SpecialLook? = when (id) {
    FamiliaThemeId.Dbz -> SpecialLook(
        greeting = R.string.theme_greeting_dbz,
        titleFont = LuckiestGuy,
        // « HIeR · Jeu. 3 DéC. » mixed two heights of letters, hard to read (ACC-109).
        dayFont = false,
        badge = FamSpecial.DbzBadge,
        done = DoneColors(FamSpecial.DbzDoneFill, FamSpecial.DbzDoneEdge, FamSpecial.DbzDoneInk),
        calm = R.string.theme_calm_dbz,
        owners = R.string.theme_owners_dbz,
    )
    FamiliaThemeId.Manga -> SpecialLook(
        greeting = R.string.theme_greeting_manga,
        titleFont = Bangers,
        dayFont = true,
        badge = FamSpecial.MangaBadge,
        done = DoneColors(FamSpecial.MangaDoneFill, FamSpecial.MangaDoneEdge, FamSpecial.MangaDoneInk),
        calm = R.string.theme_calm_manga,
        ink = FamSpecial.MangaInk,
        owners = R.string.theme_owners_manga,
    )
    FamiliaThemeId.Toothless -> SpecialLook(
        greeting = R.string.theme_greeting_toothless,
        titleFont = Cinzel,
        titleWeight = FontWeight.Black,
        badge = FamSpecial.ToothlessBadge,
        done = DoneColors(FamSpecial.ToothlessDoneFill, FamSpecial.ToothlessDoneEdge, FamSpecial.ToothlessDoneInk),
        calm = R.string.theme_calm_toothless,
        owners = R.string.theme_owners_toothless,
    )
    FamiliaThemeId.AnimalFox, FamiliaThemeId.AnimalSnowFox -> animals(FamSpecial.FoxDoneEdge)
    FamiliaThemeId.AnimalRedPanda -> animals(FamSpecial.RedPandaDoneEdge)
    FamiliaThemeId.AnimalOtter -> animals(FamSpecial.OtterDoneEdge)
    FamiliaThemeId.Pirate -> SpecialLook(
        greeting = R.string.theme_greeting_pirate,
        titleFont = ImFellEnglishSc,
        badge = FamSpecial.PirateBadge,
        done = DoneColors(FamSpecial.PirateDoneFill, FamSpecial.PirateDoneEdge, FamSpecial.PirateDoneInk),
        calm = R.string.theme_calm_pirate,
    )
    else -> null
}

/** The special look of the screen; null for the photo themes, Classique and « Contraste fort ». */
val LocalSpecialLook = staticCompositionLocalOf<SpecialLook?> { null }

/** The dark of the special theme shown (bubble of the day, part chosen, edge of « Publier »), or [default]. */
@Composable
@ReadOnlyComposable
fun specialDark(default: Color): Color =
    if (LocalSpecialLook.current != null) LocalPhotoTheme.current?.dark?.let { Color(it) } ?: default else default

/** The accent of the special theme shown (ring of the day bubble), or [default]. */
@Composable
@ReadOnlyComposable
fun specialAccent(default: Color): Color =
    if (LocalSpecialLook.current != null) LocalPhotoTheme.current?.accent?.let { Color(it) } ?: default else default
