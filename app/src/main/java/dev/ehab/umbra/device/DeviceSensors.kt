package dev.ehab.umbra.device

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import dev.ehab.umbra.domain.LevelTracker
import dev.ehab.umbra.domain.SensorKind
import dev.ehab.umbra.domain.Shadow
import kotlin.math.min

class DeviceSensors(private val context: Context) : SensorEventListener {
    private val manager = context.getSystemService(SensorManager::class.java)
    private val types = mapOf(
        SensorKind.LIGHT to Sensor.TYPE_LIGHT,
        SensorKind.PROXIMITY to Sensor.TYPE_PROXIMITY,
        SensorKind.ACCELEROMETER to Sensor.TYPE_ACCELEROMETER,
    )
    private var active = false
    private var tracker = LevelTracker()

    var missing: Set<SensorKind> = emptySet()
        private set
    var lux: Float? = null
        private set
    var shadow = Shadow()
        private set

    fun start() {
        if (active) return
        active = true
        missing = types.filterValues { type ->
            val sensor = manager?.getDefaultSensor(type)
            sensor == null || !manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_UI)
        }.keys
    }

    fun stop() {
        active = false
        manager?.unregisterListener(this)
        tracker = LevelTracker()
        lux = null
        shadow = Shadow()
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!active) return
        val ms = event.timestamp / 1_000_000L
        val values = event.values
        when (event.sensor.type) {
            Sensor.TYPE_LIGHT -> lux = values[0].takeIf { it.isFinite() && it >= 0f }
            Sensor.TYPE_ACCELEROMETER -> tracker.accept(values[0], values[1], values[2], ms)
            Sensor.TYPE_PROXIMITY -> {
                // Binary sensors often report their maximum range for "far".
                val cutoff = min(5f, event.sensor.maximumRange)
                if (cutoff > 0 && values[0].isFinite() && values[0] >= 0) {
                    shadow = shadow.observe(values[0] < cutoff, ms)
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit

    fun level(nowMs: Long) = tracker.status(nowMs)

    fun batteryPercent(): Int? {
        val battery = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?: return null
        val level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        return if (scale > 0 && level in 0..scale) (100L * level / scale).toInt() else null
    }
}
