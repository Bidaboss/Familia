package fr.familia.app.feature.whoisit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.model.WhoIsItFaceReview
import fr.familia.app.core.model.WhoIsItGuess
import fr.familia.app.core.model.WhoIsItSaid
import fr.familia.app.core.model.saidKey
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.FormSubmitButton
import fr.familia.app.core.ui.GlassButton
import fr.familia.app.core.ui.GlassColors
import fr.familia.app.core.ui.GlassInk
import fr.familia.app.core.ui.GlassSection
import fr.familia.app.core.ui.KinAvatar
import fr.familia.app.feature.trips.joinNames

/*
 * What the family said of each face of « Qui est-ce ? » (maquette qui-est-ce-tags-FIGE-v2, écrans 4
 * and 5): its author judges it before the reveal, then everyone reads it. Never a score.
 */

/** « Encore 2 à décider », on the page of the photo, and the way to the answers; its author only. */
@Composable
internal fun JudgeEntry(state: WhoIsItPostUiState.Ready, onOpen: () -> Unit) {
    GlassSection(stringResource(R.string.who_is_it_judge)) {
        JudgeStatus(state)
        GlassButton(stringResource(if (state.validated) R.string.who_is_it_judge_see else R.string.who_is_it_judge_open), onOpen, Modifier.fillMaxWidth(), enabled = !state.sending, strong = !state.validated)
    }
}

/** Where the author stands: to decide, all decided but not sent, validated. */
@Composable
private fun JudgeStatus(state: WhoIsItPostUiState.Ready) {
    val waiting = state.toDecide > 0
    val text = when {
        waiting -> pluralStringResource(R.plurals.who_is_it_judge_left, state.toDecide, state.toDecide)
        state.canValidate -> stringResource(R.string.who_is_it_judge_decided)
        state.revealed -> stringResource(R.string.who_is_it_judge_done_revealed)
        else -> stringResource(R.string.who_is_it_judge_done)
    }
    Text(
        text,
        color = if (waiting) GlassColors.Warning else GlassColors.Green,
        fontWeight = FontWeight.ExtraBold,
        fontSize = FamSize.Text,
        modifier = Modifier
            .fillMaxWidth()
            .clip(FamRadius.CardShape)
            .background(if (waiting) WaitYellow else GlassColors.GreenPale)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    )
}

/** Écran 4: a card per face with each answer once, « ✓ » and « ✕ », then « Valider les réponses ». */
@Composable
internal fun JudgeSections(state: WhoIsItPostUiState.Ready, actions: WhoIsItActions) {
    GlassSection(null) {
        RevealBanner(state)
        if (!state.revealed) {
            val total = maxOf(state.players, state.guesses.size)
            Text(pluralStringResource(R.plurals.who_is_it_judge_secret, state.guesses.size, state.guesses.size, total), color = GlassColors.Soft, fontSize = FamSize.Note)
        }
        JudgeStatus(state)
        Text(stringResource(R.string.who_is_it_judge_help), color = GlassColors.Soft, fontSize = FamSize.Note)
    }
    state.faces.forEachIndexed { face, review -> JudgeFace(face, review, enabled = !state.sending, actions) }
    if (state.failed) {
        GlassSection(null) {
            Text(stringResource(R.string.who_is_it_judge_failed), color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
    FormSubmitButton(
        stringResource(if (state.validated) R.string.who_is_it_judge_validated else R.string.who_is_it_judge),
        actions.onValidate,
        enabled = state.canValidate && !state.sending,
        busy = state.sending,
    )
}

@Composable
private fun JudgeFace(face: Int, review: WhoIsItFaceReview, enabled: Boolean, actions: WhoIsItActions) {
    GlassSection(null) {
        val title = when {
            review.name.name.isNotBlank() -> review.name.name
            review.nobody -> stringResource(R.string.who_is_it_face_still_unknown)
            else -> stringResource(R.string.who_is_it_judge_who)
        }
        val spoken = stringResource(R.string.who_is_it_face_named, face + 1, title)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.clearAndSetSemantics { heading(); contentDescription = spoken },
        ) {
            FaceNumber(face + 1, filled = true)
            Text(title, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Title)
        }
        if (review.said.isEmpty()) {
            Text(stringResource(R.string.who_is_it_judge_nothing), color = GlassColors.Soft, fontSize = FamSize.Note)
        }
        Column {
            review.said.forEachIndexed { i, said ->
                if (i > 0) HorizontalDivider(color = GlassColors.Line)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                ) {
                    Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}) {
                        Text(said.name.name, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Body)
                        Text(joinNames(said.by), color = GlassColors.Soft, fontSize = FamSize.Note)
                    }
                    if (review.asked) {
                        // « Retenir »: this answer becomes the name of a face its author did not know.
                        val kept = review.kept == said.key
                        val label = stringResource(if (kept) R.string.who_is_it_judge_kept_label else R.string.who_is_it_judge_keep_label, said.name.name)
                        GlassButton(
                            stringResource(if (kept) R.string.who_is_it_judge_kept else R.string.who_is_it_judge_keep),
                            { actions.onKeep(face, said.key) },
                            Modifier.semantics { contentDescription = label },
                            enabled = enabled,
                            strong = kept,
                        )
                    } else {
                        RightOrWrong(said, enabled) { right -> actions.onJudge(face, said.key, right) }
                    }
                }
            }
        }
        if (review.asked && review.said.isNotEmpty()) {
            GlassButton(
                stringResource(if (review.nobody) R.string.who_is_it_judge_nobody_chosen else R.string.who_is_it_judge_nobody),
                { actions.onKeep(face, null) },
                Modifier.fillMaxWidth(),
                enabled = enabled,
            )
        }
    }
}

