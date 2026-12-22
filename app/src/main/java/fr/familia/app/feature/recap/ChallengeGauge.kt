package fr.familia.app.feature.recap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.model.MonthChallenge

/** The challenge of the month: its title and a gauge that moves by itself, never a name. */
@Composable
internal fun ChallengeGauge(challenge: MonthChallenge) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.tree_challenge, challenge.emoji, challenge.title),
            style = MaterialTheme.typography.titleMedium,
        )
        val gauge = stringResource(R.string.tree_challenge_progress, challenge.progress, challenge.target)
        LinearProgressIndicator(
            progress = { challenge.fraction },
            modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp)).semantics { contentDescription = gauge },
        )
        Text(
            if (challenge.achieved) stringResource(R.string.tree_challenge_done) else gauge,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
