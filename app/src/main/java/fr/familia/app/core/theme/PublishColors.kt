package fr.familia.app.core.theme

import androidx.compose.ui.graphics.Color

/**
 * The colors of « Publier dans la gazette » v1, version A « Ticket guidé » (validée par l'admin le
 * 05/12, design/accueil/publier/v1/spec-publier-v1.md). The app is light everywhere (AUDIT-1 du 03/12),
 * so the sheet has no dark variant.
 */
object PublishColors {
    val Cream = Color(0xFFFFF8EE)
    val Terracotta = Color(0xFFA8552E)
    val TerracottaPale = Color(0xFFFBEBDD)
    val Ink = Color(0xFF3A2A1A)
    val Soft = Color(0xFF7A6650)
    val Orange = Color(0xFFF0A030)
    val Line = Color(0xFFE6D8C3)

    // « Publier » while nothing is written: still touchable, it says what is missing.
    val OffFill = Color(0xFFEFE5D6)
    val OffEdge = Color(0xFFD8C6A8)
    val OffText = Color(0xFFA8967C)
    val OffDot = Color(0xFFDCCDB4)

    // The pale circle of the number of an answer in the poll.
    val NumberPale = Color(0xFFFBEFD8)
}
