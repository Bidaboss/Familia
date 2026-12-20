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
import fr.familia.app.core.ui.FamButtonTone
import fr.familia.app.core.data.AppContainer
import fr.familia.app.core.model.Member
import fr.familia.app.core.model.Tale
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
 * The line of « Ma journée » for the story being written, or null when it does not wait for me
 * (none, one of the two last authors, « Pas cette fois », « Voir comme »). [onWrite] opens the volet D.
 */
@Composable
fun rememberTaleDayLine(container: AppContainer?, currentMember: Member, onWrite: () -> Unit): MyDayLine? {
    val tales = container?.taleRepository
    val row = rememberTaleRow(tales, currentMember.id) ?: return null
    if (LocalViewAs.current.viewed != null || tales == null) return null
    val open = row.open ?: return null
    if (!taleWaitsForMe(open, row.mine)) return null
    val scope = rememberCoroutineScope()
    val title = stringResource(R.string.tale_day_title)
    val detail = taleDayDetail(open)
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
        key = "tale-${open.id}",
        emoji = "",
        title = title,
        detail = detail,
        action = stringResource(R.string.tale_write),
        content = { TaleDayRow(title, detail, onWrite = onWrite, onSkip = skip) },
        onAction = onWrite,
    )
}

/** « 4 phrases · se dévoile dim. 27 déc. » */
@Composable
private fun taleDayDetail(open: Tale): String {
    val sentences = pluralStringResource(R.plurals.tale_sentences, open.count, open.count)
    val day = open.revealAt?.let { taleDayLabel(it) } ?: return sentences
    return stringResource(R.string.tale_day_detail, sentences, day)
}

/**
 * R: the dragon on a pale blue round, « L'histoire sans fin continue », the count and the day (the
 * last sentence is not copied: it is read on opening), then « ✍️ Écrire la suite » and « Pas cette
 * fois », side by side when they fit, else stacked (measured).
 */
@Composable
fun TaleDayRow(title: String, detail: String, onWrite: () -> Unit, onSkip: () -> Unit, modifier: Modifier = Modifier) {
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
            first = { m -> FamButton(stringResource(R.string.tale_write), onClick = onWrite, modifier = m, tone = FamButtonTone.Story) },
            second = { m ->
                FamButton(
                    stringResource(R.string.tale_day_skip),
                    onClick = {
                        skipping = true
                        onSkip()
                    },
                    modifier = m,
                    kind = FamButtonKind.Secondary,
                    tone = FamButtonTone.Story,
                    enabled = !skipping,
                )
            },
            modifier = Modifier.padding(start = 52.dp, top = 8.dp),
        )
    }
}
