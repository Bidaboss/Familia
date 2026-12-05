package fr.familia.app.feature.members.admin

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import fr.familia.app.core.ui.ClayCardTitle
import fr.familia.app.core.ui.ClaySpacing
import fr.familia.app.core.usage.ReadMeter
import kotlinx.coroutines.delay

/**
 * Whether « Suivi et coûts » shows the relevé des lectures (AUDIT-13). Only the real Administration
 * of the test app provides true: the previews and screenshots never show it.
 */
internal val LocalShowReadMeter = compositionLocalOf { false }

/**
 * Relevé des lectures Firestore of this phone, in the test app only (AUDIT-13): the screens and
 * sources that read the most, to share with the developer. Text only, not translated: a tool.
 */
@Composable
internal fun ReadMeterSection(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var report by remember { mutableStateOf(ReadMeter.report()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000)
            report = ReadMeter.report()
        }
    }
    Column(
        modifier.fillMaxWidth().padding(horizontal = ClaySpacing.screen, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ClayCardTitle("Relevé des lectures (appli de test)", style = MaterialTheme.typography.titleMedium)
        Text(report.lines().take(24).joinToString("\n"), style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Relevé des lectures Familia")
                    putExtra(Intent.EXTRA_TEXT, ReadMeter.report())
                }
                context.startActivity(Intent.createChooser(send, null))
            }) { Text("Partager le relevé") }
            OutlinedButton(onClick = {
                ReadMeter.reset()
                report = ReadMeter.report()
            }) { Text("Remettre à zéro") }
        }
    }
}
