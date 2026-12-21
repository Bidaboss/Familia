package fr.familia.app.core.theme

import androidx.compose.ui.graphics.Color

/**
 * One color per member (design principles, "Couleur par membre"). All are dark enough for a white
 * initial (contrast of at least 4.5:1). A color is never the only clue: the initial and the first
 * name are always shown with it.
 */
val MemberColors: List<Color> = listOf(
    Color(0xFF9C4146),
    Color(0xFF8B5000),
    Color(0xFF6D5E0F),
    Color(0xFF3B6939),
    Color(0xFF006A60),
    Color(0xFF006590),
    Color(0xFF4355B9),
    Color(0xFF6750A4),
    Color(0xFF8E4585),
    Color(0xFF7D5260),
    Color(0xFF5D5F5F),
    // Framboise and bleu nuit (audit design 21/12): moutarde 765A00 and ardoise 4A6267 were too close to
    // olive and gris (ΔE under 10) on a small round or a trace of a trip. White initial: 5.9:1 and 11:1.
    Color(0xFFC2185B),
    Color(0xFF2C3E50),
)

val OnMemberColor: Color = Color.White
