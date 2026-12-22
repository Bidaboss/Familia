package fr.familia.app.feature.update

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fr.familia.app.R
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.ModuleEmoji
import fr.familia.app.core.ui.isLargeText

/**
 * The version offered to this phone, or null when it is up to date: provided by FamiliaApp, read by
 * the yellow dot of my photo and the first line of my account (maquette mise-a-jour v2, B and B bis).
 */
val LocalUpdateOffer = staticCompositionLocalOf<AppUpdate?> { null }

/**
 * The yellow dot, 16 dp, at the top right of my photo while a version waits (maquette v2, B). Its
 * 3 dp outline takes the color of what lies behind ([outline]). Decorative: the photo says it.
 */
@Composable
fun UpdateDot(modifier: Modifier = Modifier, outline: Color = MaterialTheme.colorScheme.surface, size: Dp = 16.dp) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(UPDATE_YELLOW)
            .border(3.dp, outline, CircleShape)
            .clearAndSetSemantics { },
    )
}

/** The green of the download ring (maquette mise-a-jour v2, C bis). */
private val RING_GREEN = Fam.BandGreen

/**
 * Around my photo while the update downloads in the background (C bis): a green ring that fills
 * up, without any figure. [size] is the whole ring; the photo lies inside it. Decorative.
 */
@Composable
fun UpdateRing(progress: Float, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    Canvas(modifier.size(size).clearAndSetSemantics { }) {
        val stroke = 3.dp.toPx()
        val inset = stroke / 2f
        val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
        drawArc(RING_GREEN.copy(alpha = 0.35f), 0f, 360f, useCenter = false, topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke))
        drawArc(
            RING_GREEN, -90f, 360f * progress.coerceIn(0f, 1f), useCenter = false,
            topLeft = Offset(inset, inset), size = arcSize, style = Stroke(stroke, cap = StrokeCap.Round),
        )
    }
}

/**
 * At the end of a download in the background (C bis): a dark band « La nouvelle version est
 * téléchargée. » and « Installer » in yellow, which hands the file to Android (it still asks).
 */
@Composable
fun UpdateReadyBanner(onInstall: () -> Unit, modifier: Modifier = Modifier, onClose: () -> Unit = {}) {
    Row(
        modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(UPDATE_DARK)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.clearAndSetSemantics { }) { UpdateOlive(size = 28) }
        Text(
            stringResource(R.string.update_ready_line),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = FamSize.Note,
            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
        )
        TextButton(
            onClick = onInstall,
            colors = ButtonDefaults.textButtonColors(contentColor = UPDATE_YELLOW),
            modifier = Modifier.heightIn(min = 56.dp),
        ) {
            Text(stringResource(R.string.update_ready_install), fontWeight = FontWeight.Black, fontSize = FamSize.Text)
        }
        // Closed until the next launch, my account still offers it (REG-103).
        IconButton(onClick = onClose, modifier = Modifier.size(56.dp)) {
            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.update_ready_close), tint = Color.White)
        }
    }
}

/**
 * The first line of my account while a version waits (maquette v2, B bis): « ⬇️ Nouvelle version »,
 * « 1.0.12 · 2 minutes » and the yellow « Mettre à jour », under the text with a large font. The
 * whole line is the target (at least 56 dp); the yellow button is the same on every theme.
 */
@Composable
fun AccountUpdateRow(versionName: String, onUpdate: () -> Unit, modifier: Modifier = Modifier, ink: Color = Color.Unspecified, soft: Color = Color.Unspecified) {
    val large = isLargeText()
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .clickable(role = Role.Button, onClick = onUpdate)
            .semantics(mergeDescendants = true) { }
            .heightIn(min = 56.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(30.dp).clearAndSetSemantics { }, contentAlignment = Alignment.Center) { ModuleEmoji("⬇️", 20.sp) }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.update_account_title), fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Body, color = ink)
                Text(stringResource(R.string.update_account_sub, versionName), fontWeight = FontWeight.Bold, fontSize = FamSize.Note, color = soft)
            }
            if (!large) {
                Spacer(Modifier.width(8.dp))
                YellowPill()
            }
        }
        if (large) YellowPill(Modifier.padding(start = 42.dp))
    }
}

@Composable
private fun YellowPill(modifier: Modifier = Modifier) {
    Text(
        stringResource(R.string.update_action),
        color = UPDATE_DARK,
        fontWeight = FontWeight.Black,
        fontSize = FamSize.Note,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(UPDATE_YELLOW)
            .heightIn(min = 40.dp)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    )
}
