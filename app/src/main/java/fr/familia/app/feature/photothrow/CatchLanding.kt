package fr.familia.app.feature.photothrow

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import fr.familia.app.R
import fr.familia.app.core.model.Member
import fr.familia.app.core.photo.FullScreenPhotos
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.core.ui.animationsOff
import fr.familia.app.core.ui.rememberTick

/**
 * Écran E: the photo [caught] from [sender] falls from the top over the screen open in Familia,
 * bounces in a little cloud of stars, a short vibration; « Fermer » or « Voir en grand » (the
 * viewer of the app). The photo is read from Familia, never from the other phone. Kept nowhere.
 */
@Composable
fun CatchLanding(caught: CaughtPhoto, sender: Member, onClose: () -> Unit) {
    val context = LocalContext.current
    val still = remember { animationsOff(context) }
    val tick = rememberTick()
    val fallFrom = with(LocalDensity.current) { -FALL.toPx() }
    val fall = remember(caught) { Animatable(if (still) 0f else fallFrom) }
    val shown = remember(caught) { Animatable(if (still) 0f else 1f) }
    var big by remember(caught) { mutableStateOf(false) }
    LaunchedEffect(caught) {
        if (still) {
            shown.animateTo(1f, tween(FADE_MS))
        } else {
            fall.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessLow))
        }
        tick()
    }
    if (big) {
        FullScreenPhotos(listOf(caught.path), 0, onClose = {
            big = false
            onClose()
        })
        return
    }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f))) {
            Box(Modifier.align(Alignment.Center).padding(bottom = 160.dp), contentAlignment = Alignment.Center) {
                Sparkles(Modifier.size(320.dp), still = still, seed = 11)
                Box(
                    Modifier
                        .graphicsLayer {
                            translationY = fall.value
                            rotationZ = -3f
                            alpha = shown.value
                        }
                        .width(260.dp)
                        .height(195.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Fam.Surface)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(6.dp)),
                ) {
                    StorageImage(
                        caught.path,
                        contentDescription = stringResource(R.string.photo_throw_caught_photo, sender.firstName),
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(topStart = FamRadius.Large, topEnd = FamRadius.Large))
                    .background(Fam.Cream)
                    .safeDrawingPadding()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                ) {
                    MemberAvatar(sender, size = 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            stringResource(R.string.photo_throw_caught_title, sender.firstName),
                            color = Fam.Ink,
                            fontSize = FamSize.Title,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.semantics { heading() },
                        )
                        caught.album?.takeIf { it.isNotBlank() }?.let { album ->
                            Text(stringResource(R.string.photo_throw_caught_album, album), color = Fam.InkSoft, fontSize = FamSize.Text)
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FamButton(
                        stringResource(R.string.photo_throw_close),
                        onClick = onClose,
                        kind = FamButtonKind.Secondary,
                        modifier = Modifier.weight(1f),
                    )
                    FamButton(
                        stringResource(R.string.photo_throw_see_big),
                        onClick = { big = true },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private val FALL = 700.dp
private const val FADE_MS = 400
