package fr.familia.app.feature.trips.trace

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import fr.familia.app.R
import fr.familia.app.core.model.TripPlace
import fr.familia.app.core.model.TripPlaceKind
import fr.familia.app.core.model.TripStep
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

/** The places of [day] for the card « Aujourd'hui »: the accommodation of the night first, then the rest by hour. */
object TodayPlaces {
    fun of(places: List<TripPlace>, steps: List<TripStep>, day: LocalDate): List<TodayPlace> {
        val byId = steps.associateBy { it.id }
        val lodging = places.filter { p ->
            p.kind == TripPlaceKind.Lodging && p.checkIn != null && p.checkOut != null && !day.isBefore(p.checkIn) && day.isBefore(p.checkOut)
        }
        val others = places.filter { it.kind != TripPlaceKind.Lodging && it.day == day }
            .sortedWith(compareBy(nullsLast<LocalTime>()) { p: TripPlace -> p.arriveTime })
        return (lodging + others).map { p ->
            TodayPlace(
                id = p.id,
                kind = p.kind,
                name = p.name,
                time = p.arriveTime,
                arrived = p.kind == TripPlaceKind.Lodging && byId[p.stepId]?.arrival != null,
            )
        }
    }
}

/** The texts of the trace written outside of a screen (the notification). */
object TraceTexts {
    /** « La Plage · 8,4 km depuis 9 h 12 · s'arrête à 22 h ». */
    fun notificationText(context: Context, place: String, km: Double, startMinute: Int): String {
        val body = context.getString(R.string.trace_notification_text, DayTrace.kmLabel(km), DayTrace.timeLabel(startMinute))
        return if (place.isBlank()) body else "$place · $body"
    }
}

/**
 * The switch « Tracer ma journée » and its way to Android's window (écrans A, B, C): the sheet of
 * explanation once, the exact position (« Lorsque vous utilisez l'appli » is enough), then the
 * notifications on Android 13 and later. A refusal leaves the switch off and nothing else.
 */
@Composable
fun rememberTraceSwitch(
    tripId: String,
    familyId: String,
    memberId: String,
    today: LocalDate,
    tripEnd: LocalDate,
    place: String,
    onOpen: () -> Unit = {},
): TraceSwitchState {
    val context = LocalContext.current
    val store = remember(context) { TraceStore(context) }
    val running by TraceRunning.state.collectAsStateWithLifecycle()
    var sheet by rememberSaveable { mutableStateOf<TraceSheet?>(null) }

    fun begin() {
        val now = LocalTime.now()
        DayTraceService.start(
            context,
            TraceSession(tripId, familyId, memberId, today, tripEnd, place, now.hour * 60 + now.minute),
        )
    }

    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { begin() }

    fun withNotifications() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            begin()
        }
    }

    val location = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        when {
            result[Manifest.permission.ACCESS_FINE_LOCATION] == true -> withNotifications()
            // « Approximative » would give a false line (1 to 3 km off): said once, then nothing.
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true && !store.exactExplained -> {
                store.exactExplained = true
                sheet = TraceSheet.Exact
            }
        }
    }

    fun ask() {
        location.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    val live = running?.takeIf { it.tripId == tripId && it.day == today }
    // « Mon tracé du jour » once stopped: the points of today are on this phone (read again when it stops).
    var traced by remember { mutableStateOf(false) }
    LaunchedEffect(tripId, today, live == null) {
        traced = withContext(Dispatchers.IO) { store.points(familyId, tripId, today, memberId).isNotEmpty() }
    }
    return TraceSwitchState(
        switch = TraceSwitch(
            live = live,
            traced = traced,
            onOpen = onOpen,
            onToggle = { on ->
                when {
                    !on -> DayTraceService.stop(context)
                    // Another trace of this phone runs (another trip): it stops first, one at a time.
                    running != null && live == null -> DayTraceService.stop(context)
                    !store.explained -> sheet = TraceSheet.Explain
                    hasExact(context) -> withNotifications()
                    else -> ask()
                }
            },
        ),
        sheet = sheet,
        onAllow = {
            store.explained = true
            sheet = null
            ask()
        },
        onDismiss = { sheet = null },
    )
}

private fun hasExact(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

enum class TraceSheet { Explain, Exact }

/** The switch, and the sheet to show over the page (écran B), if any. */
class TraceSwitchState(
    val switch: TraceSwitch,
    val sheet: TraceSheet?,
    val onAllow: () -> Unit,
    val onDismiss: () -> Unit,
)
