package fr.familia.app.core.theme

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import fr.familia.app.R

/*
 * Style Argile: Fredoka for titles, times, buttons and tabs, Nunito for text. They are embedded
 * with Fraunces and Atkinson Hyperlegible (SIL Open Font License, see assets/licences), so every
 * phone shows the same.
 */

/**
 * A variable font at [weight]. [tag], four letters of its own per file, is an axis no font has: Android
 * ignores it. Compose sets every font on one shared Paint, which does nothing when the settings are those
 * of the font just before: Fredoka 700 loaded right after Nunito 700 stayed at its default, 300, and
 * « J'aime » or the « ? » of « Qui est-ce ? » came out thin until the app restarted (retour du 30/12).
 * The settings are still marked experimental in Compose, but are stable since API 26.
 */
@OptIn(ExperimentalTextApi::class)
internal fun variableFont(resId: Int, weight: FontWeight, tag: String) =
    Font(resId, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight), FontVariation.Setting(tag, 0f)))

internal val Fredoka = FontFamily(
    variableFont(R.font.fredoka, FontWeight.Normal, "FRED"),
    variableFont(R.font.fredoka, FontWeight.Medium, "FRED"),
    variableFont(R.font.fredoka, FontWeight.SemiBold, "FRED"),
    variableFont(R.font.fredoka, FontWeight.Bold, "FRED"),
)

internal val Nunito = FontFamily(
    variableFont(R.font.nunito, FontWeight.Normal, "NUNI"),
    variableFont(R.font.nunito, FontWeight.Medium, "NUNI"),
    variableFont(R.font.nunito, FontWeight.SemiBold, "NUNI"),
    variableFont(R.font.nunito, FontWeight.Bold, "NUNI"),
)

private val Base = Typography()

private fun TextStyle.sized(size: Int, lineHeight: Int, weight: FontWeight? = null, family: FontFamily = Fredoka) =
    copy(fontSize = size.sp, lineHeight = lineHeight.sp, fontWeight = weight ?: fontWeight, fontFamily = family)

/**
 * Material 3 type scale raised one step for the grandparents (design principles, "Typographie").
 * Sizes are in sp so they follow the phone's font size setting. No style goes below 14 sp.
 * Fredoka for titles and labels, Nunito for body text (Style Argile).
 */
internal val FamiliaTypography = Base.copy(
    displaySmall = Base.displaySmall.copy(fontFamily = Fredoka),
    headlineLarge = Base.headlineLarge.copy(fontFamily = Fredoka),
    headlineMedium = Base.headlineMedium.sized(28, 36, FontWeight.SemiBold),
    headlineSmall = Base.headlineSmall.copy(fontFamily = Fredoka),
    titleLarge = Base.titleLarge.sized(22, 28, FontWeight.SemiBold),
    titleMedium = Base.titleMedium.sized(18, 24, FontWeight.Medium),
    titleSmall = Base.titleSmall.sized(16, 22, FontWeight.Medium),
    bodyLarge = Base.bodyLarge.sized(18, 26, family = Nunito),
    bodyMedium = Base.bodyMedium.sized(16, 24, family = Nunito),
    bodySmall = Base.bodySmall.sized(14, 20, family = Nunito),
    labelLarge = Base.labelLarge.sized(16, 20, FontWeight.Medium),
    labelMedium = Base.labelMedium.sized(14, 20, FontWeight.Medium),
    labelSmall = Base.labelSmall.sized(14, 18, FontWeight.Medium),
)

internal val Fraunces = FontFamily(variableFont(R.font.fraunces, FontWeight.SemiBold, "FRAU"), variableFont(R.font.fraunces, FontWeight.Bold, "FRAU"))

internal val AtkinsonHyperlegible = FontFamily(
    Font(R.font.atkinson_hyperlegible_regular, FontWeight.Normal),
    Font(R.font.atkinson_hyperlegible_bold, FontWeight.Bold),
)

/**
 * « Police des titres » (DESIGN-45, l'admin 18/11), chosen apart from the theme and kept on the phone
 * under « titleFont »: titles of screens and cards, and the day headers.
 */
enum class TitleFont(val key: String, @StringRes val labelRes: Int, internal val family: FontFamily, internal val weight: FontWeight? = null) {
    Round("fredoka", R.string.appearance_title_font_round, Fredoka),
    Elegant("fraunces", R.string.appearance_title_font_elegant, Fraunces),
    Sober("nunito", R.string.appearance_title_font_sober, Nunito, FontWeight.Bold),
    ;

    companion object {
        fun fromKey(key: String?): TitleFont = entries.firstOrNull { it.key == key } ?: Round
    }
}

/**
 * « Police du texte » (DESIGN-46, l'admin 18/11), kept on the phone under « bodyFont »: Nunito, or
 * Atkinson Hyperlegible for the poor eyes (I, l and 1 never look alike). Sizes do not change.
 */
enum class BodyFont(val key: String, @StringRes val labelRes: Int, internal val family: FontFamily) {
    Normal("nunito", R.string.appearance_body_font_normal, Nunito),
    Legible("atkinson", R.string.appearance_body_font_legible, AtkinsonHyperlegible),
    ;

    companion object {
        fun fromKey(key: String?): BodyFont = entries.firstOrNull { it.key == key } ?: Normal
    }
}

