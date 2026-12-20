package fr.familia.app.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle

internal val LightColors = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryLight,
    onSecondary = OnSecondaryLight,
    secondaryContainer = SecondaryContainerLight,
    onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = TertiaryLight,
    onTertiary = OnTertiaryLight,
    tertiaryContainer = TertiaryContainerLight,
    onTertiaryContainer = OnTertiaryContainerLight,
    error = ErrorLight,
    onError = OnErrorLight,
    errorContainer = ErrorContainerLight,
    onErrorContainer = OnErrorContainerLight,
    background = SurfaceLight,
    onBackground = OnSurfaceLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    // AUDIT-4 (17/12): Classique (Ma journée, PaperTheme) had the grey-lavender containers of Material;
    // they are now the white cards and the cream pill of Argile, like the other themes (scheme(p)).
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = SurfaceVariantLight,
    // The action of a message at the bottom: the light terracotta, not the lavender of Material.
    inversePrimary = PrimaryDark,
)

internal val DarkColors = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = TertiaryDark,
    onTertiary = OnTertiaryDark,
    tertiaryContainer = TertiaryContainerDark,
    onTertiaryContainer = OnTertiaryContainerDark,
    error = ErrorDark,
    onError = OnErrorDark,
    errorContainer = ErrorContainerDark,
    onErrorContainer = OnErrorContainerDark,
    background = SurfaceDark,
    onBackground = OnSurfaceDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    surfaceContainerLowest = DarkClayColors.card,
    surfaceContainerLow = DarkClayColors.card,
    surfaceContainer = DarkClayColors.card,
    surfaceContainerHigh = DarkClayColors.card,
    surfaceContainerHighest = SurfaceVariantDark,
    inversePrimary = PrimaryLight,
)

/**
 * Wraps every Familia screen with its theme and the Argile style.
 * [theme] is the one shown on this phone (Réglages › Thème, récit 113): a photo theme, Contraste
 * fort or Classique. The app stays light everywhere, whatever the dark mode of the phone (audit
 * design, AUDIT-1 du 03/12): [darkTheme] is never read from the phone. The dark colors of Classique
 * are kept for the contrast tests and a dark mode to come, if the family asks for one.
 * Android 12 dynamic color is intentionally not used (see Color.kt).
 */
@Composable
fun FamiliaTheme(
    darkTheme: Boolean = false,
    theme: FamiliaThemeId = FamiliaThemeId.Classic,
    /** The R1 bis presentation gives Classique its « pépins » (light only); the other themes keep theirs. */
    seeds: Boolean = false,
    /** « Police des titres » and « Police du texte », chosen apart from the theme (DESIGN-45 and 46). */
    titleFont: TitleFont = TitleFont.Round,
    bodyFont: BodyFont = BodyFont.Normal,
    content: @Composable () -> Unit,
) {
    val spec = themeSpec(theme)
    val dark = darkTheme && spec.dark != null
    val style = if (seeds && theme == FamiliaThemeId.Classic && !darkTheme) spec.style.copy(pattern = ThemePattern.Seeds) else spec.style
    CompositionLocalProvider(
        LocalClayColors provides if (dark) spec.darkClay ?: spec.lightClay else spec.lightClay,
        LocalClayStyle provides style,
        LocalTitleFont provides titleFont,
        LocalPhotoTheme provides theme.takeIf { it.isPhoto },
        // Thèmes spéciaux: « Contraste fort » is another theme, so it cuts the special look too.
        LocalSpecialLook provides specialLook(theme),
    ) {
        MaterialTheme(
            colorScheme = if (dark) spec.dark ?: spec.light else spec.light,
            typography = familiaTypography(titleFont, bodyFont),
            shapes = FamiliaShapes,
            content = content,
        )
    }
}

/**
 * A page that stays light whatever the theme and the dark mode of the phone: the carnet of « Ma
 * journée » (brief §8). The light Argile colors and style, no photo, and the fonts chosen on this phone.
 */
@Composable
fun PaperTheme(content: @Composable () -> Unit) {
    val spec = themeSpec(FamiliaThemeId.Classic)
    CompositionLocalProvider(
        LocalClayColors provides spec.lightClay,
        LocalClayStyle provides spec.style,
        LocalPhotoTheme provides null,
        LocalSpecialLook provides null,
    ) {
        MaterialTheme(colorScheme = spec.light, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes, content = content)
    }
}

/** The Argile colors of the current theme (cards, tints, reliefs). */
object FamiliaClay {
    val colors: ClayColors
        @Composable @ReadOnlyComposable
        get() = LocalClayColors.current

    /** The cards, fonts and background of the current theme. */
    val style: ClayStyle
        @Composable @ReadOnlyComposable
        get() = LocalClayStyle.current
}

/** The title font chosen on this phone, for the day headers. */
val LocalTitleFont = staticCompositionLocalOf { TitleFont.Round }

/**
 * The « Police des titres » chosen on this phone, for a title drawn at its own size (Voyages,
 * Planning, mises à jour…): never Fredoka written in hard, or Élégante and Sobre would not apply
 * there (audit design, 03/12).
 */
val titleFontFamily: FontFamily
    @Composable @ReadOnlyComposable
    get() = LocalTitleFont.current.family

/** Day headers of the planning: the title font and the day color of the theme (Argile: Fredoka, primary). */
@Composable
@ReadOnlyComposable
fun dayHeaderTextStyle(): TextStyle = dayHeaderStyle(LocalTitleFont.current, MaterialTheme.typography.titleLarge)

@Composable
@ReadOnlyComposable
fun dayHeaderColor(): Color = LocalClayStyle.current.dayColor ?: MaterialTheme.colorScheme.primary
