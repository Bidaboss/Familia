package fr.familia.app.feature.feed.publish

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.core.model.Member
import fr.familia.app.core.ui.MemberAvatar

/**
 * The colors of « Publier dans la gazette » v1, version A « Ticket guidé » (validée par Kévin le
 * 05/12, design/accueil/publier/v1/spec-publier-v1.md). The app is light everywhere (AUDIT-1 du 03/12),
 * so the sheet has no dark variant.
 */
internal object PublishColors {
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
}

internal val PublishTileShape = RoundedCornerShape(16.dp)

/**
 * The terracotta band at the top: my round photo (58, cream edge of 3), my first name in 22 sp, the
 * line under it, and the ✕ in a cream circle of 36 (touch zone 56). No maximum height: it grows with
 * the font size of the phone.
 */
@Composable
internal fun PublishHeader(me: Member, subtitle: String, heading: String, closeLabel: String, onClose: (() -> Unit)?) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .background(PublishColors.Terracotta)
            .padding(start = 14.dp, end = 4.dp, top = 9.dp, bottom = 9.dp),
    ) {
        Box(Modifier.border(3.dp, PublishColors.Cream, CircleShape).padding(3.dp)) {
            MemberAvatar(me, size = 52.dp)
        }
        Column(
            Modifier
                .weight(1f)
                .padding(start = 12.dp)
                // For TalkBack: « Publier dans la gazette · Camille · Toute la famille le verra ».
                .clearAndSetSemantics {
                    this.heading()
                    contentDescription = "$heading · ${me.firstName} · $subtitle"
                },
        ) {
            Text(me.firstName, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp)
            Text(subtitle, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, lineHeight = 17.sp)
        }
        if (onClose != null) {
            IconButton(onClick = onClose, modifier = Modifier.size(56.dp)) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(PublishColors.Cream), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Close, contentDescription = closeLabel, tint = PublishColors.Ink, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

/**
 * « Publier » style B (choisi par Kévin) : across the width, 56 high, round, an orange edge of 2, brown
 * with an orange dot ➤ when on; pale while nothing is written, but still touchable so the sheet can
 * say what is missing.
 */
@Composable
internal fun PublishButton(text: String, on: Boolean, busy: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val fill = if (on || busy) PublishColors.Ink else PublishColors.OffFill
    val edge = if (on || busy) PublishColors.Orange else PublishColors.OffEdge
    Surface(
        onClick = { if (!busy) onClick() },
        shape = RoundedCornerShape(28.dp),
        color = fill,
        border = BorderStroke(2.dp, edge),
        modifier = modifier.fillMaxWidth().heightIn(min = 56.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            if (busy) {
                CircularProgressIndicator(Modifier.size(24.dp), color = Color.White, strokeWidth = 2.dp)
            } else {
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(if (on) PublishColors.Orange else PublishColors.OffDot),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("➤", color = if (on) PublishColors.Ink else Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    text,
                    color = if (on) Color.White else PublishColors.OffText,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
        }
    }
}

/** « AJOUTER », « LA QUESTION »…: the small bold titles of the sheet. */
@Composable
internal fun PublishSectionTitle(text: String, modifier: Modifier = Modifier, end: String? = null) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text.uppercase(java.util.Locale.FRANCE),
            color = PublishColors.Soft,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (end != null) Text(end, color = PublishColors.Soft, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

/** One of the 4 square tiles (Photo, Vidéo, Où je suis, Mention): 72 high, icon 24, label never cut. */
@Composable
internal fun PublishTile(icon: String, label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 72.dp)
            .clip(PublishTileShape)
            .background(if (selected) PublishColors.TerracottaPale else Color.White)
            .border(if (selected) 2.dp else 1.5.dp, if (selected) PublishColors.Terracotta else PublishColors.Line, PublishTileShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 8.dp),
    ) {
        Text(icon, fontSize = 22.sp, lineHeight = 26.sp, color = PublishColors.Ink.copy(alpha = if (enabled) 1f else 0.4f))
        Text(
            label,
            color = PublishColors.Ink.copy(alpha = if (enabled) 1f else 0.4f),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            lineHeight = 15.sp,
        )
    }
}

/** A white line of 56 with a light edge (« 📊 Faire un sondage › »). */
@Composable
internal fun PublishLinkRow(icon: String, text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(PublishTileShape)
            .background(Color.White)
            .border(1.5.dp, PublishColors.Line, PublishTileShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(icon, fontSize = 18.sp)
        Text(text, color = PublishColors.Ink, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 12.dp))
        Text("›", color = PublishColors.Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * « 🏆 Je participe au défi du mois » with the name of the month under it: a check box of 30 (edge
 * terracotta 2,5, radius 9), full terracotta with a white ✓ once ticked, on a pale terracotta line.
 */
@Composable
internal fun DefiCheckRow(title: String, month: String, checked: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(PublishTileShape)
            .background(if (checked) PublishColors.TerracottaPale else Color.White)
            .border(if (checked) 2.dp else 1.5.dp, if (checked) PublishColors.Terracotta else PublishColors.Line, PublishTileShape)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        val box = RoundedCornerShape(9.dp)
        Box(
            Modifier
                .size(30.dp)
                .clip(box)
                .background(if (checked) PublishColors.Terracotta else Color.White)
                .border(2.5.dp, PublishColors.Terracotta, box),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Text("✓", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Text("🏆", fontSize = 18.sp, modifier = Modifier.padding(start = 14.dp))
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(title, color = PublishColors.Ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(month, color = PublishColors.Soft, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** A dashed edge (« ＋ » of the photos, « ＋ Ajouter une réponse »). */
internal fun Modifier.dashedEdge(color: Color, shape: Shape): Modifier = drawBehind {
    drawOutline(
        shape.createOutline(size, layoutDirection, this),
        color,
        style = Stroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))),
    )
}