/**
 * The type scale for the chosen fonts. The defaults (Ronde, Normale) give [FamiliaTypography]
 * unchanged. The title font goes on the headlines and titleLarge; Très lisible goes on all the
 * running text: body, labels (buttons, fields, tabs) and the small titles.
 */
internal fun familiaTypography(title: TitleFont = TitleFont.Round, body: BodyFont = BodyFont.Normal): Typography {
    var t = FamiliaTypography
    if (title != TitleFont.Round) {
        fun TextStyle.titled() = copy(fontFamily = title.family, fontWeight = title.weight ?: fontWeight)
        t = t.copy(
            displaySmall = t.displaySmall.titled(),
            headlineLarge = t.headlineLarge.titled(),
            headlineMedium = t.headlineMedium.titled(),
            headlineSmall = t.headlineSmall.titled(),
            titleLarge = t.titleLarge.titled(),
        )
    }
    if (body != BodyFont.Normal) {
        fun TextStyle.running() = copy(fontFamily = body.family)
        t = t.copy(
            titleMedium = t.titleMedium.running(),
            titleSmall = t.titleSmall.running(),
            bodyLarge = t.bodyLarge.running(),
            bodyMedium = t.bodyMedium.running(),
            bodySmall = t.bodySmall.running(),
            labelLarge = t.labelLarge.running(),
            labelMedium = t.labelMedium.running(),
            labelSmall = t.labelSmall.running(),
        )
    }
    return t
}

/** The day headers of the planning, in the title font. */
internal fun dayHeaderStyle(title: TitleFont, base: TextStyle): TextStyle =
    if (title == TitleFont.Round) base else base.copy(fontFamily = title.family, fontWeight = title.weight ?: base.fontWeight)

/** The name of a title font, written in it, at the size of a card title. */
val TitleFont.sample: TextStyle
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.typography.titleLarge.copy(fontFamily = family, fontWeight = weight ?: FontWeight.SemiBold)

/** The name of a text font, written in it, at the size of the running text. */
val BodyFont.sample: TextStyle
    @Composable @ReadOnlyComposable
    get() = MaterialTheme.typography.bodyLarge.copy(fontFamily = family)

/**
 * The text sizes of Familia (audit design du 11/12, AUDIT-11): a screen writes `FamSize.Body`, never
 * `16.sp`. They are the sizes the screens really use, from 14 sp (nothing smaller) to 30 sp; the
 * font itself still comes from the theme (titles, body, « Très lisible »). [FontSizesTest] counts
 * the `fontSize = N.sp` still written by hand, and the count only goes down, module by module.
 */
object FamSize {
    /** Notes, counts, labels in capitals: the smallest text of the app. */
    val Note = 14.sp

    /** A secondary line, the words of a chip. */
    val Text = 15.sp

    /** The running text, the words of a button. */
    val Body = 16.sp

    /** A first line that leads its card. */
    val Lead = 17.sp

    /** The title of a card or of a row. */
    val Title = 18.sp

    /** A day number, a strong figure in a card. */
    val Figure = 20.sp

    /** The title of a section on a photo or a sky. */
    val Heading = 22.sp

    /** The title of a light band of the gazette (« L'histoire sans fin »). */
    val Band = 19.sp

    /** A large title, an emoji of a tile. */
    val Large = 24.sp

    /** The hour of an agenda, the title of a cover. */
    val Hero = 26.sp

    /** The big figures of a recap. */
    val Display = 30.sp
}

/**
 * The emoji of the tiles, and of the little shows of the Accueil (récit 159 ter): drawings more than text, so apart
 * from [FamSize]. Never under 14 sp either.
 */
object FamEmoji {
    /** An emoji that falls (snowflake, leaf, flower). */
    val Drop = 26.sp

    /** A small emoji on a drawing (the puff of the cake). */
    val Small = 18.sp

    /** The emoji over the avatar, animations off. */
    val Badge = 28.sp

    /** The emoji at the start of a row or of a small tile. */
    val Row = 34.sp

    /** The emoji in the middle of an empty tile. */
    val Tile = 40.sp

    /** The face of a bubble (😵‍💫, 😴). */
    val Face = 44.sp

    /** The « ? » or the figure that fills a poster. */
    val Poster = 64.sp

    /** The one still emoji that replaces a show, animations off. */
    val Still = 72.sp
}

/*
 * A TextStyle(...) written on a screen replaces the whole current style, its font too: without
 * fontFamily, Android draws it in Roboto (audit design 20/12). These give it the font of the theme,
 * and keep a font chosen on purpose (the serif of the stories, a monospace).
 */

/** In the running font of the theme (Nunito, or Atkinson for « Très lisible »). */
@Composable
@ReadOnlyComposable
fun TextStyle.inRunningFont(): TextStyle = if (fontFamily != null) this else copy(fontFamily = MaterialTheme.typography.bodyLarge.fontFamily)

/** In the font of the buttons and labels (Fredoka, or Atkinson for « Très lisible »). */
@Composable
@ReadOnlyComposable
fun TextStyle.inLabelFont(): TextStyle = if (fontFamily != null) this else copy(fontFamily = MaterialTheme.typography.labelLarge.fontFamily)

/** In the title font chosen in Apparence (« Police des titres »). */
@Composable
@ReadOnlyComposable
fun TextStyle.inTitleFont(): TextStyle = if (fontFamily != null) this else copy(fontFamily = MaterialTheme.typography.titleLarge.fontFamily)
