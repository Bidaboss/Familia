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
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.MemberAvatar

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
            .background(Fam.BandTerracotta)
            .padding(start = 14.dp, end = 4.dp, top = 9.dp, bottom = 9.dp),
    ) {
        Box(Modifier.border(3.dp, Fam.Cream, CircleShape).padding(3.dp)) {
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
            Text(me.firstName, color = Color.White, fontSize = FamSize.Heading, fontWeight = FontWeight.Bold, lineHeight = 26.sp)
            Text(subtitle, color = Color.White, fontSize = FamSize.Note, fontWeight = FontWeight.Bold, lineHeight = 18.sp)
        }
        if (onClose != null) {
            IconButton(onClick = onClose, modifier = Modifier.size(56.dp)) {
                Box(Modifier.size(36.dp).clip(CircleShape).background(Fam.Cream), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Close, contentDescription = closeLabel, tint = Fam.Ink, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

/**
 * « Publier » style B (choisi par l'admin) : across the width, 56 high, round, an orange edge of 2, brown
 * with an orange dot ➤ when on; pale while nothing is written, but still touchable so the sheet can
 * say what is missing.
 */
@Composable
internal fun PublishButton(text: String, on: Boolean, busy: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val fill = if (on || busy) Fam.Ink else Fam.Sand
    val edge = if (on || busy) Fam.Highlight else Fam.Filet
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
                    Modifier.size(38.dp).clip(CircleShape).background(if (on) Fam.Highlight else Fam.Filet),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("➤", color = if (on) Fam.Ink else Color.White, fontSize = FamSize.Body, fontWeight = FontWeight.Bold)
                }
                Text(
                    text,
                    // Fam.InkSoft: 5.5:1 on Fam.Sand, readable before anything is written (audit design du 11/12).
                    color = if (on) Color.White else Fam.InkSoft,
                    fontSize = FamSize.Lead,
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
            color = Fam.InkSoft,
            fontSize = FamSize.Note,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (end != null) Text(end, color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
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
            .background(if (selected) Fam.AccentPale else Color.White)
            .border(if (selected) 2.dp else 1.5.dp, if (selected) Fam.BandTerracotta else Fam.Filet, PublishTileShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 8.dp),
    ) {
        Text(icon, fontSize = FamSize.Heading, lineHeight = 26.sp, color = Fam.Ink.copy(alpha = if (enabled) 1f else 0.4f))
        Text(
            label,
            color = Fam.Ink.copy(alpha = if (enabled) 1f else 0.4f),
            fontSize = FamSize.Note,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            lineHeight = 17.sp,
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
            .border(1.5.dp, Fam.Filet, PublishTileShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Text(icon, fontSize = FamSize.Title)
        Text(text, color = Fam.Ink, fontSize = FamSize.Body, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).padding(start = 12.dp))
        Text("›", color = Fam.Ink, fontSize = FamSize.Heading, fontWeight = FontWeight.Bold)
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
            .background(if (checked) Fam.AccentPale else Color.White)
            .border(if (checked) 2.dp else 1.5.dp, if (checked) Fam.BandTerracotta else Fam.Filet, PublishTileShape)
            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        val box = RoundedCornerShape(9.dp)
        Box(
            Modifier
                .size(30.dp)
                .clip(box)
                .background(if (checked) Fam.BandTerracotta else Color.White)
                .border(2.5.dp, Fam.BandTerracotta, box),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) Text("✓", color = Color.White, fontSize = FamSize.Title, fontWeight = FontWeight.Bold)
        }
        Text("🏆", fontSize = FamSize.Title, modifier = Modifier.padding(start = 14.dp))
        Column(Modifier.weight(1f).padding(start = 10.dp)) {
            Text(title, color = Fam.Ink, fontSize = FamSize.Text, fontWeight = FontWeight.Bold)
            Text(month, color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.Bold)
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
