package fr.familia.app.feature.tales

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.ui.FamButton
import fr.familia.app.core.ui.FamButtonKind
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Tale
import fr.familia.app.core.model.TaleMine
import fr.familia.app.core.model.TaleStatus
import fr.familia.app.core.model.taleVoicesLeft
import fr.familia.app.core.model.writesTaleFor
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.viewas.LocalViewAs
import fr.familia.app.feature.home.MyDayLine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/*
 * « Ma journée », à répondre (maquette R, S, proposition de l'admin du 19/12): while a story is
 * being written, every member who may write finds it among the answers, except the authors of the
 * two last sentences and who said « Pas cette fois ». It counts in the badge like any answer.
 */

/** The pale blue of the round under the dragon (R). */
private val TaleDayRound = Fam.BandBluePale

/**
 * The line of « Ma journée » for the story, or null when it does not wait for me (none, one of the
 * two last authors, my end and vote given, « Pas cette fois », « Voir comme »). The same line follows
 * the times of the concours de fins (C, G, K): the countdown, « À toi d'écrire la fin », « Choisis la
 * meilleure fin » (with the voices of the children I vote for). [onWrite] opens the volet.
 */
@Composable
fun rememberTaleDayLine(container: AppContainer?, currentMember: Member, onWrite: () -> Unit): MyDayLine? {
    val tales = container?.taleRepository
    val row = rememberTaleRow(tales, currentMember.id)
    val kids = rememberTaleKids(container, currentMember)
    if (row == null || LocalViewAs.current.viewed != null || tales == null) return null
    val open = row.open ?: return null
    if (!taleWaitsForMe(open, row.mine, kids.map { it.id })) return null
    val scope = rememberCoroutineScope()
    val today = taleToday()
    val title = when (open.status) {
        TaleStatus.Ending -> stringResource(R.string.tale_day_end_title)
        TaleStatus.Voting -> stringResource(R.string.tale_day_vote_title)
        else -> stringResource(R.string.tale_day_title)
    }
    val detail = taleDayDetail(open, row.mine, kids, today)
    val kidsLeft = taleKidsLeft(open, row.mine, kids)
    val action = when (open.status) {
        TaleStatus.Ending -> if (kidsLeft != null) stringResource(R.string.tale_write_end_kid, kidsLeft) else stringResource(R.string.tale_write_end)
        TaleStatus.Voting -> if (kidsLeft != null) stringResource(R.string.tale_choose_kid, kidsLeft) else stringResource(R.string.tale_vote)
        else -> stringResource(if (open.countdown == 1) R.string.tale_write_last else R.string.tale_write)
    }
    val icon = if (open.status == TaleStatus.Voting) TaleUrnPicto else TaleQuillPicto
    val skip: () -> Unit = {
        scope.launch {
            try {
                tales.skip(open.id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Nothing lost: the line simply stays, « Pas cette fois » can be touched again.
            }
        }
    }
    return MyDayLine(
        // A new key at each time: « Pas cette fois » of one time leaves the next one in the list.
        key = "tale-${open.id}-${open.status.name.lowercase()}",
        emoji = "",
        title = title,
        detail = detail,
        action = action,
        content = { TaleDayRow(title, detail, onWrite = onWrite, onSkip = skip, action = action, icon = icon) },
        onAction = onWrite,
    )
}

/** The children without the app [me] writes and votes for, live (empty while unknown). */
@Composable
fun rememberTaleKids(container: AppContainer?, me: Member): List<Member> {
    val flow = remember(container, me.id) {
        container?.memberRepository?.observeFamily()
            ?.map { family -> family.members.filter { writesTaleFor(me, it) } }
            ?.catch { e -> if (e is CancellationException) throw e else emit(emptyList()) }
            ?: flowOf(emptyList())
    }
    return flow.collectAsStateWithLifecycle(initialValue = emptyList()).value
}

/**
 * « 4 phrases · se dévoile dim. 27 déc. », « Plus que 3 phrases avant la fin », « Demain, on écrit la
 * fin », « L'histoire sans fin · jusqu'à demain 9 h », « L'histoire sans fin · pour Jules, jusqu'à demain 9 h »
 * (mine is given), « L'histoire sans fin · 2 voix : toi et Jules ».
 */
@Composable
private fun taleDayDetail(open: Tale, mine: TaleMine?, kids: List<Member>, today: java.time.LocalDate): String {
    val countdown = open.countdown
    val kidsLeft = taleKidsLeft(open, mine, kids)
    return when {
        kidsLeft != null -> {
            val at = if (open.status == TaleStatus.Voting) open.revealAt else open.votingAt
            stringResource(R.string.tale_day_until_kid, kidsLeft, at?.let { taleWhen(it, today) } ?: stringResource(R.string.tale_when_tomorrow))
        }
        open.status == TaleStatus.Voting && kids.isNotEmpty() -> {
            val left = taleVoicesLeft(open, mine, kids.map { it.id })
            val names = kids.filter { it.id in left }.map { it.firstName }
            if (null in left && names.isNotEmpty()) stringResource(R.string.tale_day_voices, names.size + 1, names.joinToString(", ")) else taleDayUntil(open.revealAt, today)
        }
        open.status == TaleStatus.Voting -> taleDayUntil(open.revealAt, today)
        open.status == TaleStatus.Ending -> taleDayUntil(open.votingAt, today)
        countdown != null -> pluralStringResource(R.plurals.tale_countdown, countdown, countdown)
        open.endsTomorrow -> stringResource(R.string.tale_ends_tomorrow)
        else -> {
            val sentences = pluralStringResource(R.plurals.tale_sentences, open.count, open.count)
            val day = open.revealAt?.let { taleDayLabel(it) } ?: return sentences
            stringResource(R.string.tale_day_detail, sentences, day)
        }
    }
}

@Composable
private fun taleDayUntil(at: java.time.Instant?, today: java.time.LocalDate): String =
    at?.let { stringResource(R.string.tale_day_until, taleWhen(it, today)) } ?: stringResource(R.string.tale_title)

/**
 * R: the dragon on a pale blue round, « L'histoire sans fin continue », the count and the day (the
 * last sentence is not copied: it is read on opening), then « Écrire la suite » (the quill) and « Pas cette
 * fois », side by side when they fit, else stacked (measured).
 */
@Composable
fun TaleDayRow(
    title: String,
    detail: String,
    onWrite: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
    action: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector = TaleQuillPicto,
) {
    var skipping by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp).clip(CircleShape).background(TaleDayRound)) {
                Image(painterResource(R.drawable.ic_histoire_sans_fin), contentDescription = null, modifier = Modifier.size(30.dp).clearAndSetSemantics { })
            }
            Column(Modifier.padding(start = 12.dp)) {
                Text(title, color = Fam.Ink, fontSize = FamSize.Text, fontWeight = FontWeight.ExtraBold)
                Text(detail, color = Fam.InkSoft, fontSize = FamSize.Note, fontWeight = FontWeight.SemiBold)
            }
        }
        TalePair(
            first = { m -> FamButton(action ?: stringResource(R.string.tale_write), onClick = onWrite, modifier = m, icon = icon) },
            second = { m ->
                FamButton(
                    stringResource(R.string.tale_day_skip),
                    onClick = {
                        skipping = true
                        onSkip()
                    },
                    modifier = m,
                    kind = FamButtonKind.Secondary,
                    enabled = !skipping,
                )
            },
            modifier = Modifier.padding(start = 52.dp, top = 8.dp),
        )
    }
}
