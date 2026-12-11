package fr.familia.app.core.power

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fr.familia.app.R
import fr.familia.app.core.theme.Fam
import fr.familia.app.core.theme.FamRadius
import fr.familia.app.core.theme.FamSize
import fr.familia.app.core.ui.FormSubmitButton

/** What the eco line and its sheet show: the level now (null when unknown), and whether Android's saver is on. */
data class BatteryNow(val percent: Int?, val systemSaver: Boolean)

private fun readBatteryNow(context: Context, battery: Intent?): BatteryNow {
    val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
    val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
    val powerSave = (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode == true
    return BatteryNow(if (level >= 0 && scale > 0) level * 100 / scale else null, powerSave)
}

/** The level of the battery, live while shown: the line says the real « 18 % », then « 17 % ». */
@Composable
private fun rememberBatteryNow(): BatteryNow {
    val context = LocalContext.current
    var now by remember(context) {
        mutableStateOf(readBatteryNow(context, runCatching { context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull()))
    }
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, intent: Intent) {
                val battery = if (intent.action == Intent.ACTION_BATTERY_CHANGED) intent else context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                now = readBatteryNow(context, battery)
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }
        now = readBatteryNow(context, context.registerReceiver(receiver, filter))
        onDispose { context.unregisterReceiver(receiver) }
    }
    return now
}

/**
 * The line of the trips list in économie d'énergie (maquette economie-energie-v3, piste B, validée
 * le 04/12): « 🔋 18 % · économie d'énergie » and a round « i », 48 dp, green. A touch anywhere on it
 * opens the cream sheet « Mode éco » ([EcoSheet]). Replaces the big [BatterySavingBanner] on the list only.
 */
@Composable
fun EcoLine(modifier: Modifier = Modifier) {
    val battery = rememberBatteryNow()
    var open by rememberSaveable { mutableStateOf(false) }
    val text = battery.percent?.let { stringResource(R.string.battery_eco_line_level, it) } ?: stringResource(R.string.battery_eco_line)
    val more = stringResource(R.string.battery_eco_more)
    // The touch zone is 56 dp (rule of the app); the green pill drawn inside stays at 48 dp, as on the maquette.
    // No live region: TalkBack would read every percent lost while the list is open (note C de la relecture).
    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(role = Role.Button, onClick = { open = true })
            .clearAndSetSemantics { contentDescription = "$text. $more" },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(FamRadius.Circle)
                .background(Fam.EcoPale)
                .border(BorderStroke(1.5.dp, Fam.EcoLine), FamRadius.Circle)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("🔋", fontSize = FamSize.Title)
            Text(text, color = Fam.Eco, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Box(
                Modifier.size(28.dp).border(2.dp, Fam.Eco, FamRadius.Circle),
                contentAlignment = Alignment.Center,
            ) {
                Text("i", color = Fam.Eco, fontWeight = FontWeight.ExtraBold, fontSize = FamSize.Note)
            }
        }
    }
    if (open) EcoSheet(battery, onDismiss = { open = false })
}

/** The cream sheet « Mode éco » (colonne C de la maquette): the leaf, the level, why, and « Compris ». */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EcoSheet(battery: BatteryNow, onDismiss: () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Fam.Cream,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(52.dp).clip(FamRadius.Circle).background(Fam.EcoPale), contentAlignment = Alignment.Center) {
                    Text("🍃", fontSize = FamSize.Hero)
                }
                Column {
                    Text(
                        stringResource(R.string.battery_eco_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = Fam.Ink,
                        modifier = Modifier.semantics { heading() },
                    )
                    val sub = battery.percent?.let { stringResource(R.string.battery_eco_level, it) }
                        ?: stringResource(R.string.battery_eco_saver).takeIf { battery.systemSaver }
                    if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = Fam.InkSoft)
                }
            }
            Text(
                stringResource(R.string.battery_eco_body),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = Fam.Ink,
            )
            FormSubmitButton(stringResource(R.string.battery_eco_ok), onClick = onDismiss, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