/** « ✓ » and « ✕ », 56 dp each, said in words by TalkBack with the answer they are about. */
@Composable
private fun RightOrWrong(said: WhoIsItSaid, enabled: Boolean, onJudge: (Boolean) -> Unit) {
    Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        JudgeButton(Icons.Outlined.Check, stringResource(R.string.who_is_it_judge_right, said.name.name), said.right == true, GlassColors.Green, enabled) { onJudge(true) }
        JudgeButton(Icons.Outlined.Close, stringResource(R.string.who_is_it_judge_wrong, said.name.name), said.right == false, MaterialTheme.colorScheme.error, enabled) { onJudge(false) }
    }
}

@Composable
private fun JudgeButton(icon: ImageVector, label: String, chosen: Boolean, color: Color, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        shape = FamRadius.Circle,
        color = if (chosen) color else Fam.Surface,
        contentColor = if (chosen) Fam.OnDark else GlassColors.Brown,
        border = BorderStroke(1.5.dp, if (chosen) color else Fam.Edge),
        modifier = Modifier.size(56.dp).clip(FamRadius.Circle).selectable(selected = chosen, enabled = enabled, role = Role.RadioButton, onClick = onClick),
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = label) }
    }
}

/** Écran 5: the true names, and « Trouvé grâce à Inès et Jules » under a face its author did not know. */
@Composable
internal fun FacesAnswer(state: WhoIsItPostUiState.Ready) {
    val year = state.answer?.year
    // The pale green stays pale in the dark theme: dark ink in both.
    GlassInk { Column(Modifier.fillMaxWidth().clip(FamRadius.CardShape).background(GlassColors.GreenPale).padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(
            if (year == null) stringResource(R.string.who_is_it_answer) else stringResource(R.string.who_is_it_answer_in, year),
            color = GlassColors.Green,
            fontWeight = FontWeight.ExtraBold,
            fontSize = FamSize.Title,
            modifier = Modifier.semantics { heading() },
        )
        state.faces.forEachIndexed { face, review ->
            val thanks = review.thanksTo.takeIf { it.isNotEmpty() }?.let { stringResource(R.string.who_is_it_found_thanks, joinNames(it)) }
            FaceRow(face + 1, filled = true, text = review.name.name.ifBlank { stringResource(R.string.who_is_it_face_still_unknown) }, note = thanks)
        }
    } }
}

/** « Les réponses de chacun »: a touch on someone opens what they said of each face. */
@Composable
internal fun FacesGuesses(state: WhoIsItPostUiState.Ready) {
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    Column {
        state.guesses.forEachIndexed { i, guess ->
            if (i > 0) HorizontalDivider(color = GlassColors.Line)
            val opened = open == guess.memberId
            val stateText = stringResource(if (opened) R.string.who_is_it_guess_open else R.string.who_is_it_guess_closed)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clickable(role = Role.Button) { open = if (opened) null else guess.memberId }
                    .semantics { stateDescription = stateText },
            ) {
                KinAvatar(guess.memberId, guess.name, size = 40.dp)
                Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                    Text(guess.name, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Body)
                    Text(guessYear(guess, state.answer?.year), color = GlassColors.Soft, fontSize = FamSize.Note)
                }
                Icon(if (opened) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown, contentDescription = null, tint = GlassColors.Soft)
            }
            if (opened) GuessedFaces(guess, state.faces)
        }
    }
    Text(stringResource(R.string.who_is_it_no_score), color = GlassColors.Soft, fontSize = FamSize.Note)
}

/** « Vers 1960 », « 1961 🎯 », « Sans année ». */
@Composable
private fun guessYear(guess: WhoIsItGuess, year: Int?): String = when (guess.year) {
    null -> stringResource(R.string.who_is_it_guess_no_year)
    year -> stringResource(R.string.who_is_it_guess_good_year, guess.year)
    else -> stringResource(R.string.who_is_it_my_year, guess.year)
}

@Composable
private fun GuessedFaces(guess: WhoIsItGuess, faces: List<WhoIsItFaceReview>) {
    // An app from before the faces wrote one text for the whole photo.
    if (guess.names.isEmpty()) {
        Text(guess.who.ifBlank { stringResource(R.string.who_is_it_badge_dont_know) }, modifier = Modifier.padding(start = 12.dp, bottom = 12.dp))
        return
    }
    Column(Modifier.padding(start = 12.dp, bottom = 8.dp)) {
        faces.forEachIndexed { face, review ->
            val name = guess.names.getOrNull(face)
            val key = name?.saidKey()
            val said = review.said.firstOrNull { it.key == key }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp).semantics(mergeDescendants = true) {},
            ) {
                FaceNumber(face + 1, filled = false)
                Text(if (name == null || key == null) stringResource(R.string.who_is_it_face_unknown) else name.name, fontSize = FamSize.Text, modifier = Modifier.weight(1f))
                when {
                    said == null || said.right == false -> Unit
                    said.right == true -> FaceTag(stringResource(R.string.who_is_it_badge_found), GlassColors.Green, GlassColors.GreenPale)
                    else -> FaceTag(stringResource(R.string.who_is_it_badge_to_judge), GlassColors.Warning, WaitYellow)
                }
            }
        }
    }
}

@Composable
private fun FaceTag(text: String, color: Color, background: Color) {
    Text(
        text,
        color = color,
        fontWeight = FontWeight.ExtraBold,
        fontSize = FamSize.Note,
        modifier = Modifier.clip(FamRadius.SmallShape).background(background).padding(horizontal = 10.dp, vertical = 4.dp),
    )
}
