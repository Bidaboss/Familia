package fr.familia.app.feature.trips.trace

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import fr.familia.app.FamiliaApplication
import fr.familia.app.MainActivity
import fr.familia.app.R
import fr.familia.app.core.notifications.FamiliaMessagingService
import fr.familia.app.core.notifications.NotificationChannels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

/**
 * « Tracer ma journée » (récit 151, écran D): a service in the foreground, of type location, that
 * notes where the phone is once a minute while the member wants it. It only starts from the switch
 * of the page (the app in use: « Lorsque vous utilisez l'appli » is enough, never « Toujours »), shows
 * a notification that cannot be swiped away with « Voir le tracé » and « Arrêter », and stops by
 * itself at 22 h, at the end of the trip and under 15 % of battery. The points stay on the phone and
 * go to the server in batches, one document per person and day.
 */
class DayTraceService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var store: TraceStore
    private var session: TraceSession? = null
    private val points = mutableListOf<TracePoint>()
    private var unsent = 0
    private var battery: Int? = null
    private var charging = false
    private var finished = false

    private val listener = LocationListener { onFix(it) }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (level >= 0 && scale > 0) battery = level * 100 / scale
            val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
            charging = plugged != 0
            check()
        }
    }

    /** Every minute, even without a fix: 22 h comes at its time in a tunnel too. */
    private val tick = object : Runnable {
        override fun run() {
            check()
            if (!finished) handler.postDelayed(this, DayTrace.INTERVAL_MS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        store = TraceStore(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            finish(null)
            return START_NOT_STICKY
        }
        if (session != null) return START_NOT_STICKY
        val current = store.session()
        if (current == null || !hasPermission()) {
            stopSelf()
            return START_NOT_STICKY
        }
        session = current
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                running(current, 0.0),
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0,
            )
        } catch (e: Exception) {
            // Android refused (the permission taken back, the app no longer in use): nothing runs.
            store.clear()
            stopSelf()
            return START_NOT_STICKY
        }
        // Relaunched the same day, the trace goes on from its points (« Relancer reprend le même tracé »).
        points.clear()
        points.addAll(store.points(current))
        store.sweep(current.day)
        publish()
        ContextCompat.registerReceiver(this, batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED)
        listen()
        handler.post(tick)
        return START_NOT_STICKY
    }

    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private fun listen() {
        val manager = getSystemService(LocationManager::class.java) ?: return
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }
        val provider = providers.firstOrNull { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) } ?: return
        runCatching { manager.requestLocationUpdates(provider, DayTrace.INTERVAL_MS, DayTrace.MIN_MOVE_M.toFloat(), listener, Looper.getMainLooper()) }
    }

    private fun onFix(location: Location) {
        val current = session ?: return
        if (finished || check()) return
        val now = LocalTime.now()
        val point = TracePoint(location.latitude, location.longitude, now.hour * 60 + now.minute)
        if (!DayTrace.keeps(points.lastOrNull(), point)) return
        points += point
        store.append(current, point)
        unsent++
        publish()
        if (unsent >= DayTrace.BATCH_POINTS) send()
    }

    /** Stops the trace when its time has come; true when it did. */
    private fun check(): Boolean {
        val current = session ?: return false
        val reason = DayTrace.stopReason(LocalTime.now(), LocalDate.now(), current.day, current.tripEnd, battery, charging) ?: return false
        finish(reason)
        return true
    }

    private fun publish() {
        val current = session ?: return
        val km = DayTrace.km(points)
        TraceRunning.set(TraceLive(current.tripId, current.day, current.startMinute, km))
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED ||
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU
        ) {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, running(current, km))
        }
    }

    private fun send() {
        val current = session ?: return
        val repository = (application as? FamiliaApplication)?.container?.forFamily(current.familyId)?.dayTraceRepository ?: return
        val all = points.toList()
        unsent = 0
        scope.launch {
            runCatching { repository.save(current.tripId, current.memberId, current.day, all, current.startMinute) }
        }
    }

    /** [reason] null: « Arrêter », touched by the member. */
    private fun finish(reason: TraceStop?) {
        if (finished) return
        finished = true
        handler.removeCallbacks(tick)
        runCatching { getSystemService(LocationManager::class.java)?.removeUpdates(listener) }
        runCatching { unregisterReceiver(batteryReceiver) }
        if (points.isNotEmpty()) send()
        val current = session
        store.clear()
        TraceRunning.set(null)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        if (current != null && reason != null) ended(current, reason)
        stopSelf()
    }

    override fun onDestroy() {
        if (!finished && session != null) {
            // Android closed it: what is on the phone goes, the switch shows off; relaunch goes on.
            handler.removeCallbacks(tick)
            runCatching { getSystemService(LocationManager::class.java)?.removeUpdates(listener) }
            runCatching { unregisterReceiver(batteryReceiver) }
            if (points.isNotEmpty()) send()
            TraceRunning.set(null)
        }
        // The last batch is already written in the local cache of Firestore, which sends it later.
        handler.postDelayed({ scope.cancel() }, 2_000)
        super.onDestroy()
    }

    private fun openTrip(session: TraceSession, code: Int): PendingIntent {
        val open = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(FamiliaMessagingService.EXTRA_TRIP_ID, session.tripId)
            .putExtra(FamiliaMessagingService.EXTRA_FAMILY_ID, session.familyId)
            .putExtra(FamiliaMessagingService.EXTRA_TRACE_DAY, session.day.toString())
        return PendingIntent.getActivity(this, code, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Écran D: « Trace de ta journée en cours · La Plage · 8,4 km depuis 9 h 12 · s'arrête à 22 h ». */
    private fun running(session: TraceSession, km: Double): Notification {
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, DayTraceService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val see = openTrip(session, 2)
        val text = TraceTexts.notificationText(this, session.place, km, session.startMinute)
        return NotificationCompat.Builder(this, NotificationChannels.TRACE)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(this, R.color.notification_accent))
            .setContentTitle(getString(R.string.trace_notification_title))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(see)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, getString(R.string.trace_notification_see), see)
            .addAction(0, getString(R.string.trace_notification_stop), stop)
            .build()
    }

    /** At 22 h « Ta journée est tracée : 14,2 km », or why it stopped (battery, end of the trip). */
    private fun ended(session: TraceSession, reason: TraceStop) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        val km = DayTrace.kmLabel(DayTrace.km(points))
        val (title, text) = when (reason) {
            TraceStop.Evening -> getString(R.string.trace_done_title, km) to getString(R.string.trace_done_text)
            TraceStop.Battery -> getString(R.string.trace_battery_title) to getString(R.string.trace_battery_text, DayTrace.MIN_BATTERY, km)
            TraceStop.TripEnded -> getString(R.string.trace_trip_ended_title) to getString(R.string.trace_trip_ended_text, km)
        }
        val notice = NotificationCompat.Builder(this, NotificationChannels.TRACE)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(ContextCompat.getColor(this, R.color.notification_accent))
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openTrip(session, 3))
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(this).notify(ENDED_ID, notice)
    }

    companion object {
        private const val NOTIFICATION_ID = 151
        private const val ENDED_ID = 152
        private const val ACTION_STOP = "fr.familia.app.trace.STOP"

        /** Starts the trace of [session] (from the switch, the app in use). */
        fun start(context: Context, session: TraceSession) {
            val store = TraceStore(context)
            store.keepFirstMinute(session)
            val first = store.firstMinute(session) ?: session.startMinute
            store.start(session.copy(startMinute = first))
            ContextCompat.startForegroundService(context, Intent(context, DayTraceService::class.java))
        }

        /** « Arrêter » from the switch. */
        fun stop(context: Context) {
            if (TraceRunning.state.value == null) return
            context.startService(Intent(context, DayTraceService::class.java).setAction(ACTION_STOP))
        }
    }
}
