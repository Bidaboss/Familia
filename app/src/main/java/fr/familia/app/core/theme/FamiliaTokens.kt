package fr.familia.app.core.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The one palette of Familia (audit design du 03/12, maquette « palette et états » validée par
 * l'admin le 04/12, DESIGN-3). It starts from the glass pages, the newest design. Each color has a
 * role: a screen never picks « an orange », it picks [Accent].
 *
 * Contrast is measured on [Cream] (WCAG): text needs 4.5:1. [Highlight], [Line] and [Edge] are never
 * used for text, only for backgrounds, strokes and badges. The app is always light (AUDIT-1).
 *
 * A screen writes `Fam.Ink`, never `Color(0xFF3A2A1A)`: [HardcodedColorsTest] counts the colors
 * still written by hand outside this folder, and the count only goes down.
 */
object Fam {
    /** Titles, text, strong buttons. 13.0:1. */
    val Ink = Color(0xFF3A2A1A)

    /** Secondary text, titles in capitals. 6.4:1. */
    val InkSoft = Color(0xFF4F5D66)

    /** Background of the pages without a photo. */
    val Cream = Color(0xFFFFF8EC)

    /** The cream glass: at 88 % over a photo, plain without one. */
    val Glass = Color(0xFFFFF8EC)

    /** Cards, fields, buttons. */
    val Surface = Color(0xFFFFFFFF)

    /** A chosen option, a chip, a calm area. Never [Accent] on it. */
    val Sand = Color(0xFFF3E6D8)

    /** The main filled button, a link, an important number. 5.1:1. */
    val Accent = Color(0xFFB5481F)

    /** Background of a piece of news to notice. Its text is [Ink]: [Accent] on it is only 4.46:1. */
    val AccentPale = Color(0xFFFBE6DA)

    /** « C'est fait », yes, present. 7.5:1. */
    val Success = Color(0xFF1F5C3C)

    /** Background of a success; its text is [Success]. */
    val SuccessPale = Color(0xFFDDEFE4)

    /** Delete, remove, error. 6.2:1. */
    val Danger = Color(0xFFB3261E)

    /** Background of a warning; its text is [Danger]. */
    val DangerPale = Color(0xFFFCE4E1)

    /** An @mention, the challenges (replaces the three lilacs). 6.7:1. */
    val Mention = Color(0xFF5A45B5)

    /** The text of a lilac pill (« Quiz », « Judo » of the days of the Accueil): 5.8:1 on its #C9B8F5 (AUDIT-29, TRA-06). */
    val MentionDeep = Color(0xFF3F2E8F)

    /** The tab that is on, the badge of news. Never text. */
    val Highlight = Color(0xFFF2C14E)

    /** The shade laid on a photo, more or less see-through, so that a light text on it is readable. */
    val PhotoShade = Color(0xFF000000)

    /** A separator, the border of a calm button. Never text. */
    val Line = Color(0xFFF0E2D2)

    /** The thin edge of a floating cream pill (the reactions of the gazette, 04/12). Never text. */
    val Filet = Color(0xFFE4D3B8)

    /** « Déjà fait » on J'aime and Commenter (récit 157): the button I already used. Its text is [FaitEncre]. */
    val Fait = Color(0xFFF6DDCC)

    /** The edge of a [Fait] button, 1.5 dp: 4:1 on the cream, so the state never hangs on the tint alone. */
    val FaitTrait = Color(0xFFB5653F)

    /** The text of a [Fait] button: 5.4:1 on it. */
    val FaitEncre = Color(0xFF8E4322)

    /** J'aime or Commenter under the finger (with the ripple). Never text. */
    val FaitAppui = Color(0xFFEBCDB8)

    /** The track of « Je viens · Peut-être · Non » (AUDIT-3, 19/12): the three parts lie on it. */
    val AnswerTrack = Color(0xFFFFFDF8)

    /** The edge of the track, 1.5 dp: 3.3:1 on the cream, the threshold of a control. Never text. */
    val AnswerEdge = Color(0xFF9C8669)

    /** The decorative line between two parts of the track. Never text. */
    val AnswerFilet = Color(0xFFD9C7AE)

    /** The part chosen, white text on it: 14.5:1. */
    val AnswerChosen = Color(0xFF3B2412)

    /** The border of a field: 3.1:1 is enough for a stroke. Never text. */
    val Edge = Color(0xFF9C8B7D)

    /** A loading block, breathing towards [SkeletonLight]. */
    val Skeleton = Color(0xFFEFE5D8)

    /** The other end of the breath of [Skeleton]. */
    val SkeletonLight = Color(0xFFF7F0E6)

    /** Only the sky and the globe of Voyages. */
    val TripSky = Color(0xFFDDEFF7)

    /** The blue of what is chosen in Voyages, and the edge of the 4 buttons of a trip (spec du 05/12). */
    /**
     * The dots under a day of the Planning (20/12, l’admin : « trop proches ») : four hues far apart,
     * pink, orange, green and blue, each ringed in white so it reads on the white, gold or brown day.
     */
    val PlanningDotBirthday = Color(0xFFE0287D)
    val PlanningDotParty = Color(0xFFF28C1B)
    val PlanningDotTrip = Color(0xFF2E9D4C)
    val PlanningDotFamily = Color(0xFF2D6FD6)
    val TripBlue = Color(0xFF2F6F8F)

    /** The navy of the count of « Valise ». */
    val TripNavy = Color(0xFF1B3340)

    /** Only the « économie d'énergie » line of Voyages (maquette economie-energie-v3, 04/12): its text and its « i ». 7.0:1 on [EcoPale]. */
    val Eco = Color(0xFF25602A)

    /** Background of the « économie d'énergie » line and of the leaf of its sheet. Never text. */
    val EcoPale = Color(0xFFE4F1E0)

    /** The thin edge of the « économie d'énergie » line. Never text. */
    val EcoLine = Color(0xFFB9D9B2)

    /*
     * The bands of the gazette « ticket » v2 (validated 04/12) and of Publier, white text on them
     * (5.2 to 6.4:1). Melted into Fam on 11/12 (AUDIT-10), values kept.
     */

    /** What a member publishes: text, recipe, wishes, album, Qui est-ce, event; the head of Publier. */
    val BandTerracotta = Color(0xFFA8552E)

    /** Image du jour, Défi du mois, the whole trip. */
    val BandBlue = Color(0xFF2F6486)

    /** The round under the dragon of « L'histoire sans fin » in Ma journée. */
    val BandBluePale = Color(0xFFE3EEF5)

    /** A card that waits for my answer: its 3 dp edge (R2), the box « quelqu'un a écrit avant toi ». */
    val Waits = Color(0xFFF0A030)
    val WaitsPale = Color(0xFFFFF1DC)

    /**
     * The bookmark of « L'histoire sans fin » (maquette tuile-histoire-FIGE-v2): « 2 phrases gardées
     * secrètes », sand with a thin edge; [BookmarkInk] on it at 6.2:1.
     */
    val Bookmark = Color(0xFFF3E6CF)
    val BookmarkEdge = Color(0xFFE2CDA9)
    val BookmarkInk = Color(0xFF6A4E2E)

    /** The two rules around « Fin » on the sand of the chosen end (concours de fins, maquette L). */
    val BookmarkRule = Color(0xFFC9A878)

    /** The sentence before the last one of a story being written: soft, still 5.8:1 on the cream. */
    val TaleSoft = Color(0xFF6E5E4E)

    /** « Tu pourras écrire après … »: the calm blue box of the two last authors, [WaitInk] at 8:1. */
    val WaitPale = Color(0xFFEAF1F6)
    val WaitEdge = Color(0xFFC9DAE6)
    val WaitInk = Color(0xFF244B66)

    /** « Ton vote est enregistré » (concours de fins, maquette J): pale green, [VotedInk] at 7.5:1. */
    val VotedPale = Color(0xFFE6F2EA)
    val VotedEdge = Color(0xFFBFDCC9)
    val VotedInk = Color(0xFF245A38)

    /** An end of the vote (maquette I): its edge, and my own end that I cannot choose, dashed. */
    val BallotEdge = Color(0xFFE2D3BD)
    val BallotMine = Color(0xFFF1ECE4)
    val BallotSelected = Color(0xFFFBEDE6)

    /** The memories: capsule, Il y a un an, Notre année. */
    val BandGreen = Color(0xFF2F7A4E)

    /** The label of a light band (a date, a place), with [Ink] on it. Never text. */
    val BandLabel = Color(0xFFF5C518)

    /** « À apporter » (récit 155): the dot of a free line. Never text. */
    val BringFree = Color(0xFFE0A030)

    /** « À apporter »: the background of my own line, [Ink] on it. */
    val BringMine = Color(0xFFFBEFD2)

    /** A group of the sheet « Tout Familia » (feuille v2, 19/12): its beige panel on [Cream]. Never text. */
    val Panel = Color(0xFFF5EADB)

    /** The title of a group on [Panel]: 5.0:1 on it, 5.6:1 on [Cream]. */
    val PanelInk = Color(0xFF6B5D4E)

    /** Grimaces (récit 160): the dark stage under the photo of the editor, in both modes. */
    val PhotoStage = Color(0xFF1E1712)

    /** Grimaces: the ring of the face chosen, its number, the edge of the number chosen. */
    val Spotlight = Color(0xFFF0A030)
}

/**
 * Four corners instead of fifteen (DESIGN-1, 03/12): 12, 16, 24 and round. A button of 56 dp is
 * round ([Circle]), not « 28 dp ».
 */
object FamRadius {
    /** Thumbnails, photos of a grid, fields, square chips, skeletons. */
    val Small = 12.dp

    /** White cards, tiles, list rows. */
    val Card = 16.dp

    /** The glass, bottom sheets, dialogs. */
    val Large = 24.dp

    val SmallShape = RoundedCornerShape(Small)
    val CardShape = RoundedCornerShape(Card)
    val LargeShape = RoundedCornerShape(Large)

    /** The buttons: round ends at 56 dp, and corners that never cut a text on 2 lines (AUDIT-32). */
    val ButtonShape = RoundedCornerShape(28.dp)

    /** Rounds, badges, avatars, the tab that is on. */
    val Circle = CircleShape
}

/**
 * The pastel vignettes of a wish or a member without a photo: blue, green, pink, lilac, yellow.
 * Backgrounds only, always with [Fam.Ink] on them.
 */
val FamPastels: List<Color> = listOf(
    Color(0xFFE3F1FA),
    Color(0xFFE6F4E1),
    Color(0xFFFDECE6),
    Color(0xFFEDE7F8),
    Color(0xFFFFF4D6),
)

/**
 * Les thèmes spéciaux (DESIGN-3 du 20/12, brief-dev-themes-speciaux.md): the few colors they add to
 * their photo theme (SpecialLook). [Badge]s carry a white figure (5:1 at least); a [DoneFill] carries
 * its [DoneInk] (4.5:1 at least), its [DoneEdge] is a stroke only.
 */
object FamSpecial {
    val DbzBadge = Color(0xFFC2410C)
    val DbzDoneFill = Color(0xFFFFE3BF)
    val DbzDoneEdge = Color(0xFFF39A2B)
    val DbzDoneInk = Color(0xFF7A3A06)

    val MangaBadge = Color(0xFFD62828)
    val MangaDoneFill = Color(0xFFFFE9E6)
    val MangaDoneEdge = Color(0xFFD62828)
    val MangaDoneInk = Color(0xFF9E1B1B)

    /** Manga: the greeting, the date, the lines of the days and the titles on its light paper. 15.6:1. */
    val MangaInk = Color(0xFF141414)

    val ToothlessBadge = Color(0xFF3F7A12)
    val ToothlessDoneFill = Color(0xFFE6F4D3)
    val ToothlessDoneEdge = Color(0xFF8CD23C)
    val ToothlessDoneInk = Color(0xFF2F5A0C)

    val AnimalBadge = Color(0xFFB4472A)
    val AnimalDoneFill = Color(0xFFFCE1C8)
    val AnimalDoneInk = Color(0xFF7A3A12)
    val FoxDoneEdge = Color(0xFFEE8A3C)
    val RedPandaDoneEdge = Color(0xFFD4603A)
    val OtterDoneEdge = Color(0xFFC79A6B)

    val PirateBadge = Color(0xFF7A1F1F)
    val PirateDoneFill = Color(0xFFF3E6C4)
    val PirateDoneEdge = Color(0xFFB08A3A)
    val PirateDoneInk = Color(0xFF5A3E10)
}
