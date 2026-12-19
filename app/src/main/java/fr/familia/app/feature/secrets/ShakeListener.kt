package fr.familia.app.feature.secrets

import android.content.Context
import android.content.SharedPreferences
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

/** « Secouer pour une surprise » (récit 159 ter): on by default, kept on this phone only. */
class SecretPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("familia", Context.MODE_PRIVATE)

    var shakeOn: Boolean
        get() = prefs.getBoolean(SHAKE_KEY, true)
        set(value) = prefs.edit { putBoolean(SHAKE_KEY, value) }

    internal fun watch(onChange: (Boolean) -> Unit): SharedPreferences.OnSharedPreferenceChangeListener {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key -> if (key == SHAKE_KEY) onChange(shakeOn) }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        return listener
    }

    internal fun unwatch(listener: SharedPreferences.OnSharedPreferenceChangeListener) {
        prefs.unregisterOnSharedPreferenceChangeListener(listener)
    }

    private companion object {
        const val SHAKE_KEY = "shakeSurprise"
    }
}

/** Whether « Secouer pour une surprise » is on, live: switched in Apparence, the Accueil follows. */
@Composable
fun rememberShakeOn(): Boolean {
    val context = LocalContext.current
    val prefs = remember(context) { SecretPreferences(context.applicationContext) }
    var on by remember(prefs) { mutableStateOf(prefs.shakeOn) }
    DisposableEffect(prefs) {
        on = prefs.shakeOn
        val listener = prefs.watch { on = it }
        onDispose { prefs.unwatch(listener) }
    }
    return on
}

/**
 * Listens to the accelerometer while [enabled] and the screen is in front (resumed), and calls
 * [onShake] at each shake. Nothing is listened to otherwise: no battery spent off the Accueil.
 */
@Composable
fun ListenForShake(enabled: Boolean, onShake: (nowMs: Long) -> Unit) {
    val context = LocalContext.current
    val resumed by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val listening = enabled && resumed.isAtLeast(Lifecycle.State.RESUMED)
    val latest by rememberUpdatedState(onShake)
    DisposableEffect(listening, context) {
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (!listening || manager == null || sensor == null) return@DisposableEffect onDispose { }
        val detector = ShakeDetector()
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val now = SystemClock.elapsedRealtime()
                if (detector.onReading(now, event.values[0], event.values[1], event.values[2])) latest(now)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { manager.unregisterListener(listener) }
    }
}
