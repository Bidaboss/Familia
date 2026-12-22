package fr.familia.app.feature.photothrow

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import fr.familia.app.R
import fr.familia.app.core.photo.StorageImage
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.ui.MemberAvatar
import fr.familia.app.core.ui.animationsOff
import fr.familia.app.core.ui.rememberTick
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * Lancer une photo (écrans B, C, D, F): the photo at [path], already in Familia, floats over the
 * night; a round per phone of the family found nearby. A push up toward a round, or a touch on the
 * round (TalkBack: « Lancer à … »), throws it. [album]: the name shown on the other phone, if known.
 */
@Composable
fun PhotoThrowStage(path: String, album: String?, onClose: () -> Unit) {
    val toss = LocalPhotoThrow.current
    if (toss == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }
    val context = LocalContext.current
    val density = LocalDensity.current
    val tick = rememberTick()
    val still = remember { animationsOff(context) }
    val scope = rememberCoroutineScope()
    var step by remember { mutableStateOf(firstStep(context)) }
    var attempt by remember { mutableIntStateOf(0) }
    val catchers = remember { mutableStateListOf<NearbyCatcher>() }
    val roundCenters = remember { mutableStateMapOf<String, Offset>() }
    var photoCenter by remember { mutableStateOf(Offset.Zero) }
    val drag = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val flight = remember { Animatable(0f) }
    // Under the finger, without animation; handed to [drag] when the finger lets go.
    var held by remember { mutableStateOf(Offset.Zero) }

    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        toss.asked = true
        if (result.isNotEmpty() && result.values.all { it }) {
            // Given once for both: this phone now catches too, the sheet G will not come.
            toss.turnCatching(true)
            step = afterPermission(context)
        } else {
            onClose()
        }
    }

    val looking = step == ThrowStep.Looking
    LaunchedEffect(looking, attempt) {
        if (!looking) return@LaunchedEffect
        catchers.clear()
        val search = launch {
            toss.link.look(toss.mark, toss.self.id)
                .catch { emit(emptyList()) }
                .collect { found ->
                    catchers.clear()
                    catchers.addAll(found.filter { toss.member(it.memberId) != null })
                }
        }
        delay(PhotoThrowLink.LOOK_MS)
        if (catchers.isEmpty()) {
            search.cancel()
            step = ThrowStep.Nobody
        }
    }

    fun throwTo(catcher: NearbyCatcher) {
        if (step != ThrowStep.Looking) return
        step = ThrowStep.Flying(catcher.memberId)
        tick()
        val target = roundCenters[catcher.memberId]?.minus(photoCenter) ?: Offset(0f, -photoCenter.y)
        scope.launch {
            launch {
                if (still) {
                    flight.animateTo(1f, tween(FADE_MS))
                } else {
                    launch { drag.animateTo(target, tween(FLIGHT_MS)) }
                    flight.animateTo(1f, tween(FLIGHT_MS))
                }
            }
            val sent = toss.link.throwTo(
                catcher,
                PhotoToss(family = toss.mark, from = toss.self.id, path = path, album = album?.take(ThrowProtocol.ALBUM_MAX)),
                toss.self.id,
            )
            if (sent) {
                step = ThrowStep.Thrown(catcher.memberId)
                tick()
                delay(DONE_MS)
                onClose()
            } else {
                step = ThrowStep.Missed(catcher.memberId)
                drag.snapTo(Offset.Zero)
                flight.snapTo(0f)
            }
        }
    }

    fun again() {
        drag.let { scope.launch { it.snapTo(Offset.Zero) } }
        scope.launch { flight.snapTo(0f) }
        step = afterPermission(context)
        attempt++
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Fam.TripNavy, Color.Black))),
        ) {
            Column(
                Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // The rounds of the phones found (C, D), or the words of F.
                Box(Modifier.fillMaxWidth().heightIn(min = 120.dp), contentAlignment = Alignment.Center) {
                    when (val now = step) {
                        ThrowStep.Looking, is ThrowStep.Flying, is ThrowStep.Thrown -> {
                            if (catchers.isEmpty() && now == ThrowStep.Looking) {
                                Text(
                                    stringResource(R.string.photo_throw_looking),
                                    color = Color.White,
                                    fontSize = FamSize.Body,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                )
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    catchers.forEach { catcher ->
                                        val member = toss.member(catcher.memberId) ?: return@forEach
                                        val aimed = (now as? ThrowStep.Flying)?.memberId == member.id ||
                                            (now as? ThrowStep.Thrown)?.memberId == member.id
                                        CatcherRound(
                                            name = member.firstName,
                                            aimed = aimed,
                                            onThrow = { throwTo(catcher) },
                                            avatar = { MemberAvatar(member, size = ROUND) },
                                            modifier = Modifier.onGloballyPositioned { roundCenters[member.id] = it.boundsInRoot().center },
                                        )
                                    }
                                }
                            }
                        }
                        else -> Unit
                    }
                }

                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (!still && (step == ThrowStep.Looking || step is ThrowStep.Flying)) {
                        Sparkles(Modifier.size(320.dp))
                    }
                    val photoLabel = stringResource(R.string.photo_throw_photo)
                    Box(
                        Modifier
                            .onGloballyPositioned { photoCenter = it.boundsInRoot().center }
                            .graphicsLayer {
                                translationX = drag.value.x + held.x
                                translationY = drag.value.y + held.y
                                rotationZ = -4f
                                val shrink = 1f - 0.7f * flight.value
                                scaleX = shrink
                                scaleY = shrink
                                alpha = if (still) 1f - flight.value else 1f
                            }
                            .width(240.dp)
                            .height(180.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Fam.Surface)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .semantics { contentDescription = photoLabel }
                            .pointerInput(step, catchers.size) {
                                if (step != ThrowStep.Looking || catchers.isEmpty()) return@pointerInput
                                detectDragGestures(
                                    onDrag = { change, amount ->
                                        change.consume()
                                        held += amount
                                    },
                                    onDragEnd = {
                                        val moved = held
                                        held = Offset.Zero
                                        // Measured outside the graphics layer: the center at rest.
                                        val rest = photoCenter
                                        val above = rest.y - (roundCenters.values.firstOrNull()?.y ?: 0f)
                                        val xs = catchers.map { (roundCenters[it.memberId]?.x ?: rest.x) - rest.x }
                                        val index = ThrowRules.aimed(moved.x, moved.y, xs, above, with(density) { MIN_UP.toPx() })
                                        scope.launch {
                                            drag.snapTo(moved)
                                            if (index == null) drag.animateTo(Offset.Zero, tween(BACK_MS))
                                        }
                                        if (index != null) throwTo(catchers[index])
                                    },
                                    onDragCancel = {
                                        val moved = held
                                        held = Offset.Zero
                                        scope.launch {
                                            drag.snapTo(moved)
                                            drag.animateTo(Offset.Zero, tween(BACK_MS))
                                        }
                                    },
                                )
                            },
                    ) {
                        StorageImage(path, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                }

                StageWords(step)

                Spacer(Modifier.height(16.dp))
                when (step) {
                    ThrowStep.Nobody, ThrowStep.BluetoothOff, is ThrowStep.Missed -> {
                        FamButton(stringResource(R.string.photo_throw_retry), onClick = ::again, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(12.dp))
                        FamButton(stringResource(R.string.photo_throw_cancel), onClick = onClose, kind = FamButtonKind.Secondary, modifier = Modifier.fillMaxWidth())
                    }
                    ThrowStep.Looking -> FamButton(
                        stringResource(R.string.photo_throw_cancel),
                        onClick = onClose,
                        kind = FamButtonKind.Secondary,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    else -> Spacer(Modifier.height(56.dp))
                }
            }

            if (step == ThrowStep.Ask) {
                AskSheet(
                    title = stringResource(R.string.photo_throw_ask_title),
                    body = stringResource(R.string.photo_throw_ask_body),
                    onAllow = { permissions.launch(NearbyPermissions.required().toTypedArray()) },
                    onNotNow = {
                        toss.asked = true
                        onClose()
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
    }
}

/** The words under the photo: what to do (C), where it went (D), why nothing happened (F). */
@Composable
private fun StageWords(step: ThrowStep) {
    val toss = LocalPhotoThrow.current
    val (title, body) = when (step) {
        ThrowStep.Looking -> stringResource(R.string.photo_throw_push) to null
        ThrowStep.Nobody -> stringResource(R.string.photo_throw_nobody_title) to stringResource(R.string.photo_throw_nobody_body)
        ThrowStep.BluetoothOff -> stringResource(R.string.photo_throw_bluetooth_title) to stringResource(R.string.photo_throw_bluetooth_body)
        is ThrowStep.Missed -> stringResource(R.string.photo_throw_missed_title) to stringResource(R.string.photo_throw_missed_body)
        is ThrowStep.Thrown -> stringResource(R.string.photo_throw_done, toss?.member(step.memberId)?.firstName.orEmpty()) to null
        else -> null to null
    }
    Column(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (title != null) {
            val done = step is ThrowStep.Thrown
            Text(
                if (done) "✨ $title" else title,
                color = if (done) Fam.Ink else Color.White,
                fontSize = FamSize.Title,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                modifier = if (done) {
                    Modifier.clip(FamRadius.Circle).background(Fam.Cream).padding(horizontal = 20.dp, vertical = 14.dp)
                } else {
                    Modifier
                },
            )
        }
        if (body != null) {
            Spacer(Modifier.height(8.dp))
            Text(body, color = Color.White, fontSize = FamSize.Body, textAlign = TextAlign.Center)
        }
    }
}

/** A phone of the family found nearby: its avatar of 72 dp and the first name, touched to throw. */
@Composable
private fun CatcherRound(
    name: String,
    aimed: Boolean,
    onThrow: () -> Unit,
    avatar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.photo_throw_to, name)
    Column(
        modifier
            .widthIn(min = 88.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClickLabel = label, onClick = onThrow)
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                onClick(label) {
                    onThrow()
                    true
                }
            }
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(ROUND + 8.dp)
                .border(3.dp, if (aimed) Fam.Highlight else Color.White.copy(alpha = 0.5f), FamRadius.Circle)
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) { avatar() }
        Spacer(Modifier.height(6.dp))
        Text(name, color = Color.White, fontSize = FamSize.Body, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The cream sheet of B and G: a hat, a title, one sentence, « Autoriser » and « Pas maintenant ». */
@Composable
internal fun AskSheet(title: String, body: String, onAllow: () -> Unit, onNotNow: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = FamRadius.Large, topEnd = FamRadius.Large))
            .background(Fam.Cream)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp),
    ) {
        // The words scroll, the two answers stay on screen: at 200 %, « Pas maintenant » was out of reach (GAZ-101, AUDIT-36).
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            Text("🎩✨", style = MaterialTheme.typography.displaySmall, modifier = Modifier.clearAndSetSemantics { })
            Spacer(Modifier.height(8.dp))
            Text(title, color = Fam.Ink, fontSize = FamSize.Heading, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            Text(body, color = Fam.Ink, fontSize = FamSize.Body)
        }
        Spacer(Modifier.height(20.dp))
        FamButton(stringResource(R.string.photo_throw_allow), onClick = onAllow, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        FamButton(stringResource(R.string.photo_throw_not_now), onClick = onNotNow, kind = FamButtonKind.Secondary, modifier = Modifier.fillMaxWidth())
    }
}

/** B when the permission is still to give, else C (or F when Bluetooth is off). */
private fun firstStep(context: Context): ThrowStep =
    if (!NearbyPermissions.granted(context)) ThrowStep.Ask else afterPermission(context)

private fun afterPermission(context: Context): ThrowStep =
    if (NearbyPermissions.bluetoothOn(context)) ThrowStep.Looking else ThrowStep.BluetoothOff

private val ROUND = 72.dp
private val MIN_UP = 80.dp
private const val FLIGHT_MS = 650
private const val FADE_MS = 300
private const val BACK_MS = 250
private const val DONE_MS = 3_000L
